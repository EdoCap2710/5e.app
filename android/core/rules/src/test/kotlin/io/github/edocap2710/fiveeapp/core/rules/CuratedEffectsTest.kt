package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseBackground
import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseSpecies
import io.github.edocap2710.fiveeapp.core.rules.Decision.ChooseSubclass
import io.github.edocap2710.fiveeapp.core.rules.Decision.Equip
import io.github.edocap2710.fiveeapp.core.rules.Decision.GainClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision.ImproveAbilities
import io.github.edocap2710.fiveeapp.core.rules.Decision.MakeChoice
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.levels
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.log
import io.github.edocap2710.fiveeapp.core.rules.Fixtures.scores
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CuratedEffectsTest {
    private fun sheet(
        edition: RulesEdition,
        vararg decisions: Decision,
        engine: RulesEngine = Fixtures.engine(edition),
    ): CharacterSheet {
        val evaluation = engine.evaluate(log(edition, decisions.toList()))
        // Some tests put a class in armour it is not trained in: that is the point of them.
        val problems = evaluation.problems.filterNot { it is RulesProblem.ArmorWithoutTraining }
        assertEquals("problems", emptyList<RulesProblem>(), problems)
        return evaluation.sheet
    }

    private fun feat(
        classId: String,
        level: Int,
        id: FeatureId,
    ) = ImproveAbilities(classId, level, Improvement.Feat(id))

    // Armour class

    @Test
    fun monkUnarmoredDefenseAddsWisdomWithoutArmourOrShield() {
        val monk = { equip: Equip ->
            sheet(Edition2014, scores(10, 16, 10, 10, 16, 10), GainClassLevel("monk"), equip).armorClass.value
        }

        assertEquals(16, monk(Equip()))
        // A shield turns it off: 10 + Dex + shield.
        assertEquals(15, monk(Equip(shieldId = "shield")))
        assertEquals(14, monk(Equip(armorId = "leather")))
    }

    @Test
    fun barbarianUnarmoredDefenseKeepsTheShield() {
        val sheet =
            sheet(Edition2014, scores(15, 14, 16, 10, 10, 10), GainClassLevel("barbarian"), Equip(shieldId = "shield"))

        assertEquals(17, sheet.armorClass.value)
    }

    @Test
    fun twoUnarmoredDefensesDoNotStack() {
        val sheet =
            sheet(Edition2014, scores(13, 14, 16, 10, 13, 10), GainClassLevel("barbarian"), GainClassLevel("monk"))

        assertEquals(15, sheet.armorClass.value)
    }

    @Test
    fun unarmoredDefenseIsGainedOnceIn2014() {
        val scores = scores(13, 14, 12, 10, 18, 10)
        val barbarianFirst = arrayOf(scores, GainClassLevel("barbarian"), GainClassLevel("monk"))
        val monkFirst = arrayOf(scores, GainClassLevel("monk"), GainClassLevel("barbarian"))

        // 10 + Dex + Con: the monk level does not bring Wisdom.
        assertEquals(13, sheet(Edition2014, *barbarianFirst).armorClass.value)
        assertEquals(16, sheet(Edition2014, *monkFirst).armorClass.value)
        // With a shield the monk's gives nothing, and the barbarian's was never gained.
        assertEquals(14, sheet(Edition2014, *monkFirst, Equip(shieldId = "shield")).armorClass.value)
        // 2024: both, and the player uses the better one.
        assertEquals(16, sheet(Edition2024, *barbarianFirst).armorClass.value)
    }

    /** The scores of a class with [feature] at its first level, in ability order, wearing [item]. */
    private fun raised(
        feature: FeatureId,
        edition: RulesEdition,
        vararg base: Int,
        item: RuleModifier? = null,
        override: Decision.Override? = null,
    ): List<Int> {
        val catalog =
            RulesCatalog(
                classes = listOf(ClassDefinition("class", HitDie.D12, Grants(features = listOf(feature)))),
                items = listOf(ItemDefinition("item:belt", effect = { listOfNotNull(item) })),
            )
        val inventory = Decision.SetInventory(Inventory(listOf(InventoryLine(1, "item:belt", inUse = true))))
        val decisions = listOfNotNull(scores(*base), GainClassLevel("class"), inventory, override)
        val evaluation = RulesEngine(catalog).evaluate(log(edition, decisions))
        assertEquals(emptyList<RulesProblem>(), evaluation.problems)
        return evaluation.sheet.abilities.values
            .map { it.score.value }
    }

    @Test
    fun primalChampionRaisesTwoScoresPastTwenty() {
        val champion = FeatureIds.BARBARIAN_PRIMAL_CHAMPION
        assertEquals(listOf(24, 14, 22, 10, 10, 10), raised(champion, Edition2014, 20, 14, 18, 10, 10, 10))
        assertEquals(listOf(24, 14, 20, 10, 10, 10), raised(champion, Edition2024, 20, 14, 16, 10, 10, 10))
        // The maximum is the one thing that differs, and a higher score is not lowered.
        assertEquals(24, raised(champion, Edition2014, 22, 10, 10, 10, 10, 10).first())
        assertEquals(25, raised(champion, Edition2024, 22, 10, 10, 10, 10, 10).first())
        assertEquals(26, raised(champion, Edition2024, 26, 10, 10, 10, 10, 10).first())
    }

    @Test
    fun primalChampionComesBeforeWhatItemsDo() {
        val champion = FeatureIds.BARBARIAN_PRIMAL_CHAMPION
        val belt = RuleModifier.AbilityScoreBonus(Ability.Strength, 2, 20)
        assertEquals(23, raised(champion, Edition2014, 19, 10, 10, 10, 10, 10, item = belt).first())
        val giant = RuleModifier.AbilityScoreSet(Ability.Strength, 29)
        assertEquals(29, raised(champion, Edition2014, 20, 10, 10, 10, 10, 10, item = giant).first())
        val byHand = Decision.Override(StatKey.AbilityScore(Ability.Strength), 18)
        assertEquals(18, raised(champion, Edition2014, 20, 10, 10, 10, 10, 10, override = byHand).first())
    }

    @Test
    fun bodyAndMindRaisesDexterityAndWisdom() {
        val monk = raised(FeatureIds.MONK_BODY_AND_MIND, Edition2024, 10, 20, 14, 10, 22, 10)
        assertEquals(listOf(10, 24, 14, 10, 25, 10), monk)
    }

    @Test
    fun aDancerDefendsWithCharismaUnlessAnotherWayIsBetter() {
        fun armorClass(
            edition: RulesEdition,
            equip: Equip = Equip(),
            wisdom: Int = 10,
            features: List<FeatureId>,
        ): Int {
            val catalog =
                RulesCatalog(
                    classes = listOf(ClassDefinition("class", HitDie.D8, Grants(features = features))),
                    armor = listOf(Fixtures.leather),
                    shields = listOf(Fixtures.shield),
                )
            val decisions = listOf(scores(10, 14, 10, 10, wisdom, 18), GainClassLevel("class"), equip)
            return RulesEngine(catalog).sheet(log(edition, decisions)).armorClass.value
        }
        val dance = FeatureIds.BARD_DANCE_UNARMORED_DEFENSE
        val monk = FeatureIds.MONK_UNARMORED_DEFENSE
        assertEquals(16, armorClass(Edition2024, features = listOf(dance)))
        assertEquals(13, armorClass(Edition2024, Equip("leather"), features = listOf(dance)))
        assertEquals(12, armorClass(Edition2024, Equip(shieldId = "shield"), features = listOf(dance)))
        // 2024: the better of two; 2014: only the first.
        assertEquals(16, armorClass(Edition2024, wisdom = 12, features = listOf(monk, dance)))
        assertEquals(13, armorClass(Edition2014, wisdom = 12, features = listOf(monk, dance)))
    }

    @Test
    fun naturalArmorCountsUnderWornArmorUnlessArmorIsUseless() {
        fun armorClass(
            species: List<RuleModifier>,
            equip: Equip,
        ): Int {
            val catalog =
                RulesCatalog(
                    classes = listOf(Fixtures.fighter),
                    species = listOf(SpeciesDefinition("scaly", effect = { species })),
                    armor = listOf(Fixtures.leather, Fixtures.plate),
                    shields = listOf(Fixtures.shield),
                )
            val decisions =
                listOf(scores(15, 14, 10, 10, 10, 10), ChooseSpecies("scaly"), GainClassLevel("fighter"), equip)
            return RulesEngine(catalog).sheet(log(Edition2014, decisions)).armorClass.value
        }
        val scales = listOf(RuleModifier.ArmorClassFormula(13, listOf(Ability.Dexterity), allowsShield = true))
        assertEquals(15, armorClass(scales, Equip()))
        assertEquals(17, armorClass(scales, Equip("leather", "shield")))
        assertEquals(18, armorClass(scales, Equip("plate")))
        val shell =
            listOf(RuleModifier.ArmorClassFormula(17, emptyList(), allowsShield = true), RuleModifier.NoArmorBenefit)
        assertEquals(19, armorClass(shell, Equip("plate", "shield")))
    }

    @Test
    fun thaumaturgeAndMagicianAddWisdomToTwoSkills() {
        fun skills(
            feature: FeatureId,
            role: String,
            wisdom: Int,
        ): Map<Skill, Int> {
            val choice = ChoiceId("${feature.value}#option")
            val grants =
                Grants(features = listOf(feature), choices = listOf(ChoiceDefinition(choice, ChoiceKind.Other)))
            val catalog = RulesCatalog(classes = listOf(ClassDefinition("class", HitDie.D8, grants)))
            val decisions =
                listOf(
                    scores(10, 10, 10, 12, wisdom, 10),
                    GainClassLevel("class"),
                    MakeChoice(choice, listOf(role)),
                )
            return RulesEngine(catalog)
                .sheet(log(Edition2024, decisions))
                .skills
                .mapValues { it.value.bonus.value }
                .filterKeys { it.ability == Ability.Intelligence }
                .filterValues { it != 1 }
        }
        val order = FeatureIds.CLERIC_DIVINE_ORDER
        assertEquals(mapOf(Skill.Arcana to 4, Skill.Religion to 4), skills(order, "Thaumaturge", wisdom = 16))
        // At least +1, however low Wisdom is.
        assertEquals(mapOf(Skill.Arcana to 2, Skill.Religion to 2), skills(order, "Thaumaturge", wisdom = 8))
        assertEquals(emptyMap<Skill, Int>(), skills(order, "Protector", wisdom = 16))
        val magician = skills(FeatureIds.DRUID_PRIMAL_ORDER, "Magician", wisdom = 16)
        assertEquals(mapOf(Skill.Arcana to 4, Skill.Nature to 4), magician)
    }

    @Test
    fun draconicResilienceDiffersBetweenEditions() {
        val classic =
            sheet(
                Edition2014,
                scores(10, 14, 10, 10, 10, 18),
                GainClassLevel("sorcerer"),
                ChooseSubclass("sorcerer", "sorcerer:draconic"),
            )
        val modern =
            sheet(
                Edition2024,
                scores(10, 14, 10, 10, 10, 18),
                *levels("sorcerer", 3).toTypedArray(),
                ChooseSubclass("sorcerer", "sorcerer:draconic"),
            )

        // 2014: 13 + Dex; 6 + 1 hit points. 2024: 10 + Dex + Cha; 6 + 4 + 4 + 3 hit points.
        assertEquals(15, classic.armorClass.value)
        assertEquals(7, classic.maxHitPoints.value)
        assertEquals(16, modern.armorClass.value)
        assertEquals(17, modern.maxHitPoints.value)
    }

    @Test
    fun draconicResilienceDoesNotApplyInArmour() {
        val sheet =
            sheet(
                Edition2014,
                scores(10, 14, 10, 10, 10, 18),
                GainClassLevel("sorcerer"),
                ChooseSubclass("sorcerer", "sorcerer:draconic"),
                Equip(armorId = "leather"),
            )

        assertEquals(13, sheet.armorClass.value)
    }

    @Test
    fun defenseFightingStyleAddsOneOnlyInArmour() {
        val fighter = { equip: Equip ->
            sheet(
                Edition2014,
                scores(13, 14, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTING_STYLE, listOf(FeatureIds.FIGHTING_STYLE_DEFENSE.value)),
                equip,
            ).armorClass.value
        }

        assertEquals(17, fighter(Equip(armorId = "chain-mail")))
        assertEquals(12, fighter(Equip()))
    }

    @Test
    fun mediumArmorMasterRaisesTheDexterityCapToThree() {
        val sheet =
            sheet(
                Edition2014,
                scores(13, 18, 10, 10, 10, 10),
                *levels("fighter", 4).toTypedArray(),
                feat("fighter", 4, FeatureIds.FEAT_MEDIUM_ARMOR_MASTER),
                Equip(armorId = "half-plate"),
            )

        assertEquals(18, sheet.armorClass.value)
    }

    // Attacks

    @Test
    fun archeryAddsTwoToRangedAttacksOnly() {
        val sheet =
            sheet(
                Edition2014,
                scores(16, 16, 10, 10, 10, 10),
                GainClassLevel("fighter"),
                MakeChoice(Fixtures.FIGHTING_STYLE, listOf(FeatureIds.FIGHTING_STYLE_ARCHERY.value)),
                Equip(weaponIds = listOf("longbow", "longsword")),
            )

        val attacks = sheet.weaponAttacks.associate { it.weaponId to it.attackBonus }
        assertEquals(mapOf("longbow" to 8, "longsword" to 5), attacks)
    }

    // Hit points

    @Test
    fun toughAndDwarvenToughnessAddPerCharacterLevel() {
        val sheet =
            sheet(
                Edition2014,
                scores(15, 10, 14, 10, 10, 10),
                ChooseSpecies("hill-dwarf"),
                *levels("fighter", 4).toTypedArray(),
                feat("fighter", 4, FeatureIds.FEAT_TOUGH),
            )

        // Con 16: 13 + 3 * 9 = 40, plus 4 (dwarf) and 8 (Tough).
        assertEquals(52, sheet.maxHitPoints.value)
    }

    // Initiative and checks

    @Test
    fun alertAddsFiveIn2014AndTheProficiencyBonusIn2024() {
        val classic =
            sheet(
                Edition2014,
                scores(15, 14, 10, 10, 10, 10),
                *levels("fighter", 4).toTypedArray(),
                feat("fighter", 4, FeatureIds.FEAT_ALERT),
            )
        val modernLevel1 =
            sheet(Edition2024, scores(15, 14, 10, 10, 10, 10), ChooseBackground("sage"), GainClassLevel("fighter"))
        val modernLevel5 =
            sheet(
                Edition2024,
                scores(15, 14, 10, 10, 10, 10),
                ChooseBackground("sage"),
                *levels("fighter", 5).toTypedArray(),
            )

        assertEquals(7, classic.initiative.value)
        assertEquals(4, modernLevel1.initiative.value)
        assertEquals(5, modernLevel5.initiative.value)
    }

    @Test
    fun jackOfAllTradesCoversInitiativeOnlyIn2014() {
        val bard = { edition: RulesEdition ->
            sheet(edition, scores(10, 14, 10, 10, 10, 13), *levels("bard", 2).toTypedArray())
        }

        val classic = bard(Edition2014)
        val modern = bard(Edition2024)

        assertEquals(3, classic.initiative.value)
        assertEquals(2, modern.initiative.value)
        listOf(classic, modern).forEach {
            assertEquals(CheckLine(ProficiencyLevel.Half, StatValue(1)), it.skills[Skill.Athletics])
        }
    }

    @Test
    fun remarkableAthleteRoundsUpOnPhysicalChecksIn2014Only() {
        val classic =
            sheet(
                Edition2014,
                scores(16, 14, 10, 10, 10, 10),
                *levels("fighter", 3).toTypedArray(),
                ChooseSubclass("fighter", "fighter:champion"),
                *levels("fighter", 4).toTypedArray(),
            )
        val modern =
            sheet(
                Edition2024,
                scores(16, 14, 10, 10, 10, 10),
                *levels("fighter", 3).toTypedArray(),
                ChooseSubclass("fighter", "fighter:champion"),
            )

        // Level 7: proficiency +3, half rounded up is +2.
        assertEquals(4, classic.initiative.value)
        assertEquals(CheckLine(ProficiencyLevel.Half, StatValue(5)), classic.skills[Skill.Athletics])
        assertEquals(CheckLine(ProficiencyLevel.None, StatValue(0)), classic.skills[Skill.Arcana])
        assertEquals(2, modern.initiative.value)
        assertEquals(CheckLine(ProficiencyLevel.None, StatValue(3)), modern.skills[Skill.Athletics])
    }

    @Test
    fun observantAddsFiveToPassivePerceptionAndInvestigationIn2014() {
        val sheet =
            sheet(
                Edition2014,
                scores(13, 10, 10, 10, 14, 10),
                *levels("fighter", 4).toTypedArray(),
                feat("fighter", 4, FeatureIds.FEAT_OBSERVANT),
            )

        assertEquals(17, sheet.passivePerception.value)
        assertEquals(15, sheet.passiveInvestigation.value)
        assertEquals(12, sheet.passiveInsight.value)
    }

    // Speed and carrying

    @Test
    fun unarmoredMovementGrowsWithMonkLevels() {
        val monk = { level: Int, equip: Equip ->
            sheet(Edition2014, scores(10, 13, 10, 10, 13, 10), *levels("monk", level).toTypedArray(), equip).speed.value
        }

        assertEquals(30, monk(1, Equip()))
        assertEquals(40, monk(2, Equip()))
        assertEquals(45, monk(6, Equip()))
        assertEquals(60, monk(18, Equip()))
        assertEquals(30, monk(6, Equip(shieldId = "shield")))
    }

    @Test
    fun fastMovementDoesNotWorkInHeavyArmour() {
        val barbarian = { equip: Equip ->
            sheet(
                Edition2014,
                scores(16, 10, 10, 10, 10, 10),
                *levels("barbarian", 5).toTypedArray(),
                equip,
            ).speed.value
        }

        assertEquals(40, barbarian(Equip()))
        assertEquals(30, barbarian(Equip(armorId = "plate")))
    }

    @Test
    fun dwarvesKeepTheirSpeedInHeavyArmour() {
        val sheet =
            sheet(
                Edition2014,
                scores(10, 10, 10, 10, 10, 10),
                ChooseSpecies("hill-dwarf"),
                GainClassLevel("fighter"),
                Equip(armorId = "plate"),
            )

        assertEquals(25, sheet.speed.value)
    }

    @Test
    fun powerfulBuildDoublesCarryingCapacity() {
        val sheet = sheet(Edition2024, scores(16, 10, 10, 10, 10, 10), ChooseSpecies("goliath"))

        assertEquals(480.0, sheet.carryingCapacity.value, 0.0)
        assertEquals(960.0, sheet.dragLiftPush.value, 0.0)
        assertEquals(35, sheet.speed.value)
    }

    // Registry

    @Test
    fun featuresWithoutAnEffectAreListedButChangeNothing() {
        val sheet =
            sheet(Edition2024, scores(10, 10, 10, 10, 10, 10), ChooseBackground("soldier"), GainClassLevel("fighter"))

        assertTrue(FeatureId("feat:savage-attacker") in sheet.features)
        assertEquals(10, sheet.armorClass.value)
    }

    @Test
    fun theRegistryCanBeExtended() {
        val savageArmor = FeatureEffect { listOf(RuleModifier.ArmorClassBonus(1)) }
        val engine =
            RulesEngine(
                Fixtures.catalog(Edition2024),
                CuratedEffects.registry + (FeatureId("feat:savage-attacker") to savageArmor),
            )

        val sheet =
            sheet(
                Edition2024,
                scores(10, 10, 10, 10, 10, 10),
                ChooseBackground("soldier"),
                GainClassLevel("fighter"),
                engine = engine,
            )

        assertEquals(11, sheet.armorClass.value)
    }

    @Test
    fun featuresAddAnAbilityOrTheProficiencyBonusToInitiative() {
        fun initiative(
            feature: FeatureId,
            charisma: Int = 14,
        ): Int {
            val fighter = Fixtures.fighter
            val first = fighter.progression[1] ?: Grants()
            val changed =
                fighter.copy(
                    progression = fighter.progression + (1 to first.copy(features = first.features + feature)),
                )
            val log = CharacterLog(Edition2014, listOf(scores(10, 14, 10, 16, 12, charisma), GainClassLevel("fighter")))
            return RulesEngine(RulesCatalog(classes = listOf(changed))).sheet(log).initiative.value
        }

        assertEquals(4, initiative(FeatureIds.INITIATIVE_CHARISMA))
        assertEquals(2, initiative(FeatureIds.INITIATIVE_CHARISMA, charisma = 8))
        assertEquals(5, initiative(FeatureIds.INITIATIVE_INTELLIGENCE))
        assertEquals(4, initiative(FeatureIds.INITIATIVE_PROFICIENCY))
        assertEquals(4, initiative(FeatureIds.SPECIES_HARE_TRIGGER))
        assertEquals(3, initiative(FeatureIds.RANGER_DREAD_AMBUSHER))
        assertEquals(3, initiative(FeatureIds.RANGER_DREADFUL_STRIKE))
    }
}
