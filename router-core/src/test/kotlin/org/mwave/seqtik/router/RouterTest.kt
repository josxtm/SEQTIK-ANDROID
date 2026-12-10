package org.mwave.seqtik.router

import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.*

private class FakeClock(var time: Long = 0) : Clock {
    override fun nowNs() = time
}

private open class Port : OutputPort {
    val bytes = mutableListOf<List<Int>>()

    override fun send(bytes: ByteArray) {
        this.bytes.add(bytes.map { it.toInt() and 255 })
    }

    override fun close() {}
}

private fun intent(
    id: String,
    kind: Kind = Kind.ON,
    route: String = "A",
    pitch: Int = 60,
    producer: String = "tik",
    channel: Int = 1,
) = Intent(route, ProducerOwner(producer, id), kind, channel, pitch)

private fun MidiRouter.drain(route: String) {
    repeat(2048) {
        val f = reserve(route) ?: return
        perform(f)
    }
    error("Unbounded drain")
}

private fun fixture(limits: RouterLimits = RouterLimits()): Triple<MidiRouter, FakeClock, Port> {
    val c = FakeClock()
    val p = Port()
    val r = MidiRouter(c, limits, false)
    r.attach("A", "portA", p)
    assertTrue(r.rearm("A"))
    return Triple(r, c, p)
}

private fun evidence(name: String, r: MidiRouter) {
    val dir = System.getProperty("traceDir") ?: return
    File(dir).mkdirs()
    File(dir, "$name.tsv")
        .writeText(
            "record\tsession\tlinkGeneration\tepoch\troute\tproducer\towner\tchannel\tpitch\tkind\tmusicalGeneration\tlogicalNs\texactNs\tobservedNs\tstage\toutcome\treason\n" +
                r.traces().joinToString("\n") {
                    listOf(
                            it.record,
                            it.session,
                            it.generation,
                            it.epoch,
                            it.route,
                            it.producer,
                            it.owner,
                            it.channel,
                            it.pitch,
                            it.kind,
                            it.musicalGeneration,
                            it.logicalNs,
                            it.exactNs,
                            it.observedNs,
                            it.stage,
                            it.outcome,
                            it.reason,
                        )
                        .joinToString("\t")
                } +
                "\n"
        )
}

class RouterTest {
    @Test
    fun checkedCloseAttemptsEveryResourceAndDoesNotMaskRxOrDeviceFailure() {
        for (failingIndex in 0..2) {
            val attempts = mutableListOf<Int>()
            val resources = (0..2).map { index ->
                AutoCloseable {
                    attempts.add(index)
                    if (index == failingIndex) throw java.io.IOException("close-$index")
                }
            }
            val failure = assertThrows(java.io.IOException::class.java) {
                closeResourcesChecked(*resources.toTypedArray())
            }
            assertEquals("close-$failingIndex", failure.message)
            assertEquals(listOf(0, 1, 2), attempts)
        }
    }

    @Test
    fun checkedClosePreservesMultipleFailuresAndAllowsCleanOrAbsentResources() {
        val attempts = mutableListOf<Int>()
        val first = java.io.IOException("TX")
        val second = java.io.IOException("device")
        val failure = assertThrows(java.io.IOException::class.java) {
            closeResourcesChecked(
                AutoCloseable { attempts.add(1); throw first },
                null,
                AutoCloseable { attempts.add(2); throw second },
            )
        }
        assertSame(first, failure)
        assertSame(second, failure.suppressed.single())
        assertEquals(listOf(1, 2), attempts)
        closeResourcesChecked(null, AutoCloseable { attempts.add(3) })
        assertEquals(listOf(1, 2, 3), attempts)
    }


    @Test
    fun queuedWrongKeyOffCannotReleaseOwnerCapacity() {
        val (r, _, a) = fixture(RouterLimits(owners = 1))
        val b = Port()
        r.attach("B", "portB", b)
        assertTrue(r.rearm("B"))
        assertTrue(r.submit(intent("X")) is Admission.Recorded)
        assertTrue(r.submit(intent("X", Kind.OFF, pitch = 61)) is Admission.Recorded)
        assertTrue(r.submit(intent("Y", pitch = 62)) is Admission.RouteRejected)
        assertEquals("OWNER_LIMIT", r.snapshot().first { it.route == "A" }.reason)
        r.drain("A")
        assertTrue(a.bytes.isEmpty())
        assertTrue(r.submit(intent("Z", route = "B")) is Admission.Recorded)
        r.drain("B")
        assertEquals(listOf(listOf(0x90, 60, 100)), b.bytes)
        evidence("c2-wrong-key-owner-limit", r)
    }

