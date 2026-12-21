package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSource
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSuggestions
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDrafts
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PictureCropper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

/** What the form of the roleplay details shows. */
data class DetailsUiState(
    val loading: Boolean = true,
    val details: DetailsDraft = DetailsDraft(),
    /** What the character's background suggests; a field without suggestions offers none. */
    val suggestions: CharacteristicSuggestions = CharacteristicSuggestions(),
    /** The address of the picture just picked, while the player crops it. */
    val picture: String? = null,
    /** True when the picture just picked cannot be opened. */
    val pictureRejected: Boolean = false,
)

/**
 * State holder of the form of the roleplay details, for the builder and for a saved character: they differ only in
 * where [onChange] keeps what the player writes. It is told of every change, at once.
 */
class DetailsEditor(
    private val scope: CoroutineScope,
    private val source: CharacteristicSource,
    private val cropper: PictureCropper,
    private val savedState: SavedStateHandle,
    private val random: Random = Random.Default,
    private val onChange: (DetailsDraft) -> Unit,
) {
    private val state = MutableStateFlow(DetailsUiState(picture = savedState[KEY_PICTURE]))
    val uiState: StateFlow<DetailsUiState> = state.asStateFlow()
    val details: DetailsDraft get() = state.value.details

    private var background: EntryId? = null
    private var suggestionsJob: Job? = null

    /** Shows [details]; nothing can be written before. */
    fun open(details: DetailsDraft) = state.update { it.copy(loading = false, details = details) }

    fun onBackground(id: EntryId?) {
        if (id == background) return
        background = id
        suggestionsJob?.cancel()
        suggestionsJob =
            scope.launch {
                val suggestions = id?.let { source.suggestions(it) } ?: CharacteristicSuggestions()
                state.update { it.copy(suggestions = suggestions) }
            }
    }

    fun onText(
        field: ProfileField,
        text: String,
    ) = change { it.copy(profile = it.profile.with(field, text)) }

    /** [suggestion] was tapped among those for [field]. */
    fun onSuggestion(
        field: ProfileField,
        suggestion: String,
    ) = onText(field, suggestedText(field).toggled(suggestion))

    fun onRoll(field: ProfileField) = onText(field, suggestedText(field).rolled(random))

    private fun suggestedText(field: ProfileField) =
        SuggestedText(details.profile[field], state.value.suggestions[field].map { it.text }, field.suggestionCount)

    // Portrait

    fun onPicturePicked(uri: String) = showPicture(uri)

    fun onCropCancelled() = showPicture(null)

    /** The picture picked cannot be shown. */
    fun onPictureRejected() {
        showPicture(null)
        state.update { it.copy(pictureRejected = true) }
    }

    fun onPictureRejectedSeen() = state.update { it.copy(pictureRejected = false) }

    /** Makes the portrait out of the part of the picture in [crop]. */
    fun onCrop(crop: PortraitCrop) {
        val uri = state.value.picture ?: return
        showPicture(null)
        scope.launch {
            val portrait = cropper.crop(uri, crop)
            if (portrait == null) onPictureRejected() else change { it.copy(portrait = portrait) }
        }
    }

    fun onRemovePortrait() = change { it.copy(portrait = null) }

    /** The picture survives the end of the process: the player may still be cropping it. */
    private fun showPicture(uri: String?) {
        savedState[KEY_PICTURE] = uri
        state.update { it.copy(picture = uri) }
    }

    private fun change(edit: (DetailsDraft) -> DetailsDraft) {
        val current = state.value
        if (current.loading) return
        val next = edit(current.details)
        if (next == current.details) return
        state.update { it.copy(details = next) }
        onChange(next)
    }

    private companion object {
        const val KEY_PICTURE = "details-picture"
    }
}

/** What the builder needs for the roleplay details of the character it makes. */
class DetailsSources(
    val suggestions: CharacteristicSource,
    val cropper: PictureCropper,
    val drafts: DetailsDrafts,
)
