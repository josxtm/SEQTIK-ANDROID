package org.mwave.seqtik.tik

import org.junit.Assert.*
import org.junit.Test

private class FakeClock : Clock {
    var time = 0L

    override fun nowNs() = time
}

private class MemorySink : EventSink {
    val events = mutableListOf<PlannedEvent>()
    var delivery: (PlannedEvent) -> Delivery = { Delivery.CONFIRMED }

    override fun send(event: PlannedEvent): Delivery {
        check(event.absoluteNs <= event.dispatchedAtNs)
        events += event
        return delivery(event)
    }
}

private fun project(
    notes: List<Note>,
    length: Long = 960,
    direction: Direction = Direction.FWD,
    phase: Long = 0,
    rate: Rational = Rational.ONE,
    transpose: Int = 0,
): Project =
    Project(
        listOf(Phrase("p", length, notes)),
        listOf(
            Head(
                "h",
                "p",
                "route",
                direction = direction,
                phase = Rational.of(phase),
                rate = rate,
                transpose = transpose,
            )
        ),
    )

private class Rig(p: Project, config: Config = Config(), bpm: String = "120") {
    val clock = FakeClock()
    val sink = MemorySink()
    val engine = TikEngine(p, clock, sink, config, bpm)
    var id = 0L

    fun command(c: Command) = engine.process(listOf(Request(++id, c))).single()

    fun at(ns: Long) {
        clock.time = ns
        engine.pump()
    }

    fun commands(vararg commands: Command) = engine.process(commands.map { Request(++id, it) })

    fun play() {
        assertTrue(command(Command.Play).accepted)
    }

    fun kinds() = sink.events.map { it.kind }
}

class TikEngineTest {
    @Test
    fun T01a_absoluteFloorAndThirtyMinuteNoDrift() {
        val times = listOf(60L to 250_000_000L, 120L to 125_000_000L, 180L to 83_333_333L)
        times.forEach { (bpm, expected) ->
            assertEquals(
                expected,
                MusicalTime.ticksToNs(Rational.of(240), Rational.of(bpm)).floorLong(),
            )
        }
        assertEquals(
            listOf(83_333_333L, 166_666_666L, 250_000_000L),
            (1..3).map {
                MusicalTime.ticksToNs(Rational.of(240L * it), Rational.of(180)).floorLong()
            },
        )
        var previous = -1L
        for (step in 0..21600) {
            val ns = MusicalTime.ticksToNs(Rational.of(240L * step), Rational.of(180)).floorLong()
            assertTrue(ns > previous)
            previous = ns
        }
        assertEquals(1_800_000_000_000L, previous)
    }

    @Test
    fun T01b_allRatesAndCycles() {
        val cases =
            listOf(
                Triple(Rational.of(1, 4), 500_000_000L, 32_000_000_000L),
                Triple(Rational.of(1, 2), 250_000_000L, 16_000_000_000L),
                Triple(Rational.ONE, 125_000_000L, 8_000_000_000L),
                Triple(Rational.of(2), 62_500_000L, 4_000_000_000L),
                Triple(Rational.of(4), 31_250_000L, 2_000_000_000L),
                Triple(Rational.of(2, 3), 187_500_000L, 12_000_000_000L),
                Triple(Rational.of(3, 2), 83_333_333L, 5_333_333_333L),
            )
        cases.forEach { (rate, step, cycle) ->
            assertEquals(
                step,
                MusicalTime.ticksToNs(Rational.of(240), Rational.of(120), rate).floorLong(),
            )
            assertEquals(
                cycle,
                MusicalTime.ticksToNs(Rational.of(15360), Rational.of(120), rate).floorLong(),
            )
            val r = Rig(project(listOf(Note("n", 0, 240, 60)), 15360, rate = rate))
            r.play()
            r.at(step)
            assertEquals(listOf(0L, step), r.sink.events.map { it.absoluteNs })
        }
        assertEquals(Rational.of(2, 3), Rational.of(4, 6))
    }