    @Test
    fun queuedValidOffReleasesCapacityWithoutDisarming() {
        val (r, _, p) = fixture(RouterLimits(owners = 1))
        assertTrue(r.submit(intent("X")) is Admission.Recorded)
        r.drain("A")
        assertTrue(r.submit(intent("X", Kind.OFF)) is Admission.Recorded)
        assertTrue(r.submit(intent("Y", pitch = 62)) is Admission.Recorded)
        r.drain("A")
        assertEquals(listOf(listOf(0x90, 60, 100), listOf(0x80, 60, 0), listOf(0x90, 62, 100)), p.bytes)
        assertTrue(1 in r.snapshot().single().armed)
        evidence("c2-valid-off-owner-limit", r)
    }

    @Test
    fun pausedContinuityWrongKeyCannotReleaseReservedSlot() {
        val (r, _, p) = fixture(RouterLimits(owners = 1))
        r.submit(intent("X"))
        r.drain("A")
        r.stopProducer(preserveResume = true)
        r.drain("A")
        r.playProducer()
        assertTrue(r.submit(intent("X", Kind.OFF, pitch = 61)) is Admission.Recorded)
        assertTrue(r.submit(intent("Y", pitch = 62)) is Admission.RouteRejected)
        r.drain("A")
        assertEquals(listOf(0x90, 0x80), p.bytes.map { it[0] })
    }

    @Test
    fun failedCloseWithoutNotesRetainsIdentityAndOtherPortStillWorks() {
        val failed = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val bSent = CountDownLatch(1)
        val r = MidiRouter(FakeClock(), RouterLimits(ports = 2))
        r.attach(
            "A", "portA",
            object : Port() {
                override fun close() { throw java.io.IOException("uncertain") }
            },
            onCloseUncertain = { failed.countDown() },
            onClosed = { closed.countDown() },
        )
        r.attach("B", "portB", object : Port() {
            override fun send(bytes: ByteArray) { super.send(bytes); bSent.countDown() }
        })
        try {
            r.detach("A")
            assertTrue(failed.await(5, TimeUnit.SECONDS))
            assertEquals(1L, closed.count)
            assertFalse(r.forget("A"))
            assertFalse(r.rearm("A"))
            assertEquals("CLOSE_UNCERTAIN", r.snapshot().first { it.route == "A" }.reason)
            assertThrows(IllegalArgumentException::class.java) { r.attach("replacement", "portA", Port()) }
            assertThrows(IllegalArgumentException::class.java) { r.attach("extra", "portC", Port()) }
            r.panic("A")
            assertEquals("CLOSE_UNCERTAIN", r.snapshot().first { it.route == "A" }.reason)
            assertTrue(r.rearm("B"))
            assertTrue(r.submit(intent("B", route = "B")) is Admission.Recorded)
            assertTrue(bSent.await(5, TimeUnit.SECONDS))
        } finally {
            r.close()
        }
    }

    @Test
    fun confirmedCloseWithoutNotesReleasesIdentity() {
        val done = CountDownLatch(1)
        val r = MidiRouter(FakeClock(), RouterLimits(ports = 1))
        r.attach("A", "portA", Port(), onClosed = { done.countDown() })
        try {
            r.detach("A")
            assertTrue(done.await(5, TimeUnit.SECONDS))
            assertTrue(r.forget("A"))
            r.attach("replacement", "portA", Port())
            assertTrue(r.rearm("replacement"))
        } finally {
            r.close()
        }
    }

    @Test
    fun aliasesShareOwnersAndDistinctDestinationsStaySeparate() {
        val (r, _, p) = fixture()
        r.alias("alias", "A")
        val b = Port()
        r.attach("B", "portB", b)
        r.rearm("B")
        r.submit(intent("one"))
        r.submit(intent("two", route = "alias"))
        r.submit(intent("b", route = "B"))
        r.drain("A")
        r.drain("B")
        assertEquals(1, p.bytes.size)
        assertEquals(1, b.bytes.size)
        r.submit(intent("one", Kind.OFF))
        r.drain("A")
        assertEquals(1, p.bytes.size)
        r.submit(intent("two", Kind.OFF, route = "alias"))
        r.drain("A")
        assertEquals(0x80, p.bytes.last()[0])
        assertEquals(1, b.bytes.size)
        evidence("alias-arbitration", r)
    }

