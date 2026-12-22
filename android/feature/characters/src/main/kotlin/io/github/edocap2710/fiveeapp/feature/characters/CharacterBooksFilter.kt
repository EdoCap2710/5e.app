package io.github.edocap2710.fiveeapp.feature.characters

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.books.BookShelf
import io.github.edocap2710.fiveeapp.core.ui.books.BooksChip
import io.github.edocap2710.fiveeapp.core.ui.books.BooksIcon
import io.github.edocap2710.fiveeapp.core.ui.books.BooksSheet
import io.github.edocap2710.fiveeapp.core.ui.R as CoreUiR

/**
 * The books of one character on a chip, or on an icon where there is no room for it ([iconOnly]), and the sheet that
 * changes them; nothing until they are known.
 */
@Composable
internal fun CharacterBooksFilter(
    shelf: BookShelf?,
    onChange: (BookChange) -> Unit,
    modifier: Modifier = Modifier,
    iconOnly: Boolean = false,
) {
    if (shelf == null) return
    var open by rememberSaveable { mutableStateOf(false) }
    if (iconOnly) {
        BooksIcon(shelf = shelf, onClick = { open = true }, modifier = modifier)
    } else {
        BooksChip(shelf = shelf, onClick = { open = true }, modifier = modifier)
    }
    if (open) {
        BooksSheet(
            shelf = shelf,
            onChange = onChange,
            onDismiss = { open = false },
            hint = stringResource(CoreUiR.string.books_of_character),
        )
    }
}
