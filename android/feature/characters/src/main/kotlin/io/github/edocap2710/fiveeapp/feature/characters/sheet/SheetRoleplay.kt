package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsStart
import io.github.edocap2710.fiveeapp.feature.characters.details.ProfileGroup
import io.github.edocap2710.fiveeapp.feature.characters.details.labelRes

/** The groups with something written: the others do not show on the sheet. */
internal fun CharacterProfile.writtenGroups(): List<ProfileGroup> =
    ProfileGroup.entries.filter { group -> group.fields.any { this[it].isNotBlank() } }

/** What the player wrote in the fields of [group], and a way to change it. */
@Composable
internal fun RoleplayCard(
    group: ProfileGroup,
    profile: CharacterProfile,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(group.labelRes)
    val (long, short) = group.fields.filter { profile[it].isNotBlank() }.partition(ProfileField::isLong)
    SheetCard(
        title = title,
        modifier = modifier,
        trailing = {
            IconButton(onClick = { actions.onEditDetails(DetailsStart(group.fields.first())) }) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.details_edit_group, title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        Column(Modifier.cardInset(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (short.isNotEmpty()) {
                val cells = short.map { field -> @Composable { cell: Modifier -> ShortText(field, profile, cell) } }
                BalancedGrid(cells, columns = listOf(minOf(cells.size, 3), 2, 1), minCellWidth = 96.dp)
            }
            long.forEach { LongText(it, profile[it].trim(), actions) }
        }
    }
}

@Composable
private fun ShortText(
    field: ProfileField,
    profile: CharacterProfile,
    modifier: Modifier = Modifier,
) {
    Column(modifier.semantics(mergeDescendants = true) {}) {
        Text(
            stringResource(field.labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(profile[field].trim(), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Lines of a long text on the sheet; the rest is read in the editor. */
private const val MAX_TEXT_LINES = 12

@Composable
private fun LongText(
    field: ProfileField,
    text: String,
    actions: SheetActions,
) {
    var cut by remember(text) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        SubHeading(stringResource(field.labelRes))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = MAX_TEXT_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { cut = it.hasVisualOverflow },
            modifier = Modifier.padding(top = 2.dp),
        )
        if (cut) {
            TextButton(
                onClick = { actions.onEditDetails(DetailsStart(field, write = true)) },
                modifier = Modifier.align(Alignment.End),
            ) { Text(stringResource(R.string.details_read_all)) }
        }
    }
}

/** The end of the sheet of a character without roleplay details: a way to add some, not something missing. */
@Composable
internal fun AddRoleplay(
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TextButton(onClick = { actions.onEditDetails(null) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(stringResource(R.string.details_add))
        }
    }
}
