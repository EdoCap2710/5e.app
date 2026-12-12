package io.github.edocap2710.fiveeapp.core.ui.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * App-wide Material 3 theme: the colour scheme of [style] ([ThemeStyle.Classic] by default) unless
 * [dynamicColor] asks for the device's wallpaper colours (Android 12+ only); the style's typography,
 * shapes and [FiveeDecor] either way.
 */
@Composable
fun FiveeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    style: ThemeStyle = ThemeStyle.Classic,
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme =
        if (dynamicColor && isDynamicColorAvailable) {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            style.colorScheme(darkTheme)
        }
    val decor = remember(style, colorScheme) { style.decor(colorScheme) }
    CompositionLocalProvider(LocalFiveeDecor provides decor) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = style.typography,
            shapes = style.shapes,
            content = content,
        )
    }
}

/** Whether dynamic colour ("Use device colors") is supported: it needs Android 12. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
val isDynamicColorAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
