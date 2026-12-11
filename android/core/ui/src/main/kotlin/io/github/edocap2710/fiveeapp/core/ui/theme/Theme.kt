package io.github.edocap2710.fiveeapp.core.ui.theme

import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * App-wide Material 3 theme: the brand palette ([BrandLightColors], [BrandDarkColors]) unless
 * [dynamicColor] asks for the device's wallpaper colours (Android 12+ only); brand typography and
 * shapes either way.
 */
@Composable
fun FiveeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme =
        when {
            dynamicColor && isDynamicColorAvailable -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> {
                BrandDarkColors
            }

            else -> {
                BrandLightColors
            }
        }
    MaterialTheme(colorScheme = colorScheme, typography = FiveeTypography, shapes = FiveeShapes, content = content)
}

/** Whether dynamic colour ("Use device colors") is supported: it needs Android 12. */
@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
val isDynamicColorAvailable: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
