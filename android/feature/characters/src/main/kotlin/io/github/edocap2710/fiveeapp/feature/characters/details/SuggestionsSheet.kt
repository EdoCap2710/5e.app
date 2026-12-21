package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestion
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R

/** The background's [suggestions] for [field], the ones in its text marked; it closes once the field has enough. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SuggestionsSheet(
    field: ProfileField,
    suggestions: List<CharacteristicSuggestion>,
    picked: List<String>,
    onToggle: (String) -> Unit,
    onClose: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden)) {
        SuggestionList(
            field = field,
            suggestions = suggestions,
            picked = picked,
            onToggle = { text ->
                onToggle(text)
                if (text !in picked && picked.size + 1 >= field.suggestionCount) onClose()
            },
        )
    }
}

@Composable
private fun SuggestionList(
    field: ProfileField,
    suggestions: List<CharacteristicSuggestion>,
    picked: List<String>,
    onToggle: (String) -> Unit,
) {
    LazyColumn {
        item {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp)) {
                Text(
                    stringResource(field.labelRes),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    stringResource(
                        if (field.suggestionCount > 1) {
                            R.string.details_suggestions_two
                        } else {
                            R.string.details_suggestions
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        itemsIndexed(suggestions) { index, suggestion ->
            SuggestionRow(index + 1, suggestion, suggestion.text in picked) { onToggle(suggestion.text) }
        }
    }
}

@Composable
private fun SuggestionRow(
    number: Int,
    suggestion: CharacteristicSuggestion,
    picked: Boolean,
    onToggle: () -> Unit,
) {
    Surface(color = if (picked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = picked, role = Role.Checkbox, onValueChange = { onToggle() })
                .heightIn(min = 56.dp)
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                number.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(min = 20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(suggestion.text, style = MaterialTheme.typography.bodyLarge)
                suggestion.alignment?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (picked) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@PreviewLightDark
@Composable
private fun SuggestionsPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            SuggestionList(
                field = ProfileField.Ideals,
                suggestions =
                    listOf(
                        CharacteristicSuggestion("Change. Nothing should stay as it is.", "Chaotic"),
                        CharacteristicSuggestion("Honor. I keep my word, whatever it costs me.", "Lawful"),
                        CharacteristicSuggestion("Friends. The others come first.", "Good"),
                    ),
                picked = listOf("Friends. The others come first."),
                onToggle = {},
            )
        }
    }
}
