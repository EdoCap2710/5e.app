package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.header.HeaderField
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import io.github.edocap2710.fiveeapp.core.render.HeaderCard
import io.github.edocap2710.fiveeapp.core.render.RenderCallbacks
import io.github.edocap2710.fiveeapp.core.render.bodyContentItems
import io.github.edocap2710.fiveeapp.core.ui.books.BooksAction
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.label
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Stateful entry point: binds [DetailScreen] to the [DetailViewModel] of [entryId].
 *
 * @param onOpenEntry a link was followed; push the detail of that entry.
 * @param onBack the up arrow was tapped.
 */
@Composable
internal fun DetailRoute(
    entryId: EntryId,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = koinViewModel(parameters = { parametersOf(entryId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnOpenEntry by rememberUpdatedState(onOpenEntry)
    LaunchedEffect(state.pendingNavigation) {
        state.pendingNavigation?.let { target ->
            viewModel.onNavigationHandled()
            currentOnOpenEntry(target)
        }
    }
    val previewActions =
        remember(viewModel) {
            PreviewActions(
                onBack = viewModel::onPreviewBack,
                onOpen = viewModel::onPreviewOpen,
                onDismiss = viewModel::onPreviewDismiss,
            )
        }
    val diceActions =
        remember(viewModel) {
            DiceActions(
                onReroll = viewModel::onDiceReroll,
                onAdvantage = viewModel::onDiceAdvantage,
                onVariant = viewModel::onDiceVariant,
                onLevel = viewModel::onDiceLevel,
                onDismiss = viewModel::onDiceDismiss,
            )
        }
    val classPageActions =
        remember(viewModel) {
            ClassPageActions(
                onOpenPicker = viewModel::onOpenSubclassPicker,
                onDismissPicker = viewModel::onDismissSubclassPicker,
                onSelect = viewModel::onSubclassSelected,
                onOpenSubclass = { id ->
                    viewModel.onDismissSubclassPicker()
                    currentOnOpenEntry(id)
                },
            )
        }
    DetailScreen(
        state = state,
        onLinkClick = viewModel::onLinkClick,
        onDiceSpanClick = viewModel::onDiceSpanClick,
        onBack = onBack,
        modifier = modifier,
        previewActions = previewActions,
        diceActions = diceActions,
        onVersionSelected = viewModel::onVersionSelected,
        classPageActions = classPageActions,
        // Favorites and collections keep the concrete version shown.
        actions = { if (state.content is DetailContent.Loaded) EntryLibraryActions(state.shownId) },
    )
}

@Composable
internal fun DetailScreen(
    state: DetailUiState,
    onLinkClick: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onDiceSpanClick: (Inline.Dice) -> Unit = {},
    previewActions: PreviewActions = PreviewActions(),
    diceActions: DiceActions = DiceActions(),
    onVersionSelected: (EntryId) -> Unit = {},
    classPageActions: ClassPageActions = ClassPageActions(),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val callbacks =
        remember(onLinkClick, onDiceSpanClick) {
            RenderCallbacks(onLinkClick = onLinkClick, onDiceSpanClick = onDiceSpanClick)
        }
    Box(modifier = modifier.fillMaxSize()) {
        DetailPage(
            state = state,
            callbacks = callbacks,
            onLinkClick = onLinkClick,
            onBack = onBack,
            actions = actions,
            onVersionSelected = onVersionSelected,
            onOpenSubclassPicker = classPageActions.onOpenPicker,
        )
        DetailOverlays(state = state, callbacks = callbacks, previewActions = previewActions, diceActions = diceActions)
        val classPage = state.classPage
        if (state.subclassPickerVisible && classPage != null) {
            SubclassPickerSheet(page = classPage, actions = classPageActions)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailPage(
    state: DetailUiState,
    callbacks: RenderCallbacks,
    onLinkClick: (EntryId) -> Unit,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    onVersionSelected: (EntryId) -> Unit,
    onOpenSubclassPicker: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    // The page title is the first item: once it scrolls away, the bar takes over naming the page.
    val titleScrolledAway by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val name = (state.content as? DetailContent.Loaded)?.name
    Column(modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection)) {
        TopAppBar(
            title = {
                AnimatedVisibility(visible = titleScrolledAway && name != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            scrollBehavior = scrollBehavior,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.detail_back))
                }
            },
            actions = {
                // The versions, subclasses and references of a page depend on the books.
                BooksAction()
                actions()
            },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        when (val content = state.content) {
            DetailContent.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            DetailContent.NotFound -> {
                ScreenPlaceholder(
                    title = stringResource(R.string.detail_not_found_title),
                    message = stringResource(R.string.detail_not_found_message),
                )
            }

            is DetailContent.Loaded -> {
                LoadedDetail(
                    content = content,
                    state = state,
                    listState = listState,
                    callbacks = callbacks,
                    onOpenReference = onLinkClick,
                    onVersionSelected = onVersionSelected,
                    onOpenSubclassPicker = onOpenSubclassPicker,
                )
            }
        }
    }
}

@Composable
private fun LoadedDetail(
    content: DetailContent.Loaded,
    state: DetailUiState,
    listState: LazyListState,
    callbacks: RenderCallbacks,
    onOpenReference: (EntryId) -> Unit,
    onVersionSelected: (EntryId) -> Unit,
    onOpenSubclassPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val images = state.images
    val referencedBy = state.referencedBy
    // Lazy, so that a long body (a class with its features, a legendary monster) is composed block by
    // block as it scrolls into view instead of all at once when the page opens.
    LazyColumn(modifier = modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(16.dp)) {
        item(key = "title", contentType = "title") {
            Text(
                text = content.name,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = ItemSpacing).semantics { heading() },
            )
        }
        item(key = "source", contentType = "source") {
            Text(
                text = stringResource(R.string.detail_kind_source, content.kind.label(), sourceLine(content)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = ItemSpacing),
            )
        }
        if (state.versions.size > 1) {
            item(key = "versions", contentType = "versions") {
                VersionPicker(
                    versions = state.versions,
                    shownId = state.shownId,
                    onSelect = onVersionSelected,
                    modifier = Modifier.padding(bottom = ItemSpacing),
                )
            }
        }
        item(key = "header", contentType = "header") {
            HeaderCard(
                header = content.header,
                callbacks = callbacks,
                kind = content.kind,
                images = images,
                modifier = Modifier.padding(bottom = ItemSpacing),
            )
        }
        val classPage = state.classPage
        if (classPage != null) {
            classPageItems(
                page = classPage,
                callbacks = callbacks,
                images = images,
                onOpenPicker = onOpenSubclassPicker,
            )
        } else {
            bodyContentItems(blocks = content.blocks, callbacks = callbacks, images = images)
        }
        lore(content = content, images = images, callbacks = callbacks)
        if (referencedBy.isNotEmpty()) {
            item(key = "referencedBy", contentType = "referencedBy") {
                ReferencedBy(entries = referencedBy, onOpen = onOpenReference)
            }
        }
    }
}

/** Space between the title, the source line, the header card and the body; the body blocks use the same. */
private val ItemSpacing = 12.dp

/**
 * The entry's lore (contract §4.1 `fluff`) under its own heading, its pictures first. Hidden when there
 * is no lore text and the pictures cannot be shown.
 */
private fun LazyListScope.lore(
    content: DetailContent.Loaded,
    images: ImageSettings,
    callbacks: RenderCallbacks,
) {
    val pictures = if (images.enabled) content.images else emptyList()
    if (content.fluff.isEmpty() && pictures.isEmpty()) return
    item(key = "loreHeading", contentType = "loreHeading") {
        Column(
            modifier = Modifier.padding(bottom = ItemSpacing),
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
        ) {
            HorizontalDivider()
            Text(
                text = stringResource(R.string.detail_lore),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
    bodyContentItems(blocks = pictures + content.fluff, callbacks = callbacks, images = images)
}

@Composable
internal fun sourceLine(content: DetailContent.Loaded): String =
    if (content.page == null) {
        content.source
    } else {
        stringResource(R.string.detail_source_page, content.source, content.page)
    }

@Composable
private fun ReferencedBy(
    entries: List<EntrySummary>,
    onOpen: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        HorizontalDivider()
        Text(
            text = stringResource(R.string.detail_referenced_by),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 12.dp).semantics { heading() },
        )
        // The same rows as every other list of the app, lined up with the page text.
        entries.forEachIndexed { index, entry ->
            EntryListRow(
                title = entry.name,
                onClick = { onOpen(entry.id) },
                position = RowPosition.of(index, entries.size),
                subtitle = entry.kind.label(),
                source = sourcesLabel(entry.sources),
                horizontalMargin = 0.dp,
            )
        }
    }
}

private val previewState =
    DetailUiState(
        entryId = EntryId("spell:fireball|xphb"),
        content =
            DetailContent.Loaded(
                name = "Fireball",
                kind = Kind.Spell,
                source = "XPHB",
                page = 241,
                edition = Edition.Modern,
                header =
                    Header(
                        subtitle = listOf(Inline.Text("Level 3 Evocation")),
                        fields = listOf(HeaderField("range", listOf(Inline.Text("150 feet")))),
                    ),
                blocks = listOf(Block.Paragraph(listOf(Inline.Text("A bright streak flashes from you.")))),
            ),
        referencedBy =
            listOf(EntrySummary(EntryId("spell:fire bolt|xphb"), Kind.Spell, "Fire Bolt", "XPHB", null)),
    )

@PreviewLightDark
@Composable
private fun DetailScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        DetailScreen(state = previewState, onLinkClick = {}, onBack = {})
    }
}

@PreviewLightDark
@Composable
private fun DetailScreenNotFoundPreview() {
    FiveeTheme(dynamicColor = false) {
        DetailScreen(
            state = DetailUiState(entryId = EntryId("spell:nope|xphb"), content = DetailContent.NotFound),
            onLinkClick = {},
            onBack = {},
        )
    }
}
