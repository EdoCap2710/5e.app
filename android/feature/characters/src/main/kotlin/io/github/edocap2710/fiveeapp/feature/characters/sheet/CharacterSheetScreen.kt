package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.character.StoredDecision
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.UndoSnackbarEffect
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.LevelActions
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStart
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsStart
import io.github.edocap2710.fiveeapp.feature.characters.export.ExportAction
import io.github.edocap2710.fiveeapp.feature.characters.inventory.InventoryActions
import io.github.edocap2710.fiveeapp.feature.characters.inventory.InventoryCard
import io.github.edocap2710.fiveeapp.feature.characters.inventory.InventoryDialog
import io.github.edocap2710.fiveeapp.feature.characters.inventory.InventoryDialogs
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point: binds [CharacterSheetScreen] to its [CharacterSheetViewModel]. */
@Composable
internal fun CharacterSheetRoute(
    characterId: Long,
    onEdit: (BuilderStart?) -> Unit,
    onLevelUp: () -> Unit,
    onAddItem: () -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onEditDetails: (DetailsStart?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CharacterSheetViewModel = koinViewModel(key = "character-$characterId") { parametersOf(characterId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val removed by viewModel.removed.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    UndoSnackbarEffect(
        hostState = snackbar,
        message = removed?.let { stringResource(R.string.inventory_removed, it.name) },
        onUndo = viewModel::onUndoRemove,
        onDismissed = viewModel::onRemoveSeen,
    )
    val rested by viewModel.rested.collectAsStateWithLifecycle()
    UndoSnackbarEffect(
        hostState = snackbar,
        message = rested?.let { stringResource(it.rest.takenRes) },
        onUndo = viewModel::onUndoRest,
        onDismissed = viewModel::onRestSeen,
    )
    CharacterSheetScreen(
        state = state,
        onCorrect = viewModel::onCorrect,
        onEdit = onEdit,
        onOpenEntry = onOpenEntry,
        onBack = onBack,
        modifier = modifier,
        onEditDetails = onEditDetails,
        onLevelUp = onLevelUp,
        levelActions = {
            LevelActions(characterId, onLevelUp, onEdit = { onEdit(null) }, onEditDetails = { onEditDetails(null) })
        },
        exportAction = { sheet -> ExportAction(characterId, sheet) },
        inventoryActions =
            InventoryActions(
                onAdd = onAddItem,
                onToggleUse = viewModel::onToggleUse,
                onToggleAttuned = viewModel::onToggleAttuned,
                onToggleOffHand = viewModel::onToggleOffHand,
                onEditItem = viewModel::onEditItem,
                onRemoveItem = viewModel::onRemoveItem,
                onCoins = viewModel::onCoins,
                onWriteAttack = viewModel::onWriteAttack,
            ),
        resourceActions =
            ResourceActions(
                onUse = viewModel::onUse,
                onSetLeft = viewModel::onSetLeft,
                onRest = viewModel::onRest,
            ),
        snackbar = snackbar,
    )
}

/** The numbers being corrected survive a rotation by their stored ids. */
private val keysSaver =
    listSaver<List<StatKey>, String>(
        save = { keys -> keys.map(StoredDecision::statKeyId) },
        restore = { ids -> ids.mapNotNull(StoredDecision::statKeyOf) },
    )

/** The sheet of a character under a bar with its name, and the dialog that corrects its numbers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharacterSheetScreen(
    state: SheetUiState,
    onCorrect: (Map<StatKey, Int?>) -> Unit,
    onEdit: (BuilderStart?) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onEditDetails: (DetailsStart?) -> Unit = {},
    onLevelUp: () -> Unit = {},
    levelActions: @Composable () -> Unit = {},
    exportAction: @Composable (CharacterSheetModel) -> Unit = {},
    inventoryActions: InventoryActions = InventoryActions(),
    resourceActions: ResourceActions = ResourceActions(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val ready = state as? SheetUiState.Ready
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(ready?.sheet?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.characters_back),
                        )
                    }
                },
                actions = {
                    if (ready != null) {
                        exportAction(ready.sheet)
                        levelActions()
                    }
                },
                windowInsets = WindowInsets(0.dp),
            )
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding()) },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            when (state) {
                SheetUiState.Loading -> {
                    CircularProgressIndicator(Modifier.padding(32.dp))
                }

                SheetUiState.Unavailable -> {
                    ScreenPlaceholder(
                        title = stringResource(R.string.summary_unavailable_title),
                        message = stringResource(R.string.summary_unavailable),
                    )
                }

                is SheetUiState.Ready -> {
                    var correcting by rememberSaveable(stateSaver = keysSaver) { mutableStateOf(emptyList()) }
                    var dialog by rememberSaveable { mutableStateOf<String?>(null) }
                    val inventory = inventoryActions.copy(onOpen = { dialog = it.id })
                    SheetContent(
                        state,
                        SheetActions(
                            onCorrect = { correcting = it },
                            onOpenEntry = onOpenEntry,
                            onDecide = onEdit,
                            onEditDetails = onEditDetails,
                            onLevelUp = onLevelUp,
                            resources = resourceActions,
                            inventory = inventory,
                        ),
                    )
                    InventoryDialogs(dialog?.let(InventoryDialog::of), state.sheet, state.spent, inventory, {
                        dialog =
                            null
                    })
                    val numbers = state.sheet.numbers.filter { it.key in correcting }
                    if (numbers.isNotEmpty()) {
                        CorrectionDialog(
                            numbers = numbers,
                            sheet = state.sheet,
                            onConfirm = {
                                onCorrect(it)
                                correcting = emptyList()
                            },
                            onDismiss = { correcting = emptyList() },
                        )
                    }
                }
            }
        }
    }
}

/** The parts of the sheet the tabs jump to. */
private enum class SheetPart { Overview, Resources, Skills, Attacks, Spells, Features, Equipment, Roleplay }

/** One card of the sheet, or a group that spans every column ([wide]). */
private class SheetBlock(
    val key: String,
    val part: SheetPart,
    val wide: Boolean = false,
    val content: @Composable () -> Unit,
)

/** The cards of the sheet in reading order. */
private fun sheetBlocks(
    state: SheetUiState.Ready,
    actions: SheetActions,
): List<SheetBlock> {
    val sheet = state.sheet
    return buildList {
        add(SheetBlock("identity", SheetPart.Overview, wide = true) { IdentityCard(sheet, actions) })
        if (state.pending.isNotEmpty() || state.problems.isNotEmpty()) {
            add(
                SheetBlock("open", SheetPart.Overview, wide = true) {
                    OpenPointsCard(state.pendingLines(), state.problemLines(), actions)
                },
            )
        }
        add(SheetBlock("vitals", SheetPart.Overview, wide = true) { Vitals(sheet, actions) })
        add(SheetBlock("abilities", SheetPart.Overview, wide = true) { Abilities(sheet, actions) })
        if (sheet.resources.isNotEmpty()) {
            add(
                SheetBlock("resources", SheetPart.Resources) {
                    ResourcesCard(sheet.resources, state.spent, actions)
                },
            )
        }
        add(SheetBlock("skills", SheetPart.Skills) { SkillsCard(sheet, actions) })
        add(SheetBlock("senses", SheetPart.Skills) { SensesCard(sheet, actions) })
        add(SheetBlock("proficiencies", SheetPart.Skills) { ProficienciesCard(sheet) })
        add(SheetBlock("attacks", SheetPart.Attacks) { AttacksCard(sheet, state.spent, actions) })
        if (sheet.hasCastingNumbers) {
            add(SheetBlock("casting", SheetPart.Spells) { SpellcastingCard(sheet, actions) })
        }
        state.copySpellStart()?.let { start ->
            add(SheetBlock("copy-spell", SheetPart.Spells) { CopySpell(start, actions) })
        }
        sheet.spells.forEach { group ->
            add(
                SheetBlock("spells-${group.level}", SheetPart.Spells) {
                    SpellsCard(group, sheet.hasSeveralSpellSources, actions)
                },
            )
        }
        sheet.features.forEach { group ->
            add(
                SheetBlock("features-${group.source}-${group.entry?.id?.value}", SheetPart.Features) {
                    FeaturesCard(group, state.spent, actions)
                },
            )
        }
        add(SheetBlock("equipment", SheetPart.Equipment) { InventoryCard(sheet, state.equipmentProblems(), actions) })
        sheet.profile.writtenGroups().forEach { group ->
            add(
                SheetBlock("roleplay-$group", SheetPart.Roleplay) { RoleplayCard(group, sheet.profile, actions) },
            )
        }
        if (sheet.profile.isEmpty) {
            add(SheetBlock("roleplay-add", SheetPart.Equipment, wide = true) { AddRoleplay(actions) })
        }
    }
}

private val TwoColumnsWidth = 640.dp
private val ThreeColumnsWidth = 1080.dp

/** As many columns of cards as the pane has room for; larger text needs wider columns. */
private fun columnsFor(
    width: Dp,
    fontScale: Float,
): Int {
    val scale = fontScale.coerceAtLeast(1f)
    return when {
        width >= ThreeColumnsWidth * scale -> 3
        width >= TwoColumnsWidth * scale -> 2
        else -> 1
    }
}

/** The cards in one to three columns, under tabs that jump to the parts of the sheet. */
@Composable
private fun SheetContent(
    state: SheetUiState.Ready,
    actions: SheetActions,
) {
    val gridState = rememberLazyStaggeredGridState()
    val scope = rememberCoroutineScope()
    // Known once the cards are listed, long before one of them is tapped.
    var equipment = 0
    val showEquipment: () -> Unit = { scope.launch { gridState.animateScrollToItem(equipment) } }
    val blocks = sheetBlocks(state, actions.copy(onShowEquipment = showEquipment))
    equipment = blocks.indexOfFirst { it.part == SheetPart.Equipment }
    Column {
        PartTabs(blocks, gridState)
        BoxWithConstraints(Modifier.weight(1f)) {
            val columns = columnsFor(maxWidth, LocalDensity.current.fontScale)
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(columns),
                state = gridState,
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp),
                verticalItemSpacing = SheetSpacing,
                horizontalArrangement = Arrangement.spacedBy(SheetSpacing),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    blocks,
                    key = { it.key },
                    span = { if (it.wide) StaggeredGridItemSpan.FullLine else StaggeredGridItemSpan.SingleLane },
                ) { block -> block.content() }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PartTabs(
    blocks: List<SheetBlock>,
    gridState: LazyStaggeredGridState,
) {
    val parts = blocks.map { it.part }.distinct()
    val partOfBlock = blocks.map { it.part }
    val scope = rememberCoroutineScope()
    val current by remember(partOfBlock) { derivedStateOf { gridState.currentPart(partOfBlock) } }
    SecondaryScrollableTabRow(selectedTabIndex = parts.indexOf(current), edgePadding = 8.dp) {
        parts.forEach { part ->
            Tab(
                selected = part == current,
                onClick = {
                    val index = partOfBlock.indexOf(part)
                    scope.launch { gridState.animateScrollToItem(index) }
                },
                text = { Text(part.label()) },
            )
        }
    }
}

/**
 * The part being read: the one of the last card that starts in the top of the viewport. At the ends of the
 * list it is the first and the last part, whose cards may never get there.
 */
private fun LazyStaggeredGridState.currentPart(partOfBlock: List<SheetPart>): SheetPart {
    val cards = layoutInfo.visibleItemsInfo
    // Not laid out yet: back from an entry, the list already knows where it was.
    if (cards.isEmpty()) return partOfBlock.getOrElse(firstVisibleItemIndex) { partOfBlock.first() }
    val reached = layoutInfo.viewportStartOffset + layoutInfo.viewportSize.height * READING_LINE
    val index = cards.filter { it.offset.y <= reached }.maxOfOrNull { it.index } ?: 0
    return when {
        !canScrollBackward -> partOfBlock.first()
        !canScrollForward -> partOfBlock.last()
        else -> partOfBlock.getOrElse(index) { partOfBlock.first() }
    }
}

/** How far down the viewport a card has to start to be the one being read. */
private const val READING_LINE = 0.3f

@Composable
private fun SheetPart.label(): String =
    stringResource(
        when (this) {
            SheetPart.Overview -> R.string.sheet_section_overview
            SheetPart.Resources -> R.string.resources_title
            SheetPart.Skills -> R.string.sheet_section_skills
            SheetPart.Attacks -> R.string.sheet_section_attacks
            SheetPart.Spells -> R.string.summary_spells
            SheetPart.Features -> R.string.summary_features
            SheetPart.Equipment -> R.string.summary_equipment
            SheetPart.Roleplay -> R.string.details_title
        },
    )

@Composable
private fun PreviewSheet(state: SheetUiState) {
    FiveeTheme(dynamicColor = false) {
        CharacterSheetScreen(state, onCorrect = {}, onEdit = {}, onOpenEntry = {}, onBack = {})
    }
}

@PreviewLightDark
@Preview(fontScale = 1.5f)
@Composable
private fun SheetPreview() = PreviewSheet(SheetUiState.Ready(SheetSamples.wizardCleric))

@Preview(widthDp = 840, heightDp = 1000)
@Composable
private fun SheetWidePreview() =
    PreviewSheet(
        SheetUiState.Ready(
            SheetSamples.wizardCleric,
            pending = listOf(PendingDecision.Background, PendingDecision.Species),
        ),
    )

@PreviewLightDark
@Composable
private fun SheetUnavailablePreview() = PreviewSheet(SheetUiState.Unavailable)
