package io.github.edocap2710.fiveeapp.feature.characters

import io.github.edocap2710.fiveeapp.core.data.rules.BookCatalog
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterLibrary
import io.github.edocap2710.fiveeapp.core.data.rules.content
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog

/** Serves [catalog]; new characters start with every book of their edition. */
internal class FakeLibrary(
    private val catalog: BookCatalog = BookCatalog(),
) : CharacterLibrary {
    override suspend fun catalog(): BookCatalog = catalog

    override suspend fun visibility(
        log: CharacterLog,
        settings: ContentVisibility,
    ): ContentVisibility {
        val enabled = log.books?.let(catalog::enabled) ?: return settings.copy(edition = log.edition.content)
        return ContentVisibility(log.edition.content, catalog.books.map { it.id }.toSet() - enabled)
    }

    override suspend fun startingBooks(edition: Edition): CharacterBooks =
        catalog.choiceOf(BookPreset(edition, BookScope.Full))

    companion object {
        private fun book(
            id: String,
            edition: Edition,
            type: SourceType = SourceType.Core,
        ) = SourceBook(id, id, id, edition, null, type, 1)

        /** Two books of each edition, with the presets Core and Full. */
        val books: BookCatalog =
            listOf(
                book("PHB", Edition.Classic),
                book("XGE", Edition.Classic, SourceType.Supplement),
                book("XPHB", Edition.Modern),
                book("EFA", Edition.Modern, SourceType.Setting),
            ).let { all ->
                BookCatalog(
                    all,
                    Edition.entries
                        .flatMap { edition ->
                            val own = all.filter { it.edition == edition }
                            listOf(
                                BookPreset(edition, BookScope.Core) to own.filter { it.type == SourceType.Core },
                                BookPreset(edition, BookScope.Full) to own,
                            )
                        }.toMap(),
                )
            }
    }
}
