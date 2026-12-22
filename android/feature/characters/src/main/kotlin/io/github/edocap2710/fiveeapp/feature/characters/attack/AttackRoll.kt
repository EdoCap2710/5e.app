package io.github.edocap2710.fiveeapp.feature.characters.attack

import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.model.dice.DiceExpression
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.model.dice.DiceTerm
import io.github.edocap2710.fiveeapp.core.model.dice.RollResult
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import java.io.Serializable

/** One way to make an attack: in one hand, in two, thrown, or with magic ammunition of some [name]. */
internal data class AttackMode(
    val kind: Kind,
    val attackBonus: String,
    val damage: String?,
    val name: String? = null,
) {
    enum class Kind { Normal, TwoHands, Thrown, Ammunition }
}

internal val SheetAttack.modes: List<AttackMode>
    get() =
        listOfNotNull(
            AttackMode(AttackMode.Kind.Normal, attackBonus, damage),
            twoHandedDamage?.let { AttackMode(AttackMode.Kind.TwoHands, attackBonus, it) },
            thrownDamage?.let { AttackMode(AttackMode.Kind.Thrown, attackBonus, it) },
        ) + shots.map { AttackMode(AttackMode.Kind.Ammunition, it.attackBonus, it.damage, it.name) }

/** Dice as they fell: one type of damage, or the d20 with its bonus. */
internal data class RolledPart(
    /** The damage types; empty for an attack roll. */
    val type: String,
    val kept: List<Int>,
    val dropped: List<Int>,
    val bonus: Int,
) : Serializable {
    val total: Int get() = kept.sum() + bonus
}

internal data class Rolled(
    val parts: List<RolledPart>,
) : Serializable {
    val total: Int get() = parts.sumOf { it.total }
}

/** What the player chose for an attack and what was rolled. [Serializable], to be kept across a rotation. */
internal data class AttackRollState(
    /** The place in [modes]. */
    val mode: Int = 0,
    val advantage: Advantage = Advantage.None,
    val critical: Boolean = false,
    /** The places of the extra damage that applies among [SheetAttack.extras]. */
    val used: Set<Int> = emptySet(),
    /** The spell slot chosen for an extra, by its place; the lowest one if there is none. */
    val slots: Map<Int, Int> = emptyMap(),
    val toHit: Rolled? = null,
    val damage: Rolled? = null,
) : Serializable {
    /** Damage is never negative (both editions). */
    val damageTotal: Int? get() = damage?.total?.coerceAtLeast(0)
    val isNatural20: Boolean get() = toHit?.parts?.firstOrNull()?.kept == listOf(NATURAL_20)
    val isNatural1: Boolean get() = toHit?.parts?.firstOrNull()?.kept == listOf(1)
}

/** Rolls [attack] with what a state says; every change is a new state. */
internal class AttackRoller(
    private val attack: SheetAttack,
    private val dice: DiceRoller = DiceRoller(),
) {
    /** What every hit deals is on from the start. */
    fun initial(): AttackRollState =
        AttackRollState(
            used =
                attack.extras.indices
                    .filter { attack.extras[it].use == ExtraUse.EveryHit }
                    .toSet(),
        )

    fun mode(state: AttackRollState): AttackMode = attack.modes.getOrElse(state.mode) { attack.modes.first() }

    /** Turns the extra at [index] on or off; of alternatives at most one is on, and what every hit deals comes back. */
    fun toggle(
        state: AttackRollState,
        index: Int,
    ): AttackRollState {
        val group = attack.extras[index].group
        val others = attack.extras.indices.filter { it != index && group != null && attack.extras[it].group == group }
        val used =
            if (index in state.used) {
                state.used - index + others.filter { attack.extras[it].use == ExtraUse.EveryHit }
            } else {
                state.used - others.toSet() + index
            }
        return state.copy(used = used, damage = null)
    }

    fun slotOf(
        state: AttackRollState,
        index: Int,
    ): Int? =
        attack.extras[index].slotDamage.keys.let { levels ->
            state.slots[index]?.takeIf { it in levels } ?: levels.minOrNull()
        }

    /** The dice of the extra at [index], with the slot chosen for it. */
    fun damageOf(
        state: AttackRollState,
        index: Int,
    ): String = attack.extras[index].run { slotDamage[slotOf(state, index)] ?: damage }

    /** `+7`, with what the extras that are on add; null without an attack roll the app can read. */
    fun attackBonus(state: AttackRollState): Int? =
        mode(state)
            .attackBonus
            .takeIf { attack.save == null }
            ?.toExpression()
            ?.takeIf { expression -> expression.terms.all { it is DiceTerm.Constant } }
            ?.let { it.minimum + used(state).sumOf(SheetExtra::attackBonus) }

    /** The text of all the damage, `2d8+3` and its type first; null when the app cannot read it. */
    fun damage(state: AttackRollState): List<Pair<String, String>>? {
        val own = mode(state).damage?.let { it to attack.damageType.orEmpty() }
        val extras =
            state.used.sorted().filter { it in attack.extras.indices }.map { index ->
                // Extra damage without a type of its own has the one of the weapon.
                val type =
                    attack.extras[index]
                        .damageTypes
                        .joinToString("/")
                        .ifEmpty { attack.damageType.orEmpty() }
                damageOf(state, index) to type
            }
        return (listOfNotNull(own) + extras).takeIf { parts ->
            parts.isNotEmpty() && parts.all { (text, _) -> text.toExpression() != null }
        }
    }

    /** A new attack roll starts over: a natural 20 is a critical hit, and the last damage was another hit's. */
    fun rollToHit(state: AttackRollState): AttackRollState {
        val bonus = attackBonus(state) ?: return state
        val d20 = DiceExpression(listOf(DiceTerm.Dice(1, NATURAL_20))).withAdvantage(state.advantage)
        val rolled = Rolled(listOf(dice.roll(d20).part(type = "", bonus = bonus)))
        return state.copy(toHit = rolled, damage = null).let { it.copy(critical = it.isNatural20) }
    }

    fun rollDamage(state: AttackRollState): AttackRollState {
        val parts = damage(state) ?: return state
        val rolled =
            parts.map { (text, type) ->
                val expression = checkNotNull(text.toExpression())
                dice.roll(if (state.critical) expression.doubled() else expression).part(type)
            }
        return state.copy(damage = Rolled(rolled))
    }

    private fun used(state: AttackRollState) = attack.extras.filterIndexed { index, _ -> index in state.used }

    private fun RollResult.part(
        type: String,
        bonus: Int = 0,
    ) = RolledPart(
        type = type,
        kept = dice.filter { it.kept }.map { it.value },
        dropped = dice.filterNot { it.kept }.map { it.value },
        bonus = bonus + total - dice.filter { it.kept }.sumOf { it.value },
    )
}

/** A critical hit rolls the dice twice; the bonus counts once. */
private fun DiceExpression.doubled() =
    copy(terms = terms.map { if (it is DiceTerm.Dice) it.copy(count = it.count * 2) else it })

/** The sheet writes a real minus sign. */
private fun String.toExpression(): DiceExpression? = DiceExpression.parseOrNull(replace('−', '-'))

private const val NATURAL_20 = 20
