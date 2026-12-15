package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Decision.GainClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision.ImproveAbilities
import io.github.edocap2710.fiveeapp.core.rules.Decision.MakeChoice
import org.junit.Assert.assertEquals
import org.junit.Test

/** What level-up adds to the engine: levels of a log, replaced and optional picks, a feat per improvement. */
class LevelsTest {
    private val edition = RulesEdition.Edition2024
    private val learned = ChoiceId("sorcerer#metamagic:2")
    private val replacement = ChoiceId("sorcerer#swap:out")

    private fun sorcerer(
        replaced: Set<String> = emptySet(),
        optional: Boolean = false,
    ) = ClassDefinition(
        id = "sorcerer",
        hitDie = HitDie.D6,
        startingGrants = Grants(),
        abilityScoreImprovementLevels = setOf(4, 8),
        progression =
            mapOf(
                2 to
                    Grants(
                        choices =
                            listOf(
                                ChoiceDefinition(learned, ChoiceKind.Feature, 2, replaced = replaced),
                                ChoiceDefinition(replacement, ChoiceKind.Other, optional = optional),
                            ),
                    ),
            ),
    )

    private fun levels(vararg classIds: String) = CharacterLog(edition, classIds.map { GainClassLevel(it) })

    @Test
    fun levelsCountEachClassInTheOrderTaken() {
        assertEquals(
            listOf(ClassLevel("fighter", 1), ClassLevel("wizard", 1), ClassLevel("fighter", 2)),
            levels("fighter", "wizard", "fighter").levels,
        )
    }

    @Test
    fun anEarlierLevelKeepsTheOtherDecisions() {
        val choice = MakeChoice(learned, listOf("quickened"))
        val log = CharacterLog(edition, listOf(GainClassLevel("fighter"), choice, GainClassLevel("wizard")))

        assertEquals(listOf(GainClassLevel("fighter"), choice), log.upToLevel(1).decisions)
        assertEquals(log, log.upToLevel(2))
    }

    @Test
    fun aReplacedPickFillsItsChoiceButNoLongerCounts() {
        val engine = RulesEngine(RulesCatalog(classes = listOf(sorcerer(replaced = setOf("subtle"), optional = true))))
        val log = levels("sorcerer", "sorcerer") + MakeChoice(learned, listOf("subtle", "quickened"))

        val evaluation = engine.evaluate(log)

        assertEquals(listOf(FeatureId("quickened")), evaluation.sheet.features)
        assertEquals(emptyList<RulesProblem>(), evaluation.problems)
        assertEquals(emptyList<Any>(), evaluation.pending.filterIsInstance<PendingDecision.Choice>())
    }

    @Test
    fun onlyChoicesThePlayerMustMakeArePending() {
        val engine = RulesEngine(RulesCatalog(classes = listOf(sorcerer())))

        val pending = engine.evaluate(levels("sorcerer", "sorcerer")).pending

        assertEquals(
            listOf(learned, replacement),
            pending.filterIsInstance<PendingDecision.Choice>().map { it.choiceId },
        )
    }

    @Test
    fun aRepeatedFeatHasItsOwnChoicesAtEachImprovement() {
        val feat = FeatureId("elemental adept")

        fun at(level: Int) =
            FeatDefinition(
                feat,
                Grants(
                    choices = listOf(ChoiceDefinition(ChoiceId("sorcerer#feat:$level"), ChoiceKind.AbilityIncrease)),
                ),
                repeatable = true,
            )
        val catalog =
            RulesCatalog(
                classes = listOf(sorcerer(optional = true)),
                improvementFeats = listOf(4, 8).associate { ClassLevel("sorcerer", it) to at(it) },
            )
        val taken = { level: Int, ability: String ->
            ImproveAbilities(
                "sorcerer",
                level,
                Improvement.Feat(feat, mapOf(ChoiceId("sorcerer#feat:$level") to listOf(ability))),
            )
        }
        val log =
            CharacterLog(edition, List(8) { GainClassLevel("sorcerer") } + taken(4, "cha") + taken(8, "con"))

        val evaluation = RulesEngine(catalog).evaluate(log)

        assertEquals(emptyList<RulesProblem>(), evaluation.problems)
        val scores = evaluation.sheet.abilities.mapValues { it.value.score.value }
        assertEquals(11, scores[Ability.Charisma])
        assertEquals(11, scores[Ability.Constitution])
    }
}
