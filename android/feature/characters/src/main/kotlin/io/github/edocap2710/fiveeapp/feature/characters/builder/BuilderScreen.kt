package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.explain.EntryPart
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.CharacterBooksFilter
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.labelRes
import io.github.edocap2710.fiveeapp.feature.characters.names.NameGeneratorRoute
import io.github.edocap2710.fiveeapp.feature.characters.readable
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Everything the steps of the builder can ask for; forwarded to [BuilderViewModel]. */
internal data class BuilderActions(
    val onEdition: (RulesEdition) -> Unit = {},
    val onBooks: (BookChange) -> Unit = {},
    val onSelectClass: (EntryId) -> Unit = {},
    val onSelectSubclass: (EntryId) -> Unit = {},
    val onSelectSpecies: (EntryId) -> Unit = {},
    val onSelectSize: (Size) -> Unit = {},
    val onSelectBackground: (EntryId) -> Unit = {},
    val onScoreMethod: (AbilityScoreMethod) -> Unit = {},
    val onStandardScore: (Ability, Int) -> Unit = { _, _ -> },
    val onPointBuy: (Ability, Int) -> Unit = { _, _ -> },
    val onRoll: () -> Unit = {},
    val onAssignRoll: (Ability, Int) -> Unit = { _, _ -> },
    val onManualScore: (Ability, Int) -> Unit = { _, _ -> },
    val onIncreaseMode: (IncreaseMode) -> Unit = {},
    val onPlusTwo: (Ability) -> Unit = {},
    val onPlusOne: (Ability) -> Unit = {},
    val onOneOfThree: (Ability) -> Unit = {},
    val onToggleOption: (ChoiceSpec, String) -> Unit = { _, _ -> },
    val onRollGold: (ChoiceSpec) -> Unit = {},
    val onNameChange: (String) -> Unit = {},
    /** Suggest names for the species. */
    val onSuggestNames: () -> Unit = {},
    val onOpenEntry: (EntryId) -> Unit = {},
    val onStep: (BuilderStep) -> Unit = {},
    val onGainLevel: () -> Unit = {},
    val onNextLevel: () -> Unit = {},
    val onOpenLevel: (Int, BuilderStep) -> Unit = { _, _ -> },
    val onLevelDone: () -> Unit = {},
    val onRemoveLastLevel: () -> Unit = {},
    val onSelectLevelClass: (EntryId) -> Unit = {},
    val onHitPoints: (HitPointGain) -> Unit = {},
    val onRollHitPoints: () -> Unit = {},
    val onAdjustHitPoints: (Int) -> Unit = {},
    val onImprovementMode: (ImprovementMode) -> Unit = {},
    val onImproveAbility: (Ability) -> Unit = {},
    val onSelectFeat: (String) -> Unit = {},
    /** Opens or closes the text of an entry under the row with this key. */
    val onToggleText: (String, EntryPart) -> Unit = { _, _ -> },
    val onFilterOptions: (String, String) -> Unit = { _, _ -> },
    val onFilterSpellLevel: (String, Int?) -> Unit = { _, _ -> },
    val onShowAllOptions: (String) -> Unit = {},
)

