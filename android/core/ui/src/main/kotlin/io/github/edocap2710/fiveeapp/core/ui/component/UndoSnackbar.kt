package io.github.edocap2710.fiveeapp.core.ui.component

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.ui.R

/**
 * Offers to undo a removal: while [message] is not null, [hostState] shows it with an Undo action. Tapping
 * Undo calls [onUndo]; the close button or the timeout calls [onDismissed]. A newer removal (a new [message])
 * replaces the offer, so only the last removal can be undone.
 */
@Composable
fun UndoSnackbarEffect(
    hostState: SnackbarHostState,
    message: String?,
    onUndo: () -> Unit,
    onDismissed: () -> Unit,
) {
    val undoLabel = stringResource(R.string.undo)
    val currentOnUndo by rememberUpdatedState(onUndo)
    val currentOnDismissed by rememberUpdatedState(onDismissed)
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val result =
            hostState.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
        if (result == SnackbarResult.ActionPerformed) currentOnUndo() else currentOnDismissed()
    }
}
