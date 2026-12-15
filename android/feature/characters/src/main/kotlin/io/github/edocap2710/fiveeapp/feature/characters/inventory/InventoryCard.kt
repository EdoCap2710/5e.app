package io.github.edocap2710.fiveeapp.feature.characters.inventory

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetEquipment
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItem
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItemKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.sheet.BalancedGrid
import io.github.edocap2710.fiveeapp.feature.characters.sheet.Note
import io.github.edocap2710.fiveeapp.feature.characters.sheet.NumberTile
import io.github.edocap2710.fiveeapp.feature.characters.sheet.RowDivider
import io.github.edocap2710.fiveeapp.feature.characters.sheet.SheetActions
import io.github.edocap2710.fiveeapp.feature.characters.sheet.SheetCard
import io.github.edocap2710.fiveeapp.feature.characters.sheet.SheetSamples
import io.github.edocap2710.fiveeapp.feature.characters.sheet.SubHeading
import io.github.edocap2710.fiveeapp.feature.characters.sheet.ValueTile
import io.github.edocap2710.fiveeapp.feature.characters.sheet.asNumber
import io.github.edocap2710.fiveeapp.feature.characters.sheet.cardInset

/** What the sheet can ask of the inventory and of the attacks written by hand. */
internal data class InventoryActions(
    /** Pick something to add. */
    val onAdd: () -> Unit = {},
    val onOpen: (InventoryDialog) -> Unit = {},
    val onToggleUse: (SheetItem) -> Unit = {},
    val onToggleAttuned: (SheetItem) -> Unit = {},
    val onToggleOffHand: (SheetItem) -> Unit = {},
    val onEditItem: (SheetItem, ItemText) -> Unit = { _, _ -> },
    val onRemoveItem: (SheetItem) -> Unit = {},
    val onCoins: (Coins) -> Unit = {},
    val onWriteAttack: (SheetAttack?, AttackText?) -> Unit = { _, _ -> },
)

/**
 * What the character carries: first what it wears, wields and is attuned to, then the rest, its money and
 * weight. [problems] are what is wrong with it, in words.
 */
@Composable
internal fun InventoryCard(
    sheet: CharacterSheetModel,
    problems: List<String>,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val equipment = sheet.equipment
    SheetCard(
        stringResource(R.string.summary_equipment),
        modifier,
        trailing = { AddButton(stringResource(R.string.inventory_add), actions.inventory.onAdd) },
    ) {
        problems.forEach { ProblemLine(it) }
        if (equipment.items.isEmpty()) {
            Note(stringResource(R.string.sheet_no_equipment), Modifier.cardInset())
        }
        val (used, rest) = equipment.items.partition { it.inUse || it.attuned }
        // With nothing in use there is nothing to tell apart.
        ItemGroup(stringResource(R.string.inventory_in_use), used, actions)
        ItemGroup(stringResource(R.string.inventory_carried).takeIf { used.isNotEmpty() }, rest, actions)
        Money(equipment.coins, { actions.inventory.onOpen(InventoryDialog.Money) }, Modifier.padding(top = 8.dp))
        Weights(equipment, actions)
    }
}

/**
 * The button at the top of a card that adds a row to it, read aloud as [label]. With a large font the title of
 * the card needs the room, so only its icon is left.
 */
@Composable
internal fun AddButton(
    label: String,
    onClick: () -> Unit,
) {
    if (LocalDensity.current.fontScale > ICON_ONLY_FONT_SCALE) {
        FilledTonalIconButton(onClick = onClick) { Icon(Icons.Filled.Add, contentDescription = label) }
        return
    }
    FilledTonalButton(
        onClick = onClick,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier.semantics { contentDescription = label },
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.inventory_add_short), Modifier.clearAndSetSemantics {})
    }
}

private const val ICON_ONLY_FONT_SCALE = 1.2f

