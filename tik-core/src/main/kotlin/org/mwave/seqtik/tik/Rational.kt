package org.mwave.seqtik.tik

import java.math.BigDecimal
import java.math.BigInteger

/** Exact, reduced fractions. Bounds protect arithmetic complexity, not a commercial tempo range. */
class Rational private constructor(val numerator: BigInteger, val denominator: BigInteger) :
    Comparable<Rational> {
    companion object {
        val ZERO = of(0)
        val ONE = of(1)
        private const val MAX_BITS = 4096

        fun of(n: Long, d: Long = 1): Rational = of(BigInteger.valueOf(n), BigInteger.valueOf(d))

        fun of(n: BigInteger, d: BigInteger = BigInteger.ONE): Rational {
            require(d.signum() != 0) { "Zero denominator" }
            require(n.bitLength() <= MAX_BITS && d.bitLength() <= MAX_BITS) {
                "Numeric complexity exceeded"
            }
            val gcd = n.gcd(d)
            val sign = if (d.signum() < 0) BigInteger.valueOf(-1) else BigInteger.ONE
            return Rational(n.divide(gcd).multiply(sign), d.divide(gcd).multiply(sign))
        }

        fun decimal(text: String): Rational {
            require(text.length <= 32 && text.matches(Regex("[+-]?[0-9]+(\\.[0-9]{1,3})?"))) {
                "Tempo requires at most three decimal places"
            }
            val value = BigDecimal(text)
            return of(value.unscaledValue(), BigInteger.TEN.pow(value.scale()))
        }
    }

    operator fun plus(other: Rational) =
        of(
            numerator * other.denominator + other.numerator * denominator,
            denominator * other.denominator,
        )

    operator fun minus(other: Rational) =
        of(
            numerator * other.denominator - other.numerator * denominator,
            denominator * other.denominator,
        )

    operator fun times(other: Rational) =
        of(numerator * other.numerator, denominator * other.denominator)

    operator fun div(other: Rational) =
        of(numerator * other.denominator, denominator * other.numerator)

    fun floor(): BigInteger {
        val (q, r) = numerator.divideAndRemainder(denominator)
        return if (r.signum() < 0) q - BigInteger.ONE else q
    }

    fun ceil(): BigInteger = -of(-numerator, denominator).floor()

    fun floorLong(): Long = floor().longValueExact()

    override fun compareTo(other: Rational) =
        (numerator * other.denominator).compareTo(other.numerator * denominator)

    override fun equals(other: Any?) =
        other is Rational && numerator == other.numerator && denominator == other.denominator

    override fun hashCode() = 31 * numerator.hashCode() + denominator.hashCode()

    override fun toString() =
        if (denominator == BigInteger.ONE) "$numerator" else "$numerator/$denominator"
}

object MusicalTime {
    const val PPQN = 960L
    private val minuteNs = Rational.of(60_000_000_000L)

    fun ticksToNs(ticks: Rational, bpm: Rational, rate: Rational = Rational.ONE): Rational {
        require(bpm > Rational.ZERO && rate > Rational.ZERO)
        return ticks * minuteNs / (bpm * Rational.of(PPQN) * rate)
    }

    fun nsToTicks(ns: Rational, bpm: Rational): Rational = ns * bpm * Rational.of(PPQN) / minuteNs
}
