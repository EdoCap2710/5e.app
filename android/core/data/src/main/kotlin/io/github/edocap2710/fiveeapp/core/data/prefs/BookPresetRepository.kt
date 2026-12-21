package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Ready-made choices of books, on top of the books turned off in [UserPreferences]. */
interface BookPresetRepository {
    /** The preset in use; `null` once the user turns single books on or off. */
    val selected: Flow<BookPreset?>

    /** The books each preset turns on; empty without a content database. */
    suspend fun contents(): Map<BookPreset, List<SourceBook>>

    /** Turns on exactly the books of [preset] and switches to the rules of its edition. */
    suspend fun apply(preset: BookPreset)

    /**
     * Fits the books to the preset in use again: a content update can bring books, which would otherwise
     * start turned on. The rules edition stays as the user left it.
     */
    suspend fun refresh()
}

/** [books] lists every book of the content database, [booksWith] the ids of those with entries of some kinds. */
internal class DataStoreBookPresetRepository(
    private val dataStore: DataStore<Preferences>,
    private val books: suspend () -> List<SourceBook>,
    private val booksWith: suspend (List<Kind>) -> List<String>,
) : BookPresetRepository {
    override val selected: Flow<BookPreset?> =
        dataStore.data.map { prefs -> prefs[UserPreferenceKeys.BOOK_PRESET]?.let(BookPreset::fromId) }

    override suspend fun contents(): Map<BookPreset, List<SourceBook>> {
        val books = books()
        if (books.isEmpty()) return emptyMap()
        val withOptions = booksWith(CHARACTER_OPTIONS).toSet()
        return BookPreset.entries.associateWith { presetBooks(it, books, withOptions) }
    }

    override suspend fun apply(preset: BookPreset) {
        val disabled = disabledBy(preset) ?: return
        dataStore.edit { prefs ->
            prefs[UserPreferenceKeys.EDITION] = preset.edition.id
            prefs[UserPreferenceKeys.DISABLED_SOURCES] = disabled
            prefs[UserPreferenceKeys.BOOK_PRESET] = preset.id
        }
    }

    override suspend fun refresh() {
        val preset = selected.first() ?: return
        val disabled = disabledBy(preset) ?: return
        dataStore.edit { prefs ->
            // The user may have changed the books in the meantime.
            if (prefs[UserPreferenceKeys.BOOK_PRESET] == preset.id) {
                prefs[UserPreferenceKeys.DISABLED_SOURCES] = disabled
            }
        }
    }

    private suspend fun disabledBy(preset: BookPreset): Set<String>? {
        val enabled = contents()[preset]?.map { it.id }?.toSet() ?: return null
        return books().map { it.id }.toSet() - enabled
    }
}

/** What a player picks for a character: a book with any of these belongs to [BookScope.Expanded]. */
private val CHARACTER_OPTIONS =
    listOf(Kind.Class, Kind.Subclass, Kind.Race, Kind.Background, Kind.Feat, Kind.OptFeature, Kind.Spell)

/**
 * The big official expansions of each edition, by source id. The data has no such notion, so the list is
 * kept by hand: add the next big book here.
 */
private val BIG_EXPANSIONS =
    mapOf(
        Edition.Classic to setOf("VGM", "XGE", "MTF", "TCE", "FTD", "MPMM", "BGG", "BMT"),
        Edition.Modern to setOf("FRHoF", "EFA", "RHW", "AU"),
    )

/** The [books] that [preset] turns on; [withOptions] are the ids of those with [CHARACTER_OPTIONS]. */
internal fun presetBooks(
    preset: BookPreset,
    books: List<SourceBook>,
    withOptions: Set<String>,
): List<SourceBook> {
    val expansions = BIG_EXPANSIONS[preset.edition].orEmpty()
    return books.filter { book ->
        val core = book.type == SourceType.Core
        val big = core || book.id in expansions
        book.edition == preset.edition &&
            when (preset.scope) {
                BookScope.Core -> core
                BookScope.CorePlus -> big
                BookScope.Expanded -> big || book.id in withOptions
                BookScope.Full -> true
            }
    }
}
