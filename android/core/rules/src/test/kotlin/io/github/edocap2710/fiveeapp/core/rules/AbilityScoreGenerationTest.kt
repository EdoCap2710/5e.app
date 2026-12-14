package io.github.edocap2710.fiveeapp.core.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AbilityScoreGenerationTest {
    @Test
    fun standardArrayMatchesInAnyOrder() {
        assertTrue(StandardArray.matches(AbilityScores.of(8, 10, 12, 13, 14, 15)))
        assertFalse(StandardArray.matches(AbilityScores.of(15, 15, 13, 12, 10, 8)))
    }

    @Test
    fun pointBuyCostsFollowThePlayersHandbookTable() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 7, 9), (8..15).map { PointBuy.cost(it) })
        assertNull(PointBuy.cost(7))
        assertNull(PointBuy.cost(16))
    }

    @Test
    fun threeFifteensAndThreeEightsSpendExactlyTheBudget() {
        assertEquals(27, PointBuy.totalCost(AbilityScores.of(15, 15, 15, 8, 8, 8)))
    }

    @Test
    fun totalCostIsNullWhenAScoreCannotBeBought() {
        assertNull(PointBuy.totalCost(AbilityScores.of(16, 8, 8, 8, 8, 8)))
    }

    @Test
    fun fourD6DropsTheLowestDie() {
        val dice = ArrayDeque(listOf(6, 1, 4, 5))
        val roll = FourD6DropLowest.roll { dice.removeFirst() }

        assertEquals(listOf(6, 1, 4, 5), roll.dice)
        assertEquals(1, roll.dropped)
        assertEquals(15, roll.total)
    }

    @Test
    fun aSetHasSixRollsOfFourD6() {
        var calls = 0
        val set =
            FourD6DropLowest.rollSet { sides ->
                assertEquals(6, sides)
                calls++
                3
            }

        assertEquals(24, calls)
        assertEquals(List(6) { 9 }, set.map { it.total })
    }

    @Test
    fun randomRollerStaysWithinTheDie() {
        val roller = DiceRoller.from(kotlin.random.Random(42))

        repeat(200) { assertTrue(roller.roll(6) in 1..6) }
    }
}