    @Test
    fun contiguousOwnersRetriggerUnlessThirdOwnerRemains() {
        for (third in listOf(false, true)) {
            val (r, _, p) = fixture()
            r.submit(intent("one"))
            if (third) r.submit(intent("third", producer = "input"))
            r.drain("A")
            r.submit(intent("one", Kind.OFF))
            r.submit(intent("two"))
            r.drain("A")
            assertEquals(
                if (third) listOf(0x90) else listOf(0x90, 0x80, 0x90),
                p.bytes.map { it[0] },
            )
        }
    }

    @Test
    fun stopAndPauseScopeRetainsIndependentOwnerAndQueuedInput() {
        val (r, _, p) = fixture()
        r.submit(intent("tik"))
        r.submit(intent("third", producer = "input"))
        r.drain("A")
        r.submit(intent("pending"))
        r.submit(intent("input2", pitch = 64, producer = "input"))
        r.stopProducer()
        r.drain("A")
        assertEquals(listOf(0x90, 0x90), p.bytes.map { it[0] })
        assertTrue(r.submit(intent("no")) is Admission.RouteRejected)
        r.submit(intent("third", Kind.OFF, producer = "input"))
        r.drain("A")
        assertEquals(0x80, p.bytes.last()[0])
        evidence("stop-third-owner", r)
    }

    @Test
    fun queueCapacityPlusOneInvalidatesOnlyAffectedDestination() {
        val (r, _, p) = fixture(RouterLimits(queued = 2))
        val b = Port()
        r.attach("B", "portB", b)
        r.rearm("B")
        assertTrue(r.submit(intent("1")) is Admission.Recorded)
        assertTrue(r.submit(intent("2", pitch = 61)) is Admission.Recorded)
        assertTrue(r.submit(intent("3", pitch = 62)) is Admission.RouteRejected)
        r.submit(intent("b", route = "B"))
        r.drain("A")
        r.drain("B")
        assertTrue(p.bytes.isEmpty())
        assertEquals(1, b.bytes.size)
        evidence("capacity-plus-one", r)
    }

    @Test
    fun ownerCapacityPlusOneHasNoPartialNewAttack() {
        val (r, _, p) = fixture(RouterLimits(owners = 1))
        r.submit(intent("1"))
        r.drain("A")
        assertTrue(r.submit(intent("2", pitch = 61)) is Admission.RouteRejected)
        r.drain("A")
        assertEquals(listOf(0x90, 0x80), p.bytes.map { it[0] })
    }

    @Test
    fun controlBeforeReservationNeverTouchesPortAndPlayCannotRearmPanic() {
        val (r, _, p) = fixture()
        r.submit(intent("x"))
        r.panic("A")
        r.panic("A")
        assertNull(r.reserve("A"))
        r.playProducer()
        assertTrue(r.submit(intent("y")) is Admission.RouteRejected)
        assertTrue(p.bytes.isEmpty())
        assertTrue(r.rearm("A"))
        r.submit(intent("x", Kind.OFF))
        r.drain("A")
        assertTrue(p.bytes.isEmpty())
        r.submit(intent("fresh"))
        r.drain("A")
        assertEquals(1, p.bytes.size)
        evidence("control-before-reserve", r)
    }

    @Test
    fun reservationBeforeDoublePanicRetainsKeyUntilCleanup() {
        val (r, _, p) = fixture()
        r.submit(intent("x"))
        val f = r.reserve("A")!!
        r.submit(intent("y", pitch = 64))
        r.panic("A")
        r.panic("A")
        assertFalse(r.rearm("A"))
        assertEquals(setOf(PhysicalKey(1, 60)), r.snapshot().single().possible)
        r.perform(f)
        r.drain("A")
        assertEquals(listOf(listOf(0x90, 60, 100), listOf(0x80, 60, 0)), p.bytes)
        assertTrue(r.rearm("A"))
        assertNull(r.reserve("A"))
        evidence("reserve-before-double-panic", r)
    }