    @Test
    fun T01c_tempoReanchorsWithoutPositionReset() {
        val r = Rig(project(emptyList()))
        r.play()
        r.clock.time = 500_000_000
        r.command(Command.SetTempo("60"))
        assertEquals(Rational.of(960), r.engine.snapshot().position)
        r.at(1_500_000_000)
        assertEquals(Rational.of(1920), r.engine.snapshot().position)
    }

    @Test
    fun T01d_temposValidateBeforeMutation() {
        val r = Rig(project(emptyList()))
        r.play()
        for (s in listOf("0", "-1", "1000.001", "0.999", "120.0001", "NaN", "1e2")) {
            val before = r.engine.snapshot()
            assertFalse(s, r.command(Command.SetTempo(s)).accepted)
            val after = r.engine.snapshot()
            assertEquals(before.tempo, after.tempo)
            assertEquals(before.generation, after.generation)
            assertEquals(before.position, after.position)
        }
        for (s in listOf("1", "1000", "120.125")) assertTrue(
            r.command(Command.SetTempo(s)).accepted
        )
        assertEquals(Rational.of(961, 8), r.engine.snapshot().tempo)
    }

    @Test
    fun T01d_overflowIsExplicitAndInitialPlayHasNoPartialOn() {
        assertThrows(ArithmeticException::class.java) {
            (Rational.of(Long.MAX_VALUE) + Rational.ONE).floorLong()
        }
        val r = Rig(project(listOf(Note("n", 0, 960, 60))))
        r.clock.time = Long.MAX_VALUE - 5
        assertFalse(r.command(Command.Play).accepted)
        assertTrue(r.sink.events.isEmpty())
        assertEquals(TransportState.STOPPED, r.engine.snapshot().state)
        assertTrue(r.engine.snapshot().diagnostics.any { it.code == "OVERFLOW" })
    }

    @Test
    fun T02a_fwdRevAndPingGolden() {
        val cases =
            listOf(
                Direction.FWD to listOf(62_500_000L, 187_500_000L),
                Direction.REV to listOf(312_500_000L, 437_500_000L),
                Direction.PING to listOf(62_500_000L, 187_500_000L, 812_500_000L, 937_500_000L),
            )
        cases.forEach { (direction, expected) ->
            val r = Rig(project(listOf(Note("n", 120, 360, 60)), direction = direction))
            r.play()
            expected.forEach(r::at)
            assertEquals(expected, r.sink.events.map { it.absoluteNs })
            assertEquals(expected.indices.map { if (it % 2 == 0) Kind.ON else Kind.OFF }, r.kinds())
        }
    }

    @Test
    fun T02b_pingMergesAtTurnAndCircularWrap() {
        val turn = Rig(project(listOf(Note("n", 720, 960, 60)), direction = Direction.PING))
        turn.play()
        listOf(375_000_000L, 500_000_000L, 625_000_000L).forEach(turn::at)
        assertEquals(listOf(375_000_000L, 625_000_000L), turn.sink.events.map { it.absoluteNs })
        val wrap = Rig(project(listOf(Note("n", 0, 240, 60)), direction = Direction.PING))
        wrap.play()
        listOf(125_000_000L, 875_000_000L, 1_000_000_000L, 1_125_000_000L).forEach(wrap::at)
        assertEquals(
            listOf(0L, 125_000_000L, 875_000_000L, 1_125_000_000L),
            wrap.sink.events.map { it.absoluteNs },
        )
    }

    @Test
    fun T02c_phaseSyntheticOnAndExclusiveEnd() {
        val r = Rig(project(listOf(Note("n", 120, 360, 60)), phase = 240))
        r.play()
        r.at(62_500_000)
        assertEquals(listOf(0L, 62_500_000L), r.sink.events.map { it.absoluteNs })
        val end = Rig(project(listOf(Note("n", 120, 360, 60)), phase = 360))
        end.play()
        assertTrue(end.sink.events.isEmpty())
        val normalized = Rig(project(listOf(Note("n", 120, 360, 60)), phase = 1200))
        normalized.play()
        assertEquals(listOf(Kind.ON), normalized.kinds())
    }

