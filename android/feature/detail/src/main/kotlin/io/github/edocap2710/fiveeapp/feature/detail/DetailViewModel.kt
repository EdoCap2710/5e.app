package io.github.edocap2710.fiveeapp.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.model.dice.DiceOutcome
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRollRequest
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val entryId: EntryId,
    val content: DetailContent = DetailContent.Loading,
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

/** State holder of the detail page of one entry. */
class DetailViewModel(
    private val entryId: EntryId,
    private val repository: EntryRepository,
    private val preferences: UserPreferencesRepository,
    images: ImageSettingsRepository,
    private val diceRoller: DiceRoller = DiceRoller(),
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(DetailUiState(entryId = entryId))
    val uiState: StateFlow<DetailUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val content = repository.getEntry(entryId)?.toLoadedContent() ?: DetailContent.NotFound
            mutableUiState.update { it.copy(content = content) }
        }
        viewModelScope.launch {
            preferences.preferences.map { it.visibility }.distinctUntilChanged().collectLatest { visibility ->
                val referencedBy = repository.referencedBy(entryId, visibility)
                mutableUiState.update { it.copy(referencedBy = referencedBy) }
            }
        }
        viewModelScope.launch {
            images.settings.collect { settings -> mutableUiState.update { it.copy(images = settings) } }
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
