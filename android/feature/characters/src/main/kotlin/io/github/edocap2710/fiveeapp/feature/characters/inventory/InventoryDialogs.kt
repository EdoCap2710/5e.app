package io.github.edocap2710.fiveeapp.feature.characters.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.sheet.AttackKind
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.attack.AttackRollDialog
import io.github.edocap2710.fiveeapp.feature.characters.sheet.label

/** A dialog of the inventory or the attacks, kept across a rotation by its [id]. */
internal sealed interface InventoryDialog {
    val id: String

    /** Edits the inventory line [key]. */
    data class Item(
        val key: Int,
    ) : InventoryDialog {
        override val id get() = "$ITEM$key"
    }

    data object Money : InventoryDialog {
        override val id get() = "money"
    }

    /** Corrects the attack [key], or edits it if it was added by hand. */
    data class Attack(
        val key: String,
    ) : InventoryDialog {
        override val id get() = "$ATTACK$key"
    }

    /** Rolls the attack [key]. */
    data class Roll(
        val key: String,
    ) : InventoryDialog {
        override val id get() = "$ROLL$key"
    }

    data object NewAttack : InventoryDialog {
        override val id get() = "new attack"
    }

    companion object {
        private const val ITEM = "item:"
        private const val ATTACK = "attack:"
        private const val ROLL = "roll:"

        fun of(id: String): InventoryDialog? =
            when {
                id == Money.id -> Money
                id == NewAttack.id -> NewAttack
                id.startsWith(ITEM) -> id.removePrefix(ITEM).toIntOrNull()?.let(::Item)
                id.startsWith(ROLL) -> Roll(id.removePrefix(ROLL))
                id.startsWith(ATTACK) -> Attack(id.removePrefix(ATTACK))
                else -> null
            }
    }
}

/** The open [dialog] over the [sheet]; nothing if what it is about is gone. */
@Composable
internal fun InventoryDialogs(
    dialog: InventoryDialog?,
    sheet: CharacterSheetModel,
    spent: Map<String, Int>,
    actions: InventoryActions,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        null -> {}

        is InventoryDialog.Item -> {
            val item = sheet.equipment.items.firstOrNull { it.key == dialog.key } ?: return
            ItemDialog(
                title = item.name,
                initial = ItemText(item.name, item.quantity, item.notes, item.weight.orEmpty(), item.attuned),
                // What the compendium has says itself what it weighs and whether it needs attunement.
                byHand = item.entryId == null,
                onConfirm = {
                    actions.onEditItem(item, it)
                    onDismiss()
                },
                onDismiss = onDismiss,
                onRemove = {
                    actions.onRemoveItem(item)
                    onDismiss()
                },
            )
        }

        InventoryDialog.Money -> {
            CoinsDialog(
                sheet.equipment.coins,
                onConfirm = {
                    actions.onCoins(it)
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }

        is InventoryDialog.Attack -> {
            // Under the name the sheet shows: the app itself names an unarmed strike.
            val attack = sheet.attacks.firstOrNull { it.key == dialog.key }?.named() ?: return
            AttackDialog(attack, { actions.onWriteAttack(attack, it) }, onDismiss)
        }

        is InventoryDialog.Roll -> {
            val attack = sheet.attacks.firstOrNull { it.key == dialog.key } ?: return
            AttackRollDialog(attack, { actions.onOpen(InventoryDialog.Attack(attack.key)) }, onDismiss, spent = spent)
        }

        InventoryDialog.NewAttack -> {
            AttackDialog(null, { actions.onWriteAttack(null, it) }, onDismiss)
        }
    }
}

private val itemTextSaver =
    listSaver<ItemText, Any>(
        save = { listOf(it.name, it.quantity, it.notes, it.weight, it.attuned) },
        restore = { ItemText(it[0] as String, it[1] as Int, it[2] as String, it[3] as String, it[4] as Boolean) },
    )

/** Name, quantity and notes of an item; also weight and attunement of one written [byHand]. */
@Composable
internal fun ItemDialog(
    title: String,
    initial: ItemText,
    byHand: Boolean,
    onConfirm: (ItemText) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    var text by rememberSaveable(stateSaver = itemTextSaver) { mutableStateOf(initial) }
    var quantity by rememberSaveable { mutableStateOf(initial.quantity.toString()) }
    val typed = text.copy(quantity = quantity.trim().toIntOrNull() ?: 0)
    // The name can be cleared to go back to the compendium's.
    val valid = typed.isValid || (!byHand && typed.copy(name = title).isValid)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QuantityField(quantity, { quantity = it })
                TextField(R.string.inventory_name, text.name, { text = text.copy(name = it) })
                TextField(R.string.inventory_notes, text.notes, { text = text.copy(notes = it) }, singleLine = false)
                if (byHand) {
                    TextField(
                        R.string.inventory_item_weight,
                        text.weight,
                        { text = text.copy(weight = it) },
                        isError = text.weight.isNotBlank() && text.pounds == null,
                        keyboard = KeyboardType.Decimal,
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(text.attuned, role = Role.Checkbox) { text = text.copy(attuned = it) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(text.attuned, onCheckedChange = null, Modifier.padding(12.dp))
                        Text(stringResource(R.string.inventory_attuned), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                onRemove?.let {
                    TextButton(onClick = it) {
                        Text(stringResource(R.string.inventory_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(typed) }, enabled = valid) {
                Text(stringResource(R.string.characters_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.characters_cancel)) } },
    )
}

@Composable
private fun QuantityField(
    text: String,
    onChange: (String) -> Unit,
) {
    val label = stringResource(R.string.inventory_quantity)
    val value = text.trim().toIntOrNull()
    val step = { delta: Int -> onChange(((value ?: 0) + delta).coerceIn(ItemText.QUANTITIES).toString()) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val lower = stringResource(R.string.builder_decrease, label)
        FilledTonalIconButton(onClick = { step(-1) }, Modifier.semantics { contentDescription = lower }) {
            // The core icon set has no minus; the sign itself reads better than a drawn one.
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            label = { Text(label) },
            singleLine = true,
            isError = value == null || value !in ItemText.QUANTITIES,
            textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.width(120.dp),
        )
        FilledTonalIconButton(onClick = { step(1) }) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.builder_increase, label))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ItemPickerUiState.AMOUNTS.drop(1).forEach { amount ->
            AssistChip(onClick = { step(amount) }, label = { Text(stringResource(R.string.inventory_amount, amount)) })
        }
    }
}

private val coinLabels =
    listOf(
        R.string.inventory_platinum,
        R.string.inventory_gold,
        R.string.inventory_electrum,
        R.string.inventory_silver,
        R.string.inventory_copper,
    )

/** The amount typed for a coin: empty is none; null when it is no amount. */
internal fun parseCoins(text: String): Int? =
    if (text.isBlank()) 0 else text.trim().toIntOrNull()?.takeIf { it in 0..MAX_COINS }

private const val MAX_COINS = 99_999_999

@Composable
internal fun CoinsDialog(
    coins: Coins,
    onConfirm: (Coins) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var texts by rememberSaveable {
        mutableStateOf(
            coins.run { listOf(platinum, gold, electrum, silver, copper) }.map { if (it == 0) "" else it.toString() },
        )
    }
    val amounts = texts.map(::parseCoins)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.sheet_money)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                coinLabels.forEachIndexed { index, label ->
                    TextField(
                        label,
                        texts[index],
                        { text -> texts = texts.mapIndexed { i, old -> if (i == index) text else old } },
                        isError = amounts[index] == null,
                        keyboard = KeyboardType.Number,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val (platinum, gold, electrum, silver, copper) = amounts.map { it ?: 0 }
                    onConfirm(Coins(copper, silver, electrum, gold, platinum))
                },
                enabled = amounts.none { it == null },
            ) { Text(stringResource(R.string.characters_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.characters_cancel)) } },
    )
}

