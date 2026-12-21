package io.github.edocap2710.fiveeapp.core.data.rules

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreBookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreUserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CharacterLibraryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val core = BookPreset(Edition.Modern, BookScope.Core)
    private val book = SourceBook("XPHB", "XPHB", "XPHB", Edition.Modern, null, SourceType.Core, 1)

    private val books =
        listOf(
            book,
            book.copy(id = "EFA", type = SourceType.Setting),
            book.copy(id = "PHB", edition = Edition.Classic),
            book.copy(id = "XGE", edition = Edition.Classic, type = SourceType.Supplement),
        )

    private class Repositories(
        val presets: BookPresetRepository,
        val preferences: UserPreferencesRepository,
        val library: CharacterLibrary,
    )

    private fun TestScope.repositories(): Repositories {
        val store =
            PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.root.resolve("test.preferences_pb") }
        val presets = DataStoreBookPresetRepository(store, { books }, { emptyList() })
        val preferences = DataStoreUserPreferencesRepository(store)
        return Repositories(presets, preferences, DefaultCharacterLibrary({ books }, presets, preferences))
    }

    @Test
    fun aNewCharacterStartsWithTheBooksNearestToTheSettings() =
        runTest {
            val app = repositories()
            assertEquals("everything is on", "2014:full", app.library.startingBooks(Edition.Classic).preset)

            app.preferences.updateDisabledSources { setOf("EFA", "PHB", "XGE") }
            assertEquals(CharacterBooks(sources = setOf("XPHB")), app.library.startingBooks(Edition.Modern))
            assertEquals("2014 is all off", "2014:full", app.library.startingBooks(Edition.Classic).preset)

            app.presets.apply(core)
            assertEquals(CharacterBooks("2014:core", setOf("PHB")), app.library.startingBooks(Edition.Classic))
        }

    @Test
    fun aCharacterWithoutBooksFollowsTheSettingsUnlessTheyLeaveOutItsEdition() =
        runTest {
            val app = repositories()
            val log = CharacterLog(RulesEdition.Edition2024)
            val some = ContentVisibility(Edition.Classic, setOf("EFA", "XGE"))
            assertEquals(some.copy(edition = Edition.Modern), app.library.visibility(log, some))

            app.presets.apply(BookPreset(Edition.Classic, BookScope.Core))
            val settings =
                app.preferences.preferences
                    .first()
                    .visibility
            assertEquals(setOf("EFA", "PHB", "XGE"), app.library.visibility(log, settings).disabledSources)
        }

    @Test
    fun aCharacterWithBooksIgnoresTheSettings() =
        runTest {
            val log = CharacterLog(RulesEdition.Edition2024, books = CharacterBooks(sources = setOf("EFA")))

            val visibility = repositories().library.visibility(log, ContentVisibility(Edition.Classic, setOf("EFA")))

            assertEquals(ContentVisibility(Edition.Modern, setOf("XPHB", "PHB", "XGE")), visibility)
        }

    @Test
    fun aPresetStandsForTheBooksItHasNow() {
        val later = BookCatalog(listOf(book), mapOf(core to listOf(book, book.copy(id = "NEW"))))

        assertEquals(setOf("XPHB", "NEW"), later.enabled(CharacterBooks(core.id, setOf("XPHB"))))
        assertEquals(
            "a preset this app does not know",
            setOf("XPHB"),
            later.enabled(CharacterBooks("2024:x", setOf("XPHB"))),
        )
        assertEquals(setOf("EFA"), later.enabled(CharacterBooks(sources = setOf("EFA"))))
    }

    @Test
    fun theBooksAreStoredWithTheCharacter() {
        val log = CharacterLog(RulesEdition.Edition2024, books = CharacterBooks(core.id, setOf("XPHB", "EFA")))

        assertEquals(log, CharacterDocument.decode(CharacterDocument.of(log, emptyMap()).encode())?.toLog())
    }

    @Test
    fun aCharacterWithoutBooksOfItsOwnIsStoredAsBefore() {
        val stored = CharacterDocument.of(CharacterLog(RulesEdition.Edition2014), emptyMap()).encode()

        assertFalse("books" in stored)
        assertNull(CharacterDocument.decode(stored)?.books)
    }
}
