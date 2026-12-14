package io.github.edocap2710.fiveeapp.core.rules

/** Weights in pounds a creature can carry and drag, lift or push. */
data class CarryingLimits(
    val carry: Double,
    val dragLiftPush: Double,
)

/**
 * Carrying capacity. The 2014 rule (Strength x 15 lb, x 30 to drag, lift or push; halved for Tiny,
 * doubled for each size above Medium) and the 2024 size table (Tiny x 7.5, Small and Medium x 15,
 * Large x 30, Huge x 60, Gargantuan x 120, twice that to drag, lift or push) give the same numbers.
 */
object CarryingCapacity {
    /** Limits for a [strength] score at [size]; a trait like Powerful Build passes the next size up. */
    fun of(
        strength: Int,
        size: Size,
    ): CarryingLimits {
        val carry = strength * 15.0 * multiplier(size)
        return CarryingLimits(carry = carry, dragLiftPush = carry * 2)
    }

    /** The next size up, for traits that count a creature as one size larger when carrying. */
    fun largerSize(size: Size): Size = Size.entries.getOrElse(size.ordinal + 1) { Size.Gargantuan }

    private fun multiplier(size: Size): Double =
        when (size) {
            Size.Tiny -> 0.5
            Size.Small, Size.Medium -> 1.0
            Size.Large -> 2.0
            Size.Huge -> 4.0
            Size.Gargantuan -> 8.0
        }
}