/**
 * Corrects a computed attack, edits one added by hand or, without [attack], adds one. [onWrite] gets null to
 * go back to the rules, or to remove an attack added by hand.
 */
@Composable
internal fun AttackDialog(
    attack: SheetAttack?,
    onWrite: (AttackText?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var texts by rememberSaveable { mutableStateOf(attack.texts()) }
    val written = { text: AttackText? ->
        onWrite(text)
        onDismiss()
    }
    val byHand = attack == null || attack.kind == AttackKind.ByHand
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = {
            Text(
                if (attack == null) {
                    stringResource(R.string.attack_add)
                } else {
                    stringResource(R.string.attack_correct, attack.name)
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                attackLabels.forEachIndexed { index, label ->
                    TextField(
                        label,
                        texts[index],
                        { text -> texts = texts.mapIndexed { i, old -> if (i == index) text else old } },
                    )
                }
                if (attack?.correction != null) {
                    TextButton(onClick = { written(null) }) {
                        if (byHand) {
                            Text(stringResource(R.string.inventory_remove), color = MaterialTheme.colorScheme.error)
                        } else {
                            Text(stringResource(R.string.attack_restore))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { written(attackText(texts, attack)) }, enabled = texts.first().isNotBlank()) {
                Text(stringResource(R.string.characters_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.characters_cancel)) } },
    )
}

private val attackLabels =
    listOf(
        R.string.inventory_name,
        R.string.attack_to_hit,
        R.string.attack_damage,
        R.string.attack_damage_type,
        R.string.inventory_notes,
    )

@Composable
private fun SheetAttack.named(): SheetAttack =
    copy(
        name = label(),
        computed =
            computed?.let {
                it.copy(name = it.label())
            },
    )

/** The texts of the dialog for an attack, in the order of its fields. */
internal fun SheetAttack?.texts(): List<String> =
    if (this == null) List(attackLabels.size) { "" } else fields().map { it.orEmpty() }

private fun SheetAttack.fields(): List<String?> = listOf(name, attackBonus, damage, damageType, properties)

/** What to save from the [texts] of the dialog: of a computed [attack] only what differs from the rules. */
internal fun attackText(
    texts: List<String>,
    attack: SheetAttack?,
): AttackText {
    val typed = texts.map { it.trim() }
    val given =
        if (attack == null || attack.kind == AttackKind.ByHand) {
            List(typed.size) { "" }
        } else {
            (attack.computed ?: attack).texts()
        }
    val (name, toHit, damage, type, notes) = typed.zip(given) { text, rules -> text.takeIf { it != rules } }
    return AttackText(name, toHit, damage, type, notes)
}

@Composable
private fun TextField(
    label: Int,
    value: String,
    onChange: (String) -> Unit,
    singleLine: Boolean = true,
    isError: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(stringResource(label)) },
        singleLine = singleLine,
        isError = isError,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}

@PreviewLightDark
@Composable
private fun ItemDialogPreview() {
    FiveeTheme(dynamicColor = false) {
        ItemDialog("Idol", ItemText("Idol", 2, "Hums at night", "2.5"), byHand = true, {}, {}, onRemove = {})
    }
}

@PreviewLightDark
@Composable
private fun CoinsDialogPreview() {
    FiveeTheme(dynamicColor = false) { CoinsDialog(Coins(gold = 13, silver = 4), {}, {}) }
}

@PreviewLightDark
@Composable
private fun AttackDialogPreview() {
    FiveeTheme(dynamicColor = false) { AttackDialog(null, {}, {}) }
}
