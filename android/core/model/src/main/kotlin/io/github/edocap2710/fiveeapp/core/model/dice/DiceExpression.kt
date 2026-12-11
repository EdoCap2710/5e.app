package io.github.edocap2710.fiveeapp.core.model.dice

/** Which dice of a pool a [DiceTerm.Dice] keeps: the [count] highest or lowest ones. */
data class Keep(
    val highest: Boolean,
    val count: Int,
)

/** One signed term of a [DiceExpression]. */
sealed interface DiceTerm {
    /** True when the term is subtracted. */
    val negative: Boolean

    /** [count] dice of [faces] sides, optionally keeping only some of them (`4d6kh3`). */
    data class Dice(
        val count: Int,
        val faces: Int,
        val keep: Keep? = null,
        override val negative: Boolean = false,
    ) : DiceTerm {
        /** The number of dice that count towards the total. */
        val keptCount: Int get() = keep?.count ?: count

        /** True for a plain `1d20`, the roll that advantage and disadvantage apply to. */
        val isPlainD20: Boolean get() = count == 1 && faces == D20_FACES && keep == null && !negative
    }

    data class Constant(
        val value: Int,
        override val negative: Boolean = false,
    ) : DiceTerm
}

/** Advantage state of a d20 roll. */
enum class Advantage {
    None,
    Advantage,
    Disadvantage,
}

/**
 * A parsed dice expression: a sum of signed terms (contract §4.7), e.g. `2d6+3` or `1d20-1`.
 *
 * Besides the contract grammar (`sum := term (("+"|"-") term)*`, `term := COUNT "d" FACES | INT`) the
 * parser accepts keep and drop modifiers after a dice term: `kh`/`kl` (keep highest/lowest), `dh`/`dl`
 * (drop highest/lowest), each with an optional count that defaults to 1 (`4d6dl1`, `2d20kh`). Drops are
 * normalised to the equivalent keep, so [toString] writes `4d6kh3` for `4d6dl1`.
 */
data class DiceExpression(
    val terms: List<DiceTerm>,
) {
    /** True when [withAdvantage] has a d20 to apply to. */
    val supportsAdvantage: Boolean get() = terms.any { it is DiceTerm.Dice && it.isPlainD20 }

    /** Smallest possible sum, before any multiplier. */
    val minimum: Int get() = terms.sumOf { it.extreme(highest = false) }

    /** Largest possible sum, before any multiplier. */
    val maximum: Int get() = terms.sumOf { it.extreme(highest = true) }

    /**
     * This expression with its first plain `1d20` rolled as two dice keeping the higher
     * ([Advantage.Advantage]) or lower ([Advantage.Disadvantage]) one. Unchanged without such a term.
     */
    fun withAdvantage(advantage: Advantage): DiceExpression {
        if (advantage == Advantage.None) return this
        val index = terms.indexOfFirst { it is DiceTerm.Dice && it.isPlainD20 }
        if (index < 0) return this
        val keep = Keep(highest = advantage == Advantage.Advantage, count = 1)
        return copy(terms = terms.toMutableList().also { it[index] = DiceTerm.Dice(2, D20_FACES, keep) })
    }

    /**
     * This expression plus [times] copies of [other], merging plain dice of the same size
     * (`8d6` plus two `1d6` is `10d6`). Used to scale an upcast spell.
     */
    fun plus(
        other: DiceExpression,
        times: Int = 1,
    ): DiceExpression {
        val merged = terms.toMutableList()
        repeat(times) {
            for (term in other.terms) {
                val index =
                    if (term is DiceTerm.Dice &&
                        term.keep == null
                    ) {
                        merged.indexOfFirst { it.mergesWith(term) }
                    } else {
                        -1
                    }
                if (index >= 0) {
                    val existing = merged[index] as DiceTerm.Dice
                    merged[index] = existing.copy(count = existing.count + (term as DiceTerm.Dice).count)
                } else {
                    merged.add(term)
                }
            }
        }
        return DiceExpression(merged)
    }

    /** The normalised text: no spaces, an explicit dice count, `+`/`-` between terms. */
    override fun toString(): String =
        terms
            .mapIndexed { index, term -> sign(term, first = index == 0) + body(term) }
            .joinToString(separator = "")

    private fun DiceTerm.mergesWith(other: DiceTerm.Dice): Boolean =
        this is DiceTerm.Dice && faces == other.faces && keep == null && negative == other.negative

    private fun DiceTerm.extreme(highest: Boolean): Int =
        when (this) {
            is DiceTerm.Constant -> {
                if (negative) -value else value
            }

            is DiceTerm.Dice -> {
                // A subtracted die is smallest when it rolls its maximum.
                val total = keptCount * if (highest != negative) faces else 1
                if (negative) -total else total
            }
        }

    private fun sign(
        term: DiceTerm,
        first: Boolean,
    ): String =
        when {
            term.negative -> "-"
            first -> ""
            else -> "+"
        }

    private fun body(term: DiceTerm): String =
        when (term) {
            is DiceTerm.Constant -> {
                term.value.toString()
            }

            is DiceTerm.Dice -> {
                val keep = term.keep?.let { (if (it.highest) "kh" else "kl") + it.count }.orEmpty()
                "${term.count}d${term.faces}$keep"
            }
        }

    companion object {
        /** Parses [text], or returns `null` when it is not a valid, rollable expression. */
        fun parseOrNull(text: String): DiceExpression? = DiceParser(text).parse()
    }
}

internal const val D20_FACES = 20
