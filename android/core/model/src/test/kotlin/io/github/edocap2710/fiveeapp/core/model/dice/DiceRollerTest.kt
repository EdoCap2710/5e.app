package io.github.edocap2710.fiveeapp.core.model.dice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** A [DieRoller] that returns the scripted values in order and records the dice asked for. */
internal class ScriptedDieRoller(
    vararg values: Int,
) : DieRoller {
    private val queue = ArrayDeque(values.toList())
    val faces = mutableListOf<Int>()

    override fun roll(faces: Int): Int {
        this.faces += faces
        return queue.removeFirst()
    }
}

internal fun expression(text: String): DiceExpression = requireNotNull(DiceExpression.parseOrNull(text))

class DiceRollerTest {
    @Test
    fun sumsDiceAndConstants() {
        val die = ScriptedDieRoller(4, 6)
        val result = DiceRoller(die).roll(expression("2d6+3"))

        assertEquals(listOf(6, 6), die.faces)
        assertEquals(listOf(4, 6), result.dice.map { it.value })
        assertEquals(13, result.sum)
        assertEquals(13, result.total)
    }

    @Test
    fun subtractsNegativeTerms() {
        val result = DiceRoller(ScriptedDieRoller(15, 3)).roll(expression("1d20-1d4-2"))

        assertEquals(15 - 3 - 2, result.total)
        assertEquals(listOf(15, -3, -2), result.terms.map { it.subtotal })
    }

    @Test
    fun multipliesTheSum() {
        val result = DiceRoller(ScriptedDieRoller(2, 5)).roll(expression("2d6"), multiplier = 1000)

        assertEquals(7, result.sum)
        assertEquals(7000, result.total)
    }

    @Test
    fun keepHighestDropsTheLowestDice() {
        val result = DiceRoller(ScriptedDieRoller(2, 6, 3, 5)).roll(expression("4d6kh3"))

        assertEquals(listOf(false, true, true, true), result.dice.map { it.kept })
        assertEquals(6 + 3 + 5, result.total)
    }

    @Test
    fun keepLowestDropsTheHighestDice() {
        val result = DiceRoller(ScriptedDieRoller(19, 4)).roll(expression("2d20kl1"))

        assertEquals(listOf(false, true), result.dice.map { it.kept })
        assertEquals(4, result.total)
    }

    @Test
    fun dropLowestEqualsKeepHighest() {
        val result = DiceRoller(ScriptedDieRoller(1, 2, 3, 4)).roll(expression("4d6dl1"))

        assertEquals(9, result.total)
        assertEquals(listOf(false, true, true, true), result.dice.map { it.kept })
    }

    @Test
    fun tiesKeepExactlyTheRequestedNumberOfDice() {
        val result = DiceRoller(ScriptedDieRoller(4, 4, 4)).roll(expression("3d6kh2"))

        assertEquals(2, result.dice.count { it.kept })
        assertEquals(8, result.total)
    }

    @Test
    fun keepAppliesPerTerm() {
        val result = DiceRoller(ScriptedDieRoller(1, 6, 3)).roll(expression("2d6kh1+1d8"))

        assertEquals(6 + 3, result.total)
    }

    @Test
    fun randomRollerStaysInRangeAndReachesBothEnds() {
        val roller = RandomDieRoller(Random(42))
        val values = List(2000) { roller.roll(6) }

        assertTrue(values.all { it in 1..6 })
        assertEquals(setOf(1, 2, 3, 4, 5, 6), values.toSet())
    }

    @Test
    fun seededRandomRollerIsReproducible() {
        val first = DiceRoller(RandomDieRoller(Random(7))).roll(expression("8d6"))
        val second = DiceRoller(RandomDieRoller(Random(7))).roll(expression("8d6"))

        assertEquals(first, second)
    }

    @Test
    fun totalAlwaysStaysWithinTheExpressionBounds() {
        val roller = DiceRoller(RandomDieRoller(Random(1)))
        listOf("2d6+3", "1d20-1d4", "4d6kh3", "2d20kl1+5", "8d6").map(::expression).forEach { expression ->
            repeat(500) {
                val total = roller.roll(expression).total
                assertTrue("$expression rolled $total", total in expression.minimum..expression.maximum)
            }
        }
    }
}
