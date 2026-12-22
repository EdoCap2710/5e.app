package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseSpecies
import io.github.edocap2710.fiveeapp.core.rules.Decision.Equip
import io.github.edocap2710.fiveeapp.core.rules.Decision.GainClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision.ImproveAbilities
import io.github.edocap2710.fiveeapp.core.rules.Decision.MakeChoice
import io.github.edocap2710.fiveeapp.core.rules.Decision.Override
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.engine
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.levels
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.log
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.scores
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SheetTest {
    private fun sheet(
        edition: RulesEdition,
        decisions: List<Decision>,
    ): CharacterSheet {
        val evaluation = engine(edition).evaluate(log(edition, decisions))
        assertEquals("problems", emptyList<RulesProblem>(), evaluation.problems)
        return evaluation.sheet
    }

    private fun sheet2014(vararg decisions: Decision) = sheet(Edition2014, decisions.toList())

    // Hit points

    @Test
    fun firstLevelTakesTheHitDieMaximumPlusConstitution() {
        val sheet = sheet2014(scores(15, 13, 14, 8, 12, 10), GainClassLevel("fighter"))

        assertEquals(12, sheet.maxHitPoints.value)
    }

    @Test
    fun laterLevelsTakeTheAverageOrTheRollPlusConstitution() {
        val sheet =
            sheet2014(
                scores(15, 13, 14, 8, 12, 10),
                GainClassLevel("fighter"),
                GainClassLevel("fighter"),
                GainClassLevel("fighter", HitPointGain.Rolled(3)),
            )

        // 10 + 2, then 6 + 2, then 3 + 2.
        assertEquals(25, sheet.maxHitPoints.value)
    }

    @Test
    fun eachLevelGivesAtLeastOneHitPoint() {
        val sheet =
            sheet2014(
                scores(10, 10, 3, 16, 10, 10),
                GainClassLevel("wizard"),
                GainClassLevel("wizard"),
                GainClassLevel("wizard", HitPointGain.Rolled(1)),
            )

        // 6 - 4 = 2, then 4 - 4 and 1 - 4 both become 1.
        assertEquals(4, sheet.maxHitPoints.value)
    }

    @Test
    fun aHigherConstitutionRaisesEveryEarlierLevel() {
        val sheet =
            sheet2014(
                scores(16, 10, 15, 10, 10, 10),
                *levels("fighter", 4).toTypedArray(),
                ImproveAbilities(
                    "fighter",
                    4,
                    Improvement.Increase(mapOf(Ability.Strength to 1, Ability.Constitution to 1)),
                ),
            )

        // Con 16 (+3) on all four levels: 13 + 9 * 3.
        assertEquals(40, sheet.maxHitPoints.value)
    }

    @Test
    fun multiclassHitDiceArePooledByDieSize() {
        val sheet =
            sheet2014(scores(14, 10, 10, 14, 10, 10), *(levels("fighter", 5) + levels("wizard", 3)).toTypedArray())

        assertEquals(mapOf(HitDie.D6 to 3, HitDie.D10 to 5), sheet.hitDice.mapValues { it.value.value })
        // 10 + 4 * 6 + 3 * 4.
        assertEquals(46, sheet.maxHitPoints.value)
        assertEquals(8, sheet.characterLevel)
        assertEquals(3, sheet.proficiencyBonus.value)
    }

    // Saves, skills, passives

    @Test
    fun savingThrowsComeFromTheFirstClassOnly() {
        val sheet = sheet2014(scores(14, 12, 14, 13, 10, 8), GainClassLevel("fighter"), GainClassLevel("wizard"))

        val proficient = sheet.savingThrows.filterValues { it.proficiency == ProficiencyLevel.Proficient }.keys
        assertEquals(setOf(Ability.Strength, Ability.Constitution), proficient)
        assertEquals(
            4,
            sheet.savingThrows
                .getValue(Ability.Strength)
                .bonus.value,
        )
        assertEquals(
            1,
            sheet.savingThrows
                .getValue(Ability.Intelligence)
                .bonus.value,
        )
    }

    @Test
    fun chosenSkillsAddTheProficiencyBonusAndFeedPassives() {
        val sheet =
            sheet2014(
                scores(16, 10, 10, 10, 14, 10),
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics", "perception")),
            )

        assertEquals(CheckLine(ProficiencyLevel.Proficient, StatValue(5)), sheet.skills[Skill.Athletics])
        assertEquals(
            4,
            sheet.skills
                .getValue(Skill.Perception)
                .bonus.value,
        )
        assertEquals(14, sheet.passivePerception.value)
        assertEquals(12, sheet.passiveInsight.value)
        assertEquals(10, sheet.passiveInvestigation.value)
    }

    @Test
    fun expertiseDoublesTheBonusForSkillsAndTools() {
        val sheet =
            sheet2014(
                scores(10, 16, 10, 10, 10, 10),
                GainClassLevel("rogue"),
                MakeChoice(Fixtures.ROGUE_SKILLS, listOf("stealth", "perception", "acrobatics", "deception")),
                MakeChoice(Fixtures.ROGUE_EXPERTISE, listOf("stealth", "thieves-tools")),
            )

        assertEquals(CheckLine(ProficiencyLevel.Expertise, StatValue(7)), sheet.skills[Skill.Stealth])
        assertEquals(setOf("thieves-tools"), sheet.proficiencies.toolExpertise)
    }

    // Proficiencies

    @Test
    fun multiclassingIntoAClassGivesOnlyItsMulticlassProficiencies() {
        val wizardFirst = sheet2014(scores(13, 10, 10, 13, 10, 10), GainClassLevel("wizard"), GainClassLevel("fighter"))
        val fighterFirst =
            sheet2014(scores(13, 10, 10, 13, 10, 10), GainClassLevel("fighter"), GainClassLevel("wizard"))

        assertEquals(
            setOf(ArmorTraining.Light, ArmorTraining.Medium, ArmorTraining.Shield),
            wizardFirst.proficiencies.armor,
        )
        assertTrue(ArmorTraining.Heavy in fighterFirst.proficiencies.armor)
    }

    @Test
    fun rogueMulticlassGetsOneSkillAndThievesTools() {
        val sheet =
            sheet2014(
                scores(13, 13, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                GainClassLevel("rogue"),
                MakeChoice(Fixtures.ROGUE_MULTICLASS_SKILL, listOf("stealth")),
            )

        assertEquals(ProficiencyLevel.Proficient, sheet.skills.getValue(Skill.Stealth).proficiency)
        assertEquals(setOf("thieves-tools"), sheet.proficiencies.tools)
    }

    // Armour class

    private fun armorClass(
        scores: Decision.SetAbilityScores,
        classId: String,
        equip: Equip,
        vararg extra: Decision,
    ): Int = sheet2014(scores, GainClassLevel(classId), equip, *extra).armorClass.value

    @Test
    fun unarmouredIsTenPlusDexterity() {
        assertEquals(12, armorClass(scores(10, 14, 10, 10, 10, 10), "fighter", Equip()))
    }

    @Test
    fun lightArmourAddsTheFullDexterityModifier() {
        assertEquals(15, armorClass(scores(10, 18, 10, 10, 10, 10), "fighter", Equip(armorId = "leather")))
    }

    @Test
    fun mediumArmourCapsDexterityAtTwo() {
        assertEquals(17, armorClass(scores(10, 18, 10, 10, 10, 10), "fighter", Equip(armorId = "half-plate")))
    }

    @Test
    fun heavyArmourIgnoresDexterityEvenWhenNegative() {
        assertEquals(16, armorClass(scores(13, 18, 10, 10, 10, 10), "fighter", Equip(armorId = "chain-mail")))
        assertEquals(16, armorClass(scores(13, 6, 10, 10, 10, 10), "fighter", Equip(armorId = "chain-mail")))
    }

    @Test
    fun aShieldAddsTwo() {
        assertEquals(
            18,
            armorClass(scores(13, 10, 10, 10, 10, 10), "fighter", Equip(armorId = "chain-mail", shieldId = "shield")),
        )
    }

    // Speed and carrying capacity

    @Test
    fun speedComesFromTheSpecies() {
        val sheet = sheet2014(scores(10, 10, 10, 10, 10, 10), ChooseSpecies("hill-dwarf"), GainClassLevel("fighter"))

        assertEquals(25, sheet.speed.value)
    }

    @Test
    fun heavyArmourWithoutItsStrengthCostsTenFeet() {
        val inPlate = { strength: Int ->
            sheet2014(
                scores(strength, 10, 10, 10, 10, 10),
                ChooseSpecies("human"),
                GainClassLevel("fighter"),
                Equip(armorId = "plate"),
            ).speed.value
        }

        // Plate needs Strength 15; the human's +1 counts.
        assertEquals(30, inPlate(14))
        assertEquals(20, inPlate(13))
    }

    @Test
    fun carryingCapacityIsFifteenTimesStrength() {
        val sheet = sheet2014(scores(15, 10, 10, 10, 10, 10), GainClassLevel("fighter"))

        assertEquals(225.0, sheet.carryingCapacity.value, 0.0)
        assertEquals(450.0, sheet.dragLiftPush.value, 0.0)
    }

    @Test
    fun aSpeciesWithSeveralSizesUsesTheChosenOne() {
        val sheet = sheet(Edition2024, listOf(scores(10, 10, 10, 10, 10, 10), ChooseSpecies("human-2024", Size.Small)))

        assertEquals(Size.Small, sheet.size)
    }

    // Weapons

    @Test
    fun meleeUsesStrengthFinesseTheBetterAndRangedDexterity() {
        val sheet =
            sheet2014(
                scores(16, 18, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                Equip(weaponIds = listOf("longsword", "rapier", "longbow")),
            )

        val attacks = sheet.weaponAttacks.associateBy { it.weaponId }

        fun numbers(id: String) =
            attacks.getValue(id).run { listOf(ability, proficient, attackBonus, damage, damageBonus) }
        assertEquals(listOf(Ability.Strength, true, 5, "1d8", 3), numbers("longsword"))
        assertEquals(listOf(Ability.Dexterity, true, 6, "1d8", 4), numbers("rapier"))
        // +1 longbow: Dex 4 + proficiency 2 + 1.
        assertEquals(listOf(Ability.Dexterity, true, 7, "1d8", 5), numbers("longbow"))
    }

    @Test
    fun weaponsWithoutProficiencyAddNoProficiencyBonus() {
        val sheet =
            sheet2014(scores(14, 10, 10, 10, 10, 10), GainClassLevel("wizard"), Equip(weaponIds = listOf("longsword")))

        assertEquals(false, sheet.weaponAttacks.single().proficient)
        assertEquals(2, sheet.weaponAttacks.single().attackBonus)
    }

    // Overrides

    @Test
    fun anOverrideReplacesTheComputedValueAndKeepsIt() {
        val sheet =
            sheet2014(scores(10, 14, 10, 10, 10, 10), GainClassLevel("fighter"), Override(StatKey.ArmorClass, 19))

        assertEquals(StatValue(12, 19), sheet.armorClass)
        assertEquals(19, sheet.armorClass.value)
        assertTrue(sheet.armorClass.isOverridden)
    }

    @Test
    fun anAbilityScoreOverrideFlowsIntoEverythingComputedFromIt() {
        // Gauntlets of Ogre Power: Strength 19.
        val sheet =
            sheet2014(
                scores(10, 10, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics", "perception")),
                Override(StatKey.AbilityScore(Ability.Strength), 19),
            )

        assertEquals(StatValue(10, 19), sheet.abilities.getValue(Ability.Strength).score)
        assertEquals(4, sheet.abilities.getValue(Ability.Strength).modifier)
        assertEquals(
            6,
            sheet.skills
                .getValue(Skill.Athletics)
                .bonus.value,
        )
        assertEquals(285.0, sheet.carryingCapacity.value, 0.0)
    }

    @Test
    fun aNullOverrideRemovesTheEarlierOne() {
        val sheet =
            sheet2014(
                scores(10, 10, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                Override(StatKey.MaxHitPoints, 50),
                Override(StatKey.MaxHitPoints, null),
            )

        assertFalse(sheet.maxHitPoints.isOverridden)
        assertEquals(10, sheet.maxHitPoints.value)
    }

    // Ability increases by edition

    @Test
    fun species2014IncreasesApplyFixedAndChosenBonuses() {
        val sheet =
            sheet2014(
                Decision.SetAbilityScores(AbilityScoreMethod.StandardArray, AbilityScores.of(8, 14, 13, 12, 10, 15)),
                ChooseSpecies("half-elf"),
                MakeChoice(Fixtures.HALF_ELF_ABILITIES, listOf("dex", "con")),
            )

        assertEquals(
            AbilityScores.of(8, 15, 14, 12, 10, 17),
            AbilityScores.of(
                *sheet.abilities.values
                    .map {
                        it.score.value
                    }.toIntArray(),
            ),
        )
    }

    @Test
    fun background2024IncreasesApplyTwoPlusOneOrThreeTimesOne() {
        val twoPlusOne =
            sheet(
                Edition2024,
                listOf(
                    Decision.SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(15, 14, 13, 8, 10, 12)),
                    Decision.ChooseBackground("soldier"),
                    Decision.SetBackgroundAbilityIncreases(mapOf(Ability.Strength to 2, Ability.Constitution to 1)),
                ),
            )
        val threeTimesOne =
            sheet(
                Edition2024,
                listOf(
                    Decision.SetAbilityScores(AbilityScoreMethod.PointBuy, AbilityScores.of(15, 14, 13, 8, 10, 12)),
                    Decision.ChooseBackground("soldier"),
                    Decision.SetBackgroundAbilityIncreases(Ability.entries.take(3).associateWith { 1 }),
                ),
            )

        assertEquals(
            17,
            twoPlusOne.abilities
                .getValue(Ability.Strength)
                .score.value,
        )
        assertEquals(
            14,
            twoPlusOne.abilities
                .getValue(Ability.Constitution)
                .score.value,
        )
        assertEquals(
            listOf(16, 15, 14),
            threeTimesOne.abilities.values
                .take(3)
                .map { it.score.value },
        )
    }

    @Test
    fun aFeatTakenAtAnImprovementAppliesItsEmbeddedChoices() {
        val sheet =
            sheet2014(
                scores(10, 14, 13, 16, 10, 10),
                *levels("wizard", 4).toTypedArray(),
                ImproveAbilities(
                    "wizard",
                    4,
                    Improvement.Feat(
                        FeatureId("feat:resilient"),
                        mapOf(
                            Fixtures.RESILIENT_ABILITY to listOf("con"),
                            ChoiceId("feat:resilient#save") to listOf("con"),
                        ),
                    ),
                ),
            )

        assertEquals(
            14,
            sheet.abilities
                .getValue(Ability.Constitution)
                .score.value,
        )
        assertEquals(ProficiencyLevel.Proficient, sheet.savingThrows.getValue(Ability.Constitution).proficiency)
        assertTrue(FeatureId("feat:resilient") in sheet.features)
    }

    @Test
    fun aRepeatableFeatCanBeTakenTwiceWithDifferentChoices() {
        val skilled = { skills: List<String> ->
            Improvement.Feat(FeatureId("feat:skilled"), mapOf(Fixtures.SKILLED_SKILLS to skills))
        }
        val sheet =
            sheet2014(
                scores(10, 10, 10, 10, 10, 10),
                *levels("fighter", 6).toTypedArray(),
                ImproveAbilities("fighter", 4, skilled(listOf("arcana", "history", "nature"))),
                ImproveAbilities("fighter", 6, skilled(listOf("religion", "medicine", "stealth"))),
                MakeChoice(Fixtures.FIGHTER_SKILLS, listOf("athletics", "perception")),
            )

        assertEquals(8, sheet.skills.values.count { it.proficiency == ProficiencyLevel.Proficient })
    }

    @Test
    fun aSkillOrToolChoiceGivesSkillsAndTools() {
        val sheet =
            sheet2014(
                scores(10, 10, 10, 10, 10, 10),
                *levels("fighter", 4).toTypedArray(),
                ImproveAbilities(
                    "fighter",
                    4,
                    Improvement.Feat(
                        FeatureId("feat:skilled"),
                        mapOf(Fixtures.SKILLED_SKILLS to listOf("arcana", "thieves-tools", "lute")),
                    ),
                ),
            )

        assertEquals(ProficiencyLevel.Proficient, sheet.skills.getValue(Skill.Arcana).proficiency)
        assertEquals(setOf("thieves-tools", "lute"), sheet.proficiencies.tools)
    }
}
