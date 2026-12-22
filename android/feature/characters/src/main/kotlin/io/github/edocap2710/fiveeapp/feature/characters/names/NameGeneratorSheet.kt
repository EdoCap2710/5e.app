package io.github.edocap2710.fiveeapp.feature.characters.names

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.names.NameGender
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** What the name generator can ask for. */
internal data class NameActions(
    val onStyle: (String) -> Unit = {},
    val onGender: (NameGender) -> Unit = {},
    val onSurname: (Boolean) -> Unit = {},
    val onMore: () -> Unit = {},
    val onPick: (String) -> Unit = {},
)

/** The name generator in a sheet from the bottom, at first with names for the species [speciesId]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NameGeneratorRoute(
    speciesId: String?,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    viewModel: NameGeneratorViewModel = koinViewModel(key = "names-$speciesId") { parametersOf(speciesId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberBottomSheetState(SheetValue.Hidden)) {
        NameGenerator(
            state,
            NameActions(
                onStyle = viewModel::onStyle,
                onGender = viewModel::onGender,
                onSurname = viewModel::onSurname,
                onMore = viewModel::onMore,
                onPick = onPick,
            ),
        )
    }
}

/** Whose names, which of them, and the names suggested: a tap takes one. */
@Composable
internal fun NameGenerator(
    state: NamesUiState,
    actions: NameActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "settings") {
            Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TitleRow(actions.onMore)
                PeopleField(state, actions.onStyle)
                NameKinds(state, actions)
            }
        }
        items(state.names) { name ->
            val use = stringResource(R.string.names_use, name)
            Text(
                name,
                style = MaterialTheme.typography.titleMedium,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = use, role = Role.Button) { actions.onPick(name) }
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .padding(horizontal = 24.dp, vertical = 4.dp),
            )
        }
    }
}

/** The title with the button for other names, always in view above them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TitleRow(onMore: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.names_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        FilledTonalButton(onClick = onMore) { Text(stringResource(R.string.names_more)) }
    }
}

/** Which given names, where the people tells them apart, and whether more than those. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameKinds(
    state: NamesUiState,
    actions: NameActions,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.gendered) {
            NameGender.entries.forEach { gender ->
                FilterChip(
                    selected = state.gender == gender,
                    onClick = { actions.onGender(gender) },
                    label = { Text(stringResource(gender.labelRes)) },
                )
            }
        }
        if (state.hasSurnames) {
            FilterChip(
                selected = state.withSurname,
                onClick = { actions.onSurname(!state.withSurname) },
                label = { Text(stringResource(R.string.names_surname)) },
            )
        }
    }
}

private val NameGender.labelRes: Int
    get() =
        when (this) {
            NameGender.Any -> R.string.names_any
            NameGender.Feminine -> R.string.names_feminine
            NameGender.Masculine -> R.string.names_masculine
        }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeopleField(
    state: NamesUiState,
    onStyle: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = state.style,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.names_people)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.exposedDropdownSize(),
        ) {
            state.styles.forEach { style ->
                DropdownMenuItem(
                    text = { Text(style) },
                    onClick = {
                        open = false
                        onStyle(style)
                    },
                )
            }
        }
    }
}

@PreviewLightDark
@Preview(fontScale = 2f)
@Composable
private fun NameGeneratorPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            NameGenerator(
                NamesUiState(
                    styles = listOf("Dwarf", "Elf"),
                    style = "Dwarf",
                    gendered = true,
                    hasSurnames = true,
                    names = listOf("Brunna Stonehelm", "Torvek Coalbeard", "Hildra Deepdelver"),
                ),
                NameActions(),
            )
        }
    }
}
