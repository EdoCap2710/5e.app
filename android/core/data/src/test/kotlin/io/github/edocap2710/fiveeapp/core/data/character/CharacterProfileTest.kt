package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterProfileTest {
    private val log = CharacterLog(RulesEdition.Edition2014, listOf(Decision.GainClassLevel("class:rogue|phb")))

    /** Every field with a text of its own. */
    private val full =
        ProfileField.entries.fold(CharacterProfile()) { profile, field -> profile.with(field, "The $field\nof Nìm") }

    @Test
    fun everyFieldIsReadBackWhereItWasWritten() {
        ProfileField.entries.forEach { assertEquals("The $it\nof Nìm", full[it]) }
        assertFalse(full.isEmpty)
        assertTrue(CharacterProfile(notes = " \n").isEmpty)
    }

    @Test
    fun theProfileSurvivesARoundTripOfTheDocument() {
        val document = CharacterDocument.decode(CharacterDocument.of(log, emptyMap(), full).encode())

        assertEquals(full, document?.profile)
        assertEquals(log, document?.toLog())
    }

    /** A document of 1.2, which wrote neither a version nor a profile. */
    @Test
    fun aDocumentOfTheFirstVersionLoadsUnchangedWithoutAProfile() {
        val stored = """{"edition":"2014","decisions":[{"type":"classLevel","classId":"class:rogue|phb"}]}"""

        val document = checkNotNull(CharacterDocument.decode(stored))

        assertEquals(1, document.version)
        assertEquals(log, document.toLog())
        assertEquals(CharacterProfile(), document.profile)
    }

    /** Otherwise an app that only knows the first version would open it and drop the profile. */
    @Test
    fun aNewDocumentSaysItsVersion() {
        assertTrue("\"version\":2" in CharacterDocument.of(log, emptyMap()).encode())
    }

    @Test
    fun anEmptyProfileTakesNoRoomInTheDocument() {
        assertFalse("profile" in CharacterDocument.of(log, emptyMap(), CharacterProfile()).encode())
    }

    @Test
    fun aTextIsCutAtItsLimitWithoutBreakingACharacter() {
        val limit = ProfileField.Age.maxLength

        assertEquals("a".repeat(limit), CharacterProfile().with(ProfileField.Age, "a".repeat(limit + 5)).age)
        val emoji = "a".repeat(limit - 1) + "🐉"
        assertEquals("a".repeat(limit - 1), CharacterProfile().with(ProfileField.Age, emoji).age)
    }
}
