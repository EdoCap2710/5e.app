package io.github.edocap2710.fiveeapp.feature.characters.details

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SuggestedTextTest {
    private val suggestions = listOf("Brave.", "Kind.", "Curious.", "Quiet.")

    private fun text(
        value: String,
        count: Int = 1,
    ) = SuggestedText(value, suggestions, count)

    @Test
    fun aSuggestionLandsInTheFieldAndTheNextOneTakesItsPlace() {
        assertEquals("Kind.", text("").toggled("Kind."))
        assertEquals("Brave.", text("Kind.").toggled("Brave."))
        assertEquals("", text("Kind.").toggled("Kind."))
    }

    @Test
    fun twoPersonalityTraitsStayTogether() {
        assertEquals("Kind.\nBrave.", text("Kind.", count = 2).toggled("Brave."))
        assertEquals("Brave.\nQuiet.", text("Kind.\nBrave.", count = 2).toggled("Quiet."))
    }

    @Test
    fun whatThePlayerWroteIsNeverReplaced() {
        assertEquals("Kind, mostly.\nBrave.", text("Kind, mostly.").toggled("Brave."))
        assertEquals("My own words\n\nmore\nQuiet.", text("My own words\nKind.\n\nmore\n").toggled("Quiet."))
        val rolled = text("My own words\nKind.").rolled(Random(1))
        assertTrue(rolled, rolled.startsWith("My own words\n"))
        assertEquals(2, rolled.lines().size)
    }

    @Test
    fun aRollNeverGivesWhatIsAlreadyThere() {
        repeat(50) { seed ->
            assertTrue(text("Kind.").rolled(Random(seed)) in suggestions - "Kind.")
            val two = text("Kind.\nBrave.", count = 2).rolled(Random(seed)).lines()
            assertEquals(setOf("Curious.", "Quiet."), two.toSet())
        }
    }

    @Test
    fun aRollAmongFewSuggestionsStillGivesDifferentOnes() {
        val few = SuggestedText("A", listOf("A", "B"), count = 2).rolled(Random(1)).lines()
        assertEquals(setOf("A", "B"), few.toSet())
        assertEquals("A", SuggestedText("A", listOf("A"), count = 1).rolled(Random(1)))
    }
}
