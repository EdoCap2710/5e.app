package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.fallbackName
import io.github.edocap2710.fiveeapp.feature.characters.label
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.title

/** What the player still has to decide, in words; null for what the builder does not ask at level 1. */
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
            stringResource(R.string.builder_pending_subclass)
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
            null
        }

        is PendingDecision.Choice -> {
            val spec = state.rules.choices.firstOrNull { it.id == pending.choiceId }
            spec?.let {
                stringResource(
                    R.string.builder_pending_choice,
                    it.title(),
                    it.sourceName,
                    pluralStringResource(R.plurals.builder_remaining, pending.remaining, pending.remaining),
                )
            }
        }
    }

/** The step where [pending] is decided. */
internal fun pendingStep(
    pending: PendingDecision,
    state: BuilderUiState,
): BuilderStep =
    when (pending) {
        PendingDecision.FirstClassLevel, is PendingDecision.Subclass -> {
            BuilderStep.Class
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
            state.rules.choices
                .firstOrNull { it.id == pending.choiceId }
                ?.step
                ?: BuilderStep.Choices
        }

        is PendingDecision.AbilityScoreImprovement -> {
            BuilderStep.Details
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

        is RulesProblem.ExpertiseWithoutProficiency -> {
            stringResource(R.string.builder_problem_expertise, optionName(problem.option, state))
        }

        else -> {
            stringResource(R.string.builder_problem_other)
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
