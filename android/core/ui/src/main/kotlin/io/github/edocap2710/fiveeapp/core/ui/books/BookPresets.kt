package io.github.edocap2710.fiveeapp.core.ui.books

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.ui.R
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * The [presets] of one edition at a time, starting from the one in use: tapping a preset applies it, its
 * info button first tells what it does. When there are presets of one edition only, that is the one shown.
 */
@Composable
internal fun BookPresets(
    presets: Map<BookPreset, List<SourceBook>>,
    selected: BookPreset?,
    edition: Edition,
    onPreset: (BookPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    var shownId by rememberSaveable { mutableStateOf((selected?.edition ?: edition).id) }
    var explainedId by rememberSaveable { mutableStateOf<String?>(null) }
    val editions = presets.keys.map { it.edition }.distinct()
    val shown = editions.singleOrNull() ?: Edition.fromId(shownId)
    Column(modifier = modifier.padding(top = 16.dp)) {
        Text(
            text = stringResource(R.string.books_presets),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
        )
        if (editions.size > 1) {
            EditionChips(
                selected = shown,
                onEditionSelected = { shownId = it.id },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        Column(modifier = Modifier.selectableGroup()) {
            presets.filterKeys { it.edition == shown }.forEach { (preset, books) ->
                PresetRow(
                    preset = preset,
                    bookCount = books.size,
                    selected = preset == selected,
                    onSelect = { onPreset(preset) },
                    onExplain = { explainedId = preset.id },
                )
            }
        }
    }
    explainedId?.let(BookPreset::fromId)?.let { preset ->
        PresetDialog(
            preset = preset,
            books = presets[preset].orEmpty(),
            otherEditions = editions.size > 1,
            onUse = {
                explainedId = null
                onPreset(preset)
            },
            onDismiss = { explainedId = null },
        )
    }
}

@Composable
private fun PresetRow(
    preset: BookPreset,
    bookCount: Int,
    selected: Boolean,
    onSelect: () -> Unit,
    onExplain: () -> Unit,
) {
    val name = preset.label()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(end = 4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier =
                Modifier
                    .weight(1f)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            RadioButton(selected = selected, onClick = null)
            Column {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    pluralStringResource(R.plurals.books_preset_books, bookCount, bookCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        IconButton(onClick = onExplain) {
            Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.books_preset_info, name))
        }
    }
}

/** What [preset] does, in a few friendly words, then the plain facts: its books and what changes. */
@Composable
private fun PresetDialog(
    preset: BookPreset,
    books: List<SourceBook>,
    otherEditions: Boolean,
    onUse: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(preset.label()) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(preset.explanationRes), style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = pluralStringResource(R.plurals.books_preset_books, books.size, books.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (books.size <= MAX_LISTED_BOOKS) {
                    Column {
                        books
                            .sortedWith(compareBy({ it.type.ordinal }, { it.published.orEmpty() }))
                            .forEach { Text(it.name, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                if (otherEditions) {
                    Text(
                        text = stringResource(R.string.books_preset_effect, preset.edition.id),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onUse) { Text(stringResource(R.string.books_preset_use)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.books_preset_close)) } },
    )
}

/** Longer lists are the screen itself, a scroll below. */
private const val MAX_LISTED_BOOKS = 12

@Composable
internal fun BookPreset.label(): String =
    stringResource(R.string.books_preset_name, stringResource(scope.labelRes), edition.id)

@get:StringRes
private val BookScope.labelRes: Int
    get() =
        when (this) {
            BookScope.Core -> R.string.books_preset_core
            BookScope.CorePlus -> R.string.books_preset_core_plus
            BookScope.Expanded -> R.string.books_preset_expanded
            BookScope.Full -> R.string.books_preset_full
        }

@get:StringRes
private val BookPreset.explanationRes: Int
    get() =
        when (edition) {
            Edition.Classic -> {
                when (scope) {
                    BookScope.Core -> R.string.books_preset_core_2014
                    BookScope.CorePlus -> R.string.books_preset_core_plus_2014
                    BookScope.Expanded -> R.string.books_preset_expanded_2014
                    BookScope.Full -> R.string.books_preset_full_2014
                }
            }

            Edition.Modern -> {
                when (scope) {
                    BookScope.Core -> R.string.books_preset_core_2024
                    BookScope.CorePlus -> R.string.books_preset_core_plus_2024
                    BookScope.Expanded -> R.string.books_preset_expanded_2024
                    BookScope.Full -> R.string.books_preset_full_2024
                }
            }
        }

private val previewPresets =
    BookPreset.entries.associateWith {
        listOf(SourceBook("PHB", "Player's Handbook", "PHB", it.edition, null, SourceType.Core, 100))
    }

@PreviewLightDark
@Composable
private fun BookPresetsPreview() {
    FiveeTheme(dynamicColor = false) {
        BookPresets(
            presets = previewPresets,
            selected = BookPreset(Edition.Classic, BookScope.CorePlus),
            edition = Edition.Classic,
            onPreset = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun PresetDialogPreview() {
    FiveeTheme(dynamicColor = false) {
        val preset = BookPreset(Edition.Classic, BookScope.Core)
        PresetDialog(
            preset = preset,
            books = previewPresets.getValue(preset),
            otherEditions = true,
            onUse = {},
            onDismiss = {},
        )
    }
}
