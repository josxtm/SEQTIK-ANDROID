package org.mwave.seqtik.capture

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.tik.Clock

class CaptureTimingTest {
    private val lease = InputLease("keys", "connection", 7, 1)
    private var now = 0L
    private val capture = CaptureTiming(Clock { now })

    private fun arm(bpm: String = "120", source: InputLease = lease): CaptureTake =
        checkNotNull(capture.arm(source, 1, bpm))

    private fun note(take: CaptureTake, status: Int = 0x90, pitch: Int = 60, velocity: Int = 90) =
        capture.accept(take, lease, now, status, pitch, velocity)

    private fun review(take: CaptureTake) = checkNotNull(capture.review(take))

    @Test fun exactDecimalTempoFloorsOnlyAtWholeTickBoundaries() {
        now = -9_000_000_000L
        val origin = now
        val take = arm(bpm = "125.125")
        // At this tempo, 480 ticks take 240,000,000 / 1.001 ns.
        now = origin + 239_760_239
        assertEquals(CaptureResult.RECORDED, note(take))
        now++
        assertEquals(CaptureResult.RECORDED, note(take, velocity = 0))
        assertTrue(capture.finish(take, lease, CaptureEnd.STOP))
        val observed = review(take).notes.single()
        assertEquals(479L, observed.note.startTick)
        assertEquals(480L, observed.note.endTick)
        assertEquals(90, observed.note.velocity)
        assertNull(observed.synthesizedBy)
    }

    @Test fun newTakeUsesItsOwnOriginAndTempo() {
        val first = arm()
        assertNull(capture.arm(lease.copy(generation = 8), 1, "60"))
        now = 500_000_000
        assertEquals(CaptureResult.RECORDED, note(first))
        now = 1_000_000_000
        assertTrue(capture.finish(first, lease, CaptureEnd.STOP))
        assertEquals(960L, review(first).notes.single().note.startTick)

        val fresh = lease.copy(generation = 8)
        val second = arm("60", fresh)
        assertNull(capture.review(first))
        now += 500_000_000
        assertEquals(CaptureResult.RECORDED, capture.accept(second, fresh, now, 0x90, 67, 74))
        now += 500_000_000
        assertEquals(CaptureResult.RECORDED, capture.accept(second, fresh, now, 0x80, 67, 0))
        assertTrue(capture.finish(second, fresh, CaptureEnd.STOP))
        val recorded = review(second).notes.single().note
        assertEquals(480L, recorded.startTick)
        assertEquals(960L, recorded.endTick)
    }

    @Test fun exactPhraseEndOffIsObservedAndOneNanosecondLaterClosesRemainingNotes() {
        val take = arm()
        assertEquals(CaptureResult.RECORDED, note(take))
        assertEquals(CaptureResult.RECORDED, note(take, pitch = 62))
        now = 2_000_000_000
        assertEquals(CaptureResult.REJECTED, note(take, pitch = 64))
        assertEquals(CaptureResult.RECORDED, note(take, status = 0x80))
        assertNull(capture.review(take))
        now++
        assertEquals(CaptureResult.DISARMED, note(take, status = 0x80, pitch = 62))

        val finished = review(take)
        assertEquals(CaptureEnd.TIMEOUT, finished.endReason)
        assertEquals(listOf(null, CaptureEnd.TIMEOUT), finished.notes.map { it.synthesizedBy })
        assertTrue(finished.notes.all { it.note.endTick == PhraseEditor.BAR })
        assertEquals(listOf(60), finished.toDraft(includeSynthesized = false).notes.map { it.pitch })
        assertEquals(listOf(60, 62), finished.toDraft(includeSynthesized = true).notes.map { it.pitch })
    }

    @Test fun staleTakeAndLeaseCannotRecordOrCloseEvenOnReusedPort() {
        val first = arm()
        assertTrue(capture.finish(first, lease, CaptureEnd.DISCONNECT))
        assertNull(capture.arm(lease.copy(channel = 2), 1, "120"))
        assertNull(capture.arm(lease.copy(generation = 6), 1, "120"))

        val fresh = lease.copy(generation = 8)
        val second = arm(source = fresh)
        assertEquals(CaptureResult.IGNORED, note(first))
        assertEquals(CaptureResult.IGNORED, capture.accept(first, fresh, now, 0x90, 62, 90))
        assertEquals(CaptureResult.IGNORED, capture.accept(second, lease, now, 0x90, 62, 90))
        assertFalse(capture.finish(first, fresh, CaptureEnd.TIMEOUT))
        assertFalse(capture.finish(second, lease, CaptureEnd.DISCONNECT))
        assertEquals(CaptureResult.RECORDED, capture.accept(second, fresh, now, 0x90, 67, 90))
        now = 1_000_000
        assertEquals(CaptureResult.RECORDED, capture.accept(second, fresh, now, 0x90, 67, 0))
        assertTrue(capture.finish(second, fresh, CaptureEnd.STOP))
        assertEquals(listOf(67), review(second).notes.map { it.note.pitch })
    }