/** Stateful entry point: binds [BuilderScreen] to its [BuilderViewModel]. */
@Composable
internal fun BuilderRoute(
    characterId: Long?,
    levelUp: Boolean,
    start: BuilderStart?,
    draft: String?,
    entryOpen: Boolean,
    onOpenEntry: (EntryId) -> Unit,
    onSaved: (Long) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BuilderViewModel =
        koinViewModel(key = "builder-$characterId-$levelUp-$start-$draft") {
            parametersOf(characterId, levelUp, start, draft)
        },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onSaved)
    LaunchedEffect(state.savedId) { state.savedId?.let(currentOnSaved) }
    // A new character stays among the drafts; the changes to a saved one would be lost.
    var leaving by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.changed) leaving = true else onClose() }
    // Back closes the entry open beside the builder first.
    BackHandler(enabled = !entryOpen && (state.canGoBack || state.changed)) {
        if (state.canGoBack) viewModel.onBack() else leave()
    }
    if (leaving) {
        LeaveDialog(
            onLeave = {
                leaving = false
                onClose()
            },
            onStay = { leaving = false },
        )
    }
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        NameGeneratorRoute(
            speciesId = state.speciesId,
            onPick = {
                viewModel.onNameChange(it)
                naming = false
            },
            onClose = { naming = false },
        )
    }
    val actions =
        BuilderActions(
            onEdition = viewModel::onEdition,
            onBooks = viewModel::onBooks,
            onSelectClass = viewModel::onSelectClass,
            onSelectSubclass = viewModel::onSelectSubclass,
            onSelectSpecies = viewModel::onSelectSpecies,
            onSelectSize = viewModel::onSelectSize,
            onSelectBackground = viewModel::onSelectBackground,
            onScoreMethod = viewModel::onScoreMethod,
            onStandardScore = viewModel::onStandardScore,
            onPointBuy = viewModel::onPointBuy,
            onRoll = viewModel::onRoll,
            onAssignRoll = viewModel::onAssignRoll,
            onManualScore = viewModel::onManualScore,
            onIncreaseMode = viewModel::onIncreaseMode,
            onPlusTwo = viewModel::onPlusTwo,
            onPlusOne = viewModel::onPlusOne,
            onOneOfThree = viewModel::onOneOfThree,
            onToggleOption = viewModel::onToggleOption,
            onRollGold = viewModel::onRollGold,
            onNameChange = viewModel::onNameChange,
            onSuggestNames = { naming = true },
            onOpenEntry = onOpenEntry,
            onStep = viewModel::onStep,
            onGainLevel = viewModel::onGainLevel,
            onNextLevel = viewModel::onNextLevel,
            onOpenLevel = viewModel::onOpenLevel,
            onLevelDone = viewModel::onLevelDone,
            onRemoveLastLevel = viewModel::onRemoveLastLevel,
            onSelectLevelClass = viewModel::onSelectLevelClass,
            onHitPoints = viewModel::onHitPoints,
            onRollHitPoints = viewModel::onRollHitPoints,
            onAdjustHitPoints = viewModel::onAdjustHitPoints,
            onImprovementMode = viewModel::onImprovementMode,
            onImproveAbility = viewModel::onImproveAbility,
            onSelectFeat = viewModel::onSelectFeat,
            onToggleText = viewModel::onToggleText,
            onFilterOptions = viewModel::onFilterOptions,
            onFilterSpellLevel = viewModel::onFilterSpellLevel,
            onShowAllOptions = { viewModel.onShowAllOptions(it) },
        )
    BuilderScreen(
        state = state,
        actions = actions,
        onPrevious = viewModel::onPrevious,
        onNext = viewModel::onNext,
        onSave = viewModel::onSave,
        onClose = leave,
        modifier = modifier,
        roleplay = { RoleplayStep(viewModel.details, state.name) },
    )
}

@Composable
private fun LeaveDialog(
    onLeave: () -> Unit,
    onStay: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text(stringResource(R.string.builder_leave_title)) },
        text = { Text(stringResource(R.string.builder_leave_text)) },
        confirmButton = { TextButton(onClick = onLeave) { Text(stringResource(R.string.builder_leave)) } },
        dismissButton = { TextButton(onClick = onStay) { Text(stringResource(R.string.builder_stay)) } },
    )
}

