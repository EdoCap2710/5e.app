package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.ResourceKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFeature
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetResource
import io.github.edocap2710.fiveeapp.core.ui.component.TextInputDialog
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R

/** What the resources of the sheet can ask for. */
internal data class ResourceActions(
    /** Spend one use (-1) or give one back (+1). */
    val onUse: (SheetResource, Int) -> Unit = { _, _ -> },
    val onSetLeft: (SheetResource, Int) -> Unit = { _, _ -> },
    val onRest: (Rest) -> Unit = {},
)

@get:StringRes
internal val Rest.takenRes: Int
    get() =
        when (this) {
            Rest.Short -> R.string.resources_short_rest_taken
            Rest.Long -> R.string.resources_long_rest_taken
        }

/** What the character has left of everything it spends, and the rests that bring it back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResourcesCard(
    resources: List<SheetResource>,
    spent: Map<String, Int>,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    var changing by rememberSaveable { mutableStateOf<String?>(null) }
    SheetCard(stringResource(R.string.resources_title), modifier) {
        FlowRow(
            Modifier.cardInset(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(onClick = { actions.resources.onRest(Rest.Short) }) {
                Text(stringResource(R.string.resources_short_rest))
            }
            FilledTonalButton(onClick = { actions.resources.onRest(Rest.Long) }) {
                Text(stringResource(R.string.resources_long_rest))
            }
        }
        resources.forEach { resource ->
            ResourceRow(resource, resource.left(spent), actions, onChange = { changing = resource.key })
        }
    }
    resources.firstOrNull { it.key == changing }?.let { resource ->
        TextInputDialog(
            title = resource.label(),
            label = stringResource(R.string.resources_left_label, resource.max),
            confirmLabel = stringResource(R.string.characters_save),
            dismissLabel = stringResource(R.string.characters_cancel),
            onConfirm = { text ->
                text.trim().toIntOrNull()?.let { actions.resources.onSetLeft(resource, it) }
                changing = null
            },
            onDismiss = { changing = null },
            initialText = resource.left(spent).toString(),
            keyboardType = KeyboardType.Number,
        )
    }
}

/** `Available: 2/3`, or by name what a feature gives under another one: `Superiority Dice d8: 3/4`. */
@Composable
internal fun SheetFeature.usesLeft(spent: Map<String, Int>): String? =
    resources
        .map { resource ->
            if (resource.name == name) {
                resource.usesLeft(spent)
            } else {
                val label = listOfNotNull(resource.name, resource.die).joinToString(" ")
                stringResource(R.string.resources_uses_of, label, resource.left(spent), resource.max)
            }
        }.joinToString("\n")
        .ifEmpty { null }

/** `Available: 2/3`. */
@Composable
internal fun SheetResource.usesLeft(spent: Map<String, Int>): String =
    stringResource(R.string.resources_uses, left(spent), max)

/** The name of a resource over how it comes back, and how many are left between the buttons that change them. */
@Composable
private fun ResourceRow(
    resource: SheetResource,
    left: Int,
    actions: SheetActions,
    onChange: () -> Unit,
) {
    // Large text leaves no room for the name beside the buttons.
    if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            ResourceName(resource, actions)
            UsesLeft(resource, left, actions.resources, onChange, Modifier.align(Alignment.End))
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ResourceName(resource, actions, Modifier.weight(1f))
            UsesLeft(resource, left, actions.resources, onChange)
        }
    }
}

private const val STACKED_FONT_SCALE = 1.5f

@Composable
private fun ResourceName(
    resource: SheetResource,
    actions: SheetActions,
    modifier: Modifier = Modifier,
) {
    val name = resource.label()
    val open = stringResource(R.string.builder_open_entry, name)
    val entryId = resource.entryId
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (entryId == null) {
                    Modifier
                } else {
                    Modifier.clickable(onClickLabel = open, role = Role.Button) { actions.onOpenEntry(entryId) }
                },
            ).heightIn(min = 56.dp)
            .padding(start = 16.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        val die = resource.die.takeIf { resource.kind == ResourceKind.Feature }
        Text(listOfNotNull(name, die).joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
        Text(
            listOfNotNull(resource.origin, resource.recovery()).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UsesLeft(
    resource: SheetResource,
    left: Int,
    actions: ResourceActions,
    onChange: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = resource.label()
    val spend = stringResource(R.string.resources_spend, name)
    Row(modifier.padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { actions.onUse(resource, -1) },
            enabled = left > 0,
            modifier = Modifier.semantics { contentDescription = spend },
        ) {
            // The core icon set has no minus.
            Text("−", style = MaterialTheme.typography.titleLarge, modifier = Modifier.clearAndSetSemantics {})
        }
        val description = stringResource(R.string.resources_left, name, left, resource.max)
        val change = stringResource(R.string.resources_change, name)
        Box(
            Modifier
                .clickable(onClick = onChange)
                .heightIn(min = 48.dp)
                .widthIn(min = 56.dp)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick(change) {
                        onChange()
                        true
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "$left/${resource.max}",
                style = MaterialTheme.typography.titleMedium,
                color = if (left == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        IconButton(onClick = { actions.onUse(resource, 1) }, enabled = left < resource.max) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.resources_give_back, name))
        }
    }
}

@Composable
private fun SheetResource.label(): String =
    when (kind) {
        ResourceKind.Feature -> name
        ResourceKind.SpellSlots -> stringResource(R.string.resources_slots, slotLevel ?: 0)
        ResourceKind.PactSlots -> stringResource(R.string.resources_pact_slots, slotLevel ?: 0)
        ResourceKind.HitDice -> stringResource(R.string.resources_hit_dice, name)
    }

@Composable
private fun SheetResource.recovery(): String =
    when {
        halfOnLongRest -> stringResource(R.string.resources_back_half)
        shortRest >= max -> stringResource(R.string.resources_back_short)
        shortRest > 0 -> pluralStringResource(R.plurals.resources_back_some, shortRest, shortRest)
        else -> stringResource(R.string.resources_back_long)
    }

@PreviewLightDark
@Preview(fontScale = 2f)
@Composable
private fun ResourcesPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            ResourcesCard(
                SheetSamples.wizardCleric.resources,
                spent = mapOf("wizard/arcane recovery" to 1, "slots:1" to 2),
                actions = SheetActions(),
            )
        }
    }
}
