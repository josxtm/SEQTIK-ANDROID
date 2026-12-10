package org.mwave.seqtik.smart

import java.util.TreeSet

enum class MonoPriority { LAST, HIGHEST, LOWEST }

/** A unique rendered occurrence, not merely a reusable pattern note ID. */
data class MonoOccurrence(
    val occurrenceId: String,
    val headId: String,
    val pitch: Int,
    val velocity: Int,
    val startTick: Long,
    val endTick: Long,
)

data class MonoSegment(
    val occurrenceId: String,
    val headId: String,
    val pitch: Int,
    val velocity: Int,
    val startTick: Long,
    val endTick: Long,
)

data class MonoReduction(val segments: List<MonoSegment>, val suppressedTicks: Map<String, Long>)

/**
 * Offline reduction for ONE explicitly configured monophonic destination/channel.
 * Never changes the source. Half-open intervals, release before attack at equal tick.
 * A displaced still-held note can resume; owner changes retrigger (no assumed legato).
 * Deterministic ties: later start, then lexical head and occurrence IDs.
 * Suppressed ticks are reported per occurrence, including partial interruptions.
 * Not a realtime MIDI sink or a hardware-specific slide/accent implementation.
 */
object SmartMono {
    const val MAX_OCCURRENCES = 65_536
    const val MAX_DURATION = 983_040L

    private data class Edge(val tick: Long, val note: MonoOccurrence, val on: Boolean)

    fun reduce(
        source: List<MonoOccurrence>,
        durationTicks: Long,
        priority: MonoPriority = MonoPriority.LAST,
    ): MonoReduction {
        require(durationTicks in 1..MAX_DURATION && source.size <= MAX_OCCURRENCES)
        val notes = source.toList()
        require(notes.map { it.occurrenceId }.distinct().size == notes.size)
        notes.forEach {
            require(it.occurrenceId.isNotBlank() && it.occurrenceId.length <= 128)
            require(it.headId.isNotBlank() && it.headId.length <= 128)
            require(it.pitch in 0..127 && it.velocity in 1..127)
            require(it.startTick >= 0 && it.endTick > it.startTick && it.endTick <= durationTicks)
        }
        val tie = compareByDescending<MonoOccurrence> { it.startTick }
            .thenBy { it.headId }.thenBy { it.occurrenceId }
        val order = when (priority) {
            MonoPriority.LAST -> tie
            MonoPriority.HIGHEST -> compareByDescending<MonoOccurrence> { it.pitch }.then(tie)
            MonoPriority.LOWEST -> compareBy<MonoOccurrence> { it.pitch }.then(tie)
        }
        val active = TreeSet(order)
        val edges = notes.flatMap {
            listOf(Edge(it.startTick, it, true), Edge(it.endTick, it, false))
        }.sortedWith(compareBy<Edge> { it.tick }.thenBy { it.on })
        val segments = mutableListOf<MonoSegment>()
        val audible = mutableMapOf<String, Long>()
        var winner: MonoOccurrence? = null
        var start = 0L
        var index = 0
        fun close(tick: Long) {
            val current = winner ?: return
            check(tick > start)
            segments += MonoSegment(
                current.occurrenceId, current.headId, current.pitch, current.velocity, start, tick,
            )
            audible[current.occurrenceId] = (audible[current.occurrenceId] ?: 0L) + tick - start
        }
        while (index < edges.size) {
            val tick = edges[index].tick
            while (index < edges.size && edges[index].tick == tick) {
                val edge = edges[index++]
                if (edge.on) check(active.add(edge.note)) else check(active.remove(edge.note))
            }
            val next = if (active.isEmpty()) null else active.first()
            if (next != winner) {
                close(tick)
                winner = next
                start = tick
            }
        }
        check(winner == null && active.isEmpty())
        val suppressed = notes.sortedBy { it.occurrenceId }.mapNotNull { n ->
            val missing = n.endTick - n.startTick - (audible[n.occurrenceId] ?: 0L)
            check(missing >= 0)
            if (missing == 0L) null else n.occurrenceId to missing
        }.toMap()
        return MonoReduction(segments.toList(), suppressed)
    }
}
