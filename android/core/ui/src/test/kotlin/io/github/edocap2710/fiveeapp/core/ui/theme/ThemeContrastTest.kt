package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * Every theme, light and dark, meets WCAG 2.x AA: 4.5:1 for text, 3:1 for non-text UI such as
 * outlines. Covers the Material role pairs, the inline dice span and the header card's decor.
 */
@RunWith(Parameterized::class)
class ThemeContrastTest(
    private val style: ThemeStyle,
    private val dark: Boolean,
) {
    private val scheme: ColorScheme = style.colorScheme(dark)
    private val name = "$style ${if (dark) "dark" else "light"}"

    private val surfaces
        get() =
            listOf(
                "surface" to scheme.surface,
                "surfaceContainerLow" to scheme.surfaceContainerLow,
                "surfaceContainer" to scheme.surfaceContainer,
                "surfaceContainerHigh" to scheme.surfaceContainerHigh,
                "surfaceContainerHighest" to scheme.surfaceContainerHighest,
            )

    @Test
    fun textPairsMeetAa() {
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

    @Test
    fun outlineMeetsNonTextContrast() {
        assertRatio("$name outline/surface", scheme.outline, scheme.surface, NON_TEXT_MIN)
        assertRatio("$name outline/surfaceContainer", scheme.outline, scheme.surfaceContainer, NON_TEXT_MIN)
    }

    /** Rollable dice in text: `onTertiaryContainer` on a translucent `tertiaryContainer` (InlineText). */
    @Test
    fun diceSpanMeetsAaOnEverySurface() {
        surfaces.forEach { (bgName, bg) ->
            val chip = scheme.tertiaryContainer.copy(alpha = DICE_BACKGROUND_ALPHA).compositeOver(bg)
            assertRatio("$name dice/$bgName", scheme.onTertiaryContainer, chip, TEXT_MIN)
        }
    }

    /** Body text, links and dice of subclass features on their tinted container, its side rule and its chip. */
    @Test
    fun subclassAccentKeepsTextAa() {
        val accent = scheme.subclassAccent()
        listOf(
            "onSurface" to scheme.onSurface,
            "onSurfaceVariant" to scheme.onSurfaceVariant,
            "link" to scheme.primary,
        ).forEach { (fgName, fg) -> assertRatio("$name subclass $fgName", fg, accent.container, TEXT_MIN) }
        val dice = scheme.tertiaryContainer.copy(alpha = DICE_BACKGROUND_ALPHA).compositeOver(accent.container)
        assertRatio("$name subclass dice", scheme.onTertiaryContainer, dice, TEXT_MIN)
        assertRatio("$name subclass rule", accent.rule, accent.container, NON_TEXT_MIN)
        assertRatio("$name subclass chip", accent.onChip, accent.chip, TEXT_MIN)
    }

    /** Labels and body text of the header card on the card's own background. */
    @Test
    fun headerCardTextMeetsAa() {
        val decor = style.decor(scheme)
        val container = decor.headerContainer.takeIf { it.isSpecified } ?: scheme.surfaceContainer
        val label = decor.headerLabel.takeIf { it.isSpecified } ?: scheme.onSurfaceVariant
        assertRatio("$name header label", label, container, TEXT_MIN)
        assertRatio("$name header text", scheme.onSurface, container, TEXT_MIN)
        assertRatio("$name header save", scheme.onSurfaceVariant, container, TEXT_MIN)
    }

    /**
     * Text stays AA over each card's texture at its strongest ([CardTexture.ink] composited over the
     * card's background), and over the background of browse groups shown as cards.
     */
    @Test
    fun cardTexturesKeepTextAa() {
        val cards = style.decor(scheme).cards
        val header = style.decor(scheme)
        val headerContainer = header.headerContainer.takeIf { it.isSpecified } ?: scheme.surfaceContainer
        val headerLabel = header.headerLabel.takeIf { it.isSpecified } ?: scheme.onSurfaceVariant

        fun check(
            card: String,
            decoration: CardDecoration,
            background: Color,
            texts: List<Pair<String, Color>>,
        ) {
            val ink = decoration.texture?.ink
            val ground = if (ink == null) background else ink.compositeOver(background)
            texts.forEach { (fgName, fg) -> assertRatio("$name $card $fgName", fg, ground, TEXT_MIN) }
        }
        check(
            "header",
            cards.header,
            headerContainer,
            listOf(
                "label" to headerLabel,
                "onSurface" to scheme.onSurface,
                "onSurfaceVariant" to scheme.onSurfaceVariant,
            ),
        )
        check("note", cards.inset, scheme.secondaryContainer, listOf("text" to scheme.onSecondaryContainer))
        check("read-aloud", cards.inset, scheme.tertiaryContainer, listOf("text" to scheme.onTertiaryContainer))
        check("variant", cards.inset, scheme.surfaceContainerHigh, listOf("text" to scheme.onSurface))
        check(
            "dice",
            cards.floating,
            scheme.surfaceContainerHigh,
            listOf("onSurface" to scheme.onSurface, "onSurfaceVariant" to scheme.onSurfaceVariant),
        )
        val group = cards.group.container.takeIf { it.isSpecified } ?: scheme.surface
        check(
            "group",
            cards.group,
            group,
            listOf(
                "heading" to scheme.primary,
                "onSurface" to scheme.onSurface,
                "onSurfaceVariant" to scheme.onSurfaceVariant,
            ),
        )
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

    companion object {
        private const val TEXT_MIN = 4.5
        private const val NON_TEXT_MIN = 3.0
        private const val LUMINANCE_OFFSET = 0.05

        /** Must match the dice span background alpha in `:core:render` InlineText. */
        private const val DICE_BACKGROUND_ALPHA = 0.6f

        @JvmStatic
        @Parameterized.Parameters(name = "{0} dark={1}")
        fun variants(): List<Array<Any>> =
            ThemeStyle.entries.flatMap { style -> listOf(false, true).map { dark -> arrayOf<Any>(style, dark) } }
    }
}
