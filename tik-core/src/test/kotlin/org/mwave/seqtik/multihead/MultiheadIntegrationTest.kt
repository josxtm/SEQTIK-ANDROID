package org.mwave.seqtik.multihead

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.*

class MultiheadIntegrationTest {
    private val slots = listOf("a", "b", "c", "d").map { HeadSettings(it, "shared", channel = 8) }

    private class Playback(project: Project, config: Config = Config()) {
        private var ns = 0L
        val events = mutableListOf<PlannedEvent>()
        val engine = TikEngine(project, Clock { ns }, EventSink {
            events.add(it)
            Delivery.CONFIRMED
        }, config)

        fun play() = engine.process(listOf(Request(1, Command.Play))).single()

        fun pumpAt(tick: Rational) {
            ns = MusicalTime.ticksToNs(tick, Rational.of(120)).floorLong()
            engine.pump()
        }
    }

    @Test fun fourCoincidentHeadsReleaseEveryOwnerBeforeTheNextAttack() {
        val phrase = Phrase("p", 960, listOf(Note("x", 0, 120, 60), Note("y", 120, 240, 60)))
        val run = Playback(Multihead.compile(phrase, slots))
        assertTrue(run.play().accepted)
        val ownersX = slots.map { OwnerId(it.id, "x") }
        val ownersY = slots.map { OwnerId(it.id, "y") }
        assertEquals(ownersX.toSet(), run.engine.snapshot().activeOwners)
        run.pumpAt(Rational.of(120))
        assertEquals(ownersY.toSet(), run.engine.snapshot().activeOwners)
        run.pumpAt(Rational.of(240))
        assertTrue(run.engine.snapshot().activeOwners.isEmpty())

        val expected = ownersX.map { Kind.ON to it } + ownersX.map { Kind.OFF to it } +
            ownersY.map { Kind.ON to it } + ownersY.map { Kind.OFF to it }
        assertEquals(expected, run.events.map { it.kind to it.ownerId })
        assertTrue(run.events.all { it.routeId == "shared" && it.channel == 8 && it.pitch == 60 })
    }

    @Test fun defaultOwnerLimitPlays1024AndRejects1025Atomically() {
        val notes = (1..256).map { Note("n$it", 0, 240, 60) }
        val phrase = Phrase("p", 960, notes)
        val heads = slots.mapIndexed { i, h -> h.copy(transpose = if (i == 0) 0 else 1) }
        val run = Playback(Multihead.compile(phrase, heads))
        assertTrue(run.play().accepted)
        assertEquals(1024, run.engine.snapshot().activeOwners.size)
        run.pumpAt(Rational.of(240))
        assertEquals(1024, run.events.count { it.kind == Kind.OFF })
        assertTrue(run.engine.snapshot().activeOwners.isEmpty())

        // The extra note is playable only on a: three transpose omissions, exactly one extra owner.
        val over = phrase.copy(notes = notes + Note("extra", 0, 240, 127))
        val rejected = Multihead.compileWithDiagnostics(over, heads) as Compilation.Rejected
        assertEquals(OwnerOverflow(Rational.ZERO, 1025, 1024), rejected.overflow)
        assertEquals(heads.drop(1).map { OwnerId(it.id, "extra") }, rejected.omissions.map { it.owner })
        assertThrows(IllegalArgumentException::class.java) { Multihead.compile(over, heads) }

        // Independent TIK oracle: the equivalent raw configuration refuses Play before the first On.
        val raw = Project(listOf(over), heads.map { Head(it.id, over.id, it.route, it.channel, transpose = it.transpose) })
        val native = Playback(raw)
        assertFalse(native.play().accepted)
        assertTrue(native.events.isEmpty())
        assertTrue(native.engine.snapshot().activeOwners.isEmpty())
    }

    @Test fun full4096NotePhraseIsPlayableWhenOwnersDoNotAccumulate() {
        val notes = (0 until 4096).map { Note("n$it", it * 4L, it * 4L + 2, 60) }
        val phrase = Phrase("long", 16384, notes)
        val config = Config(maxActiveOwners = 4)
        val result = Multihead.compileWithDiagnostics(phrase, slots, config.maxActiveOwners) as Compilation.Ready
        assertTrue(result.omissions.isEmpty())
        val run = Playback(result.project, config)
        assertTrue(run.play().accepted)
        assertEquals(slots.map { OwnerId(it.id, "n0") }.toSet(), run.engine.snapshot().activeOwners)
        run.pumpAt(Rational.of(2))
        assertTrue(run.engine.snapshot().activeOwners.isEmpty())
    }

