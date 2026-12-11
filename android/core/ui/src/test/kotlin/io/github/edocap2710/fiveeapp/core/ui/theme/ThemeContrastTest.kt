package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** The brand palette meets WCAG 2.x AA: 4.5:1 for text, 3:1 for non-text UI such as outlines. */
class ThemeContrastTest {
    @Test
    fun lightSchemeTextPairsMeetAa() = assertTextPairs(BrandLightColors, "light")

    @Test
    fun darkSchemeTextPairsMeetAa() = assertTextPairs(BrandDarkColors, "dark")

    @Test
    fun lightSchemeOutlineMeetsNonTextContrast() = assertOutline(BrandLightColors, "light")

    @Test
    fun darkSchemeOutlineMeetsNonTextContrast() = assertOutline(BrandDarkColors, "dark")

    private fun assertTextPairs(
        scheme: ColorScheme,
        name: String,
    ) {
        val surfaces =
            listOf(
                "surface" to scheme.surface,
                "surfaceContainerLow" to scheme.surfaceContainerLow,
                "surfaceContainer" to scheme.surfaceContainer,
                "surfaceContainerHigh" to scheme.surfaceContainerHigh,
                "surfaceContainerHighest" to scheme.surfaceContainerHighest,
            )
        val onSurfaces =
            listOf(
                "onSurface" to scheme.onSurface,
                "onSurfaceVariant" to scheme.onSurfaceVariant,
                "primary" to scheme.primary,
                "secondary" to scheme.secondary,
                "tertiary" to scheme.tertiary,
                "error" to scheme.error,
            )
        val pairs =
            surfaces.flatMap { (bgName, bg) -> onSurfaces.map { (fgName, fg) -> Triple("$fgName/$bgName", fg, bg) } } +
                listOf(
                    Triple("onBackground/background", scheme.onBackground, scheme.background),
                    Triple("onPrimary/primary", scheme.onPrimary, scheme.primary),
                    Triple("onPrimaryContainer/primaryContainer", scheme.onPrimaryContainer, scheme.primaryContainer),
                    Triple("onSecondary/secondary", scheme.onSecondary, scheme.secondary),
                    Triple(
                        "onSecondaryContainer/secondaryContainer",
                        scheme.onSecondaryContainer,
                        scheme.secondaryContainer,
                    ),
                    Triple("onTertiary/tertiary", scheme.onTertiary, scheme.tertiary),
                    Triple(
                        "onTertiaryContainer/tertiaryContainer",
                        scheme.onTertiaryContainer,
                        scheme.tertiaryContainer,
                    ),
                    Triple("onError/error", scheme.onError, scheme.error),
                    Triple("onErrorContainer/errorContainer", scheme.onErrorContainer, scheme.errorContainer),
                    Triple("onSurfaceVariant/surfaceVariant", scheme.onSurfaceVariant, scheme.surfaceVariant),
                    Triple("inverseOnSurface/inverseSurface", scheme.inverseOnSurface, scheme.inverseSurface),
                    Triple("inversePrimary/inverseSurface", scheme.inversePrimary, scheme.inverseSurface),
                )
        pairs.forEach { (label, fg, bg) -> assertRatio("$name $label", fg, bg, TEXT_MIN) }
    }

    private fun assertOutline(
        scheme: ColorScheme,
        name: String,
    ) {
        assertRatio("$name outline/surface", scheme.outline, scheme.surface, NON_TEXT_MIN)
        assertRatio("$name outline/surfaceContainer", scheme.outline, scheme.surfaceContainer, NON_TEXT_MIN)
    }

    private fun assertRatio(
        label: String,
        fg: Color,
        bg: Color,
        min: Double,
    ) {
        val ratio = contrast(fg, bg)
        assertTrue("$label contrast %.2f < %.1f".format(ratio, min), ratio >= min)
    }

    private fun contrast(
        a: Color,
        b: Color,
    ): Double {
        val la = a.luminance().toDouble()
        val lb = b.luminance().toDouble()
        return (maxOf(la, lb) + LUMINANCE_OFFSET) / (minOf(la, lb) + LUMINANCE_OFFSET)
    }

    private companion object {
        const val TEXT_MIN = 4.5
        const val NON_TEXT_MIN = 3.0
        const val LUMINANCE_OFFSET = 0.05
    }
}
