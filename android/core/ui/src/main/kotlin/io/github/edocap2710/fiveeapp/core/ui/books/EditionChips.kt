package io.github.edocap2710.fiveeapp.core.ui.books

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.ui.R

/** One of the two rules editions, as a pair of chips. */
@Composable
fun EditionChips(
    selected: Edition,
    onEditionSelected: (Edition) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Edition.entries.forEach { edition ->
            FilterChip(
                selected = selected == edition,
                onClick = { onEditionSelected(edition) },
                label = { Text(stringResource(edition.labelRes)) },
                leadingIcon =
                    if (selected == edition) {
                        {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else {
                        null
                    },
            )
        }
    }
}

/** "2014 rules" or "2024 rules". */
@get:StringRes
val Edition.labelRes: Int
    get() =
        when (this) {
            Edition.Classic -> R.string.edition_2014
            Edition.Modern -> R.string.edition_2024
        }
