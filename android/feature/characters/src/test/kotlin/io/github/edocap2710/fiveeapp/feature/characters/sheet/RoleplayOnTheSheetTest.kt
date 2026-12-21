package io.github.edocap2710.fiveeapp.feature.characters.sheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.feature.characters.details.ProfileGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleplayOnTheSheetTest {
    @Test
    fun onlyWhatIsWrittenShows() {
        assertTrue(CharacterProfile(notes = " ").writtenGroups().isEmpty())
        assertEquals(
            listOf(ProfileGroup.Looks, ProfileGroup.Story),
            CharacterProfile(eyes = "Green", backstory = "Born").writtenGroups(),
        )
    }

    @Test
    fun everyFieldBelongsToOneGroup() {
        assertEquals(ProfileField.entries.toSet(), ProfileGroup.entries.flatMap { it.fields }.toSet())
        assertEquals(ProfileField.entries.size, ProfileGroup.entries.sumOf { it.fields.size })
    }
}