    @Test fun futurePreArmAndOutOfOrderTimestampsAreRejectedBeforeTickRounding() {
        now = 10
        val take = arm()
        now = 100
        assertEquals(CaptureResult.REJECTED, capture.accept(take, lease, 9, 0x90, 62, 1))
        assertEquals(CaptureResult.REJECTED, capture.accept(take, lease, 101, 0x90, 62, 1))
        assertEquals(CaptureResult.IGNORED, capture.accept(take, lease, 100, 0x91, 62, 1))
        assertEquals(CaptureResult.IGNORED, capture.accept(take, lease, 100, 0xF8, 0, 0))
        assertEquals(CaptureResult.RECORDED, capture.accept(take, lease, 90, 0x90, 60, 1))
        assertEquals(CaptureResult.REJECTED, capture.accept(take, lease, 89, 0x80, 60, 0))
        now = 1_000_010
        assertEquals(CaptureResult.RECORDED, note(take, status = 0x80))
        assertTrue(capture.finish(take, lease, CaptureEnd.STOP))
        assertEquals(1L, review(take).notes.single().note.endTick)
    }

    @Test fun regressedClockRejectsInputAndSafetyFinishDiscardsOnlyOpenNotes() {
        val take = arm()
        assertEquals(CaptureResult.RECORDED, note(take))
        now = 1_000_000
        assertEquals(CaptureResult.RECORDED, note(take, status = 0x80))
        assertEquals(CaptureResult.RECORDED, note(take, pitch = 62))
        now--
        assertEquals(CaptureResult.REJECTED, note(take, status = 0x80, pitch = 62))
        assertFalse(capture.finish(take, lease, CaptureEnd.PANIC))
        val finished = review(take)
        assertEquals(CaptureEnd.PANIC, finished.endReason)
        assertEquals(1, finished.discardedIncomplete)
        assertEquals(listOf(60), finished.notes.map { it.note.pitch })
        assertNull(capture.arm(lease.copy(generation = 8), 1, "120"))
        now++
        assertNotNull(capture.arm(lease.copy(generation = 8), 1, "120"))
    }

    @Test fun terminationReasonsMarkSynthesizedNotesAndDiscardZeroTickDurations() {
        for (reason in listOf(CaptureEnd.STOP, CaptureEnd.PANIC, CaptureEnd.DISCONNECT, CaptureEnd.TIMEOUT)) {
            var ns = 0L
            val adapter = CaptureTiming(Clock { ns })
            val take = checkNotNull(adapter.arm(lease, 1, "120"))
            assertEquals(CaptureResult.RECORDED, adapter.accept(take, lease, ns, 0x90, 60, 92))
            ns = 1_000_000
            assertEquals(CaptureResult.RECORDED, adapter.accept(take, lease, ns, 0x90, 62, 75))
            assertTrue(adapter.finish(take, lease, reason))
            val finished = checkNotNull(adapter.review(take))
            assertEquals(reason, finished.endReason)
            assertEquals(reason, finished.notes.single().synthesizedBy)
            assertEquals(1, finished.discardedIncomplete)
            assertTrue(finished.toDraft(includeSynthesized = false).notes.isEmpty())
        }
    }

    @Test fun noteCapacityOverflowMarksClosuresAndRejectsLateReleases() {
        val take = arm()
        repeat(PhraseEditor.MAX_NOTES) {
            assertEquals(CaptureResult.RECORDED, note(take))
        }
        now = 1_000_000
        assertEquals(CaptureResult.DISARMED, note(take))
        assertEquals(CaptureResult.IGNORED, note(take, status = 0x80))
        val finished = review(take)
        assertEquals(CaptureEnd.OVERFLOW, finished.endReason)
        assertEquals(PhraseEditor.MAX_NOTES, finished.notes.size)
        assertTrue(finished.notes.all { it.synthesizedBy == CaptureEnd.OVERFLOW && it.note.endTick == 1L })
    }

    @Test fun elapsedTimeBeyondSignedLongRangeClampsSafelyToEditorBoundary() {
        now = Long.MIN_VALUE
        val take = arm()
        assertEquals(CaptureResult.RECORDED, note(take))
        now = Long.MAX_VALUE
        assertTrue(capture.finish(take, lease, CaptureEnd.DISCONNECT))
        val closed = review(take).notes.single()
        assertEquals(PhraseEditor.BAR, closed.note.endTick)
        assertEquals(CaptureEnd.DISCONNECT, closed.synthesizedBy)
    }

    @Test fun tempoAndBarsValidateBeforeTakingLease() {
        assertThrows(IllegalArgumentException::class.java) { capture.arm(lease, 9, "120") }
        assertThrows(IllegalArgumentException::class.java) { capture.arm(lease, 1, "0.999") }
        assertThrows(IllegalArgumentException::class.java) { capture.arm(lease, 1, "120.0001") }
        assertThrows(IllegalArgumentException::class.java) { capture.arm(lease, 1, "1000.001") }
        assertNotNull(capture.arm(lease, 8, "1000"))
    }
}
