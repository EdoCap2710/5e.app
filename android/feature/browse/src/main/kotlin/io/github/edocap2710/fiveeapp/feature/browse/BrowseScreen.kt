package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.books.BooksFilter
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.SearchLauncher
import io.github.edocap2710.fiveeapp.core.ui.icon
import io.github.edocap2710.fiveeapp.core.ui.label
import io.github.edocap2710.fiveeapp.core.ui.pluralLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.CardDecoration
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.ThemeStyle
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture
import org.koin.compose.viewmodel.koinViewModel
import java.text.NumberFormat

/** Stateful entry point: binds [BrowseScreen] to its [BrowseViewModel]. */
@Composable
internal fun BrowseRoute(
    onOpenKind: (Kind) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BrowseViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BrowseScreen(state = state, onOpenKind = onOpenKind, onSearch = onSearch, modifier = modifier)
}

/**
 * The home screen: a search field, then every browsable kind as a big tile with its icon and entry count,
 * grouped as in the contract (Character, Game master, Rules). Tiles flow into as many columns as the
 * window width allows.
 */
@Composable
internal fun BrowseScreen(
    state: BrowseUiState,
    onOpenKind: (Kind) -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
) {
    when (state) {
        BrowseUiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        BrowseUiState.ContentUnavailable -> {
            ScreenPlaceholder(
                title = stringResource(R.string.browse_no_content_title),
                message = stringResource(R.string.browse_no_content_message),
                modifier = modifier,
            )
        }

        is BrowseUiState.Groups -> {
            if (state.groups.isEmpty()) {
                ScreenPlaceholder(
                    title = stringResource(R.string.browse_title),
                    message = stringResource(R.string.browse_empty),
                    modifier = modifier,
                    // Most likely every book is turned off.
                    action = { BooksFilter() },
                )
            } else {
                CategoryHome(groups = state.groups, onOpenKind = onOpenKind, onSearch = onSearch, modifier = modifier)
            }
        }
    }
}

@Composable
private fun CategoryHome(
    groups: List<BrowseGroup>,
    onOpenKind: (Kind) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val decoration = LocalFiveeDecor.current.cards.group
    // A theme that gives groups a card of their own shows each group as one ornamented card around its
    // tiles; otherwise the groups are headed sections of the page. Tiles never carry ornaments.
    val asCards = decoration.container.isSpecified
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val cardInset =
            if (asCards) GroupCardPadding * 2 + decoration.outset.start + decoration.outset.end else 0.dp
        val layout =
            tileLayout(minOf(maxWidth, MaxContentWidth) - PagePadding * 2 - cardInset, LocalDensity.current.fontScale)
        LazyColumn(
            modifier = Modifier.widthIn(max = MaxContentWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = PagePadding, end = PagePadding, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(if (asCards) 12.dp else 4.dp),
        ) {
            item(key = "header", contentType = "header") { HomeHeader(onSearch) }
            groups.forEach { group ->
                item(key = "group-${group.group}", contentType = if (asCards) "groupCard" else "group") {
                    if (asCards) {
                        GroupCard(group, decoration, layout, onOpenKind)
                    } else {
                        GroupSection(group, layout, onOpenKind)
                    }
                }
            }
        }
    }
}

/** Widest the tiles may spread on a large window, so they stay tiles and not banners. */
private val MaxContentWidth = 1040.dp
private val PagePadding = 16.dp
private val GroupCardPadding = 16.dp
private val TileSpacing = 10.dp
private val MinTileWidth = 164.dp
private const val MAX_COLUMNS = 6
private const val ONE_COLUMN_FONT_SCALE = 1.4f

/** Below this width a tile stacks its icon over its name, so names are not broken mid-word. */
private val StackBelowWidth = 176.dp

/** How the tiles are laid out for the width at hand: how many columns, and whether tiles stack. */
@Immutable
private data class TileLayout(
    val columns: Int,
    val stacked: Boolean,
)

/**
 * As many columns of at least [MinTileWidth] as fit in [width]. Larger text needs wider tiles; there are two
 * columns at the least, but one from [ONE_COLUMN_FONT_SCALE] on, where two would break the names mid-word.
 */
private fun tileLayout(
    width: Dp,
    fontScale: Float,
): TileLayout {
    val scale = fontScale.coerceAtLeast(1f)
    val fewest = if (scale >= ONE_COLUMN_FONT_SCALE) 1 else 2
    val columns = ((width + TileSpacing) / (MinTileWidth * scale + TileSpacing)).toInt().coerceIn(fewest, MAX_COLUMNS)
    val cell = (width - TileSpacing * (columns - 1)) / columns
    return TileLayout(columns = columns, stacked = columns > 1 && cell < StackBelowWidth * scale)
}

@Composable
private fun HomeHeader(onSearch: () -> Unit) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Text(
            text = stringResource(R.string.browse_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp).semantics { heading() },
        )
        SearchLauncher(onClick = onSearch)
        BooksFilter(Modifier.padding(top = 8.dp))
    }
}

/** A group as a plain section: its heading over its tiles. */
@Composable
private fun GroupSection(
    group: BrowseGroup,
    layout: TileLayout,
    onOpenKind: (Kind) -> Unit,
) {
    Column {
        GroupHeading(group.group, Modifier.padding(top = 16.dp, bottom = 12.dp))
        KindTiles(group, layout, onOpenKind, outlined = false)
    }
}

