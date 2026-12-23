package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.ProficiencyLevel
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.ui.theme.CardDecoration
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStart
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsStart
import io.github.edocap2710.fiveeapp.feature.characters.inventory.InventoryActions

/** What the sections of the sheet can ask for. */
internal data class SheetActions(
    /** Correct these numbers by hand. */
    val onCorrect: (List<StatKey>) -> Unit = {},
    val onOpenEntry: (EntryId) -> Unit = {},
    /** Go where an open decision is taken. */
    val onDecide: (BuilderStart) -> Unit = {},
    /** Write the roleplay details, from a given field. */
    val onEditDetails: (DetailsStart?) -> Unit = {},
    /** Show the equipment, where its problems are put right. */
    val onShowEquipment: () -> Unit = {},
    val onLevelUp: () -> Unit = {},
    val resources: ResourceActions = ResourceActions(),
    val inventory: InventoryActions = InventoryActions(),
)

internal val SheetSpacing = 12.dp
private val CardPadding = 16.dp

/**
 * A section of the sheet. It takes the paper and outline of the theme's group cards but none of their
 * ornaments: a sheet has many cards, all of them full of numbers; the identity card carries the ornaments.
 */
@Composable
internal fun SheetCard(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val group = LocalFiveeDecor.current.cards.group
    OrnamentedCard(CardDecoration(texture = group.texture, shape = group.shape), modifier.fillMaxWidth()) {
        Surface(
            shape = group.shape ?: MaterialTheme.shapes.large,
            color = group.container.takeOrElse { MaterialTheme.colorScheme.surfaceContainerLow },
            border =
                if (group.container.isSpecified) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                } else {
                    null
                },
        ) {
            Column(Modifier.cardTexture(group.texture).padding(vertical = CardPadding)) {
                Row(
                    Modifier.padding(horizontal = CardPadding).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    trailing()
                }
                content()
            }
        }
    }
}

/** The inset of text inside a [SheetCard]; rows that can be tapped reach its edges instead. */
internal fun Modifier.cardInset(): Modifier = padding(horizontal = CardPadding)

/**
 * Cells in rows of equal length: the largest of [columns] that gives each cell [minCellWidth], which grows
 * with the font. Pass divisors of the number of cells, so no row is left half empty.
 */
