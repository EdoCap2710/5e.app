package io.github.edocap2710.fiveeapp.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * Where a row sits in a run of rows. Rows are drawn as one segmented block: the first and last rows of a
 * run get the theme's rounded (or cut) outer corners, the rows between them tight inner ones, and a thin
 * gap of page background separates every row from the next.
 */
enum class RowPosition {
    Single,
    First,
    Middle,
    Last,
    ;

    companion object {
        /** The position of the row at [index] in a run of [count] rows. */
        fun of(
            index: Int,
            count: Int,
        ): RowPosition {
            val first = index == 0
            val last = index == count - 1
            return when {
                first && last -> Single
                first -> First
                last -> Last
                else -> Middle
            }
        }
    }
}

/** The colours of an [EntryListRow]; [Color.Unspecified] takes the row's default. */
@Immutable
data class EntryListRowColors(
    val title: Color = Color.Unspecified,
)

/**
 * One entry of a list (a kind list, search results, favorites, a collection): a [title] in a strong
 * weight, an optional [subtitle] in a quieter tone and the [source] book as a compact chip. Rows sit on a
 * tonal segment of their own (see [RowPosition]) so neighbouring rows read apart at a glance; the [selected]
 * row (the one open in the detail pane) takes the secondary container colour.
 *
 * The row carries no theme ornaments: long lists stay cheap to scroll.
 *
 * @param onClick opens the entry, or `null` for a row that cannot be opened.
 * @param supporting extra lines under the subtitle (e.g. a note), in the subtitle's style.
 * @param trailing controls after the source chip, such as an icon button.
 * @param leading a picture before the texts.
 * @param horizontalMargin space between the row and the edges of its list; a list inside an already padded
 * page (the "Referenced by" rows of a detail page) passes 0 to line the rows up with the page text.
 */
@Composable
fun EntryListRow(
    title: String,
    onClick: (() -> Unit)?,
    position: RowPosition,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    source: String? = null,
    selected: Boolean = false,
    colors: EntryListRowColors = EntryListRowColors(),
    supporting: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    horizontalMargin: Dp = RowMargin,
    leading: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val container = if (selected) scheme.secondaryContainer else scheme.surfaceContainer
    val content = if (selected) scheme.onSecondaryContainer else scheme.onSurface
    val quiet = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant
    val shape = rowShape(position)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalMargin, vertical = RowGap / 2)
                .clip(shape)
                .background(container)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .then(if (selected) Modifier.semantics { this.selected = true } else Modifier)
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = if (trailing == null) 16.dp else 4.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leading != null) Box(Modifier.align(Alignment.CenterVertically)) { leading() }
        Column(
            Modifier.weight(1f).align(Alignment.CenterVertically),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (colors.title.isSpecified) colors.title else content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = quiet,
                    // Large text would cut the end off, where a spell says that it takes concentration.
                    maxLines = if (LocalDensity.current.fontScale >= LARGE_FONT_SCALE) 4 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (supporting != null) {
                CompositionLocalProvider(LocalContentColor provides quiet) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) { supporting() }
                }
            }
        }
        if (source != null) {
            SourceChip(source, color = quiet, modifier = Modifier.padding(top = 2.dp))
        }
        if (trailing != null) {
            CompositionLocalProvider(LocalContentColor provides content) { trailing() }
        }
    }
}

/** The source book's abbreviation in a small outlined chip. */
@Composable
private fun SourceChip(
    source: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val shape = MaterialTheme.shapes.extraSmall
    Text(
        text = source,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        modifier =
            modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/**
 * A list row with more in it than an [EntryListRow] holds, drawn as a segment of the same block: [content] lays
 * out the whole width of the row.
 */
@Composable
fun ListSegment(
    position: RowPosition,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = RowMargin, vertical = RowGap / 2)
            .clip(rowShape(position))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        content()
    }
}

/** The theme's medium shape with its inner corners tightened where the row meets its neighbours. */
@Composable
private fun rowShape(position: RowPosition): CornerBasedShape {
    val outer = MaterialTheme.shapes.medium
    return remember(outer, position) {
        when (position) {
            RowPosition.Single -> outer
            RowPosition.First -> outer.copy(bottomStart = InnerCorner, bottomEnd = InnerCorner)
            RowPosition.Middle -> outer.copy(all = InnerCorner)
            RowPosition.Last -> outer.copy(topStart = InnerCorner, topEnd = InnerCorner)
        }
    }
}

private val InnerCorner = CornerSize(3.dp)

/** Space between a row and the edges of its list. */
private val RowMargin = 12.dp

/** Page background showing between two rows. */
private val RowGap = 2.dp

@PreviewLightDark
@Composable
private fun EntryListRowPreview() {
    FiveeTheme(dynamicColor = false) {
        Column(Modifier.background(MaterialTheme.colorScheme.surface).padding(vertical = 8.dp)) {
            EntryListRow("Fireball", {}, RowPosition.First, subtitle = "Level 3 Evocation", source = "XPHB")
            EntryListRow(
                "Fire Bolt",
                {},
                RowPosition.Middle,
                subtitle = "Evocation Cantrip",
                source = "XPHB",
                selected = true,
            )
            EntryListRow("Prone", {}, RowPosition.Last, source = "PHB")
        }
    }
}

private const val LARGE_FONT_SCALE = 1.4f
