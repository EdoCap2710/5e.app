package io.github.edocap2710.fiveeapp.core.rules

import io.github.edocap2710.fiveeapp.core.rules.RuleModifier.SpecialSpeed
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier.SpeedBonus
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2014
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition.Edition2024
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode.Burrow
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode.Climb
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode.Fly
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode.Swim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Climbing, flying, swimming and burrowing speeds beside the walking speed. */
class SpeedsTest {
    private val plate = Armor("item:plate armor|phb", ArmorCategory.Heavy, 18, strengthRequirement = 15)
    private val picksOf = { feature: FeatureId -> ChoiceId("${feature.value}#option") }

    private fun evaluate(
        feature: FeatureId? = null,
        level: Int = 1,
        edition: RulesEdition = Edition2024,
        picks: List<String> = emptyList(),
        species: List<RuleModifier> = emptyList(),
        items: List<RuleModifier> = emptyList(),
        armored: Boolean = false,
        strength: Int = 10,
        overrides: Map<StatKey, Int> = emptyMap(),
    ): CharacterSheet {
        val choices =
            listOfNotNull(
                feature?.takeIf { picks.isNotEmpty() }?.let { ChoiceDefinition(picksOf(it), ChoiceKind.Other) },
            )
        val definition =
            ClassDefinition(
                "class",
                HitDie.D8,
                Grants(armor = setOf(ArmorTraining.Heavy), features = listOfNotNull(feature), choices = choices),
            )
        val catalog =
            RulesCatalog(
                classes = listOf(definition),
                species = listOf(SpeciesDefinition("species", effect = { species })),
                armor = listOf(plate),
                items = listOf(ItemDefinition("item:boots", effect = { items })),
            )
        val lines =
            listOf(
                InventoryLine(1, "item:boots", inUse = true),
                InventoryLine(2, plate.id, inUse = armored),
            )
        val decisions =
            listOf(Fixtures.scores(strength, 10, 10, 10, 10, 10), Decision.ChooseSpecies("species")) +
                Fixtures.levels("class", level) +
                listOfNotNull(feature?.takeIf { picks.isNotEmpty() }?.let { Decision.MakeChoice(picksOf(it), picks) }) +
                Decision.SetInventory(Inventory(lines)) +
                overrides.map { (key, value) -> Decision.Override(key, value) }
        return RulesEngine(catalog).sheet(CharacterLog(edition, decisions))
    }

    private val CharacterSheet.speeds get() = specialSpeeds.mapValues { it.value.value }

    @Test
    fun whoHasNoOtherSpeedShowsNone() {
        assertTrue(evaluate().specialSpeeds.isEmpty())
    }

    @Test
    fun aSpeedWithFeetOfItsOwnTakesTheBonusesToSpeed() {
        val wings = listOf(SpecialSpeed(Fly, 50))
        assertEquals(mapOf(Fly to 50), evaluate(species = wings).speeds)
        val fast = evaluate(species = wings, items = listOf(SpeedBonus(10)))
        assertEquals(40, fast.speed.value)
        assertEquals(mapOf(Fly to 60), fast.speeds)
    }

    @Test
    fun aBonusToWalkingLeavesTheOthers() {
        val sheet = evaluate(species = listOf(SpecialSpeed(Fly, 50)), items = listOf(SpeedBonus(10, emptySet())))
        assertEquals(40, sheet.speed.value)
        assertEquals(mapOf(Fly to 50), sheet.speeds)
    }

    @Test
    fun aSpeedEqualToWalkingFollowsItOnce() {
        val fins = listOf(SpecialSpeed(Swim))
        assertEquals(mapOf(Swim to 40), evaluate(species = fins, items = listOf(SpeedBonus(10))).speeds)
        val corrected = evaluate(species = fins, overrides = mapOf(StatKey.Speed to 45))
        assertEquals(mapOf(Swim to 45), corrected.speeds)
    }

    @Test
    fun theBestOfSeveralSpeedsCounts() {
        val sheet =
            evaluate(
                species = listOf(SpecialSpeed(Climb, 20), SpecialSpeed(Swim, 60)),
                items = listOf(SpecialSpeed(Climb), SpecialSpeed(Swim, 40)),
            )
        assertEquals(mapOf(Climb to 30, Swim to 60), sheet.speeds)
    }

    @Test
    fun heavyArmorWithoutTheStrengthSlowsEverySpeed() {
        val modes = listOf(SpecialSpeed(Fly, 50), SpecialSpeed(Climb))
        val weak = evaluate(species = modes, armored = true)
        assertEquals(20, weak.speed.value)
        assertEquals(mapOf(Climb to 20, Fly to 40), weak.speeds)
        assertEquals(mapOf(Climb to 30, Fly to 50), evaluate(species = modes, armored = true, strength = 15).speeds)
    }

