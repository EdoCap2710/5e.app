package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseBackground
import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseSpecies
import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseSubclass
import io.github.edocap2710.fiveeapp.core.rules.Decision.Equip
import io.github.edocap2710.fiveeapp.core.rules.Decision.GainClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision.ImproveAbilities
import io.github.edocap2710.fiveeapp.core.rules.Decision.MakeChoice
import io.github.edocap2710.fiveeapp.core.rules.Decision.SetAbilityScores
import io.github.edocap2710.fiveeapp.core.rules.Decision.SetBackgroundAbilityIncreases
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.levels
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.log
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.scores
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.AbilityAboveCap
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.AbilityScoreImprovementNotAvailable
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.AbilityScoreOutOfRange
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.ChoiceNotAvailable
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.DuplicateFeat
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.DuplicateOption
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.ExpertiseWithoutProficiency
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.HitPointRollOutOfRange
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.InvalidAbilityScoreImprovement
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.InvalidBackgroundIncreases
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.InvalidStandardArray
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.MulticlassPrerequisiteNotMet
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.OptionNotAllowed
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.PointBuyOverBudget
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.SizeNotAvailable
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.SubclassNotAvailable
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.TooManyLevels
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.TooManyOptions
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem.UnknownReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {
    private fun problems(
        edition: RulesEdition,
        vararg decisions: Decision,
    ): List<RulesProblem> = Fixtures.engine(edition).validate(log(edition, decisions.toList()))

    private fun problems2014(vararg decisions: Decision) = problems(Edition2014, *decisions)

    private val average = scores(10, 10, 10, 10, 10, 10)

    // Ability scores

    @Test
    fun pointBuyAtExactlyTheBudgetIsLegal() {
        val decision = SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(15, 15, 15, 8, 8, 8))

        assertEquals(emptyList<RulesProblem>(), problems2014(decision))
    }

    @Test
    fun pointBuyOverTheBudgetIsReported() {
        val decision = SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(15, 15, 15, 9, 8, 8))

        assertEquals(listOf(PointBuyOverBudget(28, 27)), problems2014(decision))
    }

    @Test
    fun pointBuyScoresOutsideEightToFifteenAreReported() {
        val decision = SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(16, 7, 10, 10, 10, 10))

        assertEquals(
            listOf(
                AbilityScoreOutOfRange(Ability.Strength, 16, 8..15),
                AbilityScoreOutOfRange(Ability.Dexterity, 7, 8..15),
            ),
            problems2014(decision),
        )
    }

    @Test
    fun aStandardArrayMustUseEachValueOnce() {
        val scores = AbilityScores.of(15, 15, 13, 12, 10, 8)

        assertEquals(
            listOf(InvalidStandardArray(scores)),
            problems2014(SetAbilityScores(AbilityScoreMethod.StandardArray, scores)),
        )
    }

    @Test
    fun rolledScoresMustBeReachableWithFourD6() {
        val decision = SetAbilityScores(AbilityScoreMethod.Rolled, AbilityScores.of(19, 3, 10, 10, 10, 10))

        assertEquals(listOf(AbilityScoreOutOfRange(Ability.Strength, 19, 3..18)), problems2014(decision))
    }

    @Test
    fun increasesStopAtTwenty() {
        val evaluation =
            Fixtures.engine(Edition2014).evaluate(
                log(
                    Edition2014,
                    listOf(scores(20, 10, 10, 10, 10, 10)) +
                        levels("fighter", 4) +
                        ImproveAbilities("fighter", 4, Improvement.Increase(mapOf(Ability.Strength to 2))),
                ),
            )

        assertEquals(listOf(AbilityAboveCap(Ability.Strength, 22, 20)), evaluation.problems)
        assertEquals(
            20,
            evaluation.sheet.abilities
                .getValue(Ability.Strength)
                .score.value,
        )
    }

    @Test
    fun anImprovementIsTwoToOneAbilityOrOneToTwo() {
        val problems =
            problems2014(
                average,
                *levels("fighter", 4).toTypedArray(),
                ImproveAbilities(
                    "fighter",
                    4,
                    Improvement.Increase(mapOf(Ability.Strength to 1, Ability.Dexterity to 2)),
                ),
            )

        assertEquals(
            listOf(InvalidAbilityScoreImprovement("fighter", 4, mapOf(Ability.Strength to 1, Ability.Dexterity to 2))),
            problems,
        )
    }

    @Test
    fun anImprovementNeedsItsClassLevel() {
        val increase = Improvement.Increase(mapOf(Ability.Strength to 2))

        assertEquals(
            listOf(
                AbilityScoreImprovementNotAvailable("fighter", 4),
                AbilityScoreImprovementNotAvailable("fighter", 5),
            ),
            problems2014(
                average,
                *levels("fighter", 3).toTypedArray(),
                ImproveAbilities("fighter", 4, increase),
                ImproveAbilities("fighter", 5, increase),
            ),
        )
    }

    @Test
    fun aNonRepeatableFeatCannotBeTakenTwice() {
        val tough = Improvement.Feat(FeatureIds.FEAT_TOUGH)

        assertEquals(
            listOf(DuplicateFeat(FeatureIds.FEAT_TOUGH)),
            problems2014(
                average,
                *levels("fighter", 6).toTypedArray(),
                ImproveAbilities("fighter", 4, tough),
                ImproveAbilities("fighter", 6, tough),
            ),
        )
    }

    // 2014 species vs 2024 background increases

    @Test
    fun speciesIncreaseChoicesAreLimitedToTheirOptions() {
        assertEquals(
            listOf(OptionNotAllowed(Fixtures.HALF_ELF_ABILITIES, "cha")),
            problems2014(
                average,
                ChooseSpecies("half-elf"),
                MakeChoice(Fixtures.HALF_ELF_ABILITIES, listOf("dex", "cha")),
            ),
        )
    }

    @Test
    fun backgroundIncreasesMustBeTwoPlusOneOrThreeTimesOneAmongItsAbilities() {
        val invalid =
            listOf(
                mapOf(Ability.Strength to 2, Ability.Intelligence to 1),
                mapOf(Ability.Strength to 3),
                mapOf(Ability.Strength to 2, Ability.Dexterity to 2),
                mapOf(Ability.Strength to 1, Ability.Dexterity to 1),
            )

        invalid.forEach { increases ->
            assertEquals(
                listOf(InvalidBackgroundIncreases(increases)),
                problems(Edition2024, average, ChooseBackground("soldier"), SetBackgroundAbilityIncreases(increases)),
            )
        }
    }

    @Test
    fun a2014BackgroundGivesNoAbilityIncreases() {
        val increases = mapOf(Ability.Wisdom to 2, Ability.Charisma to 1)

        assertEquals(
            listOf(InvalidBackgroundIncreases(increases)),
            problems2014(average, ChooseBackground("acolyte"), SetBackgroundAbilityIncreases(increases)),
        )
    }

    @Test
    fun aSizeTheSpeciesDoesNotHaveIsReported() {
        assertEquals(
            listOf(SizeNotAvailable("human-2024", Size.Large)),
            problems(Edition2024, average, ChooseSpecies("human-2024", Size.Large)),
        )
    }

    // Multiclassing

    @Test
    fun theNewClassRequirementMustBeMet() {
        assertEquals(
            listOf(MulticlassPrerequisiteNotMet("wizard", "wizard", Fixtures.wizard.multiclassRequirement)),
            problems2014(scores(15, 10, 10, 12, 10, 10), GainClassLevel("fighter"), GainClassLevel("wizard")),
        )
    }

    @Test
    fun theCurrentClassRequirementMustBeMetToo() {
        assertEquals(
            listOf(MulticlassPrerequisiteNotMet("wizard", "fighter", Fixtures.fighter.multiclassRequirement)),
            problems2014(scores(12, 12, 10, 14, 10, 10), GainClassLevel("fighter"), GainClassLevel("wizard")),
        )
    }

    @Test
    fun everyUnmetRequirementIsReported() {
        val problems =
            problems2014(scores(10, 10, 10, 13, 10, 12), GainClassLevel("wizard"), GainClassLevel("paladin"))

        assertEquals(
            listOf(
                MulticlassPrerequisiteNotMet("paladin", "paladin", Fixtures.paladin(Edition2014).multiclassRequirement),
            ),
            problems,
        )
    }

    @Test
    fun prerequisitesUseTheScoresAtTheLevelOfTheNewClass() {
        val raiseIntelligence = ImproveAbilities("fighter", 4, Improvement.Increase(mapOf(Ability.Intelligence to 2)))
        val scores = scores(15, 10, 10, 11, 10, 10)
        val before = levels("fighter", 4) + raiseIntelligence + GainClassLevel("wizard")
        val after = levels("fighter", 3) + GainClassLevel("wizard") + GainClassLevel("fighter") + raiseIntelligence

        assertEquals(emptyList<RulesProblem>(), problems2014(scores, *before.toTypedArray()))
        assertEquals(
            listOf(MulticlassPrerequisiteNotMet("wizard", "wizard", Fixtures.wizard.multiclassRequirement)),
            problems2014(scores, *after.toTypedArray()),
        )
    }

    @Test
    fun prerequisitesDoNotDependOnWhereADecisionSitsInTheLog() {
        // Editing the scores or an improvement moves the decision to the end of the log.
        val raiseIntelligence = ImproveAbilities("fighter", 4, Improvement.Increase(mapOf(Ability.Intelligence to 2)))
        val edited =
            levels("fighter", 4) + GainClassLevel("wizard") + raiseIntelligence + scores(15, 10, 10, 11, 10, 10)

        assertEquals(emptyList<RulesProblem>(), problems2014(*edited.toTypedArray()))
    }

    @Test
    fun moreLevelsInAnExistingClassNeedNoPrerequisite() {
        val log =
            listOf(scores(13, 10, 10, 13, 10, 10)) + levels("fighter", 1) + levels("wizard", 1) + levels("fighter", 1)

        assertEquals(emptyList<RulesProblem>(), problems2014(*log.toTypedArray()))
    }

    @Test
    fun levelsAboveTwentyAreReportedAndIgnored() {
        val evaluation = Fixtures.engine(Edition2014).evaluate(log(Edition2014, listOf(average) + levels("wizard", 21)))

        assertTrue(TooManyLevels(21) in evaluation.problems)
        assertEquals(20, evaluation.sheet.characterLevel)
    }

    @Test
    fun aRolledHitPointValueMustFitTheDie() {
        assertEquals(
            listOf(HitPointRollOutOfRange("wizard", 2, 7, HitDie.D6)),
            problems2014(average, GainClassLevel("wizard"), GainClassLevel("wizard", HitPointGain.Rolled(7))),
        )
    }

    @Test
    fun aSubclassNeedsItsClassLevelAndClass() {
        assertEquals(
            listOf(SubclassNotAvailable("fighter", "fighter:eldritch-knight")),
            problems2014(
                average,
                *levels("fighter", 2).toTypedArray(),
                ChooseSubclass("fighter", "fighter:eldritch-knight"),
            ),
        )
        assertEquals(
            listOf(SubclassNotAvailable("wizard", "fighter:eldritch-knight")),
            problems2014(
                average,
                *levels("wizard", 3).toTypedArray(),
                ChooseSubclass("wizard", "fighter:eldritch-knight"),
            ),
        )
    }

    // Choices

    @Test
    fun tooManySkillsAreReported() {
        val problems =
            problems2014(
                average,
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics", "perception", "survival")),
            )

        assertEquals(listOf(TooManyOptions(Fixtures.FIGHTER_SKILLS, 3, 2)), problems)
    }

    @Test
    fun aSkillOutsideTheClassListIsReported() {
        assertEquals(
            listOf(OptionNotAllowed(Fixtures.FIGHTER_SKILLS, "arcana")),
            problems2014(
                average,
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics", "arcana")),
            ),
        )
    }

    @Test
    fun theSameOptionTwiceIsReported() {
        val problems =
            problems2014(
                average,
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics", "athletics")),
            )

        assertEquals(listOf(DuplicateOption(Fixtures.FIGHTER_SKILLS, "athletics")), problems)
    }

    @Test
    fun expertiseNeedsProficiency() {
        val problems =
            problems2014(
                average,
                GainClassLevel("rogue"),
                MakeChoice(Fixtures.ROGUE_SKILLS, listOf("stealth", "perception", "acrobatics", "deception")),
                MakeChoice(Fixtures.ROGUE_EXPERTISE, listOf("stealth", "arcana")),
            )

        assertEquals(listOf(ExpertiseWithoutProficiency(Fixtures.ROGUE_EXPERTISE, "arcana")), problems)
    }

    @Test
    fun toolExpertiseNeedsToolProficiency() {
        val problems =
            problems2014(
                average,
                GainClassLevel("rogue"),
                MakeChoice(Fixtures.ROGUE_SKILLS, listOf("stealth", "perception", "acrobatics", "deception")),
                MakeChoice(Fixtures.ROGUE_EXPERTISE, listOf("thieves-tools", "disguise-kit")),
            )

        assertEquals(listOf(ExpertiseWithoutProficiency(Fixtures.ROGUE_EXPERTISE, "disguise-kit")), problems)
    }

    @Test
    fun aChoiceNoSourceOffersIsReported() {
        assertEquals(
            listOf(ChoiceNotAvailable(Fixtures.ROGUE_EXPERTISE)),
            problems2014(average, GainClassLevel("fighter"), MakeChoice(Fixtures.ROGUE_EXPERTISE, listOf("athletics"))),
        )
    }

    @Test
    fun startingChoicesOfALaterClassAreNotOffered() {
        // A rogue taken second offers its one multiclass skill, not the four starting ones.
        assertEquals(
            listOf(ChoiceNotAvailable(Fixtures.ROGUE_SKILLS)),
            problems2014(
                scores(13, 13, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                GainClassLevel("rogue"),
                MakeChoice(Fixtures.ROGUE_SKILLS, listOf("stealth")),
            ),
        )
    }

    @Test
    fun unknownIdsAreReported() {
        assertEquals(
            listOf(
                UnknownReference(ReferenceKind.Class, "artificer-x"),
                UnknownReference(ReferenceKind.Species, "elf"),
                UnknownReference(ReferenceKind.Armor, "mithral"),
            ),
            problems2014(average, GainClassLevel("artificer-x"), ChooseSpecies("elf"), Equip(armorId = "mithral")),
        )
    }

    // A complete legal character

    @Test
    fun aCompleteCharacterHasNoProblemsAndNothingPending() {
        val evaluation =
            Fixtures.engine(Edition2024).evaluate(
                log(
                    Edition2024,
                    SetAbilityScores(AbilityScoreMethod.StandardArray, AbilityScores.of(15, 14, 13, 8, 10, 12)),
                    ChooseSpecies("human-2024", Size.Medium),
                    ChooseBackground("soldier"),
                    SetBackgroundAbilityIncreases(mapOf(Ability.Strength to 2, Ability.Constitution to 1)),
                    GainClassLevel("fighter"),
                    MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("perception", "survival")),
                    MakeChoice(Fixtures.FIGHTING_STYLE, listOf(FeatureIds.FIGHTING_STYLE_DEFENSE.value)),
                    Equip(armorId = "chain-mail", shieldId = "shield", weaponIds = listOf("longsword")),
                ),
            )

        assertEquals(emptyList<RulesProblem>(), evaluation.problems)
        assertEquals(emptyList<PendingDecision>(), evaluation.pending)
        assertEquals(19, evaluation.sheet.armorClass.value)
        assertEquals(12, evaluation.sheet.maxHitPoints.value)
    }

    @Test
    fun anEmptyLogListsWhatToDecide() {
        val evaluation = Fixtures.engine(Edition2024).evaluate(CharacterLog(Edition2024))

        assertEquals(
            listOf(
                PendingDecision.AbilityScores,
                PendingDecision.Species,
                PendingDecision.Background,
                PendingDecision.FirstClassLevel,
            ),
            evaluation.pending,
        )
        assertEquals(0, evaluation.sheet.characterLevel)
        assertEquals(2, evaluation.sheet.proficiencyBonus.value)
    }

    @Test
    fun openChoicesSubclassesAndImprovementsArePending() {
        val evaluation =
            Fixtures.engine(Edition2014).evaluate(
                log(
                    Edition2014,
                    listOf(average, ChooseSpecies("human"), ChooseBackground("acolyte")) +
                        levels("fighter", 4) +
                        MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics")),
                ),
            )

        assertEquals(
            listOf(
                PendingDecision.Subclass("fighter"),
                PendingDecision.AbilityScoreImprovement("fighter", 4),
                PendingDecision.Choice(Fixtures.FIGHTER_SKILLS, ChoiceKind.Skill, 1),
                PendingDecision.Choice(Fixtures.FIGHTING_STYLE, ChoiceKind.Feature, 1),
            ),
            evaluation.pending,
        )
    }
}
