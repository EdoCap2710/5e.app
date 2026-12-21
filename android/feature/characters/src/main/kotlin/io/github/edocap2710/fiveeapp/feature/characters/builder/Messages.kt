package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.sheet.pounds
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.AbilityRequirement
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.readable
import io.github.edocap2710.fiveeapp.feature.characters.title

/** What the player still has to decide, in words. */
@Composable
internal fun pendingText(
    pending: PendingDecision,
    state: BuilderUiState,
): String? =
    when (pending) {
        PendingDecision.FirstClassLevel -> {
            stringResource(R.string.builder_pending_class)
        }

        is PendingDecision.Subclass -> {
            if (state.log.levels.size > 1) {
                stringResource(R.string.sheet_pending_subclass, className(pending.classId, state))
            } else {
                stringResource(R.string.builder_pending_subclass)
            }
        }

        PendingDecision.Species -> {
            stringResource(R.string.builder_pending_species)
        }

        PendingDecision.SpeciesSize -> {
            stringResource(R.string.builder_pending_size)
        }

        PendingDecision.Background -> {
            stringResource(R.string.builder_pending_background)
        }

        PendingDecision.AbilityScores -> {
            stringResource(R.string.builder_pending_scores)
        }

        PendingDecision.BackgroundAbilityIncreases -> {
            stringResource(R.string.builder_pending_background_increases)
        }

        is PendingDecision.AbilityScoreImprovement -> {
            stringResource(R.string.sheet_pending_improvement, className(pending.classId, state), pending.classLevel)
        }

        is PendingDecision.Choice -> {
            val spec = state.rules.choices.firstOrNull { it.id == pending.choiceId }
            spec?.let {
                stringResource(
                    R.string.builder_pending_choice,
                    it.title(),
                    it.sourceName.readable(),
                    pluralStringResource(R.plurals.builder_remaining, pending.remaining, pending.remaining),
                )
            }
        }
    }

/** The name of a class, as [level] of it are written: "Wizard". */
internal fun className(
    classId: String,
    state: BuilderUiState,
): String = state.rules.entries[EntryId(classId)]?.name ?: EntryId(classId).fallbackName()

/** The step where [pending] is decided: for a later level that level's own, or the list of levels above it. */
internal fun pendingStep(
    pending: PendingDecision,
    state: BuilderUiState,
): BuilderStep {
    val level = levelOf(pending, state.log, state.rules)
    return if (state.level == null && level > 1) BuilderStep.Levels else stepIn(pending, state.rules, level)
}

/** Where [pending] is decided. */
internal fun startOf(
    pending: PendingDecision,
    log: CharacterLog,
    rules: CharacterRules,
): BuilderStart {
    val level = levelOf(pending, log, rules)
    return BuilderStart(level, stepIn(pending, rules, level))
}

/** Where the decision that breaks a rule can be changed. */
internal fun startOf(
    problem: RulesProblem,
    log: CharacterLog,
    rules: CharacterRules,
): BuilderStart {
    val choice = problem.choiceId?.let { id -> rules.choices.firstOrNull { it.id == id } }
    val atLevel = { classLevel: ClassLevel, step: BuilderStep ->
        log.characterLevelOf(classLevel)?.takeIf { it > 1 }?.let { BuilderStart(it, step) }
    }
    val start =
        when (problem) {
            is RulesProblem.MulticlassPrerequisiteNotMet -> {
                atLevel(ClassLevel(problem.classId, 1), BuilderStep.LevelClass)
            }

            is RulesProblem.HitPointRollOutOfRange -> {
                atLevel(ClassLevel(problem.classId, problem.classLevel), BuilderStep.LevelClass)
            }

            is RulesProblem.InvalidAbilityScoreImprovement -> {
                atLevel(ClassLevel(problem.classId, problem.classLevel), BuilderStep.Improvement)
            }

            is RulesProblem.DuplicateFeat -> {
                rules.choices
                    .lastOrNull { problem.featId.value in log.selections[it.id].orEmpty() }
                    ?.let { BuilderStart(it.level, it.step) }
            }

            is RulesProblem.SizeNotAvailable -> {
                BuilderStart(1, BuilderStep.Species)
            }

            is RulesProblem.AbilityScoreOutOfRange,
            is RulesProblem.AbilityAboveCap,
            is RulesProblem.InvalidBackgroundIncreases,
            is RulesProblem.InvalidStandardArray,
            is RulesProblem.PointBuyOverBudget,
            -> {
                BuilderStart(1, BuilderStep.Abilities)
            }

            else -> {
                null
            }
        }
    // What has no step of its own is explained on the last one.
    return choice?.let { BuilderStart(it.level, it.step) } ?: start ?: BuilderStart(1, BuilderStep.Details)
}

