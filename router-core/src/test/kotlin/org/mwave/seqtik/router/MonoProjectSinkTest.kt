package org.mwave.seqtik.router

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.*

class MonoProjectSinkTest {
    private class Port : OutputPort {
        val bytes = mutableListOf<List<Int>>()
        var failOff = false
        override fun send(bytes: ByteArray) {
            val msg = bytes.map { it.toInt() and 255 }
            if (failOff && msg[0] and 0xF0 == 0x80) throw java.io.IOException("uncertain Off")
            this.bytes += msg
        }
        override fun close() {}
    }
    private class Fixture(limits: RouterLimits = RouterLimits()) {
        val router = MidiRouter(Clock { 0L }, limits, false)
        val a = Port()
        val b = Port()
        val mono: MonoProjectSink
        init {
            router.attach("A", "port-a", a)
            router.attach("B", "port-b", b)
            router.rearm("A", setOf(1))
            router.rearm("B", setOf(1))
            val v = router.snapshot().single { it.route == "A" }
            mono = MonoProjectSink(router, listOf(MonoTarget("A", v.session, v.generation, 1)))
        }
        fun drain(route: String = "A") {
            repeat(2048) { router.perform(router.reserve(route) ?: return) }
            error("Drain limit")
        }
        private var sequence = 0L
        fun event(id: String, pitch: Int, kind: Kind = Kind.ON, route: String = "A", channel: Int = 1,
                  exact: Rational = Rational.of(++sequence), reconstructed: Boolean = false) =
            PlannedEvent(exact.floorLong(), exact, Rational.ZERO, route, channel, pitch, if (kind == Kind.ON) 91 else 0,
                kind, OwnerId(id, "note"), 1, sequence, exact.floorLong(), reconstructed)
        fun send(id: String, pitch: Int, kind: Kind = Kind.ON, route: String = "A"): Admission {
            val admitted = mono.submit(event(id, pitch, kind, route))
            return mono.flush().lastOrNull() ?: admitted
        }
        fun boundary(vararg events: PlannedEvent) {
            events.forEach { assertTrue(mono.submit(it) is Admission.Recorded) }
            assertTrue(mono.flush().all { it is Admission.Recorded })
        }
    }
    @Test fun coincidentAttacksEmitOnlyFinalWinnerAndJointEndDoesNotRestore() {
        val f = Fixture()
        f.boundary(f.event("a", 48, exact = Rational.ZERO), f.event("b", 55, exact = Rational.ZERO))
        f.drain()
        assertEquals(listOf(0x90 to 55), f.a.bytes.map { it[0] to it[1] })
        val end = Rational.of(1)
        f.boundary(f.event("b", 55, Kind.OFF, exact = end), f.event("a", 48, Kind.OFF, exact = end))
        f.drain()
        assertEquals(listOf(0x90 to 55, 0x80 to 55), f.a.bytes.map { it[0] to it[1] })
    }

    @Test fun winnerEndsAndNewAttackCoincidesWithoutTransientRestoration() {
        val f = Fixture()
        f.send("a", 48); f.send("b", 55); f.drain()
        val at = Rational.of(3)
        f.boundary(f.event("b", 55, Kind.OFF, exact = at), f.event("c", 60, exact = at))
        f.drain()
        assertEquals(listOf(0x90 to 48, 0x80 to 48, 0x90 to 55, 0x80 to 55, 0x90 to 60),
            f.a.bytes.map { it[0] to it[1] })
        assertEquals(0L, f.mono.restored)
    }

    @Test fun sameOwnerOffOnRetriggersAndDifferentExactTimesNeverCollapse() {
        val f = Fixture()
        f.send("a", 48); f.drain()
        val at = Rational.of(2)
        f.boundary(f.event("a", 48, Kind.OFF, exact = at), f.event("a", 48, exact = at))
        f.drain()
        assertEquals(listOf(0x90, 0x80, 0x90), f.a.bytes.map { it[0] })
        f.boundary(f.event("b", 55, exact = Rational.of(7, 2)), f.event("c", 60, exact = Rational.of(15, 4)))
        f.drain()
        assertEquals(listOf(48, 48, 55, 60), f.a.bytes.filter { it[0] == 0x90 }.map { it[1] })
    }

    @Test fun panicBeforeFlushAndRetirementDiscardBufferedAttacks() {
        val f = Fixture()
        assertTrue(f.mono.submit(f.event("a", 48)) is Admission.Recorded)
        f.router.panic("A", setOf(1))
        assertTrue(f.mono.flush().single() is Admission.RouteRejected)
        f.drain()
        assertTrue(f.a.bytes.isEmpty())
        val g = Fixture()
        g.mono.submit(g.event("a", 48))
        g.mono.retire()
        g.router.stopProducer()
        assertTrue(g.mono.flush().isEmpty())
        g.drain()
        assertTrue(g.a.bytes.isEmpty())
    }

