package io.github.edocap2710.fiveeapp.core.model.dice

import io.github.edocap2710.fiveeapp.core.model.body.DiceScale
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceRollRequestTest {
    private fun span(
        expression: String?,
        mode: String? = null,
        multiplier: Int? = null,
        alternatives: List<String> = emptyList(),
        target: Int? = null,
        scale: DiceScale? = null,
    ) = Inline.Dice(
        content = listOf(Inline.Text(expression.orEmpty())),
        expression = expression,
        multiplier = multiplier,
        alternatives = alternatives,
        mode = mode,
        target = target,
        scale = scale,
    )

    private fun roll(
        request: DiceRollRequest,
        vararg dice: Int,
    ): DiceOutcome = requireNotNull(request.roll(DiceRoller(ScriptedDieRoller(*dice))))

    @Test
    fun rollsTheSpanExpression() {
        val outcome = roll(DiceRollRequest(span("8d6")), 1, 2, 3, 4, 5, 6, 1, 1)

        assertEquals(23, outcome.result.total)
        assertEquals(8, outcome.result.dice.size)
        assertNull(outcome.natural)
        assertNull(outcome.success)
    }

    @Test
    fun spanWithoutExpressionIsNotRollable() {
        val request = DiceRollRequest(span(null))

        assertFalse(request.isRollable)
        assertNull(request.roll(DiceRoller()))
    }

    @Test
    fun unparsableExpressionIsNotRollable() {
        assertFalse(DiceRollRequest(span("2d6*3")).isRollable)
    }

    @Test
    fun appliesTheMultiplier() {
        val outcome = roll(DiceRollRequest(span("2d6", multiplier = 1000)), 3, 4)

        assertEquals(7, outcome.result.sum)
        assertEquals(7000, outcome.result.total)
    }

    @Test
    fun alternativesAreVariants() {
        val request = DiceRollRequest(span("1d12", alternatives = listOf("1d20")))

        assertEquals(listOf("1d12", "1d20"), request.variants.map { it.toString() })
        assertEquals("1d20", request.copy(variant = 1).expression.toString())
    }

    @Test
    fun outOfRangeVariantFallsBackToTheFirst() {
        assertEquals("1d12", DiceRollRequest(span("1d12"), variant = 5).expression.toString())
    }

    @Test
    fun d20SpanReportsTheNaturalRoll() {
        val outcome = roll(DiceRollRequest(span("1d20+7", mode = "d20")), 20)

        assertEquals(27, outcome.result.total)
        assertEquals(20, outcome.natural)
        assertTrue(outcome.isNatural20)
        assertFalse(outcome.isNatural1)
    }

    @Test
    fun naturalOneIsAFumble() {
        val outcome = roll(DiceRollRequest(span("1d20+7", mode = "d20")), 1)

        assertTrue(outcome.isNatural1)
        assertEquals(8, outcome.result.total)
    }

    @Test
    fun advantageKeepsTheHigherD20() {
        val request = DiceRollRequest(span("1d20+5", mode = "d20"), advantage = Advantage.Advantage)
        val outcome = roll(request, 4, 17)

        assertTrue(request.canAdvantage)
        assertEquals("2d20kh1+5", request.expression.toString())
        assertEquals(22, outcome.result.total)
        assertEquals(17, outcome.natural)
        assertEquals(listOf(false, true), outcome.result.dice.map { it.kept })
    }

    @Test
    fun disadvantageKeepsTheLowerD20() {
        val outcome = roll(DiceRollRequest(span("1d20+5", mode = "d20"), advantage = Advantage.Disadvantage), 4, 17)

        assertEquals(9, outcome.result.total)
        assertEquals(4, outcome.natural)
    }

    @Test
    fun advantageIsOnlyOfferedForD20Spans() {
        assertFalse(DiceRollRequest(span("1d20+5")).canAdvantage)
        assertFalse(DiceRollRequest(span("8d6", mode = "d20")).canAdvantage)
        assertEquals("1d20+5", DiceRollRequest(span("1d20+5"), advantage = Advantage.Advantage).expression.toString())
    }

    @Test
    fun chanceSucceedsAtOrBelowTheTarget() {
        val request = DiceRollRequest(span("1d100", mode = "chance", target = 25))

        assertEquals(true, roll(request, 25).success)
        assertEquals(false, roll(request, 26).success)
    }

    @Test
    fun rechargeSucceedsAtOrAboveTheTarget() {
        val request = DiceRollRequest(span("1d6", mode = "recharge", target = 5))

        assertEquals(true, roll(request, 5).success)
        assertEquals(false, roll(request, 4).success)
    }

    @Test
    fun chanceWithoutTargetHasNoVerdict() {
        assertNull(roll(DiceRollRequest(span("1d100", mode = "chance")), 10).success)
    }

    @Test
    fun scalingSpanOffersLevelsAndRollsBasePlusSteps() {
        val scale = DiceScale(base = "8d6", levels = listOf(3, 4, 5, 6), step = "1d6")
        val request = DiceRollRequest(span("1d6", scale = scale))

        assertEquals(listOf(3, 4, 5, 6), request.levels)
        assertEquals("1d6", request.expression.toString())
        assertEquals("8d6", request.copy(level = 3).expression.toString())
        assertEquals("9d6", request.copy(level = 4).expression.toString())
        assertEquals("11d6", request.copy(level = 6).expression.toString())
    }

    @Test
    fun levelOutsideTheScaleRollsTheSpanExpression() {
        val scale = DiceScale(base = "8d6", levels = listOf(4, 5), step = "1d6")

        assertEquals("1d6", DiceRollRequest(span("1d6", scale = scale), level = 9).expression.toString())
    }

    @Test
    fun brokenScaleIsIgnored() {
        val scale = DiceScale(base = "PB", levels = listOf(4), step = "1d6")
        val request = DiceRollRequest(span("1d6", scale = scale))

        assertTrue(request.levels.isEmpty())
        assertNotNull(request.expression)
    }

    @Test
    fun cantripScalingAddsOneStepPerTier() {
        val scale = DiceScale(base = "1d10", levels = listOf(5, 11, 17), step = "1d10")

        assertEquals("2d10", DiceRollRequest(span("1d10", scale = scale), level = 11).expression.toString())
    }
}
