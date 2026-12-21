package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.KnownSpell
import io.github.edocap2710.fiveeapp.core.data.rules.RulesEntry
import io.github.edocap2710.fiveeapp.core.data.rules.UnmetRequirement
import io.github.edocap2710.fiveeapp.core.data.sheet.FeatureListings
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.ClassRules
import io.github.edocap2710.fiveeapp.core.model.rules.decodeRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.CharacterSheet
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode
import io.github.edocap2710.fiveeapp.core.rules.WeaponProficiency

/** A class offered for a level, with what keeps the character from taking it. */
data class LevelClassItem(
    val item: PickItem,
    /** Levels the character already has in it. */
    val levels: Int = 0,
    val unmet: List<UnmetRequirement> = emptyList(),
)

/** The hit die of a class and the abilities it lives by, for the list of classes. */
data class ClassFacts(
    val hitDie: Int? = null,
    val abilities: List<Ability> = emptyList(),
) {
    companion object {
        /** The primary abilities of 2024, or those the 2014 class asks of who multiclasses into it. */
        fun of(entry: RulesEntry): ClassFacts {
            val rules = entry.rules?.let { decodeRules<ClassRules>(it) } ?: return ClassFacts()
            val primary =
                rules.primaryAbility.flatten().ifEmpty {
                    rules.multiclass
                        ?.requirements
                        .orEmpty()
                        .flatMap { it.keys }
                }
            return ClassFacts(rules.hitDie, primary.distinct().mapNotNull(Ability::fromId))
        }
    }
}

/** The use of an Ability Score Improvement: +2, +1 to two abilities, or a feat. */
enum class ImprovementMode(
    val picks: Int,
    val amount: Int,
) {
    PlusTwo(picks = 1, amount = 2),
    TwoPlusOnes(picks = 2, amount = 1),
    Feat(picks = 0, amount = 0),
}

/** An improvement as the player enters it: abilities may still be missing, which the log cannot hold. */
data class ImprovementDraft(
    val mode: ImprovementMode = ImprovementMode.PlusTwo,
    val abilities: List<Ability> = emptyList(),
    val featId: String? = null,
) {
    /** The improvement, or null while incomplete. */
    fun improvement(): Improvement? =
        when {
            mode == ImprovementMode.Feat -> featId?.let { Improvement.Feat(FeatureId(it)) }
            abilities.size == mode.picks -> Improvement.Increase(abilities.associateWith { mode.amount })
            else -> null
        }

    fun withMode(mode: ImprovementMode): ImprovementDraft = copy(mode = mode, abilities = abilities.take(mode.picks))

    fun withAbility(ability: Ability): ImprovementDraft =
        copy(
            abilities =
                when {
                    ability in abilities -> abilities - ability
                    mode.picks == 1 -> listOf(ability)
                    else -> (abilities + ability).takeLast(mode.picks)
                },
        )

    companion object {
        fun of(improvement: Improvement?): ImprovementDraft =
            when (improvement) {
                null -> {
                    ImprovementDraft()
                }

                is Improvement.Feat -> {
                    ImprovementDraft(ImprovementMode.Feat, featId = improvement.featId.value)
                }

                is Improvement.Increase -> {
                    ImprovementDraft(
                        if (improvement.increases.size == 2) ImprovementMode.TwoPlusOnes else ImprovementMode.PlusTwo,
                        improvement.increases.keys.toList(),
                    )
                }
            }
    }
}

// Edits of the levels of a log. A level is named by its character level, 1 being the first.

/** The character's level: how many class levels it has. */
internal val CharacterLog.characterLevel: Int get() = levels.size

/** The character level at which [classLevel] was taken, if it was. */
internal fun CharacterLog.characterLevelOf(classLevel: ClassLevel): Int? =
    levels.indexOf(classLevel).takeIf { it >= 0 }?.plus(1)

internal fun CharacterLog.subclassOf(classId: String): String? =
    decisions.filterIsInstance<Decision.ChooseSubclass>().lastOrNull { it.classId == classId }?.subclassId

