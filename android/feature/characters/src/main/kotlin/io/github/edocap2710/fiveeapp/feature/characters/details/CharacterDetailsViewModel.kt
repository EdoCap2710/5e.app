package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.CharacteristicSource
import io.github.edocap2710.fiveeapp.core.data.character.DetailsDraft
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PictureCropper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * State holder of the roleplay details of a saved character. There is nothing to confirm: what the player writes is
 * saved shortly after, and at once when the screen is left ([onLeave]). [saving] outlives the screen, so the last
 * words are saved even when it is already gone.
 */
class CharacterDetailsViewModel(
    private val characterId: Long,
    private val repository: CharacterRepository,
    source: CharacteristicSource,
    cropper: PictureCropper,
    savedState: SavedStateHandle,
    private val saving: CoroutineScope,
) : ViewModel() {
    val editor = DetailsEditor(viewModelScope, source, cropper, savedState, onChange = ::onChange)

    private val mutableName = MutableStateFlow("")
    val name: StateFlow<String> = mutableName.asStateFlow()

    private val written = MutableStateFlow<CharacterProfile?>(null)
    private var savedPortrait: Portrait? = null

    init {
        viewModelScope.launch {
            val character = repository.character(characterId).first() ?: return@launch
            // A character of a newer version cannot be written back.
            val log = character.log ?: return@launch
            mutableName.value = character.name
            val background = log.decisions.filterIsInstance<Decision.ChooseBackground>().lastOrNull()
            editor.onBackground(background?.let { EntryId(it.backgroundId) })
            savedPortrait = repository.portrait(characterId)
            editor.open(DetailsDraft(character.profile, savedPortrait))
        }
        viewModelScope.launch {
            written.collectLatest { profile ->
                if (profile == null) return@collectLatest
                delay(PAUSE_MS)
                save(profile)
            }
        }
    }

    private fun onChange(details: DetailsDraft) {
        written.value = details.profile
        if (details.portrait != savedPortrait) {
            savedPortrait = details.portrait
            saving.launch { repository.setPortrait(characterId, details.portrait) }
        }
    }

    private fun save(profile: CharacterProfile) {
        saving.launch { repository.updateProfile(characterId, profile) }
    }

    /** The screen goes away, maybe for good: the system may close the app at any time from now on. */
    fun onLeave() {
        written.value?.let(::save)
    }

    override fun onCleared() = onLeave()

    private companion object {
        /** Long enough not to save at every letter. */
        const val PAUSE_MS = 500L
    }
}
