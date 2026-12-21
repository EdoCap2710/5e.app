package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.rules.picks
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.PointBuy
import io.github.edocap2710.fiveeapp.core.rules.StandardArray
import io.github.edocap2710.fiveeapp.core.rules.manualScoreRange
import kotlinx.serialization.Serializable

/**
 * The steps of the builder, in order (decision-character-builder §Builder flow), then those only a level
 * above the first has: a level goes through [LevelClass], what it brings, and [Recap].
 */
enum class BuilderStep {
    /** The rules of a new character: its options and books follow them. */
    Edition,
    Class,
    Species,
    Background,
    Abilities,
    Choices,
    Equipment,
    Spells,

    /** The levels after the first, for a character that has some. */
    Levels,

    /** Personality, looks, story and portrait: nothing in it is ever required. */
    Roleplay,
    Details,

    /** The class and the hit points of a level. */
    LevelClass,
    Subclass,

    /** An Ability Score Improvement or a feat. */
    Improvement,

    /** What the level changed. */
    Recap,
}

/** Where the builder of a saved character opens: at a decision of the character level [level]. */
@Serializable
data class BuilderStart(
    val level: Int,
    val step: BuilderStep,
    /** The choice whose list opens at once, by its id. */
    val choice: String? = null,
)

/** The step that shows a choice: by [ChoiceSpec.topic], and at a later level by what brings it. */
internal val ChoiceSpec.step: BuilderStep
    get() =
        when {
            improvement != null -> BuilderStep.Improvement

            // The origin is customized where the species is picked.
            topic == ChoiceTopic.CustomOrigin || "#origin:" in id.value -> BuilderStep.Species

            else -> topicStep
        }

/** The path of the choice in its source, without the number of a feat taken again (`feat:…#2:spells:alt`). */
private val ChoiceSpec.path: String get() = id.value.substringAfter('#').replace(TAKEN_AGAIN, "")

private val TAKEN_AGAIN = Regex("""^\d+:""")

/** The choice of spells copied into a spellbook, which comes on top of those a level gives. */
internal val ChoiceSpec.isCopiedSpells: Boolean
    get() = topic == ChoiceTopic.Spellbook && optional

/** Whether the choice comes after the ones that must be made: what may be replaced, then what may be left out. */
internal val ChoiceSpec.rank: Int
    get() =
        when {
            topic == ChoiceTopic.OptionalClassFeatures || isCopiedSpells -> 2
            topic == ChoiceTopic.Replaced || isReplacement -> 1
            else -> 0
        }

private val ChoiceSpec.topicStep: BuilderStep
    get() =
        when (topic) {
            ChoiceTopic.AbilityIncrease -> {
                if (level > 1) BuilderStep.Choices else BuilderStep.Abilities
            }

            ChoiceTopic.EquipmentOption, ChoiceTopic.EquipmentItem, ChoiceTopic.EquipmentMode, ChoiceTopic.Gold -> {
                BuilderStep.Equipment
            }

            ChoiceTopic.SpellAbility,
            ChoiceTopic.Spells,
            ChoiceTopic.Cantrips,
            ChoiceTopic.ClassSpells,
            ChoiceTopic.Spellbook,
            -> {
                BuilderStep.Spells
            }

            ChoiceTopic.Alternative -> {
                if (path.startsWith("spells")) BuilderStep.Spells else BuilderStep.Choices
            }

            ChoiceTopic.Replaced -> {
                if (id.value.substringAfter("#swap:").substringBefore(':') in SPELL_SWAPS) {
                    BuilderStep.Spells
                } else {
                    BuilderStep.Choices
                }
            }

            else -> {
                BuilderStep.Choices
            }
        }

/** What the choice ids of a level's replacements call spells; the others are named after their option slot. */
private val SPELL_SWAPS = setOf("spells", "cantrips", "arcanum", "discoveries")

/** A class, species, background or subclass the player can pick. */
data class PickItem(
    val id: EntryId,
    val name: String,
    /** Source books of the merged row, preferred first. */
    val sources: List<String>,
)

/** How the 2024 background's three abilities are increased. */
enum class IncreaseMode { PlusTwoPlusOne, ThreeTimesPlusOne }

/** One rolled score; [dice] is empty when only the score is known (a saved character does not keep them). */
data class RolledScore(
    val total: Int,
    val dice: List<Int> = emptyList(),
)

