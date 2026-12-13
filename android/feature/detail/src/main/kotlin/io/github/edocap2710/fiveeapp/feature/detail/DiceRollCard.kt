package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.model.dice.DiceMode
import io.github.edocap2710.fiveeapp.core.model.dice.DiceOutcome
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRollRequest
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.model.dice.RolledDie
import io.github.edocap2710.fiveeapp.core.model.dice.TermRoll
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.LocalFiveeDecor
import io.github.edocap2710.fiveeapp.core.ui.theme.OrnamentedCard
import io.github.edocap2710.fiveeapp.core.ui.theme.cardTexture

/** Events of the dice roll card. */
@Immutable
internal data class DiceActions(
    val onReroll: () -> Unit = {},
    val onAdvantage: (Advantage) -> Unit = {},
    val onVariant: (Int) -> Unit = {},
    val onLevel: (Int?) -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * The result of a dice roll: the total, every die (dropped ones struck through) and the controls that
 * change the roll (advantage, alternatives, scaling level) or repeat it.
 */
@Composable
internal fun DiceRollCard(
    outcome: DiceOutcome,
    actions: DiceActions,
    modifier: Modifier = Modifier,
) {
    val decoration = LocalFiveeDecor.current.cards.floating
    OrnamentedCard(decoration, modifier, entrance = true) {
        Surface(
            shape = decoration.shape ?: MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
        ) {
            DiceRollContent(outcome, actions, Modifier.cardTexture(decoration.texture))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiceRollContent(
    outcome: DiceOutcome,
    actions: DiceActions,
    modifier: Modifier = Modifier,
) {
    // 16dp of padding: at least CardOrnament.MaxInwardReach, so ornaments stay clear of the controls.
    Column(
        modifier = modifier.heightIn(max = CARD_MAX_HEIGHT).verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.dice_title, outcome.result.expression.toString()),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = actions.onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.dice_dismiss))
            }
        }
        RollResult(outcome)
        RollControls(outcome.request, actions)
        Button(onClick = actions.onReroll, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.dice_roll_again))
        }
    }
}

/** Total, dice and verdict; one live region so that a screen reader announces each new roll. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RollResult(outcome: DiceOutcome) {
    val result = outcome.result
    Column(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val totalDescription = stringResource(R.string.dice_total_description, result.total)
        Text(
            text = result.total.toString(),
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.semantics { contentDescription = totalDescription },
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            result.terms.forEachIndexed { index, term ->
                val negative = term.term.negative
                if (index > 0 || negative) Operator(if (negative) "−" else "+")
                when (term) {
                    is TermRoll.Constant -> Text(term.term.value.toString(), style = ResultStyle)
                    is TermRoll.Dice -> term.dice.forEach { DieChip(it) }
                }
            }
            if (result.multiplier != 1) {
                Text(stringResource(R.string.dice_multiplied, result.multiplier), style = ResultStyle)
            }
        }
        Verdict(outcome)
    }
}

@Composable
private fun Operator(symbol: String) {
    Text(symbol, style = ResultStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun DieChip(die: RolledDie) {
    val droppedDescription = if (die.kept) null else stringResource(R.string.dice_die_dropped, die.value)
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.semantics { droppedDescription?.let { contentDescription = it } },
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 36.dp, minHeight = 36.dp).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = die.value.toString(),
                style = ResultStyle,
                textDecoration = if (die.kept) null else TextDecoration.LineThrough,
                color =
                    if (die.kept) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }
}

/** Natural 20 / natural 1 for d20 spans, success or failure for chance and recharge rolls. */
@Composable
private fun Verdict(outcome: DiceOutcome) {
    val natural =
        when {
            outcome.isNatural20 -> stringResource(R.string.dice_natural_20)
            outcome.isNatural1 -> stringResource(R.string.dice_natural_1)
            else -> null
        }
    natural?.let { Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
    val success = outcome.success ?: return
    val target = outcome.request.span.target ?: return
    Text(
        text = stringResource(if (success) R.string.dice_success else R.string.dice_failure),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
    )
    Text(
        text =
            if (outcome.request.mode == DiceMode.Chance) {
                stringResource(R.string.dice_target_at_most, target)
            } else {
                stringResource(R.string.dice_target_at_least, target)
            },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RollControls(
    request: DiceRollRequest,
    actions: DiceActions,
) {
    if (request.canAdvantage) {
        val options =
            listOf(
                Advantage.None to R.string.dice_advantage_normal,
                Advantage.Advantage to R.string.dice_advantage,
                Advantage.Disadvantage to R.string.dice_disadvantage,
            )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (advantage, label) ->
                SegmentedButton(
                    selected = request.advantage == advantage,
                    onClick = { actions.onAdvantage(advantage) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size),
                    label = { Text(stringResource(label), maxLines = 1) },
                )
            }
        }
    }
    if (request.variants.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            request.variants.forEachIndexed { index, variant ->
                FilterChip(
                    selected = request.level == null && request.variant == index,
                    onClick = { actions.onVariant(index) },
                    label = { Text(variant.toString()) },
                )
            }
        }
    }
    if (request.levels.isNotEmpty()) {
        Text(
            text = stringResource(R.string.dice_levels_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            request.levels.forEach { level ->
                val selected = request.level == level
                FilterChip(
                    selected = selected,
                    onClick = { actions.onLevel(if (selected) null else level) },
                    label = { Text(level.toString()) },
                )
            }
        }
    }
}

private val CARD_MAX_HEIGHT = 420.dp

private val ResultStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleMedium

private fun sampleOutcome(
    expression: String,
    mode: String? = null,
): DiceOutcome =
    requireNotNull(
        DiceRollRequest(Inline.Dice(content = listOf(Inline.Text(expression)), expression = expression, mode = mode))
            .roll(DiceRoller()),
    )

@PreviewLightDark
@Composable
private fun DiceRollCardPreview() {
    FiveeTheme(dynamicColor = false) {
        DiceRollCard(outcome = sampleOutcome("8d6"), actions = DiceActions())
    }
}

@PreviewLightDark
@Composable
private fun DiceRollCardD20Preview() {
    FiveeTheme(dynamicColor = false) {
        DiceRollCard(outcome = sampleOutcome("1d20+7", mode = "d20"), actions = DiceActions())
    }
}
