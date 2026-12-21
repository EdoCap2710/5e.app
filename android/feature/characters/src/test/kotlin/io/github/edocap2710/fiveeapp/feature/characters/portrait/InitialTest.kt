package io.github.edocap2710.fiveeapp.feature.characters.portrait

import org.junit.Assert.assertEquals
import org.junit.Test

class InitialTest {
    @Test
    fun theFirstLetterStandsForTheCharacter() {
        assertEquals("N", initialOf("nim"))
        assertEquals("É", initialOf("“élan” the Quick"))
        assertEquals("7", initialOf("7 of Nine"))
        assertEquals("🐉", initialOf("🐉"))
        assertEquals("", initialOf(""))
        assertEquals("a name of spaces is none yet", "", initialOf("  "))
    }
}
