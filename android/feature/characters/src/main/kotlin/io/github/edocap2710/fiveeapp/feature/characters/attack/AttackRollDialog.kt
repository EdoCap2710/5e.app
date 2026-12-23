package io.github.edocap2710.fiveeapp.feature.characters.attack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetExtra
import io.github.edocap2710.fiveeapp.core.data.sheet.signed
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.BonusSource
import io.github.edocap2710.fiveeapp.core.rules.ExtraUse
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.sheet.asNumber
import io.github.edocap2710.fiveeapp.feature.characters.sheet.label
import io.github.edocap2710.fiveeapp.feature.characters.shortRes

/** Rolls [attack] and tells what its numbers are made of. */
@Composable
internal fun AttackRollDialog(
    attack: SheetAttack,
    onCorrect: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    spent: Map<String, Int> = emptyMap(),
    roller: AttackRoller = remember(attack) { AttackRoller(attack) },
) {
    // What was on is of the attack as it was: a change to it starts over.
    var state by rememberSaveable(attack.key, attack.extras.size, attack.modes.size) {
        mutableStateOf(roller.initial())
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(attack.label()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                AttackRollContent(attack, spent, state, roller) { state = it }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.attack_roll_close)) } },
        dismissButton = {
            TextButton(onClick = onCorrect) { Text(stringResource(R.string.attack_roll_correct)) }
        },
    )
}

@Composable
private fun AttackRollContent(
    attack: SheetAttack,
    spent: Map<String, Int>,
    state: AttackRollState,
    roller: AttackRoller,
    onChange: (AttackRollState) -> Unit,
) {
    if (attack.unattuned) {
        Text(stringResource(R.string.attack_unattuned_hint), color = MaterialTheme.colorScheme.error)
    }
    if (attack.modes.size > 1) ModeChips(attack, state, onChange)
    ToHit(attack, state, roller, onChange)
    Damage(attack, spent, state, roller, onChange)
}

@Composable
private fun ModeChips(
    attack: SheetAttack,
    state: AttackRollState,
    onChange: (AttackRollState) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        attack.modes.forEachIndexed { index, mode ->
            val label =
                when (mode.kind) {
                    AttackMode.Kind.Normal -> stringResource(R.string.attack_mode_normal)
                    AttackMode.Kind.TwoHands -> stringResource(R.string.attack_mode_two_hands)
                    AttackMode.Kind.Thrown -> stringResource(R.string.attack_mode_thrown)
                    AttackMode.Kind.Ammunition -> mode.name.orEmpty()
                }
            FilterChip(
                selected = index == state.mode,
                onClick = { onChange(state.copy(mode = index, toHit = null, damage = null)) },
                label = { Text(label) },
            )
        }
    }
}

/** The attack roll, or the save the target makes instead. */
@Composable
private fun ToHit(
    attack: SheetAttack,
    state: AttackRollState,
    roller: AttackRoller,
    onChange: (AttackRollState) -> Unit,
) {
    val save = attack.save
    val bonus = roller.attackBonus(state)
    val parts = attack.attackParts.takeIf { roller.mode(state).kind != AttackMode.Kind.Ammunition }.orEmpty()
    Part(
        title = stringResource(R.string.attack_roll_to_hit),
        value =
            when {
                save != null -> {
                    "${stringResource(save.shortRes)} ${stringResource(R.string.attack_save_dc, attack.attackBonus)}"
                }

                bonus != null -> {
                    signed(bonus)
                }

                else -> {
                    attack.attackBonus.ifEmpty { "—" }
                }
            },
        explanation = parts.explained(attack.ability),
    ) {
        if (bonus == null) return@Part
        AdvantageChips(state, onChange)
        Button(onClick = { onChange(roller.rollToHit(state)) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.attack_roll_attack))
        }
        state.toHit?.let { rolled ->
            val natural =
                when {
                    state.isNatural20 -> R.string.attack_natural_20
                    state.isNatural1 -> R.string.attack_natural_1
                    else -> null
                }
            Result(rolled, rolled.total, natural?.let { stringResource(it) })
        }
    }
}

@Composable
private fun AdvantageChips(
    state: AttackRollState,
    onChange: (AttackRollState) -> Unit,
) {
    val labels =
        listOf(
            Advantage.Advantage to R.string.attack_advantage,
            Advantage.Disadvantage to R.string.attack_disadvantage,
        )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEach { (advantage, label) ->
            val selected = state.advantage == advantage
            FilterChip(
                selected = selected,
                onClick = { onChange(state.copy(advantage = if (selected) Advantage.None else advantage)) },
                label = { Text(stringResource(label)) },
            )
        }
    }
}

