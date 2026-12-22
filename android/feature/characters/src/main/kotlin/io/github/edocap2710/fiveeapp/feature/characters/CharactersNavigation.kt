package io.github.edocap2710.fiveeapp.feature.characters

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderRoute
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStart
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderViewModel
import io.github.edocap2710.fiveeapp.feature.characters.builder.DraftSaving
import io.github.edocap2710.fiveeapp.feature.characters.details.CharacterDetailsRoute
import io.github.edocap2710.fiveeapp.feature.characters.details.CharacterDetailsViewModel
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsSources
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsStart
import io.github.edocap2710.fiveeapp.feature.characters.export.ExportViewModel
import io.github.edocap2710.fiveeapp.feature.characters.export.ImportViewModel
import io.github.edocap2710.fiveeapp.feature.characters.export.OfficialSheetsRoute
import io.github.edocap2710.fiveeapp.feature.characters.export.OfficialSheetsViewModel
import io.github.edocap2710.fiveeapp.feature.characters.inventory.ItemPickerRoute
import io.github.edocap2710.fiveeapp.feature.characters.inventory.ItemPickerViewModel
import io.github.edocap2710.fiveeapp.feature.characters.names.NameGeneratorViewModel
import io.github.edocap2710.fiveeapp.feature.characters.portrait.CoilPictureCropper
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PictureCropper
import io.github.edocap2710.fiveeapp.feature.characters.sheet.CharacterSheetRoute
import io.github.edocap2710.fiveeapp.feature.characters.sheet.CharacterSheetViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.Serializable
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/** Navigation 3 key of the characters destination: the list of characters. */
@Serializable
data object CharactersKey : NavKey

/** Navigation 3 key of a saved character's sheet. */
@Serializable
data class CharacterKey(
    val characterId: Long,
) : NavKey

/**
 * Navigation 3 key of the builder: a new character (from the draft [draft], if given), the character [characterId]
 * to edit (from [start], if given), or with [levelUp] that character gaining a level.
 */
@Serializable
data class BuilderKey(
    val characterId: Long? = null,
    val levelUp: Boolean = false,
    val start: BuilderStart? = null,
    val draft: String? = null,
) : NavKey

/** Navigation 3 key of the list of items to add to the character [characterId]. */
@Serializable
data class ItemPickerKey(
    val characterId: Long,
) : NavKey

/** Navigation 3 key of the roleplay details of a saved character, opened at [start]. */
@Serializable
data class CharacterDetailsKey(
    val characterId: Long,
    val start: DetailsStart? = null,
) : NavKey

/** Navigation 3 key of the blank official sheets the app fills in; opened from the settings. */
@Serializable
data object OfficialSheetsKey : NavKey

