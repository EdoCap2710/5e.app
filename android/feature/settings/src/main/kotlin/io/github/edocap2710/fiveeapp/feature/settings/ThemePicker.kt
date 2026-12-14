package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.ThemeStyle
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture

private val SwatchMinWidth = 104.dp
private const val MIN_COLUMNS = 3
private val SwatchShape = RoundedCornerShape(12.dp)

/**
 * A grid of the themes, each drawn as a small swatch in its own colours (light or dark per [darkTheme])
 * and heading face: a page with an "Aa" sample, a miniature header card and the three accent colours.
 * One radio group; the selected theme is marked with a check, not by colour alone.
 */
@Composable
internal fun ThemePicker(
    selected: AppTheme,
    darkTheme: Boolean,
    onThemeSelected: (AppTheme) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val fitting = (maxWidth / SwatchMinWidth).toInt().coerceIn(MIN_COLUMNS, AppTheme.entries.size)
        // Balanced rows (6 themes in 5 columns would leave one alone): as few rows as fit, evenly filled.
        val rows = (AppTheme.entries.size + fitting - 1) / fitting
        val columns = (AppTheme.entries.size + rows - 1) / rows
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTheme.entries.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { theme ->
                        ThemeSwatch(
                            theme = theme,
                            darkTheme = darkTheme,
                            selected = theme == selected,
                            onClick = { onThemeSelected(theme) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatch(
    theme: AppTheme,
    darkTheme: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = theme.toThemeStyle()
    val outline =
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier =
            modifier
                .clip(SwatchShape)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(SWATCH_ASPECT_RATIO)
                .clip(SwatchShape)
                .border(if (selected) 3.dp else 1.dp, outline, SwatchShape)
                .clearAndSetSemantics {},
        ) {
            SwatchPage(style, darkTheme)
            if (selected) SelectedBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        Text(
            text = stringResource(theme.labelRes),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

private const val SWATCH_ASPECT_RATIO = 1.1f

/** A miniature page of [style]: "Aa" in its heading face, a header card, its three accent colours. */
@Composable
private fun SwatchPage(
    style: ThemeStyle,
    darkTheme: Boolean,
) {
    val colors = style.colorScheme(darkTheme)
    val decor = remember(style, colors) { style.decor(colors) }
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.surface)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_theme_sample),
            style = style.typography.headlineSmall,
            color = colors.onSurface,
            maxLines = 1,
        )
        SwatchHeaderCard(decor, colors)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(colors.primary, colors.secondary, colors.tertiary).forEach { color ->
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            }
        }
    }
}

/**
 * The theme's header card in miniature, with its ornaments drawn at a fraction of their size so that
 * they fit the swatch.
 */
@Composable
private fun SwatchHeaderCard(
    decor: FiveeDecor,
    colors: ColorScheme,
) {
    val frame = decor.headerFrame
    val decoration = decor.cards.header
    val density = LocalDensity.current
    val small = remember(density) { Density(density.density * ORNAMENT_SCALE, density.fontScale) }
    CompositionLocalProvider(LocalDensity provides small) {
        OrnamentedCard(decoration, Modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalDensity provides density) {
                Column(
                    Modifier
                        .clip(decor.headerShape)
                        .background(decor.headerContainer.takeOrElse { colors.surfaceContainer })
                        .cardTexture(decoration.texture)
                        .then(if (frame.isSpecified) Modifier.border(1.dp, frame, decor.headerShape) else Modifier)
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    SampleLine(decor.headerLabel.takeOrElse { colors.onSurfaceVariant }, fraction = 0.5f)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(decor.headerRule.takeOrElse { colors.outlineVariant }),
                    )
                    SampleLine(colors.onSurface, fraction = 0.8f)
                }
            }
        }
    }
}

/** Ornaments in a swatch are drawn at this fraction of their size. */
private const val ORNAMENT_SCALE = 0.4f

/** A bar standing in for a line of text. */
@Composable
private fun SampleLine(
    color: Color,
    fraction: Float,
) {
    Box(
        Modifier
            .fillMaxWidth(fraction)
            .height(3.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun SelectedBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(14.dp),
        )
    }
}

@PreviewLightDark
@Composable
private fun ThemePickerPreview() {
    FiveeTheme {
        ThemePicker(selected = AppTheme.Grimoire, darkTheme = isSystemInDarkTheme(), onThemeSelected = {})
    }
}
