package io.github.edocap2710.fiveeapp.feature.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.RecentEntriesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.SubclassChoice
import io.github.edocap2710.fiveeapp.core.data.prefs.SubclassChoiceRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.model.dice.DiceOutcome
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRollRequest
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val entryId: EntryId,
    /** The version shown: [entryId] until the user picks another version of the same row. */
    val shownId: EntryId = entryId,
    /**
     * The versions of the shown entry's merged row (contract §2.6 "Merged rows"), preferred first; the
     * page offers a version picker when there are several.
     */
    val versions: List<EntryVersion> = emptyList(),
    val content: DetailContent = DetailContent.Loading,
    /** The subclass-aware body of a class with subclasses; `null` shows the body as it is. */
    val classPage: ClassPage? = null,
    /** The subclass picker sheet is open. */
    val subclassPickerVisible: Boolean = false,
    /** Visible entries that link to this one. */
    val referencedBy: List<EntrySummary> = emptyList(),
    /** The link preview sheet, or `null` while it is closed. */
    val preview: LinkPreview? = null,
    /** The last dice roll, shown in a card until dismissed. */
    val dice: DiceOutcome? = null,
    /**
     * An entry the screen must open (the "Open" action of the preview, resolved per contract §2.6).
     * The screen navigates and then calls [DetailViewModel.onNavigationHandled].
     */
    val pendingNavigation: EntryId? = null,
    /** Whether and from where images (fluff pictures, monster tokens) are loaded. */
    val images: ImageSettings = ImageSettings.Disabled,
)

sealed interface DetailContent {
    data object Loading : DetailContent

    /** The id is not in the database (or there is no database). */
    data object NotFound : DetailContent

    data class Loaded(
        val name: String,
        val kind: Kind,
        val source: String,
        val page: Int?,
        val edition: Edition,
        val header: Header,
        val blocks: List<Block>,
        /** Lore (contract §4.1 `fluff`), shown after the page. */
        val fluff: List<Block> = emptyList(),
        /** Fluff images (contract §4.1 `images`), shown with the lore. */
        val images: List<Block.Image> = emptyList(),
    ) : DetailContent
}

