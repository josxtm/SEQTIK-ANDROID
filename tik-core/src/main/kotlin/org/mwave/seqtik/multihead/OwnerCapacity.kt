package org.mwave.seqtik.multihead

import java.math.BigInteger
import org.mwave.seqtik.tik.*

/** A head repeats the same changes to its number of active owners every period of project time. */
private data class Occupancy(
    val period: Rational, val atZero: Int, val changes: List<Pair<Rational, Int>>,
) {
    fun peak(): Int {
        var count = atZero
        var peak = count
        for ((tick, delta) in changes) {
            if (tick > Rational.ZERO) count += delta
            peak = maxOf(peak, count)
        }
        return peak
    }

    fun afterZero(end: Rational) = sequence {
        if (changes.isEmpty()) return@sequence
        var cycle = Rational.ZERO
        while (cycle < end) {
            for ((offset, change) in changes) {
                val tick = cycle + offset
                if (tick >= end) return@sequence
                if (tick > Rational.ZERO) yield(tick to change)
            }
            cycle += period
        }
    }
}

private fun occupancy(voices: List<Voice>): Occupancy {
    val first = voices.first()
    val rate = first.head.rate
    val deltas = sortedMapOf<Rational, Int>()
    var atZero = 0
    for (voice in voices) {
        // Phase is normalized by TIK. At an exact boundary TIK orders OFF before ON.
        val current = voice.edges.lastOrNull { it.offset <= voice.phase } ?: voice.edges.lastOrNull()
        if (voice.continuous || current?.kind == Kind.ON) atZero++
        for (edge in voice.edges) {
            var offset = edge.offset - voice.phase
            if (offset < Rational.ZERO) offset += voice.period
            // A common rate per head preserves the order of local ticks.
            deltas[offset] = deltas.getOrDefault(offset, 0) + if (edge.kind == Kind.ON) 1 else -1
        }
    }
    val changes = deltas.entries.filter { it.value != 0 }.map { it.key / rate to it.value }
    return Occupancy(first.period / rate, atZero, changes)
}

/** Reuse TIK's actual edges, including gate, reverse, PING turns and omitted transpositions.
 * Sweep just one common period, retaining at most one upcoming event per head. */
internal fun ownerOverflow(project: Project, limit: Int): OwnerOverflow? {
    val heads = voices(project).groupBy { it.head.id }.values.map(::occupancy)
    var owners = heads.sumOf { it.atZero }
    if (owners > limit) return OwnerOverflow(Rational.ZERO, owners, limit)

    if (heads.sumOf { it.peak() } <= limit) return null

    // LCM of reduced positive fractions = LCM(numerators) / GCD(denominators).
    val numerator = heads.fold(BigInteger.ONE) { lcm, h ->
        lcm / lcm.gcd(h.period.numerator) * h.period.numerator
    }
    val denominator = heads.map { it.period.denominator }.reduce(BigInteger::gcd)
    val end = Rational.of(numerator, denominator)
    val streams = heads.map { it.afterZero(end).iterator() }
    val next = streams.map { if (it.hasNext()) it.next() else null }.toMutableList()
    while (true) {
        val tick = next.filterNotNull().minOfOrNull { it.first } ?: return null
        for (index in streams.indices) {
            val change = next[index] ?: continue
            if (change.first != tick) continue
            owners += change.second
            val stream = streams[index]
            next[index] = if (stream.hasNext()) stream.next() else null
        }
        // All releases at this exact tick precede attacks, including across different heads.
        if (owners > limit) return OwnerOverflow(tick, owners, limit)
    }
}
