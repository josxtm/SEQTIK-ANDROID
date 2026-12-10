package org.mwave.seqtik.tik

import java.math.BigInteger

internal data class Edge(val offset: Rational, val kind: Kind)

internal data class Mark(val cycle: BigInteger, val index: Int) : Comparable<Mark> {
    override fun compareTo(other: Mark): Int =
        cycle.compareTo(other.cycle).takeIf { it != 0 } ?: index.compareTo(other.index)
}

internal data class Voice(
    val owner: OwnerId,
    val head: Head,
    val note: Note,
    val period: Rational,
    val phase: Rational,
    val edges: List<Edge>,
    val pitch: Int,
) {
    val continuous
        get() = edges.isEmpty()

    fun next(mark: Mark): Mark =
        if (mark.index + 1 < edges.size) Mark(mark.cycle, mark.index + 1)
        else Mark(mark.cycle + BigInteger.ONE, 0)

    fun point(mark: Mark): Rational = period * Rational.of(mark.cycle) + edges[mark.index].offset

    fun count(from: Mark, through: Mark, kind: Kind? = null): Long {
        var count = BigInteger.ZERO
        edges.forEachIndexed { index, edge ->
            if (kind == null || edge.kind == kind) {
                val first =
                    from.cycle + if (index <= from.index) BigInteger.ONE else BigInteger.ZERO
                val last =
                    through.cycle - if (index > through.index) BigInteger.ONE else BigInteger.ZERO
                if (last >= first) count += last - first + BigInteger.ONE
            }
        }
        return count.longValueExact()
    }
}

internal data class Occurrence(
    val voice: Voice,
    val mark: Mark,
    val exactNs: Rational,
    val tick: Rational,
) {
    val ns
        get() = exactNs.floorLong()

    val kind
        get() = voice.edges[mark.index].kind
}

internal val occurrenceOrder =
    Comparator<Occurrence> { a, b ->
        a.exactNs.compareTo(b.exactNs).takeIf { it != 0 }
            ?: a.kind.compareTo(b.kind).takeIf { it != 0 }
            ?: a.voice.owner.compareTo(b.voice.owner).takeIf { it != 0 }
            ?: a.mark.compareTo(b.mark)
    }

internal fun voices(project: Project): List<Voice> {
    val phrases = project.phrases.associateBy { it.id }
    return project.heads
        .flatMap { head ->
            val phrase = phrases.getValue(head.phraseId)
            val length = Rational.of(phrase.lengthTicks)
            val period = if (head.direction == Direction.PING) length * Rational.of(2) else length
            val phase = head.phase - period * Rational.of((head.phase / period).floor())
            phrase.notes.mapNotNull { note ->
                val pitch = note.pitch.toLong() + head.transpose.toLong()
                if (pitch !in 0..127) return@mapNotNull null
                val s = Rational.of(note.startTick)
                val e = Rational.of(note.endTick)
                val edges =
                    when (head.direction) {
                        Direction.FWD ->
                            listOf(
                                Edge(s, Kind.ON),
                                Edge(if (e == period) Rational.ZERO else e, Kind.OFF),
                            )
                        Direction.REV ->
                            listOf(
                                Edge(length - e, Kind.ON),
                                Edge(
                                    if (s == Rational.ZERO) Rational.ZERO else length - s,
                                    Kind.OFF,
                                ),
                            )
                        Direction.PING ->
                            when {
                                s == Rational.ZERO && e == length -> emptyList()
                                s == Rational.ZERO ->
                                    listOf(Edge(e, Kind.OFF), Edge(period - e, Kind.ON))
                                e == length -> listOf(Edge(s, Kind.ON), Edge(period - s, Kind.OFF))
                                else ->
                                    listOf(
                                        Edge(s, Kind.ON),
                                        Edge(e, Kind.OFF),
                                        Edge(period - e, Kind.ON),
                                        Edge(period - s, Kind.OFF),
                                    )
                            }
                    }.sortedWith(compareBy<Edge> { it.offset }.thenBy { it.kind })
                Voice(OwnerId(head.id, note.id), head, note, period, phase, edges, pitch.toInt())
            }
        }
        .sortedBy { it.owner }
}

internal class Timeline(
    val voices: List<Voice>,
    val anchorNs: Long,
    val anchorTick: Rational,
    val bpm: Rational,
) {
    fun tickAt(ns: Long): Rational =
        anchorTick + MusicalTime.nsToTicks(Rational.of(ns) - Rational.of(anchorNs), bpm)

    fun event(voice: Voice, mark: Mark): Occurrence {
        val tick = (voice.point(mark) - voice.phase) / voice.head.rate
        return Occurrence(
            voice,
            mark,
            Rational.of(anchorNs) + MusicalTime.ticksToNs(tick - anchorTick, bpm),
            tick,
        )
    }

    /** floor(t)<=now is t<now+1, including fractions beyond the integer dispatch time. */
    fun lastDue(voice: Voice, now: Long): Mark {
        check(!voice.continuous)
        val thresholdTick =
            anchorTick +
                MusicalTime.nsToTicks(Rational.of(now) + Rational.ONE - Rational.of(anchorNs), bpm)
        val upper = voice.phase + thresholdTick * voice.head.rate
        return voice.edges
            .mapIndexed { index, edge ->
                Mark(((upper - edge.offset) / voice.period).ceil() - BigInteger.ONE, index)
            }
            .max()
    }

    fun initialCursors(
        now: Long,
        prior: Map<OwnerId, Mark> = emptyMap(),
    ): MutableMap<OwnerId, Mark> =
        voices
            .filterNot { it.continuous }
            .associate { voice ->
                val current = lastDue(voice, now)
                voice.owner to maxOf(current, prior[voice.owner] ?: current)
            }
            .toMutableMap()

    fun desired(cursors: Map<OwnerId, Mark>): Map<OwnerId, Voice> =
        voices
            .filter { it.continuous || it.edges[cursors.getValue(it.owner).index].kind == Kind.ON }
            .associateBy { it.owner }

    fun plan(cursors: Map<OwnerId, Mark>, endExclusiveNs: Long, limit: Int): List<Occurrence> {
        val result = mutableListOf<Occurrence>()
        for (voice in voices) {
            if (voice.continuous) continue
            var next = voice.next(cursors.getValue(voice.owner))
            while (true) {
                val occurrence = event(voice, next)
                if (occurrence.exactNs.floor() >= BigInteger.valueOf(endExclusiveNs)) break
                require(occurrence.ns >= 0) { "Event before session origin" }
                require(result.size < limit) { "Planned event capacity exceeded" }
                result += occurrence
                next = voice.next(next)
            }
        }
        return result.sortedWith(occurrenceOrder)
    }

    fun due(cursors: Map<OwnerId, Mark>, now: Long): Due {
        val latest = cursors.toMutableMap()
        var first: Long? = null
        var count = 0L
        var attacks = 0L
        voices
            .filterNot { it.continuous }
            .forEach { voice ->
                val from = cursors.getValue(voice.owner)
                val through = lastDue(voice, now)
                if (through > from) {
                    latest[voice.owner] = through
                    val next = event(voice, voice.next(from)).ns
                    first = minOf(first ?: next, next)
                    count = Math.addExact(count, voice.count(from, through))
                    attacks = Math.addExact(attacks, voice.count(from, through, Kind.ON))
                }
            }
        return Due(latest, first, count, attacks)
    }
}

internal data class Due(
    val cursors: MutableMap<OwnerId, Mark>,
    val firstNs: Long?,
    val count: Long,
    val attacks: Long,
)
