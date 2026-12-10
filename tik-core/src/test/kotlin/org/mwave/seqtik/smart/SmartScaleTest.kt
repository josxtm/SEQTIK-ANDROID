package org.mwave.seqtik.smart

import org.junit.Assert.*
import org.junit.Test
import org.mwave.seqtik.tik.Note
import org.mwave.seqtik.tik.Phrase

class SmartScaleTest {
    private val c = ScaleSpec(0, ScaleMode.MAJOR)

    @Test fun nearestHonorsExplicitTiePolicy() {
        assertEquals(60, SmartScale.nearest(61, c))
        assertEquals(62, SmartScale.nearest(61, c.copy(tie = TiePolicy.HIGHER)))
        assertEquals(64, SmartScale.nearest(64, c))
    }

    @Test fun everyPitchEveryRootEveryModeRemainsInRangeAndScale() {
        for (mode in ScaleMode.entries) for (root in 0..11) for (pitch in 0..127) {
            val scale = ScaleSpec(root, mode)
            val result = SmartScale.nearest(pitch, scale)
            assertTrue(result in 0..127)
            assertTrue(scale.contains(result))
            assertEquals(result, SmartScale.nearest(result, scale))
            val distance = kotlin.math.abs(result - pitch)
            assertFalse((0..127).any { scale.contains(it) && kotlin.math.abs(it - pitch) < distance })
        }
    }

    @Test fun selectedNotesOnlyAndOriginalPreserved() {
        val n1 = Note("a", 0, 240, 61, 90)
        val n2 = Note("b", 0, 480, 66, 75)
        val phrase = Phrase("p", 3840, listOf(n1, n2))
        val r = SmartScale.apply(phrase, c, setOf("a"))
        assertEquals(phrase, r.original)
        assertEquals(n1.copy(pitch = 60), r.quantized.notes.first())
        assertEquals(n2, r.quantized.notes.last())
        assertEquals(listOf(PitchChange("a", 61, 60)), r.changes)
        assertEquals(61, phrase.notes.first().pitch)
    }

    @Test fun overlappingNotesKeepTheirIndependentIds() {
        val phrase = Phrase("p", 3840, listOf(Note("a", 0, 240, 60), Note("b", 0, 240, 61)))
        val r = SmartScale.apply(phrase, c)
        assertEquals(listOf("a", "b"), r.quantized.notes.map { it.id })
        assertEquals(listOf(60, 60), r.quantized.notes.map { it.pitch })
    }

    @Test fun chromaticAndEmptySelectionAreNoOps() {
        val phrase = Phrase("p", 3840, listOf(Note("a", 0, 240, 61)))
        assertTrue(SmartScale.apply(phrase, ScaleSpec(9, ScaleMode.CHROMATIC)).changes.isEmpty())
        assertEquals(phrase, SmartScale.apply(phrase, c, emptySet()).quantized)
    }

    @Test fun badInputsRejected() {
        assertThrows(IllegalArgumentException::class.java) { ScaleSpec(12, ScaleMode.MAJOR) }
        assertThrows(IllegalArgumentException::class.java) { SmartScale.nearest(-1, c) }
        val p = Phrase("p", 3840, listOf(Note("a", 0, 240, 61)))
        assertThrows(IllegalArgumentException::class.java) { SmartScale.apply(p, c, setOf("missing")) }
        assertThrows(IllegalArgumentException::class.java) { SmartScale.apply(p.copy(notes = p.notes + p.notes), c) }
    }
}