    @Test
    fun T02d_fullPingKeepsOneOwnerUntilStop() {
        val r = Rig(project(listOf(Note("n", 0, 960, 60)), direction = Direction.PING))
        r.play()
        listOf(500_000_000L, 1_000_000_000L, 1_500_000_000L).forEach(r::at)
        assertEquals(listOf(Kind.ON), r.kinds())
        r.command(Command.Stop)
        r.command(Command.Stop)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        assertTrue(r.engine.snapshot().activeOwners.isEmpty())
    }

    @Test
    fun T03_invalidModelsAreAtomicAndTranspositionDiagnosed() {
        val valid = project(listOf(Note("n", 0, 240, 60)))
        val r = Rig(valid)
        for (note in
            listOf(
                Note("n", 0, 240, 128),
                Note("n", 0, 240, 60, 0),
                Note("n", 240, 240, 60),
                Note("n", 0, 961, 60),
            )) {
            assertThrows(IllegalArgumentException::class.java) {
                r.engine.load(project(listOf(note)))
            }
        }
        r.play()
        assertEquals(60, r.sink.events.single().pitch)
        for ((pitch, transpose) in listOf(127 to 1, 0 to -1)) {
            val omitted = Rig(project(listOf(Note("n", 0, 240, pitch)), transpose = transpose))
            omitted.play()
            assertTrue(omitted.sink.events.isEmpty())
            assertTrue(omitted.engine.snapshot().diagnostics.any { it.code == "TRANSPOSE_OMITTED" })
        }
    }

    @Test
    fun T06a_stopInvalidatesOldGenerationAndIsIdempotent() {
        val r = Rig(project(listOf(Note("n", 0, 240, 60))))
        r.play()
        val generation = r.engine.snapshot().generation
        r.clock.time = 50_000_000
        r.command(Command.Stop)
        r.command(Command.Stop)
        assertTrue(r.engine.snapshot().generation > generation)
        assertEquals(Rational.ZERO, r.engine.snapshot().position)
        r.at(125_000_000)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        r.play()
        assertEquals(Kind.ON, r.sink.events.last().kind)
        assertTrue(r.sink.events.last().generationId > generation)
    }

    @Test
    fun T06b_setTempoMidNoteDoesNotRetrigger() {
        val r = Rig(project(listOf(Note("n", 0, 480, 60))))
        r.play()
        r.clock.time = 125_000_000
        r.command(Command.SetTempo("60"))
        assertEquals(listOf(Kind.ON), r.kinds())
        r.at(375_000_000)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
    }

    @Test
    fun T06d_stopAndPauseSuppressBoundaryOn() {
        for (control in listOf(Command.Stop, Command.Pause)) {
            val r = Rig(project(listOf(Note("a", 120, 240, 60), Note("b", 240, 480, 60))))
            r.play()
            r.at(62_500_000)
            r.clock.time = 125_000_000
            r.command(control)
            r.command(control)
            assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
            assertEquals(listOf("a", "a"), r.sink.events.map { it.ownerId.noteId })
        }
    }