    @Test
    fun aSpeedCanBeCorrectedByHandAndStaysWhenItsSourceGoes() {
        val key = StatKey.SpecialSpeed(Fly)
        val corrected = evaluate(species = listOf(SpecialSpeed(Fly, 50)), overrides = mapOf(key to 70))
        assertEquals(StatValue(50, 70), corrected.specialSpeeds[Fly])
        assertEquals(StatValue(0, 70), evaluate(overrides = mapOf(key to 70)).specialSpeeds[Fly])
    }

    @Test
    fun rovingRaisesSpeedAndGivesClimbingAndSwimmingAtThatSpeed() {
        val ranger = evaluate(FeatureIds.RANGER_ROVING)
        assertEquals(40, ranger.speed.value)
        assertEquals(mapOf(Climb to 40, Swim to 40), ranger.speeds)
        val armored = evaluate(FeatureIds.RANGER_ROVING, armored = true, strength = 15)
        assertEquals(30, armored.speed.value)
        assertEquals(mapOf(Climb to 30, Swim to 30), armored.speeds)
        val classic = evaluate(FeatureIds.RANGER_DEFT_EXPLORER_ROVING, edition = Edition2014)
        assertEquals(35, classic.speed.value)
        assertEquals(mapOf(Climb to 35, Swim to 35), classic.speeds)
    }

    @Test
    fun bonusesToSpeedAreForEverySpeedUnlessTheTextSaysWalking() {
        fun speeds(
            feature: FeatureId,
            edition: RulesEdition,
        ) = evaluate(feature, edition = edition, species = listOf(SpecialSpeed(Fly, 50))).let {
            it.speed.value to it.speeds.getValue(Fly)
        }
        assertEquals(40 to 50, speeds(FeatureIds.PALADIN_AURA_OF_ALACRITY, Edition2014))
        assertEquals(40 to 60, speeds(FeatureIds.PALADIN_AURA_OF_ALACRITY, Edition2024))
        assertEquals(60 to 80, speeds(FeatureIds.FEAT_BOON_OF_SPEED, Edition2024))
        assertEquals(35 to 55, speeds(FeatureIds.FEAT_MARK_OF_PASSAGE, Edition2024))
        assertEquals(35 to 55, speeds(FeatureIds.FEAT_TRANSMUTED_ANATOMY, Edition2024))
        assertEquals(35 to 50, speeds(FeatureIds.FEAT_SQUAT_NIMBLENESS, Edition2014))
    }

    @Test
    fun superiorMobilityHelpsClimbingAndSwimmingButNotFlying() {
        val species = listOf(SpecialSpeed(Climb, 20), SpecialSpeed(Fly, 30), SpecialSpeed(Burrow, 20))
        val scout = evaluate(FeatureIds.ROGUE_SUPERIOR_MOBILITY, species = species, edition = Edition2014)
        assertEquals(40, scout.speed.value)
        assertEquals(mapOf(Burrow to 20, Climb to 30, Fly to 30), scout.speeds)
    }

    @Test
    fun aspectOfTheWildsGoesByTheAnimal() {
        val feature = FeatureIds.BARBARIAN_ASPECT_OF_THE_WILDS
        assertEquals(mapOf(Climb to 30), evaluate(feature, picks = listOf("Panther")).speeds)
        assertEquals(mapOf(Swim to 30), evaluate(feature, picks = listOf("Salmon")).speeds)
        assertTrue(evaluate(feature, picks = listOf("Owl")).speeds.isEmpty())
    }

    @Test
    fun theSeaStormSoulSwimsFromLevelSix() {
        val feature = FeatureIds.BARBARIAN_STORM_HERALD
        assertTrue(evaluate(feature, level = 5, picks = listOf("Sea")).speeds.isEmpty())
        assertEquals(mapOf(Swim to 30), evaluate(feature, level = 6, picks = listOf("Sea")).speeds)
        assertTrue(evaluate(feature, level = 6, picks = listOf("Tundra")).speeds.isEmpty())
    }

    @Test
    fun otherFeaturesGiveTheirSpeed() {
        val expected =
            mapOf(
                FeatureIds.ROGUE_SECOND_STORY_WORK to mapOf(Climb to 30),
                FeatureIds.DRUID_AQUATIC_AFFINITY to mapOf(Swim to 30),
                FeatureIds.SORCERER_WIND_SOUL to mapOf(Fly to 60),
                FeatureIds.WARLOCK_GIFT_OF_THE_DEPTHS to mapOf(Swim to 30),
                FeatureIds.WARLOCK_GIFT_OF_THE_SEA to mapOf(Swim to 40),
                FeatureIds.FEAT_CHILD_OF_THE_SEA to mapOf(Swim to 30),
                FeatureIds.FEAT_ATHLETE to mapOf(Climb to 30),
            )
        assertEquals(expected, expected.mapValues { evaluate(it.key).speeds })
        assertTrue(evaluate(FeatureIds.FEAT_ATHLETE, edition = Edition2014).speeds.isEmpty())
    }
}