    @Test
    fun blockedWriterAAllowsTwinBTraceBeforeRelease() {
        val c = FakeClock()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val a =
            object : Port() {
                override fun send(bytes: ByteArray) {
                    if (bytes[0].toInt() and 0xF0 == 0x90) {
                        entered.countDown()
                        check(release.await(5, TimeUnit.SECONDS))
                    }
                    super.send(bytes)
                }
            }
        val r = MidiRouter(c, automatic = false)
        val b = Port()
        r.attach("A", "portA", a)
        r.attach("B", "portB", b)
        r.rearm("A")
        r.rearm("B")
        r.submit(intent("x"))
        val f = r.reserve("A")!!
        val worker = thread { r.perform(f) }
        try {
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            r.submit(intent("y", pitch = 64))
            r.panic("A")
            r.panic("A")
            assertFalse(r.rearm("A"))
            r.submit(intent("b", route = "B"))
            r.drain("B")
            c.time = 125_000_000
            r.submit(intent("b", Kind.OFF, route = "B").copy(logicalNs = c.time))
            r.submit(intent("b2", route = "B").copy(logicalNs = c.time))
            r.drain("B")
            val twin = MidiRouter(c, automatic = false)
            val twinPort = Port()
            twin.attach("B", "portB", twinPort)
            twin.rearm("B")
            c.time = 0
            twin.submit(intent("b", route = "B"))
            twin.drain("B")
            c.time = 125_000_000
            twin.submit(intent("b", Kind.OFF, route = "B").copy(logicalNs = c.time))
            twin.submit(intent("b2", route = "B").copy(logicalNs = c.time))
            twin.drain("B")
            fun projection(router: MidiRouter) =
                router
                    .traces()
                    .filter { it.route == "B" }
                    .map {
                        listOf(it.owner, it.kind, it.logicalNs, it.observedNs, it.stage, it.outcome)
                    }
            assertEquals(projection(twin), projection(r))
            assertEquals(twinPort.bytes, b.bytes)
            assertEquals(1L, release.count)
        } finally {
            release.countDown()
            worker.join(5000)
        }
        assertFalse(worker.isAlive)
        r.drain("A")
        assertEquals(listOf(0x90, 0x80), a.bytes.map { it[0] })
        evidence("blocked-A-twin-B", r)
    }

    @Test
    fun watchdogDoesNotCancelFlightOrPermitReplacement() {
        val (r, c, _) = fixture(RouterLimits(ports = 1))
        r.submit(intent("x"))
        val f = r.reserve("A")!!
        c.time = 250_000_000
        r.watchdog()
        assertFalse(r.rearm("A"))
        assertThrows(IllegalArgumentException::class.java) { r.attach("B", "other", Port()) }
        r.perform(f)
        assertFalse(r.rearm("A"))
        r.drain("A")
        assertTrue(r.rearm("A"))
        evidence("watchdog-quarantine", r)
    }

    @Test
    fun removedLinkNeverReceivesCleanupAndResultRemainsOldGeneration() {
        val (r, _, p) = fixture()
        r.submit(intent("x"))
        val f = r.reserve("A")!!
        r.perform(f)
        r.lost("A")
        r.drain("A")
        assertEquals(1, p.bytes.size)
        assertFalse(r.rearm("A"))
        assertEquals("DESTINATION_UNVERIFIABLE", r.snapshot().single().reason)
    }

    @Test
    fun panicWithFullQueueUsesIndependentCleanup() {
        val (r, _, p) = fixture(RouterLimits(queued = 1))
        r.submit(intent("x"))
        r.drain("A")
        r.submit(intent("y", pitch = 64))
        r.panic("A")
        r.drain("A")
        assertEquals(listOf(0x90, 0x80), p.bytes.map { it[0] })
        assertEquals(0, r.snapshot().single().queued)
    }

    @Test
    fun sharedPanicHasNoCcAndSelectedChannelDoesNotCutOthers() {
        val (r, _, p) = fixture()
        r.submit(intent("1"))
        r.submit(intent("2", channel = 2))
        r.drain("A")
        r.panic("A", setOf(1))
        r.drain("A")
        assertEquals(listOf(0x90, 0x91, 0x80), p.bytes.map { it[0] })
        assertTrue(2 in r.snapshot().single().armed)
    }

    @Test
    fun exclusivePolicyIsExplicitAndBounded() {
        val p = Port()
        val r = MidiRouter(FakeClock(), automatic = false)
        r.attach("A", "p", p, setOf(1))
        r.rearm("A")
        r.panic("A")
        r.panic("A")
        r.drain("A")
        assertEquals(
            listOf(listOf(0xB0, 64, 0), listOf(0xB0, 123, 0), listOf(0xB0, 120, 0)),
            p.bytes,
        )
    }

