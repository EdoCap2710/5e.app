package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.label
import io.github.edocap2710.fiveeapp.core.ui.pluralLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: binds [BrowseScreen] to its [BrowseViewModel]. */
@Composable
internal fun BrowseRoute(
    onOpenKind: (Kind) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BrowseViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BrowseScreen(state = state, onOpenKind = onOpenKind, modifier = modifier)
}

@Composable
internal fun BrowseScreen(
    state: BrowseUiState,
    onOpenKind: (Kind) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        BrowseUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        BrowseUiState.ContentUnavailable -> {
            ScreenPlaceholder(
                title = stringResource(R.string.browse_no_content_title),
                message = stringResource(R.string.browse_no_content_message),
                modifier = modifier,
            )
        }

        is BrowseUiState.Groups -> {
            if (state.groups.isEmpty()) {
                ScreenPlaceholder(
                    title = stringResource(R.string.browse_title),
                    message = stringResource(R.string.browse_empty),
                    modifier = modifier,
                )
            } else {
                BrowseGroups(groups = state.groups, onOpenKind = onOpenKind, modifier = modifier)
            }
        }
    }
}

@Composable
private fun BrowseGroups(
    groups: List<BrowseGroup>,
    onOpenKind: (Kind) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(vertical = 8.dp)) {
        item(key = "title") {
            Text(
                text = stringResource(R.string.browse_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
        }
        groups.forEach { group ->
            item(key = "group-${group.group}") {
                Text(
                    text = group.group.label(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
                )
            }
            items(group.kinds, key = { "${group.group}-${it.kind.id}" }) { item ->
                ListItem(
                    onClick = { onOpenKind(item.kind) },
                    trailingContent = { Text(item.count.toString(), style = MaterialTheme.typography.labelLarge) },
                ) {
                    Text(item.kind.pluralLabel())
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun BrowseScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        BrowseScreen(
            state =
                BrowseUiState.Groups(
                    groups =
                        listOf(
                            BrowseGroup(
                                HomeGroup.Character,
                                listOf(BrowseKind(Kind.Spell, 391), BrowseKind(Kind.Class, 13)),
                            ),
                            BrowseGroup(HomeGroup.Rules, listOf(BrowseKind(Kind.Condition, 15))),
                        ),
                ),
            onOpenKind = {},
        )
    }
}
