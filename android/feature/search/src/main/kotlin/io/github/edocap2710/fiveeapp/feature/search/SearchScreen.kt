package io.github.edocap2710.fiveeapp.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.books.BooksFilter
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.pluralLabel
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.core.ui.subtitleLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import io.github.edocap2710.fiveeapp.core.ui.R as CoreUiR

/** Stateful entry point: binds [SearchScreen] to the [SearchViewModel] of this search (restricted to [kind]). */
@Composable
internal fun SearchRoute(
    kind: Kind?,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    selectedEntry: EntryId? = null,
    viewModel: SearchViewModel = koinViewModel(parameters = { parametersOf(kind) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onKindToggle = viewModel::onKindToggle,
        onClearKinds = viewModel::onClearKinds,
        onClearRecent = viewModel::onClearRecent,
        onOpenEntry = onOpenEntry,
        onBack = onBack,
        modifier = modifier,
        selectedEntry = selectedEntry,
    )
}

/**
 * The search screen, pushed onto the back stack of whichever tab opened it: a back button and the search
 * field (focused when the screen first opens), kind chips, then the results grouped by kind. Before anything is
 * typed it lists the last pages opened.
 */
@Composable
internal fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onKindToggle: (Kind) -> Unit = {},
    onClearKinds: () -> Unit = {},
    onClearRecent: () -> Unit = {},
    selectedEntry: EntryId? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val openEntry = { id: EntryId ->
        keyboard?.hide()
        onOpenEntry(id)
    }
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.search_back))
            }
            SearchField(query = state.query, onQueryChange = onQueryChange, modifier = Modifier.weight(1f))
        }
        BooksFilter(Modifier.padding(horizontal = 16.dp))
        val searchIcon = rememberVectorPainter(Icons.Filled.Search)
        when (val results = state.results) {
            SearchResults.Idle -> {
                if (state.selectedKinds.isNotEmpty()) {
                    KindFilterRow(
                        kinds = state.selectedKinds.toList(),
                        selected = state.selectedKinds,
                        onKindToggle = onKindToggle,
                    )
                }
                if (state.recent.isEmpty()) {
                    // Near the top: the keyboard is open and would hide a centred hint.
                    ScreenPlaceholder(
                        title = stringResource(R.string.search_idle_title),
                        message = stringResource(R.string.search_idle_message),
                        icon = searchIcon,
                        alignment = Alignment.Top,
                    )
                } else {
                    RecentList(state.recent, selectedEntry, openEntry, onClearRecent)
                }
            }

            SearchResults.ContentUnavailable -> {
                ScreenPlaceholder(
                    title = stringResource(R.string.search_no_content_title),
                    message = stringResource(R.string.search_no_content_message),
                    alignment = Alignment.Top,
                )
            }

            is SearchResults.NoResults -> {
                ScreenPlaceholder(
                    title = stringResource(R.string.search_no_results_title),
                    message = stringResource(R.string.search_no_results_message, results.query),
                    icon = searchIcon,
                    alignment = Alignment.Top,
                )
            }

            is SearchResults.Found -> {
                if (results.kinds.size > 1 || state.selectedKinds.isNotEmpty()) {
                    KindFilterRow(kinds = results.kinds, selected = state.selectedKinds, onKindToggle = onKindToggle)
                }
                if (results.groups.isEmpty() && results.inText.isEmpty()) {
                    // Hits exist, but none of the selected kinds: offer the way out.
                    ScreenPlaceholder(
                        title = stringResource(R.string.search_no_results_title),
                        message = stringResource(R.string.search_no_results_in_kinds, state.query.trim()),
                        icon = searchIcon,
                        alignment = Alignment.Top,
                        action = {
                            FilledTonalButton(onClick = onClearKinds) {
                                Text(stringResource(R.string.search_all_kinds))
                            }
                        },
                    )
                } else {
                    SearchResultList(results, selectedEntry, openEntry)
                }
            }
        }
    }
}

/** Filter chips restricting the results to some kinds. */
@Composable
private fun KindFilterRow(
    kinds: List<Kind>,
    selected: Set<Kind>,
    onKindToggle: (Kind) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Start scrolled to the first selected chip, so a restriction set on opening (a kind list's search) shows.
    val state =
        rememberLazyListState(initialFirstVisibleItemIndex = kinds.indexOfFirst { it in selected }.coerceAtLeast(0))
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(kinds, key = { it.id }) { kind ->
            FilterChip(
                selected = kind in selected,
                onClick = { onKindToggle(kind) },
                label = { Text(kind.pluralLabel()) },
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    // Focus the field once, when the search opens; not again when coming back from a result.
    var focused by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!focused) {
            focused = true
            focusRequester.requestFocus()
        }
    }
    // A pill like the search launcher of the home, so opening the search feels like the same field waking up.
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                stringResource(CoreUiR.string.search_launcher_hint),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.search_clear))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = modifier.focusRequester(focusRequester),
    )
}