    @Test fun fractionalPhaseAndRateExposeALaterOverflowAtItsExactTick() {
        val phrase = Phrase("p", 12, listOf(Note("n", 2, 4, 60)))
        val heads = listOf(slots[0], slots[1].copy(rate = Rational.of(2, 3), phase = Rational.of(1, 2)))
        val result = Multihead.compileWithDiagnostics(phrase, heads, ownerLimit = 1) as Compilation.Rejected
        val tick = Rational.of(9, 4)
        assertEquals(OwnerOverflow(tick, 2, 1), result.overflow)
        val run = Playback(Multihead.compile(phrase, heads))
        assertTrue(run.play().accepted)
        run.pumpAt(Rational.of(2))
        assertEquals(setOf(OwnerId("a", "n")), run.engine.snapshot().activeOwners)
        run.pumpAt(tick)
        assertEquals(setOf(OwnerId("a", "n"), OwnerId("b", "n")), run.engine.snapshot().activeOwners)
    }

    @Test fun staggeredFwdAndReverseSwapOnePlaceAtTheSameTick() {
        val phrase = Phrase("p", 960, listOf(Note("n", 0, 480, 60)))
        val heads = listOf(slots[0], slots[1].copy(direction = Direction.REV))
        val ready = Multihead.compileWithDiagnostics(phrase, heads, 1) as Compilation.Ready
        val run = Playback(ready.project, Config(maxActiveOwners = 1))
        assertTrue(run.play().accepted)
        run.pumpAt(Rational.of(480))
        run.pumpAt(Rational.of(960))
        assertEquals(listOf("a", "a", "b", "b", "a"), run.events.map { it.ownerId.headId })
        assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON, Kind.OFF, Kind.ON), run.events.map { it.kind })
        assertEquals(TransportState.PLAYING, run.engine.snapshot().state)
    }

    @Test fun pingTurnOverlapsARepeatedForwardCycle() {
        val phrase = Phrase("p", 12, listOf(Note("n", 0, 1, 60)))
        val heads = listOf(slots[0], slots[1].copy(direction = Direction.PING,
            rate = Rational.of(2, 3), phase = Rational.of(-16)))
        val rejected = Multihead.compileWithDiagnostics(phrase, heads, 1) as Compilation.Rejected
        assertEquals(OwnerOverflow(Rational.of(24), 2, 1), rejected.overflow)
        val run = Playback(Multihead.compile(phrase, heads))
        assertTrue(run.play().accepted)
        run.pumpAt(Rational.of(24))
        assertEquals(setOf(OwnerId("a", "n"), OwnerId("b", "n")), run.engine.snapshot().activeOwners)

        // A whole-phrase PING note has no edges but continuously occupies one owner.
        val sustained = phrase.copy(notes = listOf(Note("n", 0, 12, 60)))
        val full = Multihead.compileWithDiagnostics(sustained, heads, 1) as Compilation.Rejected
        assertEquals(OwnerOverflow(Rational.ZERO, 2, 1), full.overflow)
    }

    @Test fun omissionReportKeepsAllOwnerIdsAndBothMidiBoundaries() {
        val lows = (1..300).map { Note("low$it", 0, 120, 0) }
        val phrase = Phrase("p", 960, lows + listOf(Note("one", 0, 120, 1),
            Note("top", 0, 120, 127), Note("nearTop", 0, 120, 126)))
        val heads = listOf(slots[0].copy(transpose = -1), slots[1].copy(transpose = 1),
            slots[2].copy(mute = true, transpose = -1), slots[3].copy(enabled = false, transpose = 1))
        val ready = Multihead.compileWithDiagnostics(phrase, heads) as Compilation.Ready
        val expected = lows.map { TransposeOmission(OwnerId("a", it.id), 0, -1) } +
            TransposeOmission(OwnerId("b", "top"), 127, 128)
        assertEquals(expected, ready.omissions)
        val run = Playback(ready.project)
        assertTrue(run.play().accepted)
        run.pumpAt(Rational.of(120))
        val omitted = expected.map { it.owner }.toSet()
        assertTrue(run.events.none { it.ownerId in omitted })
        val playable = heads.take(2).flatMap { h -> phrase.notes.mapNotNull { n ->
            val pitch = n.pitch + h.transpose
            if (pitch in 0..127) OwnerId(h.id, n.id) to pitch else null
        } }.toMap()
        for (kind in Kind.entries) {
            val actual = run.events.filter { it.kind == kind }
            assertEquals(playable.size, actual.size)
            assertEquals(playable, actual.associate { it.ownerId to it.pitch })
        }
        assertEquals(0, playable[OwnerId("a", "one")])
        assertEquals(127, playable[OwnerId("b", "nearTop")])
    }
}
