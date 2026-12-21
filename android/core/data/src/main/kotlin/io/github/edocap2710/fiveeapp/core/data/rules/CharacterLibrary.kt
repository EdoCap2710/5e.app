package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Every book of the content database, and those each preset turns on. */
data class BookCatalog(
    val books: List<SourceBook> = emptyList(),
    val presets: Map<BookPreset, List<SourceBook>> = emptyMap(),
) {
    /** The ids of the books [books] stands for now: a preset can have gained some since it was chosen. */
    fun enabled(books: CharacterBooks): Set<String> =
        books.preset
            ?.let(BookPreset::fromId)
            ?.let(presets::get)
            ?.map { it.id }
            ?.toSet()
            ?: books.sources

    /** [preset] as the choice of a character. */
    fun choiceOf(preset: BookPreset): CharacterBooks =
        CharacterBooks(preset.id, presets[preset].orEmpty().map { it.id }.toSet())
}

/** The books of the characters: each has its own, all of its edition. */
interface CharacterLibrary {
    suspend fun catalog(): BookCatalog

    /**
     * What is listed for the character of [log]. One without books of its own follows the [settings], unless
     * they leave out its whole edition: then it has its [startingBooks].
     */
    suspend fun visibility(
        log: CharacterLog,
        settings: ContentVisibility,
    ): ContentVisibility

    /** The books a new character of [edition] starts with: the nearest to those of the settings. */
    suspend fun startingBooks(edition: Edition): CharacterBooks
}

/** The content edition of a character's rules. */
val RulesEdition.content: Edition
    get() = if (this == RulesEdition.Edition2014) Edition.Classic else Edition.Modern

internal class DefaultCharacterLibrary(
    private val sources: suspend () -> List<SourceBook>,
    private val presets: BookPresetRepository,
    private val preferences: UserPreferencesRepository,
) : CharacterLibrary {
    private val mutex = Mutex()
    private var catalog: BookCatalog? = null

    override suspend fun catalog(): BookCatalog =
        mutex.withLock {
            catalog
                ?: BookCatalog(sources(), presets.contents()).also { if (it.books.isNotEmpty()) catalog = it }
        }

    override suspend fun visibility(
        log: CharacterLog,
        settings: ContentVisibility,
    ): ContentVisibility {
        val edition = log.edition.content
        val catalog = catalog()
        val chosen = log.books ?: startingBooks(edition).takeIf { catalog.leavesOut(edition, settings) }
        if (chosen == null) return settings.copy(edition = edition)
        val enabled = catalog.enabled(chosen)
        return ContentVisibility(
            edition,
            catalog.books
                .map { it.id }
                .filterNot { it in enabled }
                .toSet(),
        )
    }

    private fun BookCatalog.leavesOut(
        edition: Edition,
        settings: ContentVisibility,
    ): Boolean =
        books.filter { it.edition == edition }.let { own ->
            own.isNotEmpty() &&
                own.none { settings.isEnabled(it.id) }
        }

    override suspend fun startingBooks(edition: Edition): CharacterBooks {
        val catalog = catalog()
        presets.selected.first()?.let { return catalog.choiceOf(it.copy(edition = edition)) }
        val disabled = preferences.preferences.first().disabledSources
        val ofEdition = catalog.books.filter { it.edition == edition }.map { it.id }
        val enabled = ofEdition.filterNot { it in disabled }.toSet()
        // All of them, or none because the settings are about the other edition.
        return if (enabled.isEmpty() || enabled.size == ofEdition.size) {
            catalog.choiceOf(BookPreset(edition, BookScope.Full))
        } else {
            CharacterBooks(sources = enabled)
        }
    }
}
