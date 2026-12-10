package org.mwave.seqtik.multihead

import org.mwave.seqtik.tik.*

/** Stopped-state project compilation. The original phrase is never mutated. */
data class HeadSettings(
    val id: String,
    val route: String,
    val channel: Int = 1,
    val enabled: Boolean = true,
    val mute: Boolean = false,
    val solo: Boolean = false,
    val rate: Rational = Rational.ONE,
    val direction: Direction = Direction.FWD,
    val phase: Rational = Rational.ZERO,
    val transpose: Int = 0,
    val gatePercent: Int = 100,
    val levelPercent: Int = 100,
)

object Multihead {
    val alphaRates = listOf(
        Rational.of(1, 4), Rational.of(1, 2), Rational.of(2, 3),
        Rational.ONE, Rational.of(3, 2), Rational.of(2), Rational.of(4),
    )

    /** Alpha supports up to four slots. Capacity is deliberately not hardwired into TIK. */
    fun compile(source: Phrase, settings: List<HeadSettings>): Project {
        require(source.id.isNotBlank() && source.id.length <= 128)
        require(source.lengthTicks in 1..30720 && source.notes.size <= 4096)
        require(source.notes.map { it.id }.distinct().size == source.notes.size)
        require(source.notes.all {
            it.id.isNotBlank() && it.id.length <= 128 &&
                it.startTick >= 0 && it.endTick > it.startTick &&
                it.endTick <= source.lengthTicks && it.pitch in 0..127 && it.velocity in 1..127
        })
        require(settings.size in 1..4 && settings.map { it.id }.distinct().size == settings.size)
        settings.forEach { h ->
            require(h.id.isNotBlank() && h.id.length <= 128)
            require(h.route.isNotBlank() && h.route.length <= 128 && h.channel in 1..16)
            require(h.rate in alphaRates && h.transpose in -127..127)
            require(h.phase.numerator.bitLength() <= 128 && h.phase.denominator.bitLength() <= 128)
            require(h.gatePercent in 1..100 && h.levelPercent in 1..100)
        }
        val hasSolo = settings.any { it.enabled && !it.mute && it.solo }
        val active = settings.filter { it.enabled && !it.mute && (!hasSolo || it.solo) }
        val phrases = active.mapIndexed { index, h ->
            val transformed = source.notes.map { n ->
                val duration = ((n.endTick - n.startTick) * h.gatePercent / 100).coerceAtLeast(1)
                val velocity = ((n.velocity * h.levelPercent + 50) / 100).coerceIn(1, 127)
                n.copy(endTick = n.startTick + duration, velocity = velocity)
            }
            Phrase("multihead-$index", source.lengthTicks, transformed)
        }
        val heads = active.mapIndexed { index, h ->
            Head(h.id, phrases[index].id, h.route, h.channel, h.rate, h.direction, h.phase, h.transpose)
        }
        return Project(phrases, heads)
    }
}