internal fun CharacterLog.improvementAt(slot: ClassLevel): Improvement? =
    decisions
        .filterIsInstance<Decision.ImproveAbilities>()
        .lastOrNull { it.classId == slot.classId && it.classLevel == slot.level }
        ?.improvement

internal fun CharacterLog.withImprovement(
    slot: ClassLevel,
    improvement: Improvement?,
): CharacterLog {
    val others =
        decisions.filterNot {
            it is Decision.ImproveAbilities && it.classId == slot.classId && it.classLevel == slot.level
        }
    val decision = improvement?.let { Decision.ImproveAbilities(slot.classId, slot.level, it) }
    return copy(decisions = others + listOfNotNull(decision))
}

/** The decision that took the character level [level]. */
internal fun CharacterLog.gainAt(level: Int): Decision.GainClassLevel? =
    decisions.filterIsInstance<Decision.GainClassLevel>().getOrNull(level - 1)

/** The log with [change] applied to the character level [level], the others keeping their order. */
internal fun CharacterLog.withLevel(
    level: Int,
    change: (Decision.GainClassLevel) -> Decision.GainClassLevel,
): CharacterLog {
    var taken = 0
    return copy(decisions = decisions.map { if (it is Decision.GainClassLevel && ++taken == level) change(it) else it })
}

/** The log with one more level in [classId], at the average hit points. */
internal fun CharacterLog.withNextLevel(classId: String): CharacterLog = this + Decision.GainClassLevel(classId)

/** The character level that asks for [pending]; 1 for what is decided at the start. */
internal fun levelOf(
    pending: PendingDecision,
    log: CharacterLog,
    rules: CharacterRules,
): Int =
    when (pending) {
        is PendingDecision.Choice -> {
            rules.choices.firstOrNull { it.id == pending.choiceId }?.level
        }

        is PendingDecision.Subclass -> {
            rules.catalog.classes[pending.classId]?.let {
                log.characterLevelOf(ClassLevel(pending.classId, it.subclassLevel))
            }
        }

        is PendingDecision.AbilityScoreImprovement -> {
            log.characterLevelOf(ClassLevel(pending.classId, pending.classLevel))
        }

        else -> {
            1
        }
    } ?: 1

/** True for the choice of what takes the place of a replaced spell or option. */
internal val ChoiceSpec.isReplacement: Boolean get() = "#swap:" in id.value && id.value.endsWith(":in")

/** The choice of what is given up for this replacement. */
internal val ChoiceSpec.replacedChoice: ChoiceId get() = ChoiceId(id.value.removeSuffix(":in") + ":out")

/** A number before and after a level. */
data class Change(
    val before: Int,
    val after: Int,
)

/** What a level changed, for the last step of the level-up. Only what differs is listed. */
data class LevelRecap(
    val taken: ClassLevel,
    val hitPoints: Change? = null,
    val proficiencyBonus: Change? = null,
    val armorClass: Change? = null,
    val speed: Change? = null,
    val specialSpeeds: Map<SpeedMode, Change> = emptyMap(),
    val abilities: Map<Ability, Change> = emptyMap(),
    /** By spell level. */
    val spellSlots: Map<Int, Change> = emptyMap(),
    val pactSlots: Change? = null,
    val pactSlotLevel: Change? = null,
    val features: List<FeatureId> = emptyList(),
    val spells: List<KnownSpell> = emptyList(),
    /** Spells given up for others. */
    val spellsLost: List<EntryId> = emptyList(),
    val featuresLost: List<FeatureId> = emptyList(),
    val armor: Set<ArmorTraining> = emptySet(),
    val weapons: Set<WeaponProficiency> = emptySet(),
    val savingThrows: Set<Ability> = emptySet(),
    val skills: Set<Skill> = emptySet(),
    val expertise: Set<Skill> = emptySet(),
    val tools: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
)

/** The character at one level, for comparing two. */
internal class LevelSnapshot(
    val log: CharacterLog,
    val rules: CharacterRules,
    val evaluation: Evaluation,
) {
    val sheet: CharacterSheet get() = evaluation.sheet
}

