package org.mwave.seqtik.capture

import org.mwave.seqtik.editor.EditorDraft
import org.mwave.seqtik.editor.PhraseEditor
import org.mwave.seqtik.tik.Note

/** Pure, single-owner capture; tick boundaries are supplied by the caller, never wall-clock inferred. */
data class InputLease(val source: String, val session: String, val generation: Long, val channel: Int) {
    init {
        require(source.isNotBlank() && source.length <= 128 && session.isNotBlank() && session.length <= 128)
        require(generation >= 0 && channel in 1..16)
    }
}

enum class CaptureEnd { STOP, PANIC, DISCONNECT, TIMEOUT, OVERFLOW }
enum class CaptureResult { RECORDED, IGNORED, REJECTED, DISARMED }

data class CapturedNote(val note: Note, val synthesizedBy: CaptureEnd?)

internal fun noteInputRejection(lease: InputLease, status: Int, data1: Int, data2: Int): CaptureResult? {
    if (status !in 0..255 || data1 !in 0..127 || data2 !in 0..127) return CaptureResult.REJECTED
    val type = status and 0xF0
    if (type != 0x80 && type != 0x90) return CaptureResult.IGNORED
    if ((status and 0x0F) + 1 != lease.channel) return CaptureResult.IGNORED
    return null
}

/**
 * Capture-only draft, never MIDI output or a mutation of the caller's editor.
 * Same-pitch reattacks are paired FIFO; closing before/at an attack discards that
 * incomplete occurrence. Stop/PANIC/disconnect/timeout close at the supplied
 * boundary; malformed boundaries discard active occurrences and disarm.
 * No quantization is performed. Callers must serialize all calls on one owner.
 */
class MidiCapture(private val bars: Int, private val idPrefix: String = "capture") {
    private data class Pending(val id: String, val start: Long, val pitch: Int, val velocity: Int)
    private val length = bars.toLong() * PhraseEditor.BAR
    private val completed = mutableListOf<CapturedNote>()
    private val pending = mutableMapOf<Int, ArrayDeque<Pending>>()
    private val used = mutableSetOf<InputLease>()
    private var nextId = 0L
    private var lastTick = 0L
    private var armed: InputLease? = null
    var endReason: CaptureEnd? = null
        private set
    var discardedIncomplete: Int = 0
        private set

    init {
        require(bars in 1..8)
        require(idPrefix.isNotBlank() && idPrefix.length <= 100)
    }

    /** Each lease may be armed once during this instance's lifetime (ABA guard). */
    fun arm(lease: InputLease, tick: Long): Boolean {
        if (armed != null || lease in used || used.size >= 1024 || tick < lastTick || tick !in 0 until length) return false
        used.add(lease); armed = lease; lastTick = tick; endReason = null
        return true
    }

    /** MIDI status byte and two data bytes; unsupported messages cannot change state. */
    fun accept(lease: InputLease, tick: Long, status: Int, data1: Int, data2: Int): CaptureResult {
        if (armed != lease) return CaptureResult.IGNORED
        noteInputRejection(lease, status, data1, data2)?.let { return it }
        val type = status and 0xF0
        if (tick < lastTick || tick !in 0..length) return CaptureResult.REJECTED
        val isOn = type == 0x90 && data2 != 0
        if (isOn && tick == length) return CaptureResult.REJECTED
        if (isOn && completed.size + pending.values.sumOf { it.size } >= PhraseEditor.MAX_NOTES) {
            finishInternal(tick, CaptureEnd.OVERFLOW)
            return CaptureResult.DISARMED
        }
        lastTick = tick
        if (isOn) {
            val note = Pending("$idPrefix-${nextId++}", tick, data1, data2)
            pending.getOrPut(data1) { ArrayDeque() }.addLast(note)
            return CaptureResult.RECORDED
        }
        val q = pending[data1] ?: return CaptureResult.IGNORED
        val note = q.removeFirst()
        if (q.isEmpty()) pending.remove(data1)
        close(note, tick, null)
        return CaptureResult.RECORDED
    }

    /** Only the current lease can terminate capture; stale disconnections do nothing. */
    fun finish(lease: InputLease, tick: Long, reason: CaptureEnd): Boolean {
        if (armed != lease || reason == CaptureEnd.OVERFLOW) return false
        if (tick < lastTick || tick !in 0..length) {
            discardAll(); armed = null; endReason = reason
            return false
        }
        finishInternal(tick, reason)
        return true
    }

    fun isArmed(): Boolean = armed != null
    fun snapshot(): EditorDraft = EditorDraft(bars, completed.map { it.note.copy() })

    internal fun closedNotes(): List<CapturedNote> = completed.toList()

    private fun close(note: Pending, tick: Long, reason: CaptureEnd?) {
        if (tick > note.start) {
            completed.add(CapturedNote(Note(note.id, note.start, tick, note.pitch, note.velocity), reason))
        } else {
            discardedIncomplete++
        }
    }
    private fun discardAll() {
        discardedIncomplete += pending.values.sumOf { it.size }
        pending.clear()
    }
    private fun finishInternal(tick: Long, reason: CaptureEnd) {
        // Sort by capture ID so the final snapshot is independent of map traversal order.
        pending.values.flatMap { it.toList() }
            .sortedBy { it.id.substringAfterLast('-').toLong() }
            .forEach { close(it, tick, reason) }
        pending.clear(); lastTick = tick; armed = null; endReason = reason
    }
}
