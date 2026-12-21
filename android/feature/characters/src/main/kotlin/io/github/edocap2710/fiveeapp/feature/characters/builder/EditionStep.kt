package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.rules.content
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.books.labelRes
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R

/** The first step of a new character: its rules. Changing them later asks first, since the picks go with them. */
@Composable
internal fun EditionStep(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val other = RulesEdition.entries.first { it != state.edition }
    val started = state.log.decisions.any { it !is Decision.SetAbilityScores }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.builder_edition_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RulesEdition.entries.forEach { edition ->
                EditionCard(
                    edition = edition,
                    selected = edition == state.edition,
                    onSelect = {
                        if (edition != state.edition) {
                            if (started) asking = true else actions.onEdition(edition)
                        }
                    },
                )
            }
        }
    }
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.builder_edition_change_title)) },
            text = { Text(stringResource(R.string.builder_edition_change_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        actions.onEdition(other)
                    },
                ) { Text(stringResource(other.content.labelRes)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.characters_cancel)) }
            },
        )
    }
}

@Composable
private fun EditionCard(
    edition: RulesEdition,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onSelect,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.secondaryContainer else colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth().semantics { role = Role.RadioButton },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(edition.content.labelRes), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(
                        when (edition) {
                            RulesEdition.Edition2014 -> R.string.builder_edition_2014
                            RulesEdition.Edition2024 -> R.string.builder_edition_2024
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun EditionStepPreview() {
    FiveeTheme(dynamicColor = false) {
        EditionStep(BuilderUiState(loading = false, step = BuilderStep.Edition), BuilderActions())
    }
}
