package io.github.edocap2710.fiveeapp.core.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreRulesTest {
    @Test
    fun abilityModifiersFollowTheTableFrom1To30() {
        val expected =
            mapOf(
                1 to -5,
                2 to -4,
                3 to -4,
                8 to -1,
                9 to -1,
                10 to 0,
                11 to 0,
                12 to 1,
                15 to 2,
                20 to 5,
                30 to 10,
            )

        expected.forEach { (score, modifier) -> assertEquals("score $score", modifier, abilityModifier(score)) }
    }

    @Test
    fun proficiencyBonusRisesEveryFourLevels() {
        val byLevel = (1..20).map(::proficiencyBonus)

        assertEquals(List(4) { 2 } + List(4) { 3 } + List(4) { 4 } + List(4) { 5 } + List(4) { 6 }, byLevel)
    }

    @Test(expected = IllegalArgumentException::class)
    fun proficiencyBonusRejectsLevelsOutsideOneToTwenty() {
        proficiencyBonus(21)
    }

    @Test
    fun proficiencyLevelsAddNoneHalfOnceOrTwiceTheBonus() {
        assertEquals(0, ProficiencyLevel.None.bonus(3))
        assertEquals(1, ProficiencyLevel.Half.bonus(3))
        assertEquals(2, ProficiencyLevel.Half.bonus(3, roundHalfUp = true))
        assertEquals(3, ProficiencyLevel.Proficient.bonus(3))
        assertEquals(6, ProficiencyLevel.Expertise.bonus(3))
    }

    @Test
    fun everySkillAndAbilityIdRoundTrips() {
        Skill.entries.forEach { assertEquals(it, Skill.fromId(it.id)) }
        Ability.entries.forEach { assertEquals(it, Ability.fromId(it.id)) }
        assertNull(Skill.fromId("thieves-tools"))
        assertEquals(18, Skill.entries.size)
    }

    @Test
    fun skillsUseTheirAbility() {
        assertEquals(Ability.Strength, Skill.Athletics.ability)
        assertEquals(Ability.Dexterity, Skill.SleightOfHand.ability)
        assertEquals(Ability.Intelligence, Skill.Investigation.ability)
        assertEquals(Ability.Wisdom, Skill.Insight.ability)
        assertEquals(Ability.Charisma, Skill.Performance.ability)
    }

    @Test
    fun abilityRequirementNeedsOneAlternativeInFull() {
        val paladin = AbilityRequirement.allOf(Ability.Strength to 13, Ability.Charisma to 13)
        val fighter = AbilityRequirement.anyOf(Ability.Strength to 13, Ability.Dexterity to 13)

        assertTrue(paladin.isMetBy(AbilityScores.of(13, 8, 10, 10, 10, 13)))
        assertFalse(paladin.isMetBy(AbilityScores.of(15, 8, 10, 10, 10, 12)))
        assertTrue(fighter.isMetBy(AbilityScores.of(8, 13, 10, 10, 10, 10)))
        assertFalse(fighter.isMetBy(AbilityScores.of(12, 12, 10, 10, 10, 10)))
        assertTrue(AbilityRequirement.None.isMetBy(AbilityScores.all(3)))
    }

    @Test
    fun hitDiceAverageIsHalfPlusOne() {
        assertEquals(listOf(4, 5, 6, 7), HitDie.entries.map { it.average })
    }

    @Test
    fun carryingCapacityScalesWithSize() {
        assertEquals(CarryingLimits(225.0, 450.0), CarryingCapacity.of(15, Size.Medium))
        assertEquals(CarryingLimits(225.0, 450.0), CarryingCapacity.of(15, Size.Small))
        assertEquals(CarryingLimits(82.5, 165.0), CarryingCapacity.of(11, Size.Tiny))
        assertEquals(CarryingLimits(450.0, 900.0), CarryingCapacity.of(15, Size.Large))
        assertEquals(CarryingLimits(900.0, 1800.0), CarryingCapacity.of(15, Size.Huge))
        assertEquals(CarryingLimits(1800.0, 3600.0), CarryingCapacity.of(15, Size.Gargantuan))
        assertEquals(Size.Gargantuan, CarryingCapacity.largerSize(Size.Gargantuan))
    }
}