@Composable
private fun Damage(
    attack: SheetAttack,
    spent: Map<String, Int>,
    state: AttackRollState,
    roller: AttackRoller,
    onChange: (AttackRollState) -> Unit,
) {
    val parts = roller.damage(state)
    val written = parts?.joinToString(" + ") { (dice, type) -> "$dice $type".trim() }
    // The breakdown is of the usual grip: a fighting style may not count for another, and ammunition adds its own.
    val explained = attack.damageParts.takeIf { roller.mode(state).kind == AttackMode.Kind.Normal }.orEmpty()
    Part(
        title = stringResource(R.string.attack_damage),
        value = written ?: roller.mode(state).damage ?: "—",
        explanation = explained.explained(attack.ability),
    ) {
        attack.extras.forEachIndexed { index, extra ->
            ExtraRow(extra, extra.useLabel(spent), index, state, roller, onChange)
        }
        if (parts == null) return@Part
        ToggleRow(state.critical, { onChange(state.copy(critical = it, damage = null)) }) {
            Text(stringResource(R.string.attack_critical), style = MaterialTheme.typography.bodyLarge)
            Explanation(stringResource(R.string.attack_critical_hint))
        }
        Button(onClick = { onChange(roller.rollDamage(state)) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.attack_roll_damage))
        }
        state.damage?.let { Result(it, state.damageTotal ?: it.total) }
    }
}

/** Damage that may come on top: on or off, with the spell slot it costs. */
@Composable
private fun ExtraRow(
    extra: SheetExtra,
    use: String?,
    index: Int,
    state: AttackRollState,
    roller: AttackRoller,
    onChange: (AttackRollState) -> Unit,
) {
    val used = index in state.used
    ToggleRow(used, { onChange(roller.toggle(state, index)) }) {
        val amount = extra.amount(roller.damageOf(state, index))
        Text(listOfNotNull(extra.name, amount).joinToString(" "), style = MaterialTheme.typography.bodyLarge)
        val toHit =
            extra.attackBonus
                .takeIf { it != 0 }
                ?.let { "${signed(it)} ${stringResource(R.string.sheet_to_hit)}" }
        listOfNotNull(use, toHit).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Explanation(it) }
        extra.text?.let { Explanation(it) }
    }
    if (used && extra.slotDamage.size > 1) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            extra.slotDamage.keys.forEach { level ->
                FilterChip(
                    selected = roller.slotOf(state, index) == level,
                    onClick = { onChange(state.copy(slots = state.slots + (index to level), damage = null)) },
                    label = { Text(stringResource(R.string.sheet_spell_level, level)) },
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    checked: Boolean,
    onToggle: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(checked, role = Role.Checkbox, onValueChange = onToggle)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null)
        Column(Modifier.weight(1f)) { content() }
    }
}

/** One of the two rolls: its number, what it is made of and how to roll it. */
@Composable
private fun Part(
    title: String,
    value: String,
    explanation: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.asNumber(),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (explanation.isNotEmpty()) Explanation(explanation)
        }
        content()
    }
}

@Composable
private fun Explanation(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The total beside the dice as they fell; it scrolls into view, and as a live region a screen reader says it. */
@Composable
private fun Result(
    rolled: Rolled,
    total: Int,
    verdict: String? = null,
) {
    val place = remember { BringIntoViewRequester() }
    LaunchedEffect(rolled) { place.bringIntoView() }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier =
            Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(place)
                .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val description = stringResource(R.string.attack_total, total)
            Text(
                total.toString(),
                style = MaterialTheme.typography.displaySmall.asNumber(),
                modifier = Modifier.semantics { contentDescription = description },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                verdict?.let { Text(it, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
                rolled.parts.forEach { RolledDice(it) }
            }
        }
    }
}

@Composable
private fun RolledDice(part: RolledPart) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        part.kept.forEach { Die(it) }
        part.dropped.forEach { Die(it, dropped = true) }
        if (part.bonus != 0) Text(signed(part.bonus), style = MaterialTheme.typography.titleMedium)
        if (part.type.isNotEmpty()) {
            Text("= ${part.total} ${part.type}", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Die(
    value: Int,
    dropped: Boolean = false,
) {
    val description = if (dropped) stringResource(R.string.attack_die_dropped, value) else null
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.semantics { description?.let { contentDescription = it } },
    ) {
        Text(
            value.toString(),
            Modifier.defaultMinSize(minWidth = 32.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.titleMedium.asNumber(),
            textAlign = TextAlign.Center,
            textDecoration = if (dropped) TextDecoration.LineThrough else null,
            color =
                if (dropped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@PreviewLightDark
@Composable
private fun AttackRollDialogPreview() {
    FiveeTheme(dynamicColor = false) { AttackRollDialog(sampleAttack, {}, {}) }
}

private val sampleAttack =
    SheetAttack(
        key = "item:flame tongue rapier|xdmg",
        name = "Flame Tongue Rapier",
        entryId = EntryId("item:flame tongue rapier|xdmg"),
        ability = Ability.Dexterity,
        proficient = true,
        attackBonus = "+7",
        damage = "1d8+4",
        damageType = "piercing",
        properties = "Finesse",
        mastery = null,
        extras =
            listOf(
                SheetExtra(null, "2d6", listOf("fire"), ExtraUse.WhileActive, text = "While the weapon is ablaze."),
                SheetExtra("Sneak Attack", "3d6", use = ExtraUse.OncePerTurn),
            ),
        attackParts = mapOf(BonusSource.Ability to 4, BonusSource.Proficiency to 3),
        damageParts = mapOf(BonusSource.Ability to 4),
    )
