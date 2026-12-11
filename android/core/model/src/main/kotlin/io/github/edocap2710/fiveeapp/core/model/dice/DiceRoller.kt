package io.github.edocap2710.fiveeapp.core.model.dice

import kotlin.random.Random

/** Source of randomness of the roller; inject a scripted one in tests. */
fun interface DieRoller {
    /** One roll of a die with [faces] sides: a value in `1..faces`. */
    fun roll(faces: Int): Int
}

/** Rolls with a [Random]; pass a seeded one for reproducible results. */
class RandomDieRoller(
    private val random: Random = Random.Default,
) : DieRoller {
    override fun roll(faces: Int): Int = random.nextInt(1, faces + 1)
}

/** One die of a rolled pool; a die that was dropped by a keep modifier has [kept] = false. */
data class RolledDie(
    val value: Int,
    val kept: Boolean = true,
)

/** The outcome of one [DiceTerm]. */
sealed interface TermRoll {
    val term: DiceTerm

    /** Contribution to the sum, sign included. */
    val subtotal: Int

    data class Dice(
        override val term: DiceTerm.Dice,
        val dice: List<RolledDie>,
    ) : TermRoll {
        override val subtotal: Int
            get() = dice.filter { it.kept }.sumOf { it.value }.let { if (term.negative) -it else it }
    }

    data class Constant(
        override val term: DiceTerm.Constant,
    ) : TermRoll {
        override val subtotal: Int get() = if (term.negative) -term.value else term.value
    }
}

/** Every die and constant of one roll of [expression], and the totals. */
data class RollResult(
    val expression: DiceExpression,
    val terms: List<TermRoll>,
    /** Contract `mul`: the sum is multiplied by this (1 when absent). */
    val multiplier: Int = 1,
) {
    /** Sum of all terms, before the multiplier. */
    val sum: Int get() = terms.sumOf { it.subtotal }

    val total: Int get() = sum * multiplier

    /** Every die of the roll, in order, dropped ones included. */
    val dice: List<RolledDie> get() = terms.filterIsInstance<TermRoll.Dice>().flatMap { it.dice }
}

/** Rolls [DiceExpression]s with the given [DieRoller]. */
class DiceRoller(
    private val dieRoller: DieRoller = RandomDieRoller(),
) {
    /** Rolls every die of [expression] once; the sum is multiplied by [multiplier]. */
    fun roll(
        expression: DiceExpression,
        multiplier: Int = 1,
    ): RollResult =
        RollResult(
            expression = expression,
            terms =
                expression.terms.map { term ->
                    when (term) {
                        is DiceTerm.Constant -> TermRoll.Constant(term)
                        is DiceTerm.Dice -> rollDice(term)
                    }
                },
            multiplier = multiplier,
        )

    private fun rollDice(term: DiceTerm.Dice): TermRoll.Dice {
        val values = List(term.count) { dieRoller.roll(term.faces) }
        val keep = term.keep ?: return TermRoll.Dice(term, values.map { RolledDie(it) })
        // Rank by index so that equal dice are told apart deterministically.
        val order = values.indices.sortedBy { values[it] }
        val kept = (if (keep.highest) order.takeLast(keep.count) else order.take(keep.count)).toSet()
        return TermRoll.Dice(term, values.mapIndexed { index, value -> RolledDie(value, index in kept) })
    }
}
