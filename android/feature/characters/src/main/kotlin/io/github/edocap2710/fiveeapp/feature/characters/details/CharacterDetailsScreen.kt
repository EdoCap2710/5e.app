package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.builder.MaxContentWidth
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point: binds [CharacterDetailsScreen] to its [CharacterDetailsViewModel]. */
@Composable
internal fun CharacterDetailsRoute(
    characterId: Long,
    start: DetailsStart?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CharacterDetailsViewModel = koinViewModel(key = "details-$characterId") { parametersOf(characterId) },
) {
    val state by viewModel.editor.uiState.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onLeave() }
    CharacterDetailsScreen(
        state = state,
        name = name,
        actions = DetailsActions.of(viewModel.editor),
        onBack = {
            viewModel.onLeave()
            onBack()
        },
        modifier = modifier,
        start = start,
    )
}

/** The roleplay details of the saved character [name], to write or change. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharacterDetailsScreen(
    state: DetailsUiState,
    name: String,
    actions: DetailsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    start: DetailsStart? = null,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.details_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.characters_back),
                        )
                    }
                },
                // The app shell already pads the content for the status bar.
                windowInsets = WindowInsets(0.dp),
            )
        },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (!state.loading) {
                ProfileForm(state, name, actions, Modifier.widthIn(max = MaxContentWidth), start)
            }
        }
    }
}

@PreviewLightDark
@Preview(widthDp = 900)
@Composable
private fun CharacterDetailsPreview() {
    FiveeTheme(dynamicColor = false) {
        CharacterDetailsScreen(previewDetails, name = "Nim", actions = DetailsActions(), onBack = {})
    }
}