    @Test
    fun uncertainCleanupIsNotRetriedByRepeatedPanic() {
        val p =
            object : Port() {
                override fun send(bytes: ByteArray) {
                    super.send(bytes)
                    throw java.io.IOException("partial")
                }
            }
        val r = MidiRouter(FakeClock(), automatic = false)
        r.attach("A", "p", p)
        r.rearm("A")
        r.submit(intent("x"))
        r.drain("A")
        r.panic("A")
        r.drain("A")
        assertEquals(listOf(0x90, 0x80), p.bytes.map { it[0] })
        assertFalse(r.rearm("A"))
        evidence("uncertain-cleanup", r)
    }

    @Test
    fun duplicatePhysicalPortRejectedBeforeOpeningWriter() {
        val (r, _, _) = fixture()
        assertThrows(IllegalArgumentException::class.java) { r.attach("alias", "portA", Port()) }
    }

    @Test
    fun tikRejectedRouteDoesNotFaultOtherRouteAndTempoOffKeepsIdentity() {
        val c = FakeClock()
        val p = Port()
        val r = MidiRouter(c, automatic = false)
        r.attach("B", "p", p)
        r.rearm("B")
        val phrase = Phrase("p", 960, listOf(Note("n", 0, 480, 60)))
        val e =
            TikEngine(
                Project(listOf(phrase), listOf(Head("a", "p", "A"), Head("b", "p", "B"))),
                c,
                intentSink = r,
            )
        e.process(listOf(Request(1, Command.Play)))
        r.drain("B")
        assertEquals(TransportState.PLAYING, e.snapshot().state)
        c.time = 125_000_000
        e.process(listOf(Request(2, Command.SetTempo("60"))))
        c.time = 375_000_000
        e.pump()
        r.drain("B")
        assertEquals(listOf(0x90, 0x80), p.bytes.map { it[0] })
        assertEquals(TransportState.PLAYING, e.snapshot().state)
        evidence("tik-route-rejection", r)
    }