/**
 * The builder of a character, or of one of its levels: the step in the top bar, the steps to jump to (a dot marks a
 * step with something left to decide), the current step, and Back / Next (on the last step, Save or what follows
 * a level). The content keeps a readable width on wide windows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BuilderScreen(
    state: BuilderUiState,
    actions: BuilderActions,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    roleplay: @Composable () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { BuilderTitle(state) },
                actions = {
                    // A saved character can be left at any step, not only at the last one.
                    val saves = state.editing && state.step != state.steps.lastOrNull()
                    CharacterBooksFilter(state.shelf, actions.onBooks, iconOnly = saves)
                    if (saves) {
                        TextButton(onClick = onSave, enabled = state.name.isNotBlank() && !state.loading) {
                            Text(stringResource(R.string.level_save))
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.builder_close))
                    }
                },
                windowInsets = WindowInsets(0.dp),
            )
        },
        bottomBar = {
            BuilderBottomBar(state, actions, onPrevious, onNext, onSave)
        },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
                StepHeader(state, actions)
                if (state.loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                } else {
                    StepContent(state, actions, roleplay)
                }
            }
        }
    }
}

@Composable
private fun StepContent(
    state: BuilderUiState,
    actions: BuilderActions,
    roleplay: @Composable () -> Unit,
) {
    when (state.step) {
        BuilderStep.Edition -> EditionStep(state, actions)
        BuilderStep.Class -> ClassStep(state, actions)
        BuilderStep.Species -> SpeciesStep(state, actions)
        BuilderStep.Background -> BackgroundStep(state, actions)
        BuilderStep.Abilities -> AbilitiesStep(state, actions)
        BuilderStep.Choices -> ChoicesStep(state, actions)
        BuilderStep.Equipment -> EquipmentStep(state, actions)
        BuilderStep.Spells -> SpellsStep(state, actions)
        BuilderStep.Levels -> LevelsStep(state, actions)
        BuilderStep.Roleplay -> roleplay()
        BuilderStep.Details -> DetailsStep(state, actions)
        BuilderStep.LevelClass -> LevelClassStep(state, actions)
        BuilderStep.Subclass -> SubclassStep(state, actions)
        BuilderStep.Improvement -> ImprovementStep(state, actions)
        BuilderStep.Recap -> RecapStep(state, actions)
    }
}

/** What is being built, and "Step 3 of 8 · Species". */
@Composable
private fun BuilderTitle(state: BuilderUiState) {
    val progress =
        stringResource(
            R.string.builder_step_progress,
            state.steps.indexOf(state.step).coerceAtLeast(0) + 1,
            state.steps.size,
        )
    Column {
        Text(
            builderTitle(state),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "$progress · ${stringResource(state.step.labelRes)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** What is being built: the character, or the level the player decides ("Level 5"). */
@Composable
private fun builderTitle(state: BuilderUiState): String {
    val level = state.level
    return when {
        level != null && state.name.isNotBlank() -> stringResource(R.string.level_title_named, state.name, level)
        level != null -> stringResource(R.string.level_title, level)
        state.editing -> stringResource(R.string.builder_title_edit)
        else -> stringResource(R.string.builder_title_new)
    }
}

/** A progress bar and the steps as chips that jump to them. */
@Composable
private fun StepHeader(
    state: BuilderUiState,
    actions: BuilderActions,
) {
    val index = state.steps.indexOf(state.step).coerceAtLeast(0)
    val incomplete = state.incompleteSteps
    val listState = rememberLazyListState()
    // Also when the width changes: an entry that opens beside the builder leaves room for fewer steps.
    LaunchedEffect(index) {
        snapshotFlow { listState.layoutInfo.viewportSize.width }.collect { listState.animateScrollToItem(index) }
    }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        LinearProgressIndicator(
            progress = { (index + 1f) / state.steps.size },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(state.steps) { _, step ->
                val label = stringResource(step.labelRes)
                val pending = step in incomplete && step != state.step
                val pendingDescription = stringResource(R.string.builder_step_incomplete, label)
                FilterChip(
                    selected = step == state.step,
                    onClick = { actions.onStep(step) },
                    label = {
                        if (pending) {
                            PendingLabel(label)
                        } else {
                            Text(label)
                        }
                    },
                    modifier =
                        if (pending) {
                            Modifier.semantics {
                                contentDescription = pendingDescription
                            }
                        } else {
                            Modifier
                        },
                )
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

/**
 * The name of a step with something left to decide, with a dot. Not a `BadgedBox`: it reads the baseline of the text,
 * which a lazy list does not have while the builder moves to the pane beside an entry, and that ends the app.
 */
@Composable
private fun PendingLabel(label: String) {
    Box {
        Text(label)
        Badge(Modifier.align(Alignment.TopEnd).offset(x = 6.dp).size(6.dp))
    }
}

@Composable
private fun BuilderBottomBar(
    state: BuilderUiState,
    actions: BuilderActions,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSave: () -> Unit,
) {
    val first = state.steps.firstOrNull() == state.step
    val last = state.steps.lastOrNull() == state.step
    Surface(tonalElevation = 3.dp) {
        // The buttons stay with the content, which does not grow with the window.
        Row(
            Modifier
                .fillMaxWidth()
                .wrapContentWidth()
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(onClick = onPrevious, enabled = !first) { Text(stringResource(R.string.builder_previous)) }
            Spacer(Modifier.weight(1f))
            if (last && state.level != null) {
                LevelEndButtons(state, actions, onSave)
            } else if (last) {
                Button(onClick = onSave, enabled = state.name.isNotBlank() && !state.loading) {
                    Text(stringResource(R.string.builder_save))
                }
            } else {
                Button(onClick = onNext) { Text(stringResource(R.string.builder_next)) }
            }
        }
    }
}

/** After a level: the next one, or back to the character (saved, when the builder was opened for the level up). */
@Composable
private fun LevelEndButtons(
    state: BuilderUiState,
    actions: BuilderActions,
    onSave: () -> Unit,
) {
    if ((state.level ?: 0) < MAX_CHARACTER_LEVEL) {
        OutlinedButton(onClick = actions.onNextLevel, enabled = !state.loading) {
            Text(stringResource(R.string.level_next))
        }
    }
    if (state.levelOnly) {
        Button(onClick = onSave, enabled = !state.loading) { Text(stringResource(R.string.level_save)) }
    } else {
        Button(onClick = actions.onLevelDone, enabled = !state.loading) { Text(stringResource(R.string.level_done)) }
    }
}

/** Content wider than this is centred: lists of options read badly stretched over a tablet. */
internal val MaxContentWidth = 720.dp

@PreviewLightDark
@Composable
private fun BuilderScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        BuilderScreen(BuilderSamples.fighter, BuilderActions(), {}, {}, {}, {})
    }
}

@Preview(widthDp = 1000, heightDp = 700)
@Composable
private fun BuilderScreenWidePreview() {
    FiveeTheme(dynamicColor = false) {
        BuilderScreen(BuilderSamples.fighter.copy(step = BuilderStep.Abilities), BuilderActions(), {}, {}, {}, {})
    }
}
