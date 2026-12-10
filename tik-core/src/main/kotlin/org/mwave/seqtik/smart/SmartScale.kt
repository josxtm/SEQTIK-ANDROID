package org.mwave.seqtik.smart

import org.mwave.seqtik.tik.Phrase

enum class ScaleMode(val intervals: List<Int>) {
    MAJOR(listOf(0, 2, 4, 5, 7, 9, 11)),
    NATURAL_MINOR(listOf(0, 2, 3, 5, 7, 8, 10)),
    DORIAN(listOf(0, 2, 3, 5, 7, 9, 10)),
    MIXOLYDIAN(listOf(0, 2, 4, 5, 7, 9, 10)),
    MAJOR_PENTATONIC(listOf(0, 2, 4, 7, 9)),
    MINOR_PENTATONIC(listOf(0, 3, 5, 7, 10)),
    CHROMATIC((0..11).toList()),
}

enum class TiePolicy { LOWER, HIGHER }

data class ScaleSpec(val root: Int, val mode: ScaleMode, val tie: TiePolicy = TiePolicy.LOWER) {
    init { require(root in 0..11) }

    fun contains(pitch: Int): Boolean =
        pitch in 0..127 && Math.floorMod(pitch - root, 12) in mode.intervals
}

data class PitchChange(val noteId: String, val original: Int, val mapped: Int)
data class ScaleResult(val original: Phrase, val quantized: Phrase, val changes: List<PitchChange>)

/** Explicit, offline pitch transformation. No timing, MIDI, or automatic editor mutation. */
object SmartScale {
    fun nearest(pitch: Int, scale: ScaleSpec): Int {
        require(pitch in 0..127)
        if (scale.contains(pitch)) return pitch
        for (distance in 1..127) {
            val lower = pitch - distance
            val higher = pitch + distance
            val lo = scale.contains(lower)
            val hi = scale.contains(higher)
            if (lo && hi) return if (scale.tie == TiePolicy.LOWER) lower else higher
            if (lo) return lower
            if (hi) return higher
        }
        error("No scale pitch within MIDI range")
    }

    /** Empty selection is a no-op; null means all notes. Invalid IDs reject atomically. */
    fun apply(phrase: Phrase, scale: ScaleSpec, selection: Set<String>? = null): ScaleResult {
        require(phrase.id.isNotBlank() && phrase.id.length <= 128 && phrase.lengthTicks in 1..30720)
        require(phrase.notes.size <= 4096 && phrase.notes.map { it.id }.distinct().size == phrase.notes.size)
        require(phrase.notes.all {
            it.id.isNotBlank() && it.id.length <= 128 &&
                it.startTick >= 0 && it.endTick > it.startTick &&
                it.endTick <= phrase.lengthTicks && it.pitch in 0..127 && it.velocity in 1..127
        })
        require(selection == null || selection.all { id -> phrase.notes.any { it.id == id } })
        val original = phrase.copy(notes = phrase.notes.map { it.copy() })
        val changes = mutableListOf<PitchChange>()
        val mapped = original.notes.map { n ->
            if (selection != null && n.id !in selection) n.copy()
            else {
                val p = nearest(n.pitch, scale)
                if (p != n.pitch) changes.add(PitchChange(n.id, n.pitch, p))
                n.copy(pitch = p)
            }
        }
        return ScaleResult(original, original.copy(notes = mapped), changes.toList())
    }
}