    @Test
    fun automaticWriterActuallyRunsOutsideControlMonitor() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val bSent = CountDownLatch(1)
        val r = MidiRouter(FakeClock())
        r.attach(
            "A",
            "a",
            object : Port() {
                override fun send(bytes: ByteArray) {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
            },
        )
        r.attach(
            "B",
            "b",
            object : Port() {
                override fun send(bytes: ByteArray) {
                    bSent.countDown()
                }
            },
        )
        r.rearm("A")
        r.rearm("B")
        try {
            r.submit(intent("x"))
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            r.panic("A")
            r.submit(intent("b", route = "B"))
            assertTrue(bSent.await(5, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            r.close()
        }
    }

    @Test
    fun defaultCapacityExactAndPlusOneStillCleans1024KnownKeys() {
        val (r, _, p) = fixture()
        for (n in 0 until 1024) {
            assertTrue(
                r.submit(intent("owner$n", channel = n / 128 + 1, pitch = n % 128))
                    is Admission.Recorded
            )
            r.drain("A")
        }
        assertEquals(1024, r.snapshot().single().possible.size)
        for (n in 0 until 256) assertTrue(
            r.submit(intent("owner$n", Kind.OFF, channel = n / 128 + 1, pitch = n % 128))
                is Admission.Recorded
        )
        assertEquals(256, r.snapshot().single().queued)
        assertTrue(r.submit(intent("overflow", pitch = 127)) is Admission.RouteRejected)
        assertEquals(1024, r.snapshot().single().pendingCleanup)
        r.drain("A")
        assertEquals(2048, p.bytes.size)
        assertTrue(r.snapshot().single().possible.isEmpty())
        assertTrue(r.rearm("A"))
        evidence("default-capacity-cleanup-1024", r)
    }

    @Test
    fun offWithWrongKeyCannotForgetOriginalSoundingOwner() {
        val (r, _, p) = fixture()
        r.submit(intent("owner"))
        r.drain("A")
        r.submit(intent("owner", Kind.OFF, pitch = 61))
        r.drain("A")
        assertEquals(1, p.bytes.size)
        r.panic("A")
        r.drain("A")
        assertEquals(listOf(0x80, 60, 0), p.bytes.last())
    }

    @Test
    fun failedControllerNeverAllowsRearmWithoutVerifiableRecovery() {
        val p =
            object : Port() {
                override fun send(bytes: ByteArray) {
                    throw java.io.IOException("CC uncertain")
                }
            }
        val r = MidiRouter(FakeClock(), automatic = false)
        r.attach("A", "p", p, setOf(1))
        r.rearm("A")
        r.panic("A")
        r.drain("A")
        assertFalse(r.rearm("A"))
    }

    @Test
    fun rearmDoesNotReplayPausedHistoricalNoteButLaterFreshAttackCanResumeNormally() {
        val (r, c, p) = fixture()
        val e =
            TikEngine(
                Project(
                    listOf(Phrase("p", 960, listOf(Note("n", 0, 480, 60)))),
                    listOf(Head("h", "p", "A")),
                ),
                c,
                intentSink = r,
            )
        e.process(listOf(Request(1, Command.Play)))
        r.drain("A")
        c.time = 100_000_000
        r.stopProducer(preserveResume = true)
        e.process(listOf(Request(2, Command.Pause)))
        r.drain("A")
        r.panic("A")
        r.drain("A")
        assertTrue(r.rearm("A"))
        r.playProducer()
        e.process(listOf(Request(3, Command.Play)))
        r.drain("A")
        assertEquals(listOf(0x90, 0x80), p.bytes.map { it[0] })
        c.time = 250_000_000
        e.pump()
        r.drain("A")
        c.time = 500_000_000
        e.pump()
        r.drain("A")
        assertEquals(0x90, p.bytes.last()[0])
        c.time = 600_000_000
        r.stopProducer(preserveResume = true)
        e.process(listOf(Request(4, Command.Pause)))
        r.drain("A")
        r.playProducer()
        e.process(listOf(Request(5, Command.Play)))
        r.drain("A")
        assertEquals(listOf(0x90, 0x80, 0x90, 0x80, 0x90), p.bytes.map { it[0] })
        evidence("panic-rearm-no-reconstruction", r)
    }
}

class MidiInputTest {
    @Test
    fun fragmentsRunningStatusRealtimeOffsetAndZeroVelocity() {
        val notes = mutableListOf<InputNote>()
        val p = MidiInput(notes::add)
        val g = p.recover()
        p.offer(g, byteArrayOf(1, 0x90.toByte(), 60, 2), 1, 2)
        p.drain(g)
        p.offer(g, byteArrayOf(0xF8.toByte(), 100, 61, 0), 0, 4)
        p.drain(g)
        assertEquals(listOf(InputNote(1, 60, 100, true), InputNote(1, 61, 0, false)), notes)
    }

    @Test
    fun systemCommonCancelsRunningAndSysexNeverEchoes() {
        val notes = mutableListOf<InputNote>()
        val p = MidiInput(notes::add)
        val g = p.recover()
        val bytes =
            listOf(0x90, 60, 100, 0xF1, 0, 61, 100, 0xF0, 1, 2, 0xF8, 0xF7, 62, 100, 0x80, 60, 0)
                .map { it.toByte() }
                .toByteArray()
        p.offer(g, bytes, 0, bytes.size)
        p.drain(g)
        assertEquals(2, notes.size)
        assertFalse(notes.last().on)
    }

    @Test
    fun oversizedAndQueueOverflowInvalidateWithoutTruncation() {
        val p = MidiInput({}, queueLimit = 1)
        var g = p.recover()
        assertTrue(p.offer(g, byteArrayOf(0x90.toByte()), 0, 1))
        assertFalse(p.offer(g, byteArrayOf(60), 0, 1))
        assertFalse(p.ready)
        g = p.recover()
        assertFalse(p.offer(g, ByteArray(1025), 0, 1025))
        assertEquals("RX_OVERFLOW", p.reason)
    }

    @Test
    fun staleCallbacksCannotReachRecoveredParserAndInvalidRangesRejected() {
        val notes = mutableListOf<InputNote>()
        val p = MidiInput(notes::add)
        val old = p.recover()
        val g = p.recover()
        assertFalse(p.offer(old, byteArrayOf(0x90.toByte(), 60, 100), 0, 3))
        p.drain(old)
        assertTrue(notes.isEmpty())
        assertFalse(p.offer(g, ByteArray(1), Int.MAX_VALUE, 1))
        assertEquals("INVALID_RANGE", p.reason)
    }

    @Test
    fun sysexLimitDisarmsAndRequiresExplicitRecovery() {
        val p = MidiInput({}, sysexLimit = 4)
        val g = p.recover()
        p.offer(g, byteArrayOf(0xF0.toByte(), 1, 2, 3, 4), 0, 5)
        p.drain(g)
        assertFalse(p.ready)
        assertEquals("SYSEX_LIMIT", p.reason)
    }
}
