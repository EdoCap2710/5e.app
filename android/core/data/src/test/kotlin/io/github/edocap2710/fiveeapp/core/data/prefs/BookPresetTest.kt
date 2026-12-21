package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BookPresetTest {
    @get:Rule
    val folder = TemporaryFolder()

    private var books =
        listOf(
            book("PHB", Edition.Classic, SourceType.Core),
            book("TCE", Edition.Classic, SourceType.Supplement),
            book("SCAG", Edition.Classic, SourceType.Setting),
            book("GoS", Edition.Classic, SourceType.Adventure),
            book("CoS", Edition.Classic, SourceType.Adventure),
            book("Screen", Edition.Classic, SourceType.Screen),
            book("XPHB", Edition.Modern, SourceType.Core),
            book("EFA", Edition.Modern, SourceType.Setting),
            book("WoW", Edition.Modern, SourceType.Setting),
            book("HotB", Edition.Modern, SourceType.Adventure),
        )
    private val withOptions = listOf("PHB", "TCE", "SCAG", "GoS", "XPHB", "EFA", "WoW")

    private fun book(
        id: String,
        edition: Edition,
        type: SourceType,
    ) = SourceBook(id, id, id, edition, null, type, 1)

    private fun idsOf(
        edition: Edition,
        scope: BookScope,
    ) = presetBooks(BookPreset(edition, scope), books, withOptions.toSet()).map { it.id }

    @Test
    fun eachPresetAddsToThePreviousOneAndStaysInItsEdition() {
        assertEquals(listOf("PHB"), idsOf(Edition.Classic, BookScope.Core))
        assertEquals(listOf("PHB", "TCE"), idsOf(Edition.Classic, BookScope.CorePlus))
        assertEquals(listOf("PHB", "TCE", "SCAG", "GoS"), idsOf(Edition.Classic, BookScope.Expanded))
        assertEquals(listOf("PHB", "TCE", "SCAG", "GoS", "CoS", "Screen"), idsOf(Edition.Classic, BookScope.Full))

        assertEquals(listOf("XPHB"), idsOf(Edition.Modern, BookScope.Core))
        assertEquals(listOf("XPHB", "EFA"), idsOf(Edition.Modern, BookScope.CorePlus))
        assertEquals(listOf("XPHB", "EFA", "WoW"), idsOf(Edition.Modern, BookScope.Expanded))
        assertEquals(listOf("XPHB", "EFA", "WoW", "HotB"), idsOf(Edition.Modern, BookScope.Full))
    }

    @Test
    fun storedIdsAreStable() {
        assertEquals(
            listOf(
                "2014:core",
                "2014:core-plus",
                "2014:expanded",
                "2014:full",
                "2024:core",
                "2024:core-plus",
                "2024:expanded",
                "2024:full",
            ),
            BookPreset.entries.map { it.id },
        )
        assertTrue(BookPreset.entries.all { BookPreset.fromId(it.id) == it })
        assertNull(BookPreset.fromId("2034:core"))
    }

    private class Repositories(
        val presets: BookPresetRepository,
        val preferences: UserPreferencesRepository,
    )

    private fun TestScope.repositories(): Repositories {
        val store =
            PreferenceDataStoreFactory.create(scope = backgroundScope) {
                folder.root.resolve("test.preferences_pb")
            }
        return Repositories(
            DataStoreBookPresetRepository(store, { books }, { withOptions }),
            DataStoreUserPreferencesRepository(store),
        )
    }

    @Test
    fun applyingAPresetTurnsTheOtherBooksOffAndSwitchesTheRules() =
        runTest {
            val repositories = repositories()

            repositories.presets.apply(BookPreset(Edition.Classic, BookScope.CorePlus))

            val preferences = repositories.preferences.preferences.first()
            assertEquals(Edition.Classic, preferences.edition)
            assertEquals(books.map { it.id }.toSet() - setOf("PHB", "TCE"), preferences.disabledSources)
            assertEquals(BookPreset(Edition.Classic, BookScope.CorePlus), repositories.presets.selected.first())
        }

    @Test
    fun turningABookOnOrOffLeavesThePreset() =
        runTest {
            val repositories = repositories()
            repositories.presets.apply(BookPreset(Edition.Classic, BookScope.Core))

            repositories.preferences.updateDisabledSources { it - "TCE" }

            assertNull(repositories.presets.selected.first())
        }

    @Test
    fun aBookBroughtByAnUpdateFollowsThePreset() =
        runTest {
            val repositories = repositories()
            repositories.presets.apply(BookPreset(Edition.Modern, BookScope.Core))
            repositories.preferences.setEdition(Edition.Classic)
            books = books + book("NEW", Edition.Modern, SourceType.Adventure)

            repositories.presets.refresh()

            val preferences = repositories.preferences.preferences.first()
            assertTrue("NEW" in preferences.disabledSources)
            assertEquals("the rules stay as the user left them", Edition.Classic, preferences.edition)
        }

    @Test
    fun withoutAPresetNewBooksStartTurnedOn() =
        runTest {
            val repositories = repositories()
            repositories.preferences.updateDisabledSources { setOf("CoS") }
            books = books + book("NEW", Edition.Modern, SourceType.Adventure)

            repositories.presets.refresh()

            assertEquals(
                setOf("CoS"),
                repositories.preferences.preferences
                    .first()
                    .disabledSources,
            )
        }

    @Test
    fun withoutContentNothingChanges() =
        runTest {
            books = emptyList()
            val repositories = repositories()

            repositories.presets.apply(BookPreset(Edition.Classic, BookScope.Core))

            assertEquals(emptyMap<BookPreset, List<SourceBook>>(), repositories.presets.contents())
            assertNull(repositories.presets.selected.first())
            assertEquals(UserPreferences(), repositories.preferences.preferences.first())
        }
}