@Composable
private fun ProblemLine(text: String) {
    Row(
        Modifier.cardInset().padding(bottom = 8.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp),
        )
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ColumnScope.ItemGroup(
    title: String?,
    items: List<SheetItem>,
    actions: SheetActions,
) {
    if (items.isEmpty()) return
    title?.let { SubHeading(it, Modifier.cardInset().padding(top = 8.dp)) }
    items.forEachIndexed { index, item ->
        if (index > 0) RowDivider()
        ItemRow(item, actions)
    }
}

/** One item: a tap opens its entry, or the dialog for what has none; the switches and the pencil change it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ItemRow(
    item: SheetItem,
    actions: SheetActions,
) {
    val edit = stringResource(R.string.inventory_edit_item, item.name)
    val entryId = item.entryId
    val onEdit = { actions.inventory.onOpen(InventoryDialog.Item(item.key)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Column(
                Modifier
                    .clickable(
                        onClickLabel =
                            if (entryId == null) edit else stringResource(R.string.builder_open_entry, item.name),
                        role = Role.Button,
                        onClick = { if (entryId == null) onEdit() else actions.onOpenEntry(entryId) },
                    ).fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                // Next to the switches that belong to it.
                verticalArrangement = if (item.usable) Arrangement.Bottom else Arrangement.Center,
            ) {
                Text(
                    if (item.quantity == 1) {
                        item.name
                    } else {
                        stringResource(R.string.characters_item_quantity, item.quantity, item.name)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (item.notes.isNotEmpty()) {
                    Text(
                        item.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (item.usable) {
                FlowRow(Modifier.cardInset(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switches(item, actions.inventory)
                }
            }
        }
        IconButton(onClick = onEdit, modifier = Modifier.padding(end = 4.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = edit, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Switches(
    item: SheetItem,
    actions: InventoryActions,
) {
    val use =
        when (item.kind) {
            SheetItemKind.Armor, SheetItemKind.Shield -> R.string.inventory_worn
            SheetItemKind.Weapon -> R.string.inventory_wielded
            SheetItemKind.Other -> R.string.inventory_used
        }
    Switch(stringResource(use), item.inUse) { actions.onToggleUse(item) }
    if (item.oneHanded && item.inUse) {
        Switch(stringResource(R.string.inventory_off_hand), item.offHand) { actions.onToggleOffHand(item) }
    }
    if (item.requiresAttunement || item.attuned) {
        Switch(stringResource(R.string.inventory_attuned), item.attuned) { actions.onToggleAttuned(item) }
    }
}

@Composable
private fun Switch(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon =
            if (selected) {
                { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
            } else {
                null
            },
    )
}

@Composable
private fun Money(
    coins: Coins,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .clickable(
                onClickLabel = stringResource(R.string.inventory_edit_money),
                role = Role.Button,
                onClick = onEdit,
            ).fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 16.dp, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { SubHeading(stringResource(R.string.sheet_money)) }
        Text(
            coins.label().ifEmpty { stringResource(R.string.inventory_no_money) },
            style = MaterialTheme.typography.titleMedium,
        )
        Icon(
            Icons.Filled.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** `2 pp 13 gp 4 sp`: the coins there are, the most valuable first; empty without any. */
@Composable
internal fun Coins.label(): String =
    listOf(
        platinum to R.string.inventory_coins_pp,
        gold to R.string.characters_coins_gp,
        electrum to R.string.inventory_coins_ep,
        silver to R.string.characters_coins_sp,
        copper to R.string.characters_coins_cp,
    ).filter { it.first > 0 }.map { (amount, label) -> stringResource(label, amount) }.joinToString(" ")

@Composable
private fun Weights(
    equipment: SheetEquipment,
    actions: SheetActions,
) {
    val weight = stringResource(R.string.inventory_weight)
    val pounds = stringResource(R.string.sheet_pounds, equipment.weight.toString())
    BalancedGrid(
        cells =
            listOf(
                { cell ->
                    ValueTile(weight, stringResource(R.string.sheet_number, weight, pounds), onClick = null, cell) {
                        Text(pounds, style = MaterialTheme.typography.headlineSmall.asNumber())
                    }
                },
                { cell ->
                    WeightTile(
                        stringResource(R.string.sheet_carrying_capacity),
                        equipment.carryingCapacity,
                        actions,
                        cell,
                    )
                },
                { cell ->
                    WeightTile(stringResource(R.string.sheet_drag_lift_push), equipment.dragLiftPush, actions, cell)
                },
            ),
        columns = listOf(3, 1),
        minCellWidth = 104.dp,
        modifier = Modifier.cardInset().padding(top = 8.dp),
    )
    if (equipment.attuned > 0) {
        Note(
            stringResource(R.string.inventory_attunement, equipment.attuned, equipment.attunementLimit),
            Modifier.cardInset().padding(top = 12.dp),
        )
    }
}

@Composable
private fun WeightTile(
    label: String,
    weight: SheetNumber,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    NumberTile(
        label,
        weight,
        actions,
        modifier,
        text = stringResource(R.string.sheet_pounds, weight.text),
    )
}

@PreviewLightDark
@Composable
private fun InventoryCardPreview() {
    FiveeTheme(dynamicColor = false) {
        InventoryCard(
            SheetSamples.wizardCleric,
            listOf(stringResource(R.string.inventory_problem_attuned, 4, 3)),
            SheetActions(),
        )
    }
}
