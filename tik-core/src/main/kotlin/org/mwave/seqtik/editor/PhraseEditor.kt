package org.mwave.seqtik.editor

import org.mwave.seqtik.tik.Note
import org.mwave.seqtik.tik.Phrase

/** Editor-only state. No clock, Android, I/O, or MIDI side effects. */
data class EditorDraft(val bars: Int, val notes: List<Note>)

class PhraseEditor(val phraseId: String, initial: EditorDraft = EditorDraft(1, emptyList()), private val historyLimit: Int = 64) {
    companion object {
        const val PPQN = 960L
        const val BAR = 3840L
        const val STEP = 240L
        const val MAX_NOTES = 4096
    }

    private val undo = ArrayDeque<EditorDraft>()
    private val redo = ArrayDeque<EditorDraft>()
    private var draft: EditorDraft

    init {
        require(phraseId.isNotBlank() && phraseId.length <= 128)
        require(historyLimit in 1..256)
        require(valid(initial))
        draft = copy(initial)
    }

    private fun copy(value: EditorDraft) = value.copy(notes = value.notes.map { it.copy() })
    private fun valid(value: EditorDraft): Boolean =
        value.bars in 1..8 && value.notes.size <= MAX_NOTES &&
            value.notes.map { it.id }.distinct().size == value.notes.size &&
            value.notes.all {
                it.id.isNotBlank() && it.id.length <= 128 &&
                    it.startTick >= 0 && it.endTick > it.startTick &&
                    it.endTick <= value.bars * BAR && it.pitch in 0..127 && it.velocity in 1..127
            }

    fun snapshot() = copy(draft)
    fun toPhrase() = Phrase(phraseId, draft.bars * BAR, snapshot().notes)
    fun canUndo() = undo.isNotEmpty()
    fun canRedo() = redo.isNotEmpty()

    private fun remember(stack: ArrayDeque<EditorDraft>, value: EditorDraft) {
        if (stack.size == historyLimit) stack.removeFirst()
        stack.addLast(value)
    }

    private fun commit(candidate: EditorDraft): Boolean {
        if (!valid(candidate) || candidate == draft) return false
        remember(undo, draft)
        draft = copy(candidate)
        redo.clear()
        return true
    }

    fun insert(note: Note) = commit(draft.copy(notes = draft.notes + note))
    fun delete(id: String) = commit(draft.copy(notes = draft.notes.filterNot { it.id == id }))
    fun setBars(bars: Int) = commit(draft.copy(bars = bars))

    /** Absolute destination avoids arithmetic overflow from arbitrary UI deltas. */
    fun move(id: String, start: Long, pitch: Int): Boolean {
        val n = draft.notes.find { it.id == id } ?: return false
        if (start !in 0 until draft.bars * BAR) return false
        return replace(n.copy(startTick = start, endTick = start + (n.endTick - n.startTick), pitch = pitch))
    }

    fun resize(id: String, end: Long): Boolean {
        val n = draft.notes.find { it.id == id } ?: return false
        return replace(n.copy(endTick = end))
    }

    fun velocity(id: String, value: Int): Boolean {
        val n = draft.notes.find { it.id == id } ?: return false
        return replace(n.copy(velocity = value))
    }

    private fun replace(note: Note) = commit(draft.copy(notes = draft.notes.map { if (it.id == note.id) note else it }))

    /** One atomic edit; nearest grid start, ties forward, duration preserved, bounded to phrase. */
    fun quantize(ids: Set<String>): Boolean {
        if (ids.isEmpty() || ids.any { id -> draft.notes.none { it.id == id } }) return false
        return commit(draft.copy(notes = draft.notes.map { n ->
            if (n.id !in ids) n else {
                val duration = n.endTick - n.startTick
                val last = ((draft.bars * BAR - duration) / STEP) * STEP
                val start = (((n.startTick + STEP / 2) / STEP) * STEP).coerceIn(0, last)
                n.copy(startTick = start, endTick = start + duration)
            }
        }))
    }

    /** Restore only a valid snapshot; invalid input never replaces the last valid draft. */
    fun restore(value: EditorDraft) = commit(value)

    fun undo(): Boolean {
        if (undo.isEmpty()) return false
        remember(redo, draft)
        draft = undo.removeLast()
        return true
    }

    fun redo(): Boolean {
        if (redo.isEmpty()) return false
        remember(undo, draft)
        draft = redo.removeLast()
        return true
    }
}
