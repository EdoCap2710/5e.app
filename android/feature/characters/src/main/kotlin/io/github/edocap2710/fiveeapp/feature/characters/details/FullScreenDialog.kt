package io.github.edocap2710.fiveeapp.feature.characters.details

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * A dialog that takes the whole window, behind the system bars too: the [content] pads itself for them. It is for a
 * moment apart (writing a long text, cropping a picture) that leads back exactly where it was opened.
 */
@Composable
internal fun FullScreenDialog(
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // A dialog has a window of its own, which does not know whether the theme is light.
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.surface.luminance() > HALF
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).run {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
        content()
    }
}

private const val HALF = 0.5f
