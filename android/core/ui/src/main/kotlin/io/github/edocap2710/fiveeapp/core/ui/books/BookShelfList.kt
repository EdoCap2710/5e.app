package io.github.edocap2710.fiveeapp.core.ui.books

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.ui.R

/** The [shelf] in a bottom sheet, to change the books without leaving the screen: every change applies at once. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BooksSheet(
    shelf: BookShelf,
    onChange: (BookChange) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.books_hint),
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "title") {
                Text(
                    text = stringResource(R.string.books_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).semantics { heading() },
                )
            }
            bookShelfItems(shelf, hint, onChange)
        }
    }
}

/**
 * How many books are on, the presets, and a switch for each book, as items of a list; [hint] says what the
 * choice changes.
 */
fun LazyListScope.bookShelfItems(
    shelf: BookShelf,
    hint: String,
    onChange: (BookChange) -> Unit,
) {
    item(key = "summary") {
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.books_summary,
                        shelf.totalCount,
                        shelf.enabledCount,
                        shelf.totalCount,
                    ),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (shelf.presets.isNotEmpty()) {
        item(key = "presets") {
            BookPresets(
                presets = shelf.presets,
                selected = shelf.preset,
                edition = shelf.edition,
                onPreset = { onChange(BookChange.Preset(it)) },
            )
        }
    }
    item(key = "all-or-none") { AllOrNoneRow(onChange) }
    shelf.sections.forEach { section ->
        item(key = "section-${section.edition.id}-${section.type}") {
            Text(
                text =
                    stringResource(
                        R.string.books_section,
                        section.edition.id,
                        stringResource(section.type.labelRes),
                    ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
            )
        }
        items(section.books, key = { it.book.id }) { row ->
            BookItem(row = row, onToggle = {
                id,
                on,
                ->
                onChange(BookChange.Toggle(id, on))
            })
        }
    }
}

@Composable
private fun AllOrNoneRow(
    onChange: (BookChange) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            AssistChip(
                onClick = { onChange(BookChange.All) },
                label = { Text(stringResource(R.string.books_all)) },
            )
        }
        item {
            AssistChip(
                onClick = { onChange(BookChange.None) },
                label = { Text(stringResource(R.string.books_none)) },
            )
        }
    }
}

@Composable
private fun BookItem(
    row: BookRow,
    onToggle: (String, Boolean) -> Unit,
) {
    ListItem(
        // It lies on a page and on a sheet: neither has the colour of the other.
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier =
            Modifier.toggleable(
                value = row.enabled,
                role = Role.Switch,
                onValueChange = { onToggle(row.book.id, it) },
            ),
        supportingContent = {
            Text(
                stringResource(
                    R.string.books_details,
                    row.book.abbreviation,
                    pluralStringResource(R.plurals.books_entries, row.book.entryCount, row.book.entryCount),
                ),
            )
        },
        trailingContent = { Switch(checked = row.enabled, onCheckedChange = null) },
    ) {
        Text(row.book.name)
    }
}

private val SourceType.labelRes: Int
    get() =
        when (this) {
            SourceType.Core -> R.string.books_type_core
            SourceType.Supplement -> R.string.books_type_supplement
            SourceType.Setting -> R.string.books_type_setting
            SourceType.Adventure -> R.string.books_type_adventure
            SourceType.Screen -> R.string.books_type_screen
            SourceType.Other -> R.string.books_type_other
        }