/** The base scores as the player enters them, per method, so switching methods keeps each one's values. */
data class AbilityDraft(
    val method: AbilityScoreMethod = AbilityScoreMethod.StandardArray,
    val standard: Map<Ability, Int> = Ability.entries.zip(StandardArray.scores).toMap(),
    val pointBuy: Map<Ability, Int> = Ability.entries.associateWith { PointBuy.scoreRange.first },
    /** The six 4d6 rolls, empty until rolled. */
    val rolls: List<RolledScore> = emptyList(),
    /** Ability → index in [rolls]. */
    val rolled: Map<Ability, Int> = emptyMap(),
    val manual: Map<Ability, Int> = Ability.entries.associateWith { DEFAULT_MANUAL },
) {
    /** The base scores of the selected method, or null while the rolls are not all assigned. */
    fun scores(): AbilityScores? =
        when (method) {
            AbilityScoreMethod.StandardArray -> {
                scoresOf(standard)
            }

            AbilityScoreMethod.PointBuy -> {
                scoresOf(pointBuy)
            }

            AbilityScoreMethod.Manual -> {
                scoresOf(manual)
            }

            AbilityScoreMethod.Rolled -> {
                if (rolled.size ==
                    Ability.entries.size
                ) {
                    scoresOf(rolled.mapValues { rolls[it.value].total })
                } else {
                    null
                }
            }
        }

    /** Points left of the point-buy budget. */
    val pointsLeft: Int get() = PointBuy.BUDGET - (PointBuy.totalCost(scoresOf(pointBuy)) ?: PointBuy.BUDGET)

    /** Gives [ability] the standard array [value], swapping with the ability that had it. */
    fun withStandard(
        ability: Ability,
        value: Int,
    ): AbilityDraft {
        val holder = standard.entries.firstOrNull { it.value == value }?.key ?: return this
        return copy(standard = standard + (holder to standard.getValue(ability)) + (ability to value))
    }

    /** Raises or lowers a point-buy score, within 8–15 and the budget. */
    fun withPointBuy(
        ability: Ability,
        delta: Int,
    ): AbilityDraft {
        val next = pointBuy.getValue(ability) + delta
        if (next !in PointBuy.scoreRange) return this
        val changed = pointBuy + (ability to next)
        val cost = PointBuy.totalCost(scoresOf(changed)) ?: return this
        return if (cost > PointBuy.BUDGET) this else copy(pointBuy = changed)
    }

    /** New rolls, assigned in order (Str gets the first); the player can swap them. */
    fun withRolls(rolls: List<RolledScore>): AbilityDraft =
        copy(rolls = rolls, rolled = Ability.entries.mapIndexed { index, ability -> ability to index }.toMap())

    /** Gives [ability] the roll at [index], swapping with the ability that had it. */
    fun withRoll(
        ability: Ability,
        index: Int,
    ): AbilityDraft {
        val holder = rolled.entries.firstOrNull { it.value == index }?.key
        val previous = rolled[ability]
        var next = rolled + (ability to index)
        if (holder != null &&
            holder != ability
        ) {
            next = if (previous == null) next - holder else next + (holder to previous)
        }
        return copy(rolled = next)
    }

    fun withManual(
        ability: Ability,
        delta: Int,
    ): AbilityDraft {
        val next = manual.getValue(ability) + delta
        return if (next in manualScoreRange) copy(manual = manual + (ability to next)) else this
    }

    companion object {
        private const val DEFAULT_MANUAL = 10

        /** The draft that shows stored scores under their method (rolls keep only their totals). */
        fun of(decision: Decision.SetAbilityScores): AbilityDraft {
            val scores = Ability.entries.associateWith { decision.scores[it] }
            return when (decision.method) {
                AbilityScoreMethod.StandardArray -> {
                    AbilityDraft(method = decision.method, standard = scores)
                }

                AbilityScoreMethod.PointBuy -> {
                    AbilityDraft(method = decision.method, pointBuy = scores)
                }

                AbilityScoreMethod.Manual -> {
                    AbilityDraft(method = decision.method, manual = scores)
                }

                AbilityScoreMethod.Rolled -> {
                    val rolls = decision.scores.toList().map { RolledScore(it) }
                    AbilityDraft(method = decision.method).withRolls(rolls)
                }
            }
        }

        private fun scoresOf(values: Map<Ability, Int>): AbilityScores =
            AbilityScores.of(
                *Ability.entries
                    .map {
                        values.getValue(it)
                    }.toIntArray(),
            )
    }
}

/**
 * The 2024 background increase as picked: [plusTwo] and [plusOne], or [threeOnes]. A 2024 background offers
 * three abilities, so +1 to three of them is +1 to all; one of an older book offers all six.
 */
