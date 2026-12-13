package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRowColors
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.label

/**
 * One saved entry as a list row, shared by the favorites and the collection lists: its name, its kind
 * (saved entries mix kinds) and its source. An [entry] of `null` means the id is not in the installed
 * content database: the row says so and cannot be opened.
 *
 * @param entryId the stored id, shown for unavailable entries.
 * @param trailing extra controls after the source chip.
 */
@Composable
internal fun EntryRow(
    entryId: EntryId,
    entry: EntrySummary?,
    onOpen: () -> Unit,
    position: RowPosition,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    note: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    if (entry == null) {
        EntryListRow(
            title = stringResource(R.string.favorites_unavailable),
            onClick = null,
            position = position,
            modifier = modifier,
            subtitle = stringResource(R.string.favorites_unavailable_message, entryId.value),
            colors = EntryListRowColors(title = MaterialTheme.colorScheme.onSurfaceVariant),
            trailing = trailing,
        )
    } else {
        EntryListRow(
            title = entry.name,
            onClick = onOpen,
            position = position,
            modifier = modifier,
            subtitle = entry.kind.label(),
            source = entry.source,
            selected = selected,
            supporting = note?.let { { Text(it) } },
            trailing = trailing,
        )
    }
}