    @Test
    fun T06d_tempoConsumesBoundaryOffThenOnOnce() {
        val r = Rig(project(listOf(Note("a", 120, 240, 60), Note("b", 240, 480, 60))))
        r.play()
        r.at(62_500_000)
        r.clock.time = 125_000_000
        r.command(Command.SetTempo("60"))
        r.engine.pump()
        r.at(375_000_000)
        assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON, Kind.OFF), r.kinds())
        assertEquals(
            listOf(62_500_000L, 125_000_000L, 125_000_000L, 375_000_000L),
            r.sink.events.map { it.absoluteNs },
        )
        assertEquals(listOf("a", "a", "b", "b"), r.sink.events.map { it.ownerId.noteId })
    }

    @Test
    fun T06e_pauseFreezesTickAndResumeHasSingleOn() {
        for (wait in listOf(1_000_000_000L, 10_000_000_000L)) {
            val r = Rig(project(listOf(Note("n", 120, 480, 60))))
            r.play()
            r.at(62_500_000)
            r.clock.time = 125_000_000
            r.command(Command.Pause)
            r.command(Command.SetTempo("60"))
            r.at(125_000_000 + wait)
            assertEquals(Rational.of(240), r.engine.snapshot().position)
            r.command(Command.Play)
            r.at(375_000_000 + wait)
            assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON, Kind.OFF), r.kinds())
            assertEquals(
                250_000_000L,
                r.sink.events.last().absoluteNs - r.sink.events[2].absoluteNs,
            )
        }
    }

    @Test
    fun T06e_resumeAtStartAndEndUsesHalfOpenMembership() {
        for ((phase, count) in listOf(120L to 1, 480L to 0)) {
            val r = Rig(project(listOf(Note("n", 120, 480, 60)), phase = phase))
            r.play()
            r.command(Command.Pause)
            r.sink.events.clear()
            r.command(Command.Play)
            assertEquals(count, r.sink.events.count { it.kind == Kind.ON })
        }
    }

    @Test
    fun T06f_initialQueueCapacityExactAndPlusOne() {
        val p = project(listOf(Note("a", 10, 900, 60), Note("b", 20, 900, 64)))
        val rejected = Rig(p, Config(maxPlannedEvents = 1))
        assertFalse(rejected.command(Command.Play).accepted)
        assertTrue(rejected.sink.events.isEmpty())
        assertEquals(TransportState.STOPPED, rejected.engine.snapshot().state)
        val accepted = Rig(p, Config(maxPlannedEvents = 2))
        accepted.play()
        assertEquals(2, accepted.engine.snapshot().pendingEvents)
    }

    @Test
    fun T06f_initialOwnerCapacityExactAndPlusOne() {
        val p =
            project(
                listOf(Note("a", 0, 960, 60), Note("b", 0, 960, 64)),
                direction = Direction.PING,
            )
        val rejected = Rig(p, Config(maxActiveOwners = 1))
        assertFalse(rejected.command(Command.Play).accepted)
        assertTrue(rejected.sink.events.isEmpty())
        val accepted = Rig(p, Config(maxActiveOwners = 2))
        accepted.play()
        assertEquals(2, accepted.engine.snapshot().activeOwners.size)
    }

    @Test
    fun T06f_runningQueueSaturationReleasesOutsideFullQueue() {
        val r =
            Rig(
                project(
                    listOf(Note("a", 0, 900, 60), Note("b", 100, 900, 64), Note("c", 110, 900, 67))
                ),
                Config(planningWindowNs = 10_000_000, maxPlannedEvents = 1),
            )
        r.play()
        val generation = r.engine.snapshot().generation
        r.at(43_000_000)
        assertEquals(1, r.engine.snapshot().pendingEvents)
        r.at(48_000_000)
        assertEquals(TransportState.FAULT, r.engine.snapshot().state)
        assertTrue(r.engine.snapshot().generation > generation)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        assertEquals(0, r.engine.snapshot().pendingEvents)
        r.at(100_000_000)
        assertEquals(2, r.sink.events.size)
        r.engine.configure(Config())
        r.play()
        assertEquals(Kind.ON, r.sink.events.last().kind)
    }

    @Test
    fun T06f_runningOwnerSaturationAlsoReleasesKnownOwners() {
        val r =
            Rig(
                project(listOf(Note("a", 0, 900, 60), Note("b", 100, 900, 64))),
                Config(planningWindowNs = 10_000_000, maxActiveOwners = 1),
            )
        r.play()
        r.at(48_000_000)
        assertEquals(TransportState.FAULT, r.engine.snapshot().state)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
    }

    @Test
    fun T06g_largeJumpReconcilesWithoutHistoricalAttacks() {
        val r = Rig(project(listOf(Note("old", 120, 240, 60), Note("current", 480, 900, 64))))
        r.play()
        r.at(300_000_000)
        assertEquals(listOf("current"), r.sink.events.map { it.ownerId.noteId })
        assertTrue(r.engine.snapshot().counters.omittedAttacks >= 1)
        r.at(468_750_000)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        assertTrue(r.engine.snapshot().activeOwners.isEmpty())
    }

    @Test
    fun T06g_warningThresholdNeverChangesReconciliation() {
        for ((delta, warnings) in listOf(19_999_999L to 0L, 20_000_000L to 0L, 20_000_001L to 1L)) {
            val r = Rig(project(listOf(Note("n", 120, 900, 60))))
            r.play()
            r.at(62_500_000 + delta)
            assertEquals(listOf(Kind.ON), r.kinds())
            assertEquals(warnings, r.engine.snapshot().counters.lateWarnings)
        }
    }

    @Test
    fun T06g_uncertainOffIsNotRetriedAndBlocksBlindRestart() {
        val r = Rig(project(listOf(Note("n", 0, 240, 60))))
        r.play()
        r.sink.delivery = { if (it.kind == Kind.OFF) Delivery.UNCERTAIN else Delivery.CONFIRMED }
        r.at(125_000_000)
        r.command(Command.Stop)
        r.engine.pump()
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        assertTrue(r.engine.snapshot().uncertain)
        assertEquals(TransportState.FAULT, r.engine.snapshot().state)
        assertFalse(r.command(Command.Play).accepted)
        assertTrue(r.engine.snapshot().diagnostics.any { it.code == "SINK_UNCERTAIN" })
    }

    @Test
    fun T06g_uncertainOnAttemptsOneDistinctCleanupNotRepeatedAttack() {
        val r = Rig(project(listOf(Note("n", 0, 240, 60))))
        r.sink.delivery = { Delivery.UNCERTAIN }
        r.play()
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        assertEquals(TransportState.FAULT, r.engine.snapshot().state)
        r.command(Command.Stop)
        assertEquals(2, r.sink.events.size)
    }

    @Test
    fun T06gh_lateHistoryDoesNotConsumeExactWrap() {
        val r = Rig(project(listOf(Note("A", 0, 960, 60), Note("B", 120, 240, 64))))
        r.play()
        r.at(500_000_000)
        r.at(500_000_001)
        assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON), r.kinds())
        assertEquals(listOf("A", "A", "A"), r.sink.events.map { it.ownerId.noteId })
        assertEquals(listOf(0L, 500_000_000L, 500_000_000L), r.sink.events.map { it.absoluteNs })
        assertEquals(setOf(OwnerId("h", "A")), r.engine.snapshot().activeOwners)
        assertTrue(r.engine.snapshot().counters.omittedAttacks >= 1)
    }

    @Test
    fun T06gh_lateWrapSurvivesTempoAndRateReanchorOnce() {
        for (change in listOf(Command.SetTempo("60"), Command.SetRate("h", Rational.of(2)))) {
            val r = Rig(project(listOf(Note("A", 0, 960, 60), Note("B", 120, 240, 64))))
            r.play()
            r.clock.time = 500_000_000
            assertTrue(r.command(change).accepted)
            r.at(500_000_001)
            assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON), r.kinds())
            assertEquals(listOf("A", "A", "A"), r.sink.events.map { it.ownerId.noteId })
            assertEquals(listOf(0L, 500_000_000L, 500_000_000L), r.sink.events.map { it.absoluteNs })
            assertEquals(setOf(OwnerId("h", "A")), r.engine.snapshot().activeOwners)
        }
    }

    @Test
    fun T06gh_stopAndPauseSuppressCapturedWrapEvenAfterTempoCommand() {
        for (control in listOf(Command.Stop, Command.Pause)) {
            val r = Rig(project(listOf(Note("A", 0, 960, 60), Note("B", 120, 240, 64))))
            r.play()
            r.clock.time = 500_000_000
            r.commands(Command.SetTempo("60"), control)
            r.at(500_000_001)
            assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
            assertEquals(listOf("A", "A"), r.sink.events.map { it.ownerId.noteId })
            assertTrue(r.engine.snapshot().activeOwners.isEmpty())
        }
    }

    @Test
    fun T06gh_noSyntheticAttackForHistoricalNoteEndingAtBoundary() {
        val r = Rig(project(listOf(Note("B", 120, 240, 64), Note("C", 240, 480, 67))))
        r.play()
        r.at(125_000_000)
        r.at(125_000_001)
        assertEquals(listOf(Kind.ON), r.kinds())
        assertEquals(listOf("C"), r.sink.events.map { it.ownerId.noteId })
        assertEquals(setOf(OwnerId("h", "C")), r.engine.snapshot().activeOwners)
    }

    private fun fractionalRig(): Rig {
        val p =
            Project(
                listOf(
                    Phrase("a", 10, listOf(Note("A", 1, 2, 60))),
                    Phrase("b", 10, listOf(Note("B", 0, 1, 60))),
                ),
                listOf(
                    Head("a", "a", "route", rate = Rational.of(250000, 401)),
                    Head("b", "b", "route", rate = Rational.of(250000, 403)),
                ),
            )
        return Rig(p, Config(planningWindowNs = 2), "1000")
    }

    @Test
    fun T06h_fractionalDeadlinesSortByExactTimeNotKind() {
        val r = fractionalRig()
        r.play()
        r.at(99)
        assertEquals(1, r.sink.events.size)
        r.at(100)
        r.at(101)
        assertEquals(listOf(Kind.ON, Kind.ON, Kind.OFF), r.kinds())
        assertEquals(
            listOf(Rational.ZERO, Rational.of(401, 4), Rational.of(403, 4)),
            r.sink.events.map { it.exactNs },
        )
        assertEquals(listOf(0L, 100L, 100L), r.sink.events.map { it.absoluteNs })
    }

    @Test
    fun T06h_stopAndPausePrecedeQuantizedBucket() {
        for (control in listOf(Command.Stop, Command.Pause)) {
            val r = fractionalRig()
            r.play()
            r.at(99)
            r.clock.time = 100
            r.command(control)
            r.at(101)
            assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
            assertTrue(r.sink.events.all { it.ownerId.noteId == "B" })
        }
    }

    @Test
    fun T06h_setTempoConsumesOldQuantizedFrontierOnce() {
        val r = fractionalRig()
        r.play()
        r.at(99)
        r.clock.time = 100
        r.command(Command.SetTempo("500"))
        r.at(101)
        r.at(102)
        assertEquals(listOf(Kind.ON, Kind.ON, Kind.OFF), r.kinds())
        assertEquals(listOf("B", "A", "B"), r.sink.events.map { it.ownerId.noteId })
        assertEquals(setOf(OwnerId("a", "A")), r.engine.snapshot().activeOwners)
    }

    @Test
    fun T06h_lateReconciliationUsesQuantizedMembership() {
        val r = fractionalRig()
        r.play()
        r.at(101)
        assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON), r.kinds())
        assertEquals(setOf(OwnerId("a", "A")), r.engine.snapshot().activeOwners)
        r.at(102)
        assertEquals(3, r.sink.events.size)
    }

    @Test
    fun batchedCommandsPrecedeMusicalEventsAndIdsAreIdempotent() {
        val r = Rig(project(listOf(Note("n", 0, 240, 60))))
        r.commands(Command.Play, Command.Stop)
        assertTrue(r.sink.events.isEmpty())
        val request = Request(++r.id, Command.Play)
        val result = r.engine.process(listOf(request)).single()
        assertEquals(result, r.engine.process(listOf(request)).single())
        assertEquals(listOf(Kind.ON), r.kinds())
        assertFalse(r.engine.process(listOf(Request(request.id, Command.Stop))).single().accepted)
        assertEquals(TransportState.PLAYING, r.engine.snapshot().state)
    }

    @Test
    fun modelCopiesAndSnapshotsCannotMutateTransport() {
        val notes = mutableListOf(Note("n", 0, 240, 60))
        val r = Rig(project(notes))
        notes.clear()
        r.play()
        assertEquals(1, r.sink.events.size)
        val snapshot = r.engine.snapshot()
        try {
            (snapshot.activeOwners as? MutableSet)?.clear()
        } catch (_: UnsupportedOperationException) {
            /* Immutable snapshots are also safe. */
        }
        assertEquals(1, r.engine.snapshot().activeOwners.size)
    }

    @Test
    fun manyHeadsRemainDistinctAndLogicalChannelsUnchanged() {
        val p =
            Project(
                listOf(Phrase("p", 960, listOf(Note("n", 0, 960, 60)))),
                (1..12).map {
                    Head("h$it", "p", "route$it", channel = it, direction = Direction.PING)
                },
            )
        val r = Rig(p)
        r.play()
        assertEquals(12, r.engine.snapshot().activeOwners.size)
        assertEquals((1..12).toSet(), r.sink.events.map { it.channel }.toSet())
        r.command(Command.Stop)
        assertEquals(24, r.sink.events.size)
    }

    @Test
    fun repeatedFloorFrontiersNeverDuplicateOrAccumulateDrift() {
        val r = Rig(project(listOf(Note("n", 0, 240, 60)), length = 480), bpm = "180")
        r.play()
        for (step in 1..1000) {
            val ns = MusicalTime.ticksToNs(Rational.of(step * 240L), Rational.of(180)).floorLong()
            r.at(ns)
            r.engine.pump()
            assertEquals(ns, r.sink.events.last().absoluteNs)
            assertEquals(step + 1, r.sink.events.size)
        }
        assertTrue(
            r.sink.events.zipWithNext().all { (a, b) ->
                a.sequence < b.sequence && a.absoluteNs < b.absoluteNs
            }
        )
    }

    @Test
    fun rateChangePreservesTravelAndReplansOffWithoutRetrigger() {
        val r = Rig(project(listOf(Note("n", 0, 480, 60))))
        r.play()
        r.clock.time = 125_000_000
        val before = r.engine.snapshot().heads.single().travelPosition
        r.command(Command.SetRate("h", Rational.of(2)))
        assertEquals(before, r.engine.snapshot().heads.single().travelPosition)
        assertEquals(listOf(Kind.ON), r.kinds())
        r.at(187_500_000)
        assertEquals(listOf(Kind.ON, Kind.OFF), r.kinds())
        r.command(Command.Stop)
        r.command(Command.Play)
        assertEquals(Rational.ZERO, r.engine.snapshot().heads.single().travelPosition)
        assertEquals(Rational.of(2), r.engine.snapshot().heads.single().rate)
    }

    @Test
    fun rateChangeDuringPauseKeepsFrozenTravel() {
        val r = Rig(project(listOf(Note("n", 0, 480, 60))))
        r.play()
        r.clock.time = 125_000_000
        r.command(Command.Pause)
        val before = r.engine.snapshot().heads.single().travelPosition
        r.command(Command.SetRate("h", Rational.of(2)))
        r.at(1_000_000_000)
        assertEquals(before, r.engine.snapshot().heads.single().travelPosition)
        r.command(Command.Play)
        r.at(1_062_500_000)
        assertEquals(listOf(Kind.ON, Kind.OFF, Kind.ON, Kind.OFF), r.kinds())
    }

    @Test
    fun invalidRateLeavesPhaseAndGenerationUnchanged() {
        val r = Rig(project(listOf(Note("n", 0, 480, 60))))
        r.play()
        val before = r.engine.snapshot()
        assertFalse(r.command(Command.SetRate("h", Rational.ZERO)).accepted)
        assertEquals(before.heads, r.engine.snapshot().heads)
        assertEquals(before.generation, r.engine.snapshot().generation)
    }

    @Test
    fun clockRollbackAndInvalidConfigFailExplicitly() {
        assertThrows(IllegalArgumentException::class.java) { Config(maxPlannedEvents = 0) }
        assertThrows(IllegalArgumentException::class.java) { Config(planningWindowNs = 0) }
        assertThrows(IllegalArgumentException::class.java) { Config(minBpm = "100", maxBpm = "10") }
        val r = Rig(project(emptyList()))
        r.play()
        r.at(10)
        r.clock.time = 9
        assertThrows(IllegalArgumentException::class.java) { r.engine.pump() }
    }
}