/**
 * State holder of the detail page of one entry. The page can switch to another version of the entry's
 * merged row in place ([onVersionSelected], kept in [savedStateHandle]); a class page also weaves in the
 * subclass chosen for that class ([ClassLayout], remembered in [subclassChoices]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModel(
    private val entryId: EntryId,
    private val repository: EntryRepository,
    private val preferences: UserPreferencesRepository,
    images: ImageSettingsRepository,
    private val subclassChoices: SubclassChoiceRepository,
    private val recentEntries: RecentEntriesRepository,
    private val savedStateHandle: SavedStateHandle,
    private val diceRoller: DiceRoller = DiceRoller(),
) : ViewModel() {
    private val shownId = MutableStateFlow(savedStateHandle.get<String>(SHOWN_KEY)?.let(::EntryId) ?: entryId)
    private val mutableUiState = MutableStateFlow(DetailUiState(entryId = entryId, shownId = shownId.value))
    val uiState: StateFlow<DetailUiState> = mutableUiState.asStateFlow()

    /** The entry shown, once loaded; `null` when it is not in the database. */
    private var shown: Entry? = null

    init {
        val visibilities = preferences.preferences.map { it.visibility }.distinctUntilChanged()
        viewModelScope.launch {
            shownId
                .mapLatest { id -> id to repository.getEntry(id) }
                .onEach { (id, entry) -> if (entry != null) launch { recentEntries.opened(id) } }
                .flatMapLatest { (id, entry) ->
                    val choices = if (entry?.kind == Kind.Class) subclassChoices.choice(entry.name) else flowOf(null)
                    combine(visibilities, choices) { visibility, choice -> Shown(id, entry, visibility, choice) }
                }.collectLatest { show(it) }
        }
        viewModelScope.launch {
            images.settings.collect { settings -> mutableUiState.update { it.copy(images = settings) } }
        }
    }

    private data class Shown(
        val id: EntryId,
        val entry: Entry?,
        val visibility: ContentVisibility,
        val choice: SubclassChoice?,
    )

    /** Publishes the entry with everything that depends on the settings, all at once so nothing flickers. */
    private suspend fun show(shown: Shown) {
        val entry = shown.entry
        val versions = repository.versions(shown.id, shown.visibility)
        val referencedBy = repository.referencedBy(shown.id, shown.visibility)
        val classPage = entry?.takeIf { it.kind == Kind.Class }?.let { classPage(it, shown.visibility, shown.choice) }
        this.shown = entry
        mutableUiState.update {
            it.copy(
                shownId = shown.id,
                versions = versions,
                content = entry?.toLoadedContent() ?: DetailContent.NotFound,
                classPage = classPage,
                referencedBy = referencedBy,
            )
        }
    }

    /**
     * The class page of [entry]: its visible subclasses (one option per name), the levels where their
     * features come, and the features of the chosen one. `null` when the class has no visible subclass
     * with features of known level.
     */
    private suspend fun classPage(
        entry: Entry,
        visibility: ContentVisibility,
        choice: SubclassChoice?,
    ): ClassPage? {
        val blocks = entry.body.blocks
        val options = ClassLayout.subclassOptions(repository.visibleAmong(ClassLayout.subclassIds(blocks), visibility))
        val levels = repository.subclassFeatureLevels(options.flatMap { option -> option.versions.map { it.id } })
        val subclassLevels = levels.values.flatten().toSet()
        if (subclassLevels.isEmpty()) return null
        val option = choice?.let { options.firstOrNull { it.name.equals(choice.name, ignoreCase = true) } }
        val version = option?.let { it.versions.firstOrNull { v -> v.source == choice.source } ?: it.versions.first() }
        val chosenBlocks =
            version?.let { repository.getEntry(it.id) }?.let { subclass ->
                val featureIds = ClassLayout.subclassFeatureIds(subclass.body.blocks)
                ClassLayout.subclassBlocksByLevel(subclass.body.blocks, repository.levels(featureIds))
            }
        val featureLevels = repository.levels(ClassLayout.classFeatureIds(blocks))
        return ClassPage(
            items = ClassLayout.build(blocks, featureLevels, subclassLevels, chosenBlocks, option?.name.orEmpty()),
            subclasses = options,
            chosen =
                if (option != null &&
                    version != null
                ) {
                    ChosenSubclass(option.name, version.id, version.source)
                } else {
                    null
                },
        )
    }

    /** A version of the merged row was picked: shows it in place of the current one. */
    fun onVersionSelected(id: EntryId) {
        savedStateHandle[SHOWN_KEY] = id.value
        shownId.value = id
    }

    fun onOpenSubclassPicker() {
        mutableUiState.update { it.copy(subclassPickerVisible = true) }
    }

    fun onDismissSubclassPicker() {
        mutableUiState.update { it.copy(subclassPickerVisible = false) }
    }

    /**
     * A subclass was picked for this class: [source] names the version when the user picked one, `null`
     * takes the preferred one; a `null` [option] clears the choice. Remembered for every version of the class.
     */
    fun onSubclassSelected(
        option: SubclassOption?,
        source: String? = null,
    ) {
        val className = shown?.name ?: return
        mutableUiState.update { it.copy(subclassPickerVisible = false) }
        viewModelScope.launch {
            subclassChoices.setChoice(className, option?.let { SubclassChoice(it.name, source) })
        }
    }

    /**
     * A link to [target] was tapped, in the page or in the preview sheet: opens the preview (or, when
     * it is already open, adds a page to it) for the entry [target] resolves to per contract §2.6.
     */
    fun onLinkClick(target: EntryId) {
        viewModelScope.launch {
            val visibility = preferences.preferences.first().visibility
            val resolved = repository.resolveLink(target, visibility)
            val page = previewPage(resolved, visibility)
            mutableUiState.update { it.copy(preview = LinkPreview(it.preview?.pages.orEmpty() + page), dice = null) }
        }
    }

    /** The back arrow of the sheet: returns to the previous page of the preview. */
    fun onPreviewBack() {
        mutableUiState.update { state ->
            val preview = state.preview
            state.copy(
                preview =
                    if (preview != null &&
                        preview.canGoBack
                    ) {
                        LinkPreview(preview.pages.dropLast(1))
                    } else {
                        preview
                    },
            )
        }
    }

    fun onPreviewDismiss() {
        mutableUiState.update { it.copy(preview = null, dice = null) }
    }

    /** The "Open" action of the sheet: closes it and asks the screen to show the previewed entry in full. */
    fun onPreviewOpen() {
        mutableUiState.update { state ->
            state.copy(pendingNavigation = state.preview?.current?.entryId, preview = null, dice = null)
        }
    }

    fun onNavigationHandled() {
        mutableUiState.update { it.copy(pendingNavigation = null) }
    }

    /** A rollable dice span was tapped: rolls it and shows the result. */
    fun onDiceSpanClick(span: Inline.Dice) {
        roll(DiceRollRequest(span))
    }

    fun onDiceReroll() {
        mutableUiState.value.dice?.let { roll(it.request) }
    }

    /** Re-rolls the shown span with advantage, disadvantage or neither (d20 spans only). */
    fun onDiceAdvantage(advantage: Advantage) {
        mutableUiState.value.dice?.let { roll(it.request.copy(advantage = advantage)) }
    }

    /** Re-rolls the shown span with another of its `;`-separated alternatives. */
    fun onDiceVariant(variant: Int) {
        mutableUiState.value.dice?.let { roll(it.request.copy(variant = variant, level = null)) }
    }

    /** Re-rolls the shown scaling span at [level] (an upcast slot or a character level), or as written for `null`. */
    fun onDiceLevel(level: Int?) {
        mutableUiState.value.dice?.let { roll(it.request.copy(level = level)) }
    }

    fun onDiceDismiss() {
        mutableUiState.update { it.copy(dice = null) }
    }

    private fun roll(request: DiceRollRequest) {
        val outcome = request.roll(diceRoller) ?: return
        mutableUiState.update { it.copy(dice = outcome) }
    }

    private suspend fun previewPage(
        id: EntryId,
        visibility: ContentVisibility,
    ): PreviewPage {
        val entry = repository.getEntry(id) ?: return PreviewPage(id, DetailContent.NotFound)
        val body = previewBlocks(entry.body.blocks)
        return PreviewPage(
            id,
            entry.toLoadedContent(body.blocks).copy(fluff = emptyList(), images = emptyList()),
            truncated = body.truncated,
            sourceDisabled = !visibility.isEnabled(entry.source),
        )
    }

    private companion object {
        const val SHOWN_KEY = "shownVersion"
    }

    private fun Entry.toLoadedContent(blocks: List<Block> = body.blocks) =
        DetailContent.Loaded(
            name = name,
            kind = kind,
            source = source,
            page = page,
            edition = edition,
            header = header,
            blocks = blocks,
            fluff = body.fluff,
            images = body.images,
        )
}