    @Test fun reconstructedAndAliasedRoutesRemainFailClosed() {
        val f = Fixture()
        f.router.panic("A", setOf(1))
        assertTrue(f.router.rearm("A", setOf(1)))
        assertTrue(f.mono.submit(f.event("a", 48, reconstructed = true)) is Admission.Recorded)
        assertTrue(f.mono.flush().single() is Admission.RouteRejected)
        f.drain()
        assertTrue(f.a.bytes.isEmpty())
        val g = Fixture()
        g.router.alias("alias-a", "A")
        assertTrue(g.mono.submit(g.event("a", 48)) is Admission.RouteRejected)
        g.drain()
        assertTrue(g.a.bytes.isEmpty())
    }

    @Test fun lastNoteWinsAndStillHeldNoteResumesWithOffBeforeOn() {
        val f = Fixture()
        f.send("a", 48); f.send("b", 55); f.send("c", 60)
        f.send("b", 55, Kind.OFF)
        f.send("c", 60, Kind.OFF)
        f.send("a", 48, Kind.OFF)
        f.drain()
        assertEquals(listOf(0x90 to 48, 0x80 to 48, 0x90 to 55, 0x80 to 55,
            0x90 to 60, 0x80 to 60, 0x90 to 48, 0x80 to 48), f.a.bytes.map { it[0] to it[1] })
        assertEquals(2L, f.mono.suppressed)
        assertEquals(1L, f.mono.restored)
    }

    @Test fun samePitchOwnersRetriggerAndPolyRouteIsIndependent() {
        val f = Fixture()
        f.send("a", 60); f.send("b", 60)
        f.send("x", 64, route = "B"); f.send("y", 67, route = "B")
        f.send("b", 60, Kind.OFF); f.send("a", 60, Kind.OFF)
        f.drain(); f.drain("B")
        assertEquals(listOf(0x90, 0x80, 0x90, 0x80, 0x90, 0x80), f.a.bytes.map { it[0] })
        assertEquals(listOf(64, 67), f.b.bytes.map { it[1] })
    }

    @Test fun uncertainOffNeverAllowsReplacementOn() {
        val f = Fixture()
        f.send("a", 48); f.drain()
        f.a.failOff = true
        f.send("b", 55); f.drain()
        assertEquals(listOf(48), f.a.bytes.filter { it[0] == 0x90 }.map { it[1] })
        assertTrue(f.router.snapshot().single { it.route == "A" }.armed.isEmpty())
        assertTrue(f.send("c", 60) is Admission.RouteRejected)
        f.send("x", 64, route = "B"); f.drain("B")
        assertEquals(64, f.b.bytes.single()[1])
    }

    @Test fun queueFullDisarmsWithoutLeakingAnotherAttack() {
        val f = Fixture(RouterLimits(queued = 1))
        f.send("a", 48); f.drain()
        assertTrue(f.send("b", 55) is Admission.RouteRejected)
        f.drain()
        assertEquals(listOf(0x90 to 48, 0x80 to 48), f.a.bytes.map { it[0] to it[1] })
        assertTrue(f.router.snapshot().single { it.route == "A" }.armed.isEmpty())
    }

    @Test fun retirementAndStopDoNotRestoreDisplacedNote() {
        val f = Fixture()
        f.send("a", 48); f.send("b", 55); f.drain()
        f.mono.retire()
        f.router.stopProducer()
        assertTrue(f.send("b", 55, Kind.OFF) is Admission.RouteRejected)
        f.drain()
        assertEquals(listOf(48, 55), f.a.bytes.filter { it[0] == 0x90 }.map { it[1] })
        assertEquals(listOf(48, 55), f.a.bytes.filter { it[0] == 0x80 }.map { it[1] })
    }

    @Test fun panicAndWrongChannelFailClosed() {
        val f = Fixture()
        f.send("a", 48); f.drain()
        f.router.panic("A", setOf(1))
        f.drain()
        assertTrue(f.send("b", 55) is Admission.RouteRejected)
        f.drain()
        assertEquals(listOf(48), f.a.bytes.filter { it[0] == 0x90 }.map { it[1] })
        val g = Fixture()
        assertTrue(g.mono.submit(g.event("wrong", 60, channel = 2)) is Admission.RouteRejected)
        assertTrue(g.router.snapshot().single { it.route == "A" }.armed.isEmpty())
        g.drain()
        assertTrue(g.a.bytes.isEmpty())
    }
}
