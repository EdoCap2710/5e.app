package io.github.edocap2710.fiveeapp.core.model.dice

import io.github.edocap2710.fiveeapp.core.model.body.Inline

/** How a dice span's roll is read (contract §4.5 `mode`). */
enum class DiceMode {
    /** A plain sum (the default; the key is omitted). */
    Sum,

    /** A d20 test: the natural roll matters and advantage applies. */
    D20,

    /** Success when the roll is at or below the target (`chance`). */
    Chance,

    /** Success when the roll is at or above the target (`recharge`). */
    Recharge,
    ;

    companion object {
        /** Maps a span's `mode`; absent or unknown values read as [Sum]. */
        fun fromId(id: String?): DiceMode =
            when (id) {
                "d20" -> D20
                "chance" -> Chance
                "recharge" -> Recharge
                else -> Sum
            }
    }
}

/**
 * A roll of a dice span (contract §4.2, §4.7) together with the choices the user can make before
 * rolling: which of the `;`-separated alternatives, which level of a scaling span, and advantage.
 *
 * @param variant index into [variants] (the span's expression, then its alternatives).
 * @param level one of [levels] to roll the scaled expression of (`base` plus one `step` per level
 *   above the first of [levels], the level `base` is written for), or `null` to roll the span's own expression.
 * @param advantage applies to d20 spans only (see [canAdvantage]).
 */
data class DiceRollRequest(
    val span: Inline.Dice,
    val variant: Int = 0,
    val level: Int? = null,
    val advantage: Advantage = Advantage.None,
) {
    /** The span's expression followed by its alternatives; entries that do not parse are left out. */
    val variants: List<DiceExpression> =
        (listOfNotNull(span.expression) + span.alternatives).mapNotNull { DiceExpression.parseOrNull(it) }

    val mode: DiceMode get() = DiceMode.fromId(span.mode)

    /** False when the span is shown but not rollable (no parsable expression). */
    val isRollable: Boolean get() = variants.isNotEmpty()

    private val scaleBase: DiceExpression? = span.scale?.let { DiceExpression.parseOrNull(it.base) }
    private val scaleStep: DiceExpression? = span.scale?.let { DiceExpression.parseOrNull(it.step) }

    /** Levels at which a scaling span can be rolled; empty when the span does not scale. */
    val levels: List<Int> =
        if (scaleBase != null && scaleStep != null) span.scale?.levels.orEmpty() else emptyList()

    /** The expression before advantage is applied. */
    private val baseExpression: DiceExpression?
        get() {
            val index = level?.let { levels.indexOf(it) } ?: -1
            if (index >= 0 && scaleBase != null && scaleStep != null) {
                return scaleBase.plus(scaleStep, times = index)
            }
            return variants.getOrNull(variant) ?: variants.firstOrNull()
        }

    /** True for a d20 roll that advantage or disadvantage can be applied to. */
    val canAdvantage: Boolean get() = mode == DiceMode.D20 && baseExpression?.supportsAdvantage == true

    /** The expression that [roll] rolls, with [advantage] applied; `null` when not [isRollable]. */
    val expression: DiceExpression?
        get() = baseExpression?.withAdvantage(if (canAdvantage) advantage else Advantage.None)

    /** Rolls the request, or returns `null` when it is not [isRollable]. */
    fun roll(roller: DiceRoller): DiceOutcome? {
        val expression = expression ?: return null
        val result = roller.roll(expression, multiplier = span.multiplier ?: 1)
        return DiceOutcome(
            request = this,
            result = result,
            natural = if (mode == DiceMode.D20) naturalRoll(result) else null,
            success = successOf(result),
        )
    }

    private fun naturalRoll(result: RollResult): Int? =
        result.terms
            .filterIsInstance<TermRoll.Dice>()
            .firstOrNull { it.term.faces == D20_FACES && it.term.keptCount == 1 && !it.term.negative }
            ?.dice
            ?.firstOrNull { it.kept }
            ?.value

    private fun successOf(result: RollResult): Boolean? {
        val target = span.target ?: return null
        return when (mode) {
            DiceMode.Chance -> result.sum <= target
            DiceMode.Recharge -> result.sum >= target
            DiceMode.Sum, DiceMode.D20 -> null
        }
    }
}

/** What a [DiceRollRequest] rolled. */
data class DiceOutcome(
    val request: DiceRollRequest,
    val result: RollResult,
    /** The d20 as rolled, before modifiers, for `d20` spans. */
    val natural: Int?,
    /** Whether a `chance` or `recharge` roll met its target; `null` for other modes. */
    val success: Boolean?,
) {
    val isNatural20: Boolean get() = natural == D20_FACES

    val isNatural1: Boolean get() = natural == 1
}
