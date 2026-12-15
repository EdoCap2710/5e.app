package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.FeatureSource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetCoins
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeatureGroup
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.feature.characters.R

/** The features of a class, the traits of the species, the background's feature or the feats. */
@Composable
internal fun FeaturesCard(
    group: SheetFeatureGroup,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val name = group.entry?.name.orEmpty()
    val title =
        when (group.source) {
            FeatureSource.Class -> stringResource(R.string.sheet_class_features, name)
            FeatureSource.Species -> stringResource(R.string.sheet_species_traits, name)
            FeatureSource.Background -> stringResource(R.string.sheet_background_feature)
            FeatureSource.Feats -> stringResource(R.string.sheet_feats)
        }
    SheetCard(title, modifier) {
        group.features.forEachIndexed { index, feature ->
            if (index > 0) RowDivider()
            val levels = feature.levels.takeIf { it.isNotEmpty() }?.joinToString(", ")
            EntryRow(
                name = feature.name,
                entryId = feature.entryId,
                actions = actions,
                details = feature.detail,
                modifier = Modifier.semantics(mergeDescendants = true) {},
                trailing = {
                    levels?.let {
                        Text(
                            stringResource(R.string.sheet_feature_levels, it),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 120.dp * LocalDensity.current.fontScale),
                        )
                    }
                },
            )
        }
    }
}

/** What the character carries, its money and how much it can carry. */
@Composable
internal fun EquipmentCard(
    sheet: CharacterSheetModel,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val equipment = sheet.equipment
    SheetCard(stringResource(R.string.summary_equipment), modifier) {
        if (equipment.items.isEmpty()) {
            Note(stringResource(R.string.sheet_no_equipment), Modifier.cardInset())
        }
        equipment.items.forEachIndexed { index, item ->
            if (index > 0) RowDivider()
            EntryRow(
                name =
                    if (item.quantity > 1) {
                        stringResource(R.string.characters_item_quantity, item.quantity, item.name)
                    } else {
                        item.name
                    },
                entryId = item.entryId,
                actions = actions,
                modifier = Modifier.semantics(mergeDescendants = true) {},
                trailing = { if (item.worn) WornBadge() },
            )
        }
        if (!equipment.coins.isEmpty) Money(equipment.coins, Modifier.cardInset().padding(top = 12.dp))
        BalancedGrid(
            cells =
                listOf(
                    {
                        WeightTile(
                            stringResource(R.string.sheet_carrying_capacity),
                            equipment.carryingCapacity,
                            actions,
                            it,
                        )
                    },
                    { WeightTile(stringResource(R.string.sheet_drag_lift_push), equipment.dragLiftPush, actions, it) },
                ),
            columns = listOf(2, 1),
            minCellWidth = 120.dp,
            modifier = Modifier.cardInset().padding(top = 12.dp),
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

@Composable
private fun WornBadge() {
    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(
            stringResource(R.string.sheet_worn),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun Money(
    coins: SheetCoins,
    modifier: Modifier = Modifier,
) {
    val parts =
        listOfNotNull(
            coins.gold.takeIf { it > 0 }?.let { stringResource(R.string.characters_coins_gp, it) },
            coins.silver.takeIf { it > 0 }?.let { stringResource(R.string.characters_coins_sp, it) },
            coins.copper.takeIf { it > 0 }?.let { stringResource(R.string.characters_coins_cp, it) },
        )
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { SubHeading(stringResource(R.string.sheet_money)) }
        Text(parts.joinToString(" "), style = MaterialTheme.typography.titleMedium)
    }
}
