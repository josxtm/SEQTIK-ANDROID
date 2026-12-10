package org.mwave.seqtik.smart

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class SmartMonoTest {
    private fun n(id: String, start: Long, end: Long, pitch: Int = 60, head: String = "A", velocity: Int = 100) =
        MonoOccurrence(id, head, pitch, velocity, start, end)

    @Test fun lastNoteDisplacesAndHeldNoteResumes() {
        val notes = listOf(n("a", 0, 480), n("b", 120, 240, 67, "B"))
        val result = SmartMono.reduce(notes, 960)
        assertEquals(listOf("a", "b", "a"), result.segments.map { it.occurrenceId })
        assertEquals(listOf(0L to 120L, 120L to 240L, 240L to 480L), result.segments.map { it.startTick to it.endTick })
        assertEquals(mapOf("a" to 120L), result.suppressedTicks)
        assertEquals(n("a", 0, 480), notes.first())
    }

    @Test fun pitchPriorityAndTiesAreDeterministicAcrossFourHeads() {
        val notes = listOf(n("d", 0, 240, 64, "D"), n("c", 0, 240, 64, "C"), n("b", 0, 240, 72, "B"), n("a", 0, 240, 48, "A"))
        val expected = mapOf(MonoPriority.LAST to "a", MonoPriority.HIGHEST to "b", MonoPriority.LOWEST to "a")
        expected.forEach { (policy, id) ->
            val r = SmartMono.reduce(notes, 960, policy)
            assertEquals(id, r.segments.single().occurrenceId)
            assertEquals(3, r.suppressedTicks.size)
            assertEquals(r, SmartMono.reduce(notes.reversed(), 960, policy))
        }
    }

    @Test fun suppressedNoteThatEndsNeverResumes() {
        val r = SmartMono.reduce(listOf(n("a", 0, 240), n("b", 120, 480)), 960)
        assertEquals(listOf("a", "b"), r.segments.map { it.occurrenceId })
        assertEquals(mapOf("a" to 120L), r.suppressedTicks)
    }

    @Test fun samePitchOwnerChangesAndSilenceRemainExplicit() {
        val r = SmartMono.reduce(listOf(n("a", 0, 120), n("b", 120, 240), n("c", 360, 480)), 960)
        assertEquals(listOf(0L to 120L, 120L to 240L, 360L to 480L), r.segments.map { it.startTick to it.endTick })
        assertTrue(r.suppressedTicks.isEmpty())
        assertTrue(SmartMono.reduce(emptyList(), 960).segments.isEmpty())
    }

    @Test fun matchesIndependentTickByTickOracle() {
        val random = Random(20261210)
        repeat(100) {
            val notes = List(25) { i ->
                val start = random.nextInt(0, 60).toLong()
                n("n$i", start, start + random.nextInt(1, 21), random.nextInt(0, 128), "h${i % 4}")
            }
            MonoPriority.entries.forEach { p ->
                val r = SmartMono.reduce(notes, 80, p)
                val heard = mutableMapOf<String, Long>()
                for (tick in 0L until 80L) {
                    val active = notes.filter { tick >= it.startTick && tick < it.endTick }
                    val expected = active.sortedWith(compareBy<MonoOccurrence> {
                        when (p) {
                            MonoPriority.HIGHEST -> -it.pitch
                            MonoPriority.LOWEST -> it.pitch
                            MonoPriority.LAST -> 0
                        }
                    }.thenByDescending { it.startTick }.thenBy { it.headId }.thenBy { it.occurrenceId }).firstOrNull()
                    val actual = r.segments.filter { tick >= it.startTick && tick < it.endTick }
                    assertTrue(actual.size <= 1)
                    assertEquals(expected?.occurrenceId, actual.singleOrNull()?.occurrenceId)
                    expected?.let { heard[it.occurrenceId] = (heard[it.occurrenceId] ?: 0L) + 1L }
                }
                val missing = notes.associate { it.occurrenceId to it.endTick - it.startTick - (heard[it.occurrenceId] ?: 0L) }.filterValues { it > 0 }
                assertEquals(missing, r.suppressedTicks)
            }
        }
    }

    @Test fun boundsAndDuplicateOccurrencesRejected() {
        listOf(n("a", -1, 1), n("a", 1, 1), n("a", 0, 961), n("a", 0, 1, 128), n("a", 0, 1, velocity = 0), n("", 0, 1)).forEach {
            assertThrows(IllegalArgumentException::class.java) { SmartMono.reduce(listOf(it), 960) }
        }
        assertThrows(IllegalArgumentException::class.java) { SmartMono.reduce(listOf(n("a", 0, 1), n("a", 1, 2)), 960) }
        assertThrows(IllegalArgumentException::class.java) { SmartMono.reduce(emptyList(), 0) }
        assertThrows(IllegalArgumentException::class.java) { SmartMono.reduce(List(65_537) { n("n$it", 0, 1) }, 960) }
    }
}
