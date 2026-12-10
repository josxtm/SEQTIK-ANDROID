package org.mwave.seqtik.editor

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.Note

class PhraseEditorTest {
    private fun note(id: String = "n", start: Long = 0, end: Long = 240, pitch: Int = 60, velocity: Int = 100) =
        Note(id, start, end, pitch, velocity)

    @Test fun polyphonicEditingPreservesIdsAndDuration() {
        val e = PhraseEditor("p")
        assertTrue(e.insert(note()))
        assertTrue(e.insert(note("b", 0, 480, 64)))
        assertTrue(e.move("n", 240, 62))
        assertEquals(note("n", 240, 480, 62), e.snapshot().notes.first())
        assertTrue(e.resize("n", 720))
        assertTrue(e.velocity("n", 80))
        assertEquals(note("n", 240, 720, 62, 80), e.snapshot().notes.first())
        assertTrue(e.delete("b"))
        assertEquals(1, e.snapshot().notes.size)
    }

    @Test fun invalidChangesAreAtomicAndDoNotCreateUndo() {
        val e = PhraseEditor("p", EditorDraft(1, listOf(note())))
        val before = e.snapshot()
        assertFalse(e.insert(note()))
        assertFalse(e.insert(note("z", 0, 0)))
        assertFalse(e.move("n", Long.MAX_VALUE, 60))
        assertFalse(e.move("n", 3839, 60))
        assertFalse(e.move("n", 0, 128))
        assertFalse(e.resize("n", 3841))
        assertFalse(e.velocity("n", 0))
        assertFalse(e.setBars(9))
        assertFalse(e.delete("missing"))
        assertEquals(before, e.snapshot())
        assertFalse(e.canUndo())
    }

    @Test fun undoRedoAndNewEditInvalidateRedo() {
        val e = PhraseEditor("p")
        assertTrue(e.insert(note()))
        assertTrue(e.move("n", 240, 62))
        assertTrue(e.undo())
        assertEquals(note(), e.snapshot().notes.single())
        assertTrue(e.redo())
        assertEquals(240L, e.snapshot().notes.single().startTick)
        assertTrue(e.undo())
        assertTrue(e.velocity("n", 90))
        assertFalse(e.canRedo())
    }

    @Test fun quantizationIsAtomicReversibleAndKeepsDurations() {
        val a = note("a", 120, 420)
        val b = note("b", 3610, 3840)
        val e = PhraseEditor("p", EditorDraft(1, listOf(a, b)))
        assertTrue(e.quantize(setOf("a", "b")))
        assertEquals(listOf(note("a", 240, 540), note("b", 3600, 3830)), e.snapshot().notes)
        assertTrue(e.undo())
        assertEquals(listOf(a, b), e.snapshot().notes)
        assertFalse(e.quantize(setOf("a", "missing")))
    }

    @Test fun eightBarsAndShrinkRejectOutOfBoundsNotes() {
        val e = PhraseEditor("p")
        assertTrue(e.setBars(8))
        assertTrue(e.insert(note("last", 30480, 30720, 127, 127)))
        assertEquals(30720L, e.toPhrase().lengthTicks)
        assertFalse(e.setBars(7))
        assertEquals(8, e.snapshot().bars)
    }

    @Test fun snapshotsAndRestoreProtectPriorState() {
        val external = mutableListOf(note())
        val e = PhraseEditor("p", EditorDraft(1, external))
        external.clear()
        val snapshot = e.snapshot()
        assertTrue(e.move("n", 240, 61))
        assertEquals(note(), snapshot.notes.single())
        assertTrue(e.restore(snapshot))
        assertEquals(snapshot, e.snapshot())
        assertFalse(e.restore(EditorDraft(1, listOf(note("bad", 10, 10)))))
        assertEquals(snapshot, e.snapshot())
    }

    @Test fun historyIsBoundedAndNoOpDoesNotConsumeEntry() {
        val e = PhraseEditor("p", historyLimit = 2)
        assertTrue(e.insert(note()))
        assertTrue(e.velocity("n", 90))
        assertTrue(e.velocity("n", 80))
        assertFalse(e.velocity("n", 80))
        assertTrue(e.undo())
        assertTrue(e.undo())
        assertFalse(e.undo())
        assertEquals(note(), e.snapshot().notes.single())
    }
}