data class IncreaseDraft(
    val mode: IncreaseMode = IncreaseMode.PlusTwoPlusOne,
    val plusTwo: Ability? = null,
    val plusOne: Ability? = null,
    val threeOnes: Set<Ability> = emptySet(),
) {
    /** The increases among [options], or null while incomplete. */
    fun increases(options: Set<Ability>): Map<Ability, Int>? =
        when (mode) {
            IncreaseMode.ThreeTimesPlusOne -> {
                val picked = if (options.size == THREE) options else threeOnes.filter { it in options }.toSet()
                picked.takeIf { it.size == THREE }?.associateWith { 1 }
            }

            IncreaseMode.PlusTwoPlusOne -> {
                val two = plusTwo?.takeIf { it in options }
                val one = plusOne?.takeIf { it in options && it != two }
                if (two == null || one == null) null else mapOf(two to 2, one to 1)
            }
        }

    /** [ability] added to or removed from the three +1; a fourth is ignored. */
    fun withOne(ability: Ability): IncreaseDraft =
        when {
            ability in threeOnes -> copy(threeOnes = threeOnes - ability)
            threeOnes.size < THREE -> copy(threeOnes = threeOnes + ability)
            else -> this
        }

    companion object {
        const val THREE = 3

        fun of(increases: Map<Ability, Int>): IncreaseDraft =
            if (increases.values.all { it == 1 }) {
                IncreaseDraft(IncreaseMode.ThreeTimesPlusOne, threeOnes = increases.keys)
            } else {
                IncreaseDraft(
                    plusTwo = increases.entries.firstOrNull { it.value == 2 }?.key,
                    plusOne = increases.entries.firstOrNull { it.value == 1 }?.key,
                )
            }
    }
}

/*
 * Edits of the draft log. Every decision but class levels replaces the earlier one on the same subject, so
 * the edits keep at most one of each: the log stays the plain list of the player's current picks.
 */

internal inline fun <reified T : Decision> CharacterLog.replacing(decision: T?): CharacterLog {
    val others = decisions.filterNot { it is T }
    return copy(decisions = if (decision == null) others else others + decision)
}

/**
 * The first class [classId] in place of the one there was. Later levels in the old class become levels in
 * the new one, at the average of its hit die; what the old class alone offered goes when the log is resolved.
 */
internal fun CharacterLog.withClass(classId: String): CharacterLog {
    val old = levels.firstOrNull()?.classId ?: return this + Decision.GainClassLevel(classId)
    return copy(
        decisions =
            decisions
                .filterNot { it is Decision.ChooseSubclass && it.classId == old }
                .map {
                    if (it is Decision.GainClassLevel &&
                        it.classId == old
                    ) {
                        Decision.GainClassLevel(classId)
                    } else {
                        it
                    }
                },
    )
}

internal fun CharacterLog.withSubclass(
    classId: String,
    subclassId: String,
): CharacterLog {
    val others = decisions.filterNot { it is Decision.ChooseSubclass && it.classId == classId }
    return copy(decisions = others + Decision.ChooseSubclass(classId, subclassId))
}

/** The options picked for [spec], stored with its feat when that was taken at an improvement. */
internal fun CharacterLog.withChoice(
    spec: ChoiceSpec,
    options: List<String>,
): CharacterLog {
    val slot = spec.improvement ?: return withChoice(spec.id, options)
    val feat = improvementAt(slot) as? Improvement.Feat ?: return this
    val others = feat.choices - spec.id
    return withImprovement(slot, feat.copy(choices = if (options.isEmpty()) others else others + (spec.id to options)))
}

/** The options picked for [id]; an empty list removes the choice. */
internal fun CharacterLog.withChoice(
    id: ChoiceId,
    options: List<String>,
): CharacterLog {
    val others = decisions.filterNot { it is Decision.MakeChoice && it.choiceId == id }
    return copy(decisions = if (options.isEmpty()) others else others + Decision.MakeChoice(id, options))
}

/** The picks of every choice in the log. */
internal val CharacterLog.selections: Map<ChoiceId, List<String>> get() = picks

/**
 * The selection after tapping [value]: a single pick is replaced, a multiple pick toggles [value] unless
 * [count] options are already picked.
 */
internal fun toggled(
    current: List<String>,
    value: String,
    count: Int,
): List<String> =
    when {
        value in current -> current - value
        count == 1 -> listOf(value)
        current.size >= count -> current
        else -> current + value
    }

/** Every entry id a log refers to, to store their names with it. */
internal fun CharacterLog.entryIds(): Set<EntryId> =
    decisions
        .flatMap { decision ->
            when (decision) {
                is Decision.ChooseSpecies -> listOf(decision.speciesId)
                is Decision.ChooseBackground -> listOf(decision.backgroundId)
                is Decision.GainClassLevel -> listOf(decision.classId)
                is Decision.ChooseSubclass -> listOf(decision.classId, decision.subclassId)
                is Decision.MakeChoice -> decision.options
                is Decision.Equip -> listOfNotNull(decision.armorId, decision.shieldId) + decision.weaponIds
                is Decision.SetInventory -> decision.inventory.lines.mapNotNull { it.itemId }
                is Decision.ImproveAbilities -> decision.improvement.entryIds()
                else -> emptyList()
            }
        }.filter { ':' in it }
        .map(::EntryId)
        .toSet()

private fun Improvement.entryIds(): List<String> =
    when (this) {
        is Improvement.Feat -> listOf(featId.value) + choices.values.flatten()
        is Improvement.Increase -> emptyList()
    }
