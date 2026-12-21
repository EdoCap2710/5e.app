package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsActions
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsEditor
import io.github.edocap2710.fiveeapp.feature.characters.details.ProfileForm

/** The optional step: the same form as for a saved character, kept with the draft until the character is saved. */
@Composable
internal fun RoleplayStep(
    editor: DetailsEditor,
    name: String,
) {
    val state by editor.uiState.collectAsStateWithLifecycle()
    if (state.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        ProfileForm(state, name, DetailsActions.of(editor))
    }
}
