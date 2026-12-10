package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: binds [FavoritesScreen] to its [FavoritesViewModel]. */
@Composable
internal fun FavoritesRoute(
    modifier: Modifier = Modifier,
    viewModel: FavoritesViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FavoritesScreen(state = state, modifier = modifier)
}

@Composable
internal fun FavoritesScreen(
    state: FavoritesUiState,
    modifier: Modifier = Modifier,
) {
    if (state.favorites.isEmpty()) {
        ScreenPlaceholder(
            title = stringResource(R.string.favorites_title),
            message = stringResource(R.string.favorites_empty),
            modifier = modifier,
        )
    }
}

@PreviewLightDark
@Composable
private fun FavoritesScreenEmptyPreview() {
    FiveeTheme(dynamicColor = false) {
        FavoritesScreen(state = FavoritesUiState())
    }
}