/**
 * Registers the characters destinations; call it inside the app's `entryProvider { }`. The list is a list pane. The
 * builder and a character's sheet have the whole window to themselves until an entry is opened from them: then, on
 * wide windows, they are the list pane beside that entry.
 *
 * @param onNewCharacter the new character action was tapped.
 * @param onOpenDraft a character left in the builder, given by the key of its draft, was tapped.
 * @param onOpenCharacter a character was tapped, or the builder saved one.
 * @param onEditCharacter the sheet's edit action was tapped, or with a start something still to decide on it.
 * @param onLevelUp the sheet's level up action was tapped.
 * @param onAddItem the sheet's add item action was tapped.
 * @param onEditDetails the sheet asks to write the roleplay details, from a given field if there is a start.
 * @param onOpenEntry an option or feature asks to show its compendium entry.
 * @param onBack the builder or the sheet asks to go back.
 * @param detailPlaceholder shown in the detail pane on wide windows while nothing is open there.
 * @param entryOpen whether a compendium entry is on top of the back stack.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
fun EntryProviderScope<NavKey>.charactersEntries(
    onNewCharacter: () -> Unit,
    onOpenDraft: (String) -> Unit,
    onOpenCharacter: (Long) -> Unit,
    onEditCharacter: (Long, BuilderStart?) -> Unit,
    onLevelUp: (Long) -> Unit,
    onAddItem: (Long) -> Unit,
    onEditDetails: (Long, DetailsStart?) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    detailPlaceholder: @Composable () -> Unit,
    entryOpen: Boolean = false,
) {
    val listPane = ListDetailSceneStrategy.listPane(detailPlaceholder = { detailPlaceholder() })
    val wholeWindow = if (entryOpen) listPane else emptyMap()
    entry<CharactersKey>(metadata = listPane) {
        CharactersRoute(
            onNewCharacter = onNewCharacter,
            onOpenDraft = onOpenDraft,
            onOpenCharacter = onOpenCharacter,
        )
    }
    entry<BuilderKey>(metadata = wholeWindow) { key ->
        BuilderRoute(
            characterId = key.characterId,
            levelUp = key.levelUp,
            start = key.start,
            draft = key.draft,
            entryOpen = entryOpen,
            onOpenEntry = onOpenEntry,
            onSaved = onOpenCharacter,
            onClose = onBack,
        )
    }
    entry<CharacterKey>(metadata = wholeWindow) { key ->
        CharacterSheetRoute(
            characterId = key.characterId,
            onEdit = { start -> onEditCharacter(key.characterId, start) },
            onLevelUp = { onLevelUp(key.characterId) },
            onAddItem = { onAddItem(key.characterId) },
            onOpenEntry = onOpenEntry,
            onEditDetails = { start -> onEditDetails(key.characterId, start) },
            onBack = onBack,
        )
    }
    entry<ItemPickerKey>(metadata = listPane) { key ->
        ItemPickerRoute(characterId = key.characterId, onOpenEntry = onOpenEntry, onBack = onBack)
    }
    entry<CharacterDetailsKey> { key -> CharacterDetailsRoute(key.characterId, key.start, onBack) }
    entry<OfficialSheetsKey> { OfficialSheetsRoute(onBack = onBack) }
}

/** Shown in the detail pane of a wide window while no character or entry is open there. */
@Composable
fun CharactersPanePlaceholder(modifier: Modifier = Modifier) {
    ScreenPlaceholder(
        title = stringResource(R.string.characters_pane_title),
        message = stringResource(R.string.characters_pane_message),
        modifier = modifier,
    )
}

/** Koin bindings of the characters feature; add it to the app's module list. */
val charactersModule =
    module {
        viewModel { CharactersViewModel(repository = get(), drafting = get()) }
        viewModel { params -> NameGeneratorViewModel(speciesId = params[0], source = get()) }
        viewModel { ImportViewModel(transfer = get(), files = get()) }
        viewModel { OfficialSheetsViewModel(repository = get(), files = get()) }
        viewModel { params ->
            ExportViewModel(
                characterId = params.get(),
                officialSheets = get(),
                transfer = get(),
                files = get(),
                savedState = get(),
            )
        }
        viewModel { params ->
            CharacterSheetViewModel(
                characterId = params.get(),
                repository = get(),
                preferences = get(),
                rulesLoader = get(),
                library = get(),
                sheetLoader = get(),
            )
        }
        single<PictureCropper> { CoilPictureCropper(androidContext(), get()) }
        // One at a time: what is written last is saved last.
        single(named(DETAILS_SAVING)) { CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1)) }
        factory { DraftSaving(drafts = get(), details = get(), scope = get(named(DETAILS_SAVING))) }
        viewModel { params ->
            CharacterDetailsViewModel(
                characterId = params.get(),
                repository = get(),
                source = get(),
                cropper = get(),
                savedState = get(),
                saving = get(named(DETAILS_SAVING)),
            )
        }
        viewModel { params ->
            ItemPickerViewModel(
                characterId = params.get(),
                characters = get(),
                entries = get(),
                preferences = get(),
                rulesLoader = get(),
                library = get(),
                savedState = get(),
            )
        }
        viewModel { params ->
            LevelActionsViewModel(
                characterId = params.get(),
                repository = get(),
                preferences = get(),
                loader = get(),
                library = get(),
            )
        }
        viewModel { params ->
            BuilderViewModel(
                characterId = params[0],
                levelUp = params[1],
                start = params[2],
                draftKey = params[3],
                characters = get(),
                preferences = get(),
                loader = get(),
                library = get(),
                source = get(),
                savedState = get(),
                detailsSources = DetailsSources(suggestions = get(), cropper = get(), drafts = get()),
                drafting = get(),
                explanations = get(),
            )
        }
    }

private const val DETAILS_SAVING = "detailsSaving"
