package io.github.edocap2710.fiveeapp.core.data.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FtsQueryTest {
    @Test
    fun eachTokenBecomesAPrefixTerm() {
        val query = FtsQuery.parse("fire bol")

        assertEquals("name:fire* name:bol*", query?.name)
        assertEquals("fire* bol*", query?.anywhere)
    }

    @Test
    fun punctuationAndOperatorsNeverReachTheParser() {
        val query = FtsQuery.parse("\"fire\" -ball OR (near)")

        assertEquals("fire* ball* OR* near*", query?.anywhere)
    }

    @Test
    fun accentedLettersAndDigitsAreKept() {
        val query = FtsQuery.parse("Syluné's +1")

        assertEquals("Syluné* s* 1*", query?.anywhere)
    }

    @Test
    fun inputWithoutTokensGivesNull() {
        assertNull(FtsQuery.parse(""))
        assertNull(FtsQuery.parse("  \"-*\"  "))
    }
}
