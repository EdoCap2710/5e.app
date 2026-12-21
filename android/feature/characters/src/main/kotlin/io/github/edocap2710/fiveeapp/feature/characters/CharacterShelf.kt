package io.github.edocap2710.fiveeapp.feature.characters

import io.github.edocap2710.fiveeapp.core.data.rules.BookCatalog
import io.github.edocap2710.fiveeapp.core.data.rules.content
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.books.BookShelf

/** The books of the character of [log], only those of its edition, as [visibility] has them now; null without content. */
internal fun BookCatalog.shelfOf(
    log: CharacterLog,
    visibility: ContentVisibility,
): BookShelf? {
    if (books.isEmpty()) return null
    val edition = log.edition.content
    return BookShelf.of(
        books = books,
        presets = presets,
        disabled = visibility.disabledSources,
        preset = log.books?.preset?.let(BookPreset::fromId),
        edition = edition,
        only = edition,
    )
}

/** The books of the character of [log] after [change]; until it has its own, [shelf] tells those it follows. */
internal fun BookCatalog.booksAfter(
    log: CharacterLog,
    shelf: BookShelf,
    change: BookChange,
): CharacterBooks {
    val enabled =
        log.books?.let(::enabled)
            ?: shelf.sections
                .flatMap { it.books }
                .filter { it.enabled }
                .map { it.book.id }
                .toSet()
    return when (change) {
        is BookChange.Preset -> {
            choiceOf(change.preset)
        }

        BookChange.All -> {
            choiceOf(BookPreset(shelf.edition, BookScope.Full))
        }

        BookChange.None -> {
            CharacterBooks()
        }

        is BookChange.Toggle -> {
            CharacterBooks(
                sources =
                    if (change.enabled) {
                        enabled + change.id
                    } else {
                        enabled -
                            change.id
                    },
            )
        }
    }
}
