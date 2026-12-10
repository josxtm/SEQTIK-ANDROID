package org.mwave.seqtik.editor

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.Note

class DraftCodecTest {
    @Test fun exactRoundTrip() {
        val draft = EditorDraft(8, listOf(Note("ñ-🎵", 0, 240, 0, 1), Note("end", 30480, 30720, 127, 127)))
        assertEquals(draft, DraftCodec.decode(DraftCodec.encode(draft)))
        assertEquals(EditorDraft(1, emptyList()), DraftCodec.decode(DraftCodec.encode(EditorDraft(1, emptyList()))))
    }

    @Test fun corruptedTruncatedAndExtraBytesRejected() {
        val encoded = DraftCodec.encode(EditorDraft(1, listOf(Note("a", 0, 240, 60))))
        assertThrows(IllegalArgumentException::class.java) {
            DraftCodec.decode(encoded.copyOf().apply { this[16] = (this[16].toInt() xor 1).toByte() })
        }
        assertThrows(IllegalArgumentException::class.java) { DraftCodec.decode(encoded.copyOf(encoded.size - 1)) }
        assertThrows(IllegalArgumentException::class.java) { DraftCodec.decode(encoded + byteArrayOf(0)) }
        assertThrows(IllegalArgumentException::class.java) { DraftCodec.decode(ByteArray(DraftCodec.MAX_BYTES + 1)) }
    }

    @Test fun noteCapacityAndInvalidDraftRejected() {
        val notes = List(4096) { Note("n$it", 0, 240, 60) }
        val full = EditorDraft(1, notes)
        assertEquals(full, DraftCodec.decode(DraftCodec.encode(full)))
        val editor = PhraseEditor("p", full)
        assertFalse(editor.insert(Note("extra", 0, 240, 64)))
        assertEquals(full, editor.snapshot())
        assertThrows(IllegalArgumentException::class.java) {
            DraftCodec.encode(full.copy(notes = notes + Note("extra", 0, 240, 64)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            DraftCodec.encode(EditorDraft(1, listOf(Note("a", 0, 0, 60))))
        }
    }

    @Test fun failedDecodeCannotReplaceEditorDraft() {
        val editor = PhraseEditor("p", EditorDraft(1, listOf(Note("a", 0, 240, 60))))
        val old = editor.snapshot()
        val result = runCatching { editor.restore(DraftCodec.decode(byteArrayOf(1, 2, 3))) }
        assertTrue(result.isFailure)
        assertEquals(old, editor.snapshot())
        assertFalse(editor.canUndo())
    }
}
