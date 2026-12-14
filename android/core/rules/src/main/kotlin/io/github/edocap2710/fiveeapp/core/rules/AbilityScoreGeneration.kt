package io.github.edocap2710.fiveeapp.core.rules

import kotlin.random.Random

/** Rolls one die; injected so that rolls are reproducible in tests. */
fun interface DiceRoller {
    /** A result in 1..[sides]. */
    fun roll(sides: Int): Int

    companion object {
        /** A roller backed by [random]. */
        fun from(random: Random = Random.Default): DiceRoller = DiceRoller { sides -> random.nextInt(1, sides + 1) }
    }
}

/** How the base ability scores were generated; each method has its own legality rules. */
enum class AbilityScoreMethod { StandardArray, PointBuy, Rolled, Manual }

/** The standard array: 15, 14, 13, 12, 10, 8, assigned in any order (both editions). */
object StandardArray {
    val scores: List<Int> = listOf(15, 14, 13, 12, 10, 8)

    /** True if [scores] are the standard array in some order. */
    fun matches(scores: AbilityScores): Boolean = scores.toList().sorted() == this.scores.sorted()
}

/** Point buy: 27 points, scores 8–15 before increases, with the costs of both Player's Handbooks. */
object PointBuy {
    const val BUDGET = 27
    val scoreRange: IntRange = 8..15
    private val costs = mapOf(8 to 0, 9 to 1, 10 to 2, 11 to 3, 12 to 4, 13 to 5, 14 to 7, 15 to 9)

    /** The cost of one [score], or null if it cannot be bought. */
    fun cost(score: Int): Int? = costs[score]

    /** The total cost of [scores], or null if any score cannot be bought. */
    fun totalCost(scores: AbilityScores): Int? =
        scores.toList().fold(0 as Int?) { total, score -> cost(score)?.let { total?.plus(it) } }
}

/** One 4d6-drop-lowest roll. */
data class AbilityRoll(
    val dice: List<Int>,
) {
    /** The lowest die, which is dropped. */
    val dropped: Int get() = dice.min()

    /** The score: the three highest dice. */
    val total: Int get() = dice.sum() - dropped
}

/** Roll 4d6 and drop the lowest die, six times. */
object FourD6DropLowest {
    /** Every score this method can produce. */
    val scoreRange: IntRange = 3..18

    /** One score. */
    fun roll(roller: DiceRoller): AbilityRoll = AbilityRoll(List(4) { roller.roll(6) })

    /** Six scores, to be assigned to the abilities by the player. */
    fun rollSet(roller: DiceRoller): List<AbilityRoll> = List(Ability.entries.size) { roll(roller) }
}

/** The range of scores a manually entered score may take. */
val manualScoreRange: IntRange = 1..30