/** What changed from [before] to [after], which is one level later. */
internal fun recapOf(
    before: LevelSnapshot,
    after: LevelSnapshot,
): LevelRecap? {
    val taken = after.log.levels.lastOrNull() ?: return null
    val old = before.sheet
    val new = after.sheet
    val knownBefore = before.rules.knownSpells(before.log)
    val knownAfter = after.rules.knownSpells(after.log)
    val idsBefore = knownBefore.map { it.id }.toSet()
    val idsAfter = knownAfter.map { it.id }.toSet()
    // A spell prepared from the spellbook is new in the book first, or was there already.
    val newSpells = knownAfter.filter { it.id !in idsBefore }.distinctBy { it.id }
    val skills = { sheet: CharacterSheet, level: ProficiencyLevel ->
        sheet.skills.filterValues { it.proficiency >= level }.keys
    }
    val saves = { sheet: CharacterSheet ->
        sheet.savingThrows.filterValues { it.proficiency == ProficiencyLevel.Proficient }.keys
    }
    return LevelRecap(
        taken = taken,
        hitPoints = change(old.maxHitPoints.value, new.maxHitPoints.value),
        proficiencyBonus = change(old.proficiencyBonus.value, new.proficiencyBonus.value),
        armorClass = change(old.armorClass.value, new.armorClass.value),
        speed = change(old.speed.value, new.speed.value),
        specialSpeeds =
            SpeedMode.entries
                .mapNotNull { mode ->
                    val feet = { sheet: CharacterSheet -> sheet.specialSpeeds[mode]?.value ?: 0 }
                    change(feet(old), feet(new))?.let { mode to it }
                }.toMap(),
        abilities =
            Ability.entries
                .mapNotNull { ability ->
                    change(
                        old.abilities
                            .getValue(ability)
                            .score.value,
                        new.abilities
                            .getValue(ability)
                            .score.value,
                    )?.let { ability to it }
                }.toMap(),
        spellSlots =
            new.spellSlots.indices
                .mapNotNull { index ->
                    val slots = change(old.spellSlots.getOrNull(index)?.value ?: 0, new.spellSlots[index].value)
                    slots?.let { index + 1 to it }
                }.toMap(),
        pactSlots = change(old.pactMagic?.slots?.value ?: 0, new.pactMagic?.slots?.value ?: 0),
        pactSlotLevel = change(old.pactMagic?.slotLevel ?: 0, new.pactMagic?.slotLevel ?: 0),
        features = gainedFeatures(new.features - old.features.toSet()),
        spells = newSpells,
        spellsLost = (idsBefore - idsAfter).toList(),
        featuresLost = old.features - new.features.toSet(),
        armor = new.proficiencies.armor - old.proficiencies.armor,
        weapons = new.proficiencies.weapons - old.proficiencies.weapons,
        savingThrows = saves(new) - saves(old),
        skills = skills(new, ProficiencyLevel.Proficient) - skills(old, ProficiencyLevel.Proficient),
        expertise = skills(new, ProficiencyLevel.Expertise) - skills(old, ProficiencyLevel.Expertise),
        tools = new.proficiencies.tools - old.proficiencies.tools,
        languages = new.proficiencies.languages - old.proficiencies.languages,
    )
}

/** "Barbarian Subclass" only stands for the features of the subclass: they take its place once they are there. */
private fun gainedFeatures(features: List<FeatureId>): List<FeatureId> =
    if (features.any { it.value.startsWith(SUBCLASS_FEATURE) }) {
        features.filterNot { it.value.startsWith(CLASS_FEATURE) && FeatureListings.standsForSubclass(it) }
    } else {
        features
    }

private const val CLASS_FEATURE = "classfeature:"
private const val SUBCLASS_FEATURE = "subclassfeature:"

private fun change(
    before: Int,
    after: Int,
): Change? = if (before == after) null else Change(before, after)

/** The hit points [gain] adds with the Constitution modifier [constitution], at least 1. */
internal fun hitPointsOf(
    gain: HitPointGain,
    average: Int,
    constitution: Int,
): Int =
    maxOf(
        1,
        constitution +
            when (gain) {
                HitPointGain.Average -> average
                is HitPointGain.Rolled -> gain.value
            },
    )
