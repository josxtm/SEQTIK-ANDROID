package org.mwave.seqtik.capture

import java.math.BigInteger
import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.tik.Clock
import org.mwave.seqtik.tik.Config
import org.mwave.seqtik.tik.MusicalTime
import org.mwave.seqtik.tik.Rational

/** Opaque identity to capture when registering a take's callbacks. */
class CaptureTake internal constructor()

class CaptureReview internal constructor(
    private val bars: Int,
    private val closed: List<CapturedNote>,
    val endReason: CaptureEnd,
    val discardedIncomplete: Int,
) {
    val notes: List<CapturedNote> get() = closed.toList()

    /** Explicitly choose whether synthetic releases belong in the detached editor draft. */
    fun toDraft(includeSynthesized: Boolean): EditorDraft =
        EditorDraft(bars, closed.filter { includeSynthesized || it.synthesizedBy == null }.map { it.note })
}

/**
 * One owner serializes all methods. It supplies current input leases and stamps callbacks
 * in the injected clock's nanosecond domain before queueing. Each callback retains its
 * original take and lease. This class has no timer, MIDI output or live transport.
 *
 * Tempo is fixed for the take. Elapsed time since arm maps to 960 PPQN exactly, then floors
 * to a whole tick (no grid quantization). Equal timestamps are accepted in arrival order.
 * An Off at the exact phrase end is observed; a later valid note event ends the take at the
 * phrase boundary with TIMEOUT. The owner calls finish for STOP, PANIC, disconnect or timeout.
 */
class CaptureTiming(private val clock: Clock) {
    private class Recording(
        val take: CaptureTake,
        val lease: InputLease,
        val bars: Int,
        val originNs: Long,
        val ticksPerNs: Rational,
        val capture: MidiCapture,
    ) {
        val endTick = bars * PhraseEditor.BAR
        val end = Rational.of(endTick)
        var lastEventNs = originNs

        fun elapsedTicks(ns: Long): Rational =
            Rational.of(BigInteger.valueOf(ns) - BigInteger.valueOf(originNs)) * ticksPerNs
    }

    private val tempoConfig = Config()
    private val generations = mutableMapOf<Pair<String, String>, Long>()
    private var lastClockNs: Long? = null
    private var recording: Recording? = null

    /** Same source/session requires a newer generation, including when its channel changes. */
    fun arm(lease: InputLease, bars: Int, bpm: String): CaptureTake? {
        val capture = MidiCapture(bars)
        val ticksPerNs = MusicalTime.nsToTicks(Rational.ONE, tempoConfig.tempo(bpm))
        if (recording?.capture?.isArmed() == true) return null
        val key = lease.source to lease.session
        val previous = generations[key]
        if (previous != null && lease.generation <= previous) return null
        if (previous == null && generations.size >= 1024) return null
        val now = sampleClock() ?: return null
        check(capture.arm(lease, 0))
        val take = CaptureTake()
        generations[key] = lease.generation
        recording = Recording(take, lease, bars, now, ticksPerNs, capture)
        return take
    }

    fun accept(
        take: CaptureTake,
        lease: InputLease,
        eventNs: Long,
        status: Int,
        data1: Int,
        data2: Int,
    ): CaptureResult {
        val current = active(take, lease) ?: return CaptureResult.IGNORED
        noteInputRejection(lease, status, data1, data2)?.let { return it }
        val now = sampleClock() ?: return CaptureResult.REJECTED
        if (eventNs < current.lastEventNs || eventNs > now) return CaptureResult.REJECTED
        val exact = current.elapsedTicks(eventNs)
        if (exact > current.end) {
            current.capture.finish(lease, current.endTick, CaptureEnd.TIMEOUT)
            return CaptureResult.DISARMED
        }
        val result = current.capture.accept(lease, exact.floorLong(), status, data1, data2)
        if (result != CaptureResult.REJECTED) current.lastEventNs = eventNs
        return result
    }

    /** A regressed clock discards open notes and ends the take, returning false. */
    fun finish(take: CaptureTake, lease: InputLease, reason: CaptureEnd): Boolean {
        val current = active(take, lease) ?: return false
        if (reason == CaptureEnd.OVERFLOW) return false
        val now = sampleClock()
        val tick = if (now == null) -1 else minOf(current.elapsedTicks(now), current.end).floorLong()
        return current.capture.finish(lease, tick, reason)
    }

    /** A finished take stays available for review until the next successful arm. */
    fun review(take: CaptureTake): CaptureReview? {
        val current = recording?.takeIf { it.take === take } ?: return null
        val reason = current.capture.endReason ?: return null
        return CaptureReview(current.bars, current.capture.closedNotes(), reason, current.capture.discardedIncomplete)
    }

    private fun active(take: CaptureTake, lease: InputLease): Recording? =
        recording?.takeIf { it.take === take && it.lease == lease && it.capture.isArmed() }

    private fun sampleClock(): Long? {
        val now = clock.nowNs()
        val previous = lastClockNs
        if (previous != null && now < previous) return null
        lastClockNs = now
        return now
    }
}
