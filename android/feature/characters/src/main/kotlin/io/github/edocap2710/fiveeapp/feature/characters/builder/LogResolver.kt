package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.inventory

/** A log without decisions it no longer offers, with its rules and evaluation. */
internal data class ResolvedLog(
    val log: CharacterLog,
    val rules: CharacterRules,
    val evaluation: Evaluation,
)

/**
 * Settles the draft log after an edit: decisions that nothing offers any more (the skills of another class,
 * the subclass of a class that lost its level) are dropped, which can in turn change what is offered.
 */
internal class LogResolver(
    private val loader: CharacterRulesLoader,
) {
    /**
     * Resolves [log]; with [wearStartingEquipment] what the character wears follows its starting equipment, as
     * long as the player has not changed the inventory: then it is theirs, and no decision touches it.
     */
    suspend fun resolve(
        log: CharacterLog,
        visibility: ContentVisibility,
        wearStartingEquipment: Boolean,
    ): ResolvedLog {
        var current = log
        var rounds = 0
        while (true) {
            val rules = loader.load(current, visibility)
            val kept = current.copy(decisions = current.decisions.mapNotNull { offered(it, current, rules) })
            val evaluation = rules.evaluate(kept)
            val next =
                if (wearStartingEquipment && kept.inventory == null) {
                    kept.replacing(rules.suggestedEquipment(evaluation).takeUnless { it == Decision.Equip() })
                } else {
                    kept
                }
            if (next == current || ++rounds >= MAX_ROUNDS) return ResolvedLog(current, rules, evaluation)
            current = next
        }
    }

    /**
     * [log] without its last level and everything that level brought: its choices, and what it allowed in
     * earlier ones, such as a 3rd-level spell prepared in place of a 1st-level one.
     */
    suspend fun withoutLastLevel(
        log: CharacterLog,
        visibility: ContentVisibility,
    ): ResolvedLog {
        val before = resolve(log, visibility, wearStartingEquipment = false)
        val shorter = log.upToLevel(log.characterLevel - 1)
        val after = resolve(shorter, visibility, wearStartingEquipment = false)
        val broken = disallowed(after.evaluation) - disallowed(before.evaluation)
        if (broken.isEmpty()) return after
        val cleaned =
            after.log.decisions.mapNotNull { decision ->
                if (decision !is Decision.MakeChoice) return@mapNotNull decision
                val options = decision.options.filter { (decision.choiceId to it) !in broken }
                decision.copy(options = options).takeIf { options.isNotEmpty() }
            }
        return resolve(after.log.copy(decisions = cleaned), visibility, wearStartingEquipment = false)
    }

    private fun disallowed(evaluation: Evaluation): Set<Pair<ChoiceId, String>> =
        evaluation.problems
            .filterIsInstance<RulesProblem.OptionNotAllowed>()
            .map { it.choiceId to it.option }
            .toSet()

    /** [decision] as far as [log] still offers it; null when it does not. */
    private fun offered(
        decision: Decision,
        log: CharacterLog,
        rules: CharacterRules,
    ): Decision? {
        val choices = rules.choices.map { it.id }.toSet()
        return when (decision) {
            is Decision.MakeChoice -> {
                decision.takeIf { it.choiceId in choices }
            }

            is Decision.ChooseSubclass -> {
                val from = rules.catalog.classes[decision.classId]?.subclassLevel ?: 1
                decision.takeIf { log.characterLevelOf(ClassLevel(it.classId, from)) != null }
            }

            is Decision.ImproveAbilities -> {
                val definition = rules.catalog.classes[decision.classId]
                val slot = ClassLevel(decision.classId, decision.classLevel)
                val given = definition == null || decision.classLevel in definition.abilityScoreImprovementLevels
                val improvement = decision.improvement
                when {
                    !given || log.characterLevelOf(slot) == null -> {
                        null
                    }

                    improvement is Improvement.Feat -> {
                        decision.copy(
                            improvement =
                                improvement.copy(
                                    choices = improvement.choices.filterKeys { it in choices },
                                ),
                        )
                    }

                    else -> {
                        decision
                    }
                }
            }

            else -> {
                decision
            }
        }
    }

    private companion object {
        /** Dropping stale picks and deriving the equipment settle in two or three rounds. */
        const val MAX_ROUNDS = 6
    }
}
