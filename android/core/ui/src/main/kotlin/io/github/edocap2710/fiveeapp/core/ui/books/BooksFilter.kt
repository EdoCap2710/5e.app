package io.github.edocap2710.fiveeapp.core.ui.books

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.ui.R
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/*
 * The books in use are one setting for the whole app, and every screen that lists content can change it on
 * the spot. The app shell provides it, so screens place the filter without passing it around.
 */

/** The books of the app and how to change them; without a [shelf] (no content yet) the filter is not shown. */
@Immutable
data class BooksControl(
    val shelf: BookShelf? = null,
    val onOpen: () -> Unit = {},
)

val LocalBooksControl = compositionLocalOf { BooksControl() }

/** The filter of the books of the app, for the top of a list. */
@Composable
fun BooksFilter(modifier: Modifier = Modifier) {
    val control = LocalBooksControl.current
    control.shelf?.let { BooksChip(it, control.onOpen, modifier) }
}

/** The same filter as the action of a top bar, for a screen that is no list. */
@Composable
fun BooksAction(modifier: Modifier = Modifier) {
    val control = LocalBooksControl.current
    control.shelf?.let { BooksIcon(it, control.onOpen, modifier) }
}

/** The books in use as an icon that opens them. */
@Composable
fun BooksIcon(
    shelf: BookShelf,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painterResource(R.drawable.ic_books),
            contentDescription = stringResource(R.string.books_chip, shelf.label()),
        )
    }
}

/** The books in use on a chip that opens them; it stands out when some are left out. */
@Composable
fun BooksChip(
    shelf: BookShelf,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = shelf.label()
    val description = stringResource(R.string.books_chip, label)
    FilterChip(
        selected = !shelf.isEverything,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_books), contentDescription = null) },
        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        modifier = modifier.semantics { contentDescription = description },
    )
}

/** "Core+ 2014", "All books" or "12 books". */
@Composable
private fun BookShelf.label(): String {
    val preset = preset
    return when {
        preset != null -> preset.label()
        isEverything -> stringResource(R.string.books_every)
        else -> pluralStringResource(R.plurals.books_preset_books, enabledCount, enabledCount)
    }
}

@PreviewLightDark
@Composable
private fun BooksChipPreview() {
    FiveeTheme(dynamicColor = false) {
        BooksChip(BookShelf(emptyList(), preset = BookPreset(Edition.Classic, BookScope.CorePlus)), {})
    }
}
