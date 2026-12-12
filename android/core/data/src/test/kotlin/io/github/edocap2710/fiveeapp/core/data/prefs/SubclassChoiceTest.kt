package io.github.edocap2710.fiveeapp.core.data.prefs

import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreSubclassChoiceRepository.Companion.decode
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreSubclassChoiceRepository.Companion.encode
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreSubclassChoiceRepository.Companion.keyOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubclassChoiceTest {
    @Test
    fun choicesRoundTripWithAndWithoutASource() {
        val withSource = SubclassChoice("Oath of Devotion", "XPHB")
        val withoutSource = SubclassChoice("Oath of Devotion")

        assertEquals(withSource, decode(encode(withSource)))
        assertEquals(withoutSource, decode(encode(withoutSource)))
    }

    @Test
    fun aBlankNameIsNoChoice() {
        assertNull(decode(""))
    }

    @Test
    fun theKeyIgnoresTheCaseOfTheClassName() {
        assertEquals(keyOf("Paladin"), keyOf(" paladin"))
    }
}