@Composable
internal fun BalancedGrid(
    cells: List<@Composable (Modifier) -> Unit>,
    columns: List<Int>,
    minCellWidth: Dp,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val needed = minCellWidth * LocalDensity.current.fontScale
        val count =
            columns.sortedDescending().firstOrNull { (maxWidth - SheetSpacing * (it - 1)) / it >= needed }
                ?: columns.min()
        Column(verticalArrangement = Arrangement.spacedBy(SheetSpacing)) {
            cells.chunked(count).forEach { row ->
                Row(
                    Modifier.height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(SheetSpacing),
                ) {
                    row.forEach { cell -> cell(Modifier.weight(1f).fillMaxHeight()) }
                    repeat(count - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * A computed number in a box with its name under it; tapping it corrects it. [text] and [computedText]
 * replace the plain number where it is written with a unit.
 */
@Composable
internal fun NumberTile(
    label: String,
    number: SheetNumber,
    actions: SheetActions,
    modifier: Modifier = Modifier,
    text: String = number.text,
    computedText: String = number.computedText,
    description: String = label,
) {
    ValueTile(
        label = label,
        description = numberDescription(description, number, text, computedText),
        onClick = { actions.onCorrect(listOf(number.key)) },
        modifier = modifier,
    ) {
        CorrectedText(
            text = text,
            computedText = computedText.takeIf { number.isOverridden },
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

/** A box with a value and its [label], read aloud as [description]; without [onClick] it only shows. */
@Composable
internal fun ValueTile(
    label: String,
    description: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    TileSurface(description, onClick, modifier) {
        value()
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** The box of a tile: one element for screen readers, whose content is hidden behind [description]. */
@Composable
internal fun TileSurface(
    description: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.medium
    val action = stringResource(R.string.sheet_correct)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
            modifier
                .clip(shape)
                .then(
                    if (onClick == null) {
                        Modifier
                    } else {
                        Modifier.clickable(onClickLabel = action, role = Role.Button, onClick = onClick)
                    },
                ).semantics(mergeDescendants = true) { contentDescription = description },
    ) {
        Column(
            Modifier
                .clearAndSetSemantics {}
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/**
 * This style for a number: in the face of the labels, as the heading faces of some themes have digits that
 * pass for letters.
 */
@Composable
internal fun TextStyle.asNumber(): TextStyle =
    copy(
        fontFamily = MaterialTheme.typography.labelLarge.fontFamily,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

/** A number and, when corrected by hand, the computed one struck out beside it. */
@Composable
internal fun CorrectedText(
    text: String,
    computedText: String?,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    // A long text may leave the computed number no room: it is then left out whole, and the colour still tells.
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        itemVerticalAlignment = Alignment.CenterVertically,
        maxLines = 1,
    ) {
        Text(
            text,
            style = style.asNumber(),
            color = if (computedText == null) Color.Unspecified else MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        if (computedText != null) {
            Text(
                computedText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough,
                maxLines = 1,
            )
        }
    }
}

private val MarkSize = 14.sp

/**
 * How proficient a check is, as on the paper sheet: an empty circle, half filled for half proficiency,
 * filled for proficiency and ringed for expertise. [describe] is false where a text beside it says the same.
 */
@Composable
internal fun ProficiencyMark(
    level: ProficiencyLevel,
    modifier: Modifier = Modifier,
    describe: Boolean = true,
) {
    val description = stringResource(level.labelRes)
    val filled = MaterialTheme.colorScheme.primary
    val empty = MaterialTheme.colorScheme.outline
    Canvas(
        modifier
            .size(with(LocalDensity.current) { MarkSize.toDp() })
            .then(if (describe) Modifier.semantics { contentDescription = description } else Modifier),
    ) {
        val line = size.minDimension * 0.1f
        val radius = size.minDimension / 2 - line / 2
        when (level) {
            ProficiencyLevel.None -> {
                drawCircle(empty, radius * 0.75f, style = Stroke(line))
            }

            ProficiencyLevel.Half -> {
                val inner = radius * 0.75f
                drawCircle(filled, inner, style = Stroke(line))
                drawArc(
                    color = filled,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = center.copy(x = center.x - inner, y = center.y - inner),
                    size = Size(inner * 2, inner * 2),
                )
            }

            ProficiencyLevel.Proficient -> {
                drawCircle(filled, radius * 0.8f)
            }

            ProficiencyLevel.Expertise -> {
                drawCircle(filled, radius * 0.5f)
                drawCircle(filled, radius, style = Stroke(line))
            }
        }
    }
}

/** A row that opens a compendium entry, with an arrow; without [entryId] it only shows its content. */
@Composable
internal fun EntryRow(
    name: String,
    entryId: EntryId?,
    actions: SheetActions,
    modifier: Modifier = Modifier,
    details: String? = null,
    uses: String? = null,
    muted: Boolean = false,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
) {
    val label = stringResource(R.string.builder_open_entry, name)
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (entryId == null) {
                    Modifier
                } else {
                    Modifier.clickable(onClickLabel = label, role = Role.Button) { actions.onOpenEntry(entryId) }
                },
            ).heightIn(min = 48.dp)
            .padding(start = CardPadding, end = 12.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
            )
            details?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            uses?.let { Text(it, style = MaterialTheme.typography.labelLarge.asNumber()) }
        }
        trailing()
        if (entryId == null) {
            Spacer(Modifier.size(ChevronSize))
        } else {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(ChevronSize),
            )
        }
    }
}

private val ChevronSize = 20.dp

/** A small heading inside a card. */
@Composable
internal fun SubHeading(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}

/** Muted text of a card. */
@Composable
internal fun Note(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
