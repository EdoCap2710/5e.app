package io.github.edocap2710.fiveeapp.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KindTest {
    @Test
    fun everyKindIdRoundTrips() {
        Kind.entries.filter { it != Kind.Unknown }.forEach { kind ->
            assertEquals(kind, Kind.fromId(kind.id))
        }
    }

    @Test
    fun unrecognisedIdMapsToUnknownAndIsNotBrowsable() {
        assertEquals(Kind.Unknown, Kind.fromId("spaceship"))
        assertFalse(Kind.Unknown.isBrowsable)
    }

    @Test
    fun kindIdsAreUniqueAndLowercase() {
        val ids = Kind.entries.map { it.id }

        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it == it.lowercase() })
    }

    @Test
    fun itemsAreListedForBothCharactersAndGameMasters() {
        assertEquals(setOf(HomeGroup.Character, HomeGroup.GameMaster), Kind.Item.groups)
    }

    @Test
    fun entryFlagsExposeEachBit() {
        val flags = EntryFlags(EntryFlags.SRD or EntryFlags.GENERATED)

        assertTrue(flags.isSrd)
        assertTrue(flags.isGenerated)
        assertFalse(flags.isSrd52)
        assertFalse(flags.hasFluffImages)
    }

    @Test
    fun editionFallsBackToClassic() {
        assertEquals(Edition.Modern, Edition.fromId("2024"))
        assertEquals(Edition.Classic, Edition.fromId("2014"))
        assertEquals(Edition.Classic, Edition.fromId("other"))
    }
}
