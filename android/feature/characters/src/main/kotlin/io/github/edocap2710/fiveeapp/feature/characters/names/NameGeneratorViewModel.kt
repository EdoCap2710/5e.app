package io.github.edocap2710.fiveeapp.feature.characters.names

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.names.NameBook
import io.github.edocap2710.fiveeapp.core.data.names.NameGender
import io.github.edocap2710.fiveeapp.core.data.names.NameSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.random.Random

/** What the name generator shows; without [styles] the names are still being read. */
data class NamesUiState(
    /** The peoples whose names there are. */
    val styles: List<String> = emptyList(),
    val style: String = "",
    /** Whether the people has feminine and masculine names apart. */
    val gendered: Boolean = false,
    val gender: NameGender = NameGender.Any,
    /** Whether the people has more than one name to a person. */
    val hasSurnames: Boolean = false,
    val withSurname: Boolean = true,
    val names: List<String> = emptyList(),
)

/** Suggests names in the style of a people, at first that of the species [speciesId]. */
class NameGeneratorViewModel(
    speciesId: String?,
    source: NameSource,
    private val random: Random = Random.Default,
) : ViewModel() {
    private var book: NameBook? = null
    private val mutableState = MutableStateFlow(NamesUiState())
    val uiState: StateFlow<NamesUiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            val read = source.book().also { book = it }
            suggest(NamesUiState(styles = read.styles.map { it.name }, style = read.styleOf(speciesId).name))
        }
    }

    fun onStyle(style: String) = suggest(mutableState.value.copy(style = style))

    fun onGender(gender: NameGender) = suggest(mutableState.value.copy(gender = gender))

    fun onSurname(withSurname: Boolean) = suggest(mutableState.value.copy(withSurname = withSurname))

    fun onMore() = suggest(mutableState.value)

    /** Shows [state] with new names. */
    private fun suggest(state: NamesUiState) {
        val style = book?.styles?.firstOrNull { it.name == state.style } ?: return
        mutableState.value =
            state.copy(
                gendered = style.gendered,
                hasSurnames = style.full != style.short,
                names = style.names(SUGGESTIONS, state.gender, state.withSurname, random),
            )
    }

    private companion object {
        const val SUGGESTIONS = 8
    }
}
