package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsesTextTest {
    private val numbers =
        UsesNumbers(
            proficiencyBonus = 4,
            modifiers =
                mapOf(
                    Ability.Wisdom to 3,
                    Ability.Charisma to -1,
                ),
        )

    private fun read(text: String) = UsesText.read(text, numbers)

    @Test
    fun aNumberOfTimesIsCountedWithTheCharactersNumbers() {
        val text =
            "You can use this feature a number of times equal to your %s, " +
                "and you regain all expended uses when you finish a %s."

        assertEquals(Uses(4), read(text.format("Proficiency Bonus", "Long Rest")))
        assertEquals(Uses(3, Uses.ALL), read(text.format("Wisdom modifier (minimum of once)", "Short or Long Rest")))
        assertEquals(Uses(1), read(text.format("Charisma modifier (minimum of once)", "long rest")))
    }

    @Test
    fun someUsesComeBackOnAShortRest() {
        val text =
            "You can use it twice. You regain one expended use when you finish a Short Rest, " +
                "and you regain all expended uses when you finish a Long Rest."

        assertEquals(Uses(2, 1), read(text))
    }

    @Test
    fun onceUntilARest() {
        val long = Uses(1)
        val short = Uses(1, Uses.ALL)

        assertEquals(long, read("Once you use this feature, you can't use it again until you finish a Long Rest."))
        assertEquals(short, read("Once you do so, you can’t do so again until you finish a short or long rest."))
        assertEquals(short, read("You must finish a short or long rest before you can use this feature again."))
        assertEquals(long, read("You regain the ability to do so when you finish a long rest."))
    }

    @Test
    fun whatIsNoLimitOfTheCharacterIsLeftOut() {
        assertNull(
            read("The creature can't regain hit points from this feat again until it finishes a short or long rest."),
        )
        assertNull(read("If it succeeds, you can't use this feature on it again until you finish a long rest."))
        assertNull(read("Whenever you finish a Long Rest, you can change your choice."))
        assertNull(read("You can use this feature a number of times equal to your Proficiency Bonus each turn."))
    }
}
