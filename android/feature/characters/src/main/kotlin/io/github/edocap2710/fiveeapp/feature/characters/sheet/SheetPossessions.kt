package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.FeatureSource
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeatureGroup
import io.github.edocap2710.fiveeapp.feature.characters.R

/** The features of a class, the traits of the species, the background's feature or the feats. */
@Composable
internal fun FeaturesCard(
    group: SheetFeatureGroup,
    spent: Map<String, Int>,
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
                uses = feature.usesLeft(spent),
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