/** A group as one card in the theme's [decoration], its heading and tiles inside. */
@Composable
private fun GroupCard(
    group: BrowseGroup,
    decoration: CardDecoration,
    layout: TileLayout,
    onOpenKind: (Kind) -> Unit,
) {
    OrnamentedCard(decoration = decoration, modifier = Modifier.fillMaxWidth()) {
        Surface(
            shape = decoration.shape ?: MaterialTheme.shapes.large,
            color = decoration.container,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            // Front ornaments reach at most 12dp into the card: 16dp keeps them off the tiles.
            Column(Modifier.cardTexture(decoration.texture).padding(GroupCardPadding)) {
                GroupHeading(group.group, Modifier.padding(bottom = 12.dp))
                KindTiles(group, layout, onOpenKind, outlined = true)
            }
        }
    }
}

@Composable
private fun GroupHeading(
    group: HomeGroup,
    modifier: Modifier = Modifier,
) {
    Text(
        text = group.label(),
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun KindTiles(
    group: BrowseGroup,
    layout: TileLayout,
    onOpenKind: (Kind) -> Unit,
    outlined: Boolean,
) {
    TileGrid(columns = layout.columns, spacing = TileSpacing) {
        group.kinds.forEach { item -> KindTile(item, group.group, layout.stacked, onOpenKind, outlined) }
    }
}

/**
 * One kind as a big button: its icon on a badge tinted by the group, its name and how many entries it
 * has; the icon sits beside the name, or above it on a narrow ([stacked]) tile. On a group card
 * ([outlined]) the tile is a frame over the card's texture instead of a filled block.
 */
@Composable
private fun KindTile(
    item: BrowseKind,
    group: HomeGroup,
    stacked: Boolean,
    onOpenKind: (Kind) -> Unit,
    outlined: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val (badge, onBadge) =
        when (group) {
            HomeGroup.Character -> scheme.primaryContainer to scheme.onPrimaryContainer
            HomeGroup.GameMaster -> scheme.tertiaryContainer to scheme.onTertiaryContainer
            HomeGroup.Rules -> scheme.secondaryContainer to scheme.onSecondaryContainer
        }
    Surface(
        onClick = { onOpenKind(item.kind) },
        shape = MaterialTheme.shapes.large,
        color = if (outlined) Color.Transparent else scheme.surfaceContainer,
        border = if (outlined) BorderStroke(1.dp, scheme.outline) else null,
    ) {
        if (stacked) {
            Column(
                modifier = Modifier.heightIn(min = 76.dp).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                KindBadge(item.kind, badge, onBadge)
                KindTileText(item)
            }
        } else {
            Row(
                modifier = Modifier.heightIn(min = 76.dp).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KindBadge(item.kind, badge, onBadge)
                KindTileText(item)
            }
        }
    }
}

@Composable
private fun KindBadge(
    kind: Kind,
    color: Color,
    iconColor: Color,
) {
    Box(modifier = Modifier.size(44.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
        Icon(kind.icon(), contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun KindTileText(item: BrowseKind) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = item.kind.pluralLabel(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = pluralStringResource(R.plurals.browse_kind_count, item.count, formatCount(item.count)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** [count] with the grouping separators of the app's locale ("5,161", "5.161"). */
@Composable
private fun formatCount(count: Int): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { NumberFormat.getIntegerInstance(locale) }.format(count)
}

/**
 * Lays its children out in rows of [columns] equal-width cells, each row as tall as its tallest cell. The
 * content is a handful of tiles, so it is not lazy.
 */
@Composable
private fun TileGrid(
    columns: Int,
    spacing: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val width = constraints.maxWidth
        val cell = ((width - gap * (columns - 1)) / columns).coerceAtLeast(0)
        val rows =
            measurables.chunked(columns).map { row ->
                val height = row.maxOf { it.maxIntrinsicHeight(cell) }
                row.map { it.measure(Constraints.fixed(cell, height)) }
            }
        val totalHeight = rows.sumOf { row -> row.first().height } + gap * (rows.size - 1).coerceAtLeast(0)
        layout(width, totalHeight) {
            var y = 0
            rows.forEach { row ->
                row.forEachIndexed { index, placeable -> placeable.placeRelative(index * (cell + gap), y) }
                y += row.first().height + gap
            }
        }
    }
}

private val previewState =
    BrowseUiState.Groups(
        groups =
            listOf(
                BrowseGroup(
                    HomeGroup.Character,
                    listOf(
                        BrowseKind(Kind.Spell, 391),
                        BrowseKind(Kind.Class, 13),
                        BrowseKind(Kind.Race, 52),
                        BrowseKind(Kind.Feat, 120),
                        BrowseKind(Kind.Item, 2400),
                    ),
                ),
                BrowseGroup(HomeGroup.GameMaster, listOf(BrowseKind(Kind.Monster, 4021), BrowseKind(Kind.Trap, 40))),
                BrowseGroup(HomeGroup.Rules, listOf(BrowseKind(Kind.Condition, 15), BrowseKind(Kind.Action, 20))),
            ),
    )

@PreviewLightDark
@Composable
private fun BrowseScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface { BrowseScreen(state = previewState, onOpenKind = {}) }
    }
}

@Preview(widthDp = 1000, heightDp = 700)
@Composable
private fun BrowseScreenWidePreview() {
    FiveeTheme(dynamicColor = false) {
        Surface { BrowseScreen(state = previewState, onOpenKind = {}) }
    }
}

@Preview(widthDp = 411, fontScale = 2f)
@Composable
private fun BrowseScreenLargeTextPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface { BrowseScreen(state = previewState, onOpenKind = {}) }
    }
}

@PreviewLightDark
@Composable
private fun BrowseScreenTavernPreview() {
    FiveeTheme(dynamicColor = false, style = ThemeStyle.Tavern) {
        Surface { BrowseScreen(state = previewState, onOpenKind = {}) }
    }
}
