package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.render.RenderCallbacks

/**
 * What the detail page shows above its content: the link preview sheet and the dice roll card.
 *
 * While the sheet is open the roll card lives inside it (the sheet is modal), otherwise it floats at the
 * bottom of the page so the text stays readable and other dice can be tapped.
 */
@Composable
internal fun BoxScope.DetailOverlays(
    state: DetailUiState,
    callbacks: RenderCallbacks,
    previewActions: PreviewActions,
    diceActions: DiceActions,
) {
    val preview = state.preview
    if (preview != null) {
        LinkPreviewSheet(
            preview = preview,
            callbacks = callbacks,
            actions = previewActions,
            dice = state.dice,
            diceActions = diceActions,
            images = state.images,
        )
    } else if (state.dice != null) {
        DiceRollCard(
            outcome = state.dice,
            actions = diceActions,
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
        )
    }
}
