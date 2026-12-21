package io.github.edocap2710.fiveeapp.core.ui.books

import androidx.compose.runtime.Immutable
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType

/** One book with its switch. */
data class BookRow(
    val book: SourceBook,
    val enabled: Boolean,
)

/** The books of one edition and type, e.g. "2024 · Core rulebooks". */
data class BookSection(
    val edition: Edition,
    val type: SourceType,
    val books: List<BookRow>,
)

/** The books that can be turned on and off, and the ready-made choices among them. */
@Immutable
data class BookShelf(
    val sections: List<BookSection>,
    /** What each preset turns on. */
    val presets: Map<BookPreset, List<SourceBook>> = emptyMap(),
    /** The preset in use; `null` when the books were chosen one by one. */
    val preset: BookPreset? = null,
    /** The rules edition in use. */
    val edition: Edition = Edition.Modern,
) {
    val enabledCount: Int get() = sections.sumOf { section -> section.books.count { it.enabled } }
    val totalCount: Int get() = sections.sumOf { it.books.size }
    val isEverything: Boolean get() = enabledCount == totalCount

    companion object {
        /** The [books] with those not in [disabled] turned on; with [only], just the books and presets of that edition. */
        fun of(
            books: List<SourceBook>,
            presets: Map<BookPreset, List<SourceBook>>,
            disabled: Set<String>,
            preset: BookPreset?,
            edition: Edition,
            only: Edition? = null,
        ): BookShelf =
            BookShelf(
                sections = sections(books.filter { only == null || it.edition == only }, disabled),
                presets = presets.filterKeys { only == null || it.edition == only },
                preset = preset,
                edition = edition,
            )

        /** Groups [books] by edition (2024 first), then type in [SourceType] order; books by name. */
        private fun sections(
            books: List<SourceBook>,
            disabled: Set<String>,
        ): List<BookSection> =
            books
                .groupBy { it.edition to it.type }
                .toSortedMap(
                    compareByDescending<Pair<Edition, SourceType>> { it.first.id }.thenBy { it.second.ordinal },
                ).map { (group, members) ->
                    BookSection(
                        edition = group.first,
                        type = group.second,
                        books =
                            members
                                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                                .map { BookRow(it, it.id !in disabled) },
                    )
                }
    }
}

/** What the player does to a [BookShelf]. */
sealed interface BookChange {
    data class Toggle(
        val id: String,
        val enabled: Boolean,
    ) : BookChange

    data object All : BookChange

    data object None : BookChange

    data class Preset(
        val preset: BookPreset,
    ) : BookChange
}
