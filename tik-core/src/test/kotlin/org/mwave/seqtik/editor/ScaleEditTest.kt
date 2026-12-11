package org.mwave.seqtik.editor

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.smart.*
import org.mwave.seqtik.tik.Note

class ScaleEditTest {
    private val source = EditorDraft(1, listOf(Note("a", 0, 240, 61, 93), Note("b", 120, 480, 66, 72)))
    private val c = ScaleSpec(0, ScaleMode.MAJOR)

    @Test fun wholePhraseIsOneUndoAndRedoTransaction() {
        val editor = PhraseEditor("p", source)
        val result = editor.applySmartScale(c)
        assertEquals(source.notes, result.original.notes)
        val mapped = source.copy(notes = listOf(source.notes[0].copy(pitch = 60), source.notes[1].copy(pitch = 65)))
        assertEquals(mapped, editor.snapshot())
        assertEquals(2, result.changes.size)
        assertTrue(editor.undo())
        assertEquals(source, editor.snapshot())
        assertFalse(editor.canUndo())
        assertTrue(editor.redo())
        assertEquals(mapped, editor.snapshot())
    }

    @Test fun selectedOnlyAndTiePolicyPreserveOtherNotes() {
        val editor = PhraseEditor("p", source)
        val result = editor.applySmartScale(c.copy(tie = TiePolicy.HIGHER), setOf("a"))
        assertEquals(listOf(PitchChange("a", 61, 62)), result.changes)
        assertEquals(source.notes[0].copy(pitch = 62), editor.snapshot().notes[0])
        assertEquals(source.notes[1], editor.snapshot().notes[1])
        assertTrue(editor.undo())
        assertEquals(source, editor.snapshot())
    }

    @Test fun invalidSelectionAndNoOpDoNotDestroyRedoHistory() {
        val editor = PhraseEditor("p", source)
        assertTrue(editor.move("a", 240, 64))
        assertTrue(editor.undo())
        assertThrows(IllegalArgumentException::class.java) { editor.applySmartScale(c, setOf("missing")) }
        assertTrue(editor.applySmartScale(c, emptySet()).changes.isEmpty())
        assertTrue(editor.applySmartScale(ScaleSpec(0, ScaleMode.CHROMATIC)).changes.isEmpty())
        assertFalse(editor.canUndo())
        assertTrue(editor.canRedo())
        assertEquals(source, editor.snapshot())
    }

    @Test fun previewDoesNotMutateAndOverlappingNotesKeepIds() {
        val notes = listOf(Note("a", 0, 240, 60), Note("b", 0, 240, 61))
        val editor = PhraseEditor("p", EditorDraft(1, notes))
        val preview = SmartScale.apply(editor.toPhrase(), c)
        assertEquals(notes, editor.snapshot().notes)
        assertFalse(editor.canUndo())
        editor.applySmartScale(c)
        assertEquals(preview.quantized.notes, editor.snapshot().notes)
        assertEquals(listOf("a", "b"), editor.snapshot().notes.map { it.id })
        assertTrue(editor.undo())
        assertEquals(notes, editor.snapshot().notes)
    }
}
