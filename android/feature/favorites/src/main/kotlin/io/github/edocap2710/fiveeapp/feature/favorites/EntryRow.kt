package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.ui.label

/**
 * One saved entry as a list row, shared by the favorites and the collection lists. An [entry] of
 * `null` means the id is not in the installed content database: the row says so and cannot be opened.
 *
 * @param entryId the stored id, shown for unavailable entries.
 * @param trailing extra controls after the source label.
 */
@Composable
internal fun EntryRow(
    entryId: EntryId,
    entry: EntrySummary?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    note: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    if (entry == null) {
        ListItem(
            modifier = modifier,
            supportingContent = { Text(stringResource(R.string.favorites_unavailable_message, entryId.value)) },
            trailingContent = trailing,
        ) {
            Text(
                text = stringResource(R.string.favorites_unavailable),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        ListItem(
            onClick = onOpen,
            modifier = modifier,
            selected = selected,
            supportingContent = {
                Column {
                    Text(stringResource(R.string.favorites_kind_source, entry.kind.label(), entry.source))
                    if (note != null) {
                        Text(note, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            },
            trailingContent = trailing,
        ) {
            Text(entry.name)
        }
    }
}
