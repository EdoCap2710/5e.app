package io.github.edocap2710.fiveeapp.feature.characters.builder

import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BuilderModelTest {
    private val threeAbilities = setOf(Ability.Strength, Ability.Dexterity, Ability.Constitution)

    @Test
    fun theStandardArraySwapsValuesSoItStaysLegal() {
        val draft = AbilityDraft().withStandard(Ability.Charisma, 15)

        assertEquals(15, draft.standard[Ability.Charisma])
        assertEquals(8, draft.standard[Ability.Strength])
    }

    @Test
    fun pointBuyStopsAtTheBudgetAndTheRange() {
        var draft = AbilityDraft(AbilityScoreMethod.PointBuy)
        listOf(Ability.Strength, Ability.Dexterity, Ability.Constitution, Ability.Wisdom).forEach { ability ->
            repeat(9) { draft = draft.withPointBuy(ability, 1) }
        }

        assertEquals(0, draft.pointsLeft)
        assertEquals(15, draft.pointBuy[Ability.Constitution])
        assertEquals(8, draft.pointBuy[Ability.Wisdom])
        assertEquals(8, draft.withPointBuy(Ability.Wisdom, -1).pointBuy[Ability.Wisdom])
    }

    @Test
    fun restoredRollsShowOnlyTheirTotals() {
        val scores = AbilityScores.of(16, 14, 13, 9, 11, 7)

        val draft = AbilityDraft.of(Decision.SetAbilityScores(AbilityScoreMethod.Rolled, scores))

        assertEquals(scores, draft.scores())
        assertTrue(draft.rolls.all { it.dice.isEmpty() })
    }

    @Test
    fun oneToThreeTakesAllThreeAbilitiesOrThreePicked() {
        val ones = IncreaseDraft(IncreaseMode.ThreeTimesPlusOne)
        assertEquals(threeAbilities.associateWith { 1 }, ones.increases(threeAbilities))

        val all = Ability.entries.toSet()
        assertNull(ones.increases(all))
        val picked = threeAbilities.fold(ones) { draft, ability -> draft.withOne(ability) }
        assertEquals(threeAbilities.associateWith { 1 }, picked.increases(all))
        assertEquals(picked, picked.withOne(Ability.Wisdom))
    }

    @Test
    fun aSinglePickIsReplacedAndAFullChoiceIgnoresMore() {
        assertEquals(listOf("b"), toggled(listOf("a"), "b", count = 1))
        assertEquals(listOf("a", "b"), toggled(listOf("a", "b"), "c", count = 2))
        assertEquals(listOf("b"), toggled(listOf("a", "b"), "a", count = 2))
    }
}