/** The step of the character level [level] where [pending] is decided. */
internal fun stepIn(
    pending: PendingDecision,
    rules: CharacterRules,
    level: Int,
): BuilderStep =
    when (pending) {
        PendingDecision.FirstClassLevel -> {
            BuilderStep.Class
        }

        is PendingDecision.Subclass -> {
            if (level > 1) BuilderStep.Subclass else BuilderStep.Class
        }

        PendingDecision.Species, PendingDecision.SpeciesSize -> {
            BuilderStep.Species
        }

        PendingDecision.Background -> {
            BuilderStep.Background
        }

        PendingDecision.AbilityScores, PendingDecision.BackgroundAbilityIncreases -> {
            BuilderStep.Abilities
        }

        is PendingDecision.Choice -> {
            rules.choices
                .firstOrNull { it.id == pending.choiceId }
                ?.step
                ?: BuilderStep.Choices
        }

        is PendingDecision.AbilityScoreImprovement -> {
            BuilderStep.Improvement
        }
    }

/** A rules problem in words. */
@Composable
internal fun problemText(
    problem: RulesProblem,
    state: BuilderUiState,
): String =
    when (problem) {
        is RulesProblem.UnknownReference -> {
            stringResource(R.string.builder_problem_unknown, EntryId(problem.id).fallbackName())
        }

        is RulesProblem.InvalidStandardArray -> {
            stringResource(R.string.builder_problem_standard_array)
        }

        is RulesProblem.PointBuyOverBudget -> {
            stringResource(R.string.builder_problem_point_buy, problem.spent, problem.budget)
        }

        is RulesProblem.AbilityScoreOutOfRange -> {
            stringResource(
                R.string.builder_problem_score_range,
                stringResource(problem.ability.labelRes),
                problem.score,
            )
        }

        is RulesProblem.AbilityAboveCap -> {
            stringResource(R.string.builder_problem_above_cap, stringResource(problem.ability.labelRes), problem.cap)
        }

        is RulesProblem.SizeNotAvailable -> {
            stringResource(R.string.builder_problem_size)
        }

        is RulesProblem.InvalidBackgroundIncreases -> {
            stringResource(R.string.builder_problem_background_increases)
        }

        is RulesProblem.TooManyOptions -> {
            stringResource(R.string.builder_problem_too_many, problem.allowed)
        }

        is RulesProblem.OptionNotAllowed -> {
            stringResource(R.string.builder_problem_not_allowed, optionName(problem.option, state))
        }

        is RulesProblem.DuplicateOption -> {
            stringResource(R.string.builder_problem_duplicate, optionName(problem.option, state))
        }

        is RulesProblem.MulticlassPrerequisiteNotMet -> {
            stringResource(
                R.string.level_problem_multiclass,
                className(problem.classId, state),
                requirementText(className(problem.unmetClassId, state), problem.requirement),
            )
        }

        is RulesProblem.DuplicateFeat -> {
            stringResource(R.string.builder_problem_duplicate, optionName(problem.featId.value, state))
        }

        is RulesProblem.ExpertiseWithoutProficiency -> {
            stringResource(R.string.builder_problem_expertise, optionName(problem.option, state))
        }

        is RulesProblem.Equipment -> {
            equipmentProblem(problem, state)
        }

        else -> {
            stringResource(R.string.builder_problem_other)
        }
    }

/** What is wrong with what the character wears or carries. */
@Composable
internal fun equipmentProblem(
    problem: RulesProblem.Equipment,
    state: BuilderUiState,
): String =
    when (problem) {
        is RulesProblem.SeveralArmors -> {
            stringResource(R.string.inventory_problem_armors, problem.count)
        }

        is RulesProblem.SeveralShields -> {
            stringResource(R.string.inventory_problem_shields, problem.count)
        }

        RulesProblem.ShieldInOffHand -> {
            stringResource(R.string.inventory_problem_off_hand)
        }

        is RulesProblem.ArmorWithoutTraining -> {
            stringResource(R.string.inventory_problem_training, optionName(problem.itemId, state))
        }

        is RulesProblem.TooManyAttuned -> {
            stringResource(R.string.inventory_problem_attuned, problem.count, problem.limit)
        }

        is RulesProblem.AttunedTwice -> {
            stringResource(R.string.inventory_problem_twice, optionName(problem.itemId, state))
        }

        is RulesProblem.TooMuchWeight -> {
            stringResource(R.string.inventory_problem_weight, pounds(problem.weight), pounds(problem.capacity))
        }
    }

@Composable
private fun optionName(
    value: String,
    state: BuilderUiState,
): String {
    val entry = if (':' in value) state.rules.entries[EntryId(value)] else null
    return ChoiceOption(value, entry?.name ?: if (':' in value) EntryId(value).fallbackName() else null).label()
}

/** "Paladin: Strength 13 and Charisma 13", any one group of minimums being enough. */
@Composable
internal fun requirementText(
    className: String,
    requirement: AbilityRequirement,
): String {
    val and = stringResource(R.string.level_requirement_and)
    val or = stringResource(R.string.level_requirement_or)
    val groups =
        requirement.anyOf.map { minimums ->
            minimums
                .map { (ability, minimum) -> "${stringResource(ability.labelRes)} $minimum" }
                .joinToString(" $and ")
        }
    return stringResource(R.string.level_requirement, className, groups.joinToString(" $or "))
}