/** Hits by name first; those that only mention the words come after, under a line that says so. */
@Composable
private fun SearchResultList(
    results: SearchResults.Found,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        results.groups.forEach { group -> resultGroup(group, "name", selectedEntry, onOpenEntry) }
        if (results.inText.isNotEmpty()) {
            item(key = "in-text", contentType = "section") {
                Text(
                    text = stringResource(R.string.search_in_text),
                    style = MaterialTheme.typography.titleMedium,
                    modifier =
                        Modifier
                            .padding(start = 16.dp, end = 16.dp, top = 24.dp)
                            .semantics { heading() },
                )
            }
        }
        results.inText.forEach { group -> resultGroup(group, "text", selectedEntry, onOpenEntry) }
    }
}

/** The hits of one kind under its name; [section] keeps the key of a kind that is in both parts apart. */
private fun LazyListScope.resultGroup(
    group: SearchResultGroup,
    section: String,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
) {
    item(key = "$section-${group.kind.id}", contentType = "header") {
        GroupTitle(group.kind.pluralLabel(), Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp))
    }
    entryRows(group.entries, selectedEntry, onOpenEntry)
}

private fun LazyListScope.entryRows(
    entries: List<EntrySummary>,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
) {
    itemsIndexed(entries, key = { _, entry -> entry.id.value }, contentType = { _, _ -> "entry" }) { index, entry ->
        EntryListRow(
            title = entry.name,
            onClick = { onOpenEntry(entry.id) },
            position = RowPosition.of(index, entries.size),
            subtitle = entry.subtitleLabel(),
            source = sourcesLabel(entry.sources),
            selected = entry.id == selectedEntry,
        )
    }
}

@Composable
private fun GroupTitle(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() },
    )
}

/** The last pages opened, with the way to forget them. */
@Composable
private fun RecentList(
    entries: List<EntrySummary>,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item(key = "recent", contentType = "header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GroupTitle(stringResource(R.string.search_recent), Modifier.weight(1f))
                TextButton(onClick = onClear) { Text(stringResource(R.string.search_recent_clear)) }
            }
        }
        entryRows(entries, selectedEntry, onOpenEntry)
    }
}

private val previewGroups =
    listOf(
        SearchResultGroup(
            Kind.Spell,
            listOf(
                EntrySummary(EntryId("spell:fireball|xphb"), Kind.Spell, "Fireball", "XPHB", "Level 3 Evocation"),
                EntrySummary(EntryId("spell:fire bolt|xphb"), Kind.Spell, "Fire Bolt", "XPHB", "Evocation Cantrip"),
            ),
        ),
        SearchResultGroup(
            Kind.Condition,
            listOf(EntrySummary(EntryId("condition:prone|xphb"), Kind.Condition, "Prone", "XPHB", null)),
        ),
    )

@PreviewLightDark
@Composable
private fun SearchScreenResultsPreview() {
    FiveeTheme(dynamicColor = false) {
        SearchScreen(
            state =
                SearchUiState(
                    query = "fire",
                    results = SearchResults.Found(previewGroups.take(1), previewGroups.drop(1)),
                ),
            onQueryChange = {},
            onOpenEntry = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenIdlePreview() {
    FiveeTheme(dynamicColor = false) {
        SearchScreen(state = SearchUiState(), onQueryChange = {}, onOpenEntry = {})
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenRecentPreview() {
    FiveeTheme(dynamicColor = false) {
        SearchScreen(
            state = SearchUiState(recent = previewGroups.flatMap { it.entries }),
            onQueryChange = {},
            onOpenEntry = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenNothingInKindPreview() {
    FiveeTheme(dynamicColor = false) {
        SearchScreen(
            state =
                SearchUiState(
                    query = "prone",
                    selectedKinds = setOf(Kind.Spell),
                    results = SearchResults.Found(emptyList(), kinds = listOf(Kind.Condition, Kind.Spell)),
                ),
            onQueryChange = {},
            onOpenEntry = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SearchScreenNoResultsPreview() {
    FiveeTheme(dynamicColor = false) {
        SearchScreen(
            state = SearchUiState(query = "zzz", results = SearchResults.NoResults("zzz")),
            onQueryChange = {},
            onOpenEntry = {},
        )
    }
}
