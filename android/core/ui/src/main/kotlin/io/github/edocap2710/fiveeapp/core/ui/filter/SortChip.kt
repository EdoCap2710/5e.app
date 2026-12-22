package io.github.edocap2710.fiveeapp.core.ui.filter

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.SortKey
import io.github.edocap2710.fiveeapp.core.ui.R

/** The order of the list of [kind], and a menu with the others. It goes in the `sorting` slot of a [FilterBar]. */
@Composable
fun SortChip(
    kind: Kind,
    sort: EntrySort,
    onSort: (EntrySort) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    val description = stringResource(R.string.sort_by, sort.label())
    Box(modifier) {
        FilterChip(
            selected = sort != EntrySort.ByName,
            onClick = { open = true },
            label = { Text(sort.shortLabel(), Modifier.semantics { contentDescription = description }) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_sort), contentDescription = null) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            EntrySort.of(kind).forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label()) },
                    onClick = {
                        open = false
                        onSort(option)
                    },
                    modifier = Modifier.semantics { selected = option == sort },
                    trailingIcon = {
                        if (option == sort) Icon(Icons.Filled.Check, contentDescription = null)
                    },
                )
            }
        }
    }
}

@Composable
private fun EntrySort.label(): String =
    when {
        key == SortKey.Name -> stringResource(R.string.sort_name)
        descending -> stringResource(R.string.sort_descending, key.title())
        else -> stringResource(R.string.sort_ascending, key.title())
    }

@Composable
private fun EntrySort.shortLabel(): String {
    val arrow = stringResource(if (descending) R.string.sort_down else R.string.sort_up)
    return when (key) {
        SortKey.Name -> stringResource(R.string.sort_name_short)

        // "CR ↓": the full name would push the other chips off a phone.
        SortKey.ChallengeRating -> stringResource(R.string.row_challenge_rating, arrow)

        else -> stringResource(R.string.sort_number_short, key.title(), arrow)
    }
}

/** The numeric facet of the rarity is only its rank: the name is that of the facet it ranks. */
@Composable
private fun SortKey.title(): String = facetTitle(if (this == SortKey.Rarity) "rarity" else facet.orEmpty())
