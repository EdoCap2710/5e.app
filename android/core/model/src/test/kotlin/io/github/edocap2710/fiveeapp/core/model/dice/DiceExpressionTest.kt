package io.github.edocap2710.fiveeapp.core.model.dice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiceExpressionTest {
    private fun parse(text: String): DiceExpression =
        requireNotNull(DiceExpression.parseOrNull(text)) { "not parsed: $text" }

    @Test
    fun parsesTheContractGrammar() {
        assertEquals(
            listOf(DiceTerm.Dice(2, 6), DiceTerm.Constant(3)),
            parse("2d6+3").terms,
        )
        assertEquals(
            listOf(DiceTerm.Dice(1, 20), DiceTerm.Constant(1, negative = true)),
            parse("1d20-1").terms,
        )
        assertEquals(listOf(DiceTerm.Constant(7)), parse("7").terms)
    }

    @Test
    fun parsesMultipleDiceTermsWithSigns() {
        assertEquals(
            listOf(DiceTerm.Dice(2, 6), DiceTerm.Dice(1, 4, negative = true), DiceTerm.Dice(1, 8)),
            parse("2d6-1d4+1d8").terms,
        )
    }

    @Test
    fun parsesLeniently() {
        assertEquals("1d20+5", parse(" D20 + 5 ").toString())
        assertEquals("1d8", parse("d8").toString())
        assertEquals(listOf(DiceTerm.Constant(4, negative = true)), parse("-4").terms)
    }

    @Test
    fun normalisedTextRoundTrips() {
        listOf("1d20", "8d6", "2d6+3", "1d20-1", "3d8+1d6+2", "4d6kh3", "2d20kl1+5").forEach {
            assertEquals(it, parse(it).toString())
        }
    }

    @Test
    fun keepAndDropModifiers() {
        assertEquals(Keep(highest = true, count = 3), (parse("4d6kh3").terms.single() as DiceTerm.Dice).keep)
        assertEquals(Keep(highest = false, count = 1), (parse("2d20kl").terms.single() as DiceTerm.Dice).keep)
        assertEquals(Keep(highest = true, count = 1), (parse("2d20k").terms.single() as DiceTerm.Dice).keep)
    }

    @Test
    fun dropIsNormalisedToTheEquivalentKeep() {
        assertEquals("4d6kh3", parse("4d6dl1").toString())
        assertEquals("4d6kl3", parse("4d6dh1").toString())
        assertEquals("5d10kh2", parse("5d10dl3").toString())
    }

    @Test
    fun rejectsInvalidInput() {
        listOf(
            "",
            "abc",
            "2d",
            "d",
            "2d0",
            "0d6",
            "2d6+",
            "+",
            "2d6*3",
            "2d6/2",
            "(1d6+1)",
            "summonSpellLevel",
            "4d6kh5",
            "4d6kh0",
            "4d6dl4",
            "4d6d",
            "2d6kx",
            "1d1000000",
            "999d6",
            "99999999d6",
            "99999999",
        ).forEach { assertNull("should reject '$it'", DiceExpression.parseOrNull(it)) }
    }

    @Test
    fun acceptsTheLimits() {
        assertNotNull(DiceExpression.parseOrNull("${MAX_DICE_PER_TERM}d$MAX_FACES"))
        assertNull(DiceExpression.parseOrNull("${MAX_DICE_PER_TERM + 1}d6"))
        assertNull(DiceExpression.parseOrNull("1d${MAX_FACES + 1}"))
    }

    @Test
    fun minimumAndMaximum() {
        parse("2d6+3").let {
            assertEquals(5, it.minimum)
            assertEquals(15, it.maximum)
        }
        parse("1d20-1d4").let {
            assertEquals(1 - 4, it.minimum)
            assertEquals(20 - 1, it.maximum)
        }
        parse("4d6kh3").let {
            assertEquals(3, it.minimum)
            assertEquals(18, it.maximum)
        }
    }

    @Test
    fun advantageRollsTwoD20KeepingTheHigher() {
        assertEquals("2d20kh1+7", parse("1d20+7").withAdvantage(Advantage.Advantage).toString())
        assertEquals("2d20kl1+7", parse("1d20+7").withAdvantage(Advantage.Disadvantage).toString())
        assertEquals("1d20+7", parse("1d20+7").withAdvantage(Advantage.None).toString())
    }

    @Test
    fun advantageLeavesOtherExpressionsAlone() {
        assertFalse(parse("8d6").supportsAdvantage)
        assertEquals("8d6", parse("8d6").withAdvantage(Advantage.Advantage).toString())
        assertEquals("2d20kh1", parse("2d20kh1").withAdvantage(Advantage.Disadvantage).toString())
        assertTrue(parse("1d20+3").supportsAdvantage)
    }

    @Test
    fun plusMergesDiceOfTheSameSize() {
        assertEquals("10d6", parse("8d6").plus(parse("1d6"), times = 2).toString())
        assertEquals("8d6+1d8", parse("8d6").plus(parse("1d8")).toString())
        assertEquals("3d6+3", parse("2d6+3").plus(parse("1d6")).toString())
    }

    @Test
    fun plusDoesNotMergeKeptOrSubtractedDice() {
        assertEquals("4d6kh3+1d6", parse("4d6kh3").plus(parse("1d6")).toString())
        assertEquals("1d8-1d6+1d6", parse("1d8-1d6").plus(parse("1d6")).toString())
    }
}
