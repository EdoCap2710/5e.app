package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.render.BodyContent
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point: binds [DetailScreen] to the [DetailViewModel] of [entryId]. */
@Composable
internal fun DetailRoute(
    entryId: EntryId,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = koinViewModel(parameters = { parametersOf(entryId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DetailScreen(state = state, modifier = modifier)
}

@Composable
internal fun DetailScreen(
    state: DetailUiState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = state.entryId.value, style = MaterialTheme.typography.headlineMedium)
        Text(text = stringResource(R.string.detail_placeholder), style = MaterialTheme.typography.bodyLarge)
        BodyContent(blocks = state.blocks)
    }
}

@PreviewLightDark
@Composable
private fun DetailScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        DetailScreen(state = DetailUiState(entryId = EntryId("spell:fireball|xphb")))
    }
}
