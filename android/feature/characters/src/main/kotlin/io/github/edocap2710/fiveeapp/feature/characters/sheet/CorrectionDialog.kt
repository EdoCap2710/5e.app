package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.character.StoredDecision
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R

/** What the player may enter for a number: wide enough for any house rule, narrow enough to catch slips. */
internal val StatKey.allowed: IntRange
    get() =
        when (this) {
            is StatKey.AbilityScore -> {
                1..30
            }

            is StatKey.SavingThrow, is StatKey.SkillBonus, StatKey.Initiative, is StatKey.SpellAttackBonus -> {
                -20..50
            }

            StatKey.ProficiencyBonus -> {
                0..20
            }

            is StatKey.SpellSlots, StatKey.PactSlots, is StatKey.HitDice -> {
                0..40
            }

            StatKey.CarryingCapacity, StatKey.DragLiftPush -> {
                0..99_999
            }

            is StatKey.Passive, StatKey.MaxHitPoints, StatKey.ArmorClass, StatKey.Speed, is StatKey.SpecialSpeed,
            is StatKey.SpellSaveDc,
            -> {
                0..999
            }
        }

/** The number typed for [key] (a plain or a typographic minus sign), or null when it is no allowed number. */
internal fun parseCorrection(
    text: String,
    key: StatKey,
): Int? =
    text
        .trim()
        .replace('−', '-')
        .removePrefix("+")
        .toIntOrNull()
        ?.takeIf { it in key.allowed }

/**
 * What to save from the texts of the dialog: only the numbers that change, null for those back at what the
 * rules give. Null when some text is no allowed number.
 */
internal fun corrections(
    numbers: List<SheetNumber>,
    texts: Map<StatKey, String>,
): Map<StatKey, Int?>? {
    val values =
        numbers.associateWith { number ->
            parseCorrection(texts[number.key] ?: number.value.toString(), number.key) ?: return null
        }
    return values
        .filter { (number, value) -> value != number.value || (number.isOverridden && value == number.computed) }
        .map { (number, value) -> number.key to value.takeIf { it != number.computed } }
        .toMap()
}

private val textsSaver =
    mapSaver<SnapshotStateMap<StatKey, String>>(
        save = { texts -> texts.mapKeys { StoredDecision.statKeyId(it.key) } },
        restore = { saved ->
            val texts = mutableStateMapOf<StatKey, String>()
            saved.forEach { (id, text) -> StoredDecision.statKeyOf(id)?.let { texts[it] = text as String } }
            texts
        },
    )

/**
 * Corrects one or more computed numbers by hand: a field with − and + for each, what the rules give, and a
 * button that goes back to it.
 */
@Composable
internal fun CorrectionDialog(
    numbers: List<SheetNumber>,
    sheet: CharacterSheetModel,
    onConfirm: (Map<StatKey, Int?>) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val texts = rememberSaveable(saver = textsSaver) { mutableStateMapOf<StatKey, String>() }
    val result = corrections(numbers, texts)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = {
            // The name of a single number is title enough.
            Text(numbers.singleOrNull()?.key?.label(sheet) ?: stringResource(R.string.sheet_correct))
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                numbers.forEach { number ->
                    NumberField(
                        label = number.key.label(sheet),
                        showLabel = numbers.size > 1,
                        number = number,
                        text = texts[number.key] ?: number.value.toString(),
                        onChange = { texts[number.key] = it },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { result?.let(onConfirm) }, enabled = result != null) {
                Text(stringResource(R.string.characters_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.characters_cancel)) } },
    )
}

@Composable
private fun NumberField(
    label: String,
    showLabel: Boolean,
    number: SheetNumber,
    text: String,
    onChange: (String) -> Unit,
) {
    val value = parseCorrection(text, number.key)
    val step = { delta: Int ->
        val next = (value ?: number.value) + delta
        onChange(next.coerceIn(number.key.allowed).toString())
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showLabel) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val lower = stringResource(R.string.builder_decrease, label)
            FilledTonalIconButton(
                onClick = { step(-1) },
                modifier = Modifier.semantics { contentDescription = lower },
            ) {
                // The core icon set has no minus; the sign itself reads better than a drawn one.
                Text("−", style = MaterialTheme.typography.titleLarge)
            }
            OutlinedTextField(
                value = text,
                onValueChange = onChange,
                singleLine = true,
                isError = value == null,
                textStyle =
                    MaterialTheme.typography.titleLarge
                        .asNumber()
                        .copy(textAlign = TextAlign.Center),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier.width(FieldWidth).semantics { contentDescription = label },
            )
            FilledTonalIconButton(onClick = { step(1) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.builder_increase, label))
            }
        }
        Note(stringResource(R.string.sheet_computed, number.computedText))
        if (number.key is StatKey.AbilityScore || number.key == StatKey.ProficiencyBonus) {
            Note(stringResource(R.string.sheet_correct_dependents))
        }
        if (value != number.computed) {
            TextButton(onClick = { onChange(number.computed.toString()) }) {
                Text(stringResource(R.string.sheet_restore, number.computedText))
            }
        }
    }
}

private val FieldWidth = 120.dp

@PreviewLightDark
@Composable
private fun CorrectionDialogPreview() {
    FiveeTheme(dynamicColor = false) {
        val sheet = SheetSamples.wizardCleric
        val ability = sheet.abilities.single { it.ability == Ability.Intelligence }
        CorrectionDialog(listOf(ability.score, ability.save.bonus), sheet, onConfirm = {}, onDismiss = {})
    }
}
