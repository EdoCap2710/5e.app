package io.github.edocap2710.fiveeapp.feature.characters.inventory

import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine

/** What the item dialog asks for, as typed. */
data class ItemText(
    val name: String = "",
    val quantity: Int = 1,
    val notes: String = "",
    /** Pounds of one piece, for something written by hand. */
    val weight: String = "",
    val attuned: Boolean = false,
) {
    /** The weight as a number, with a point or a comma; null when it is empty or no weight. */
    val pounds: Double?
        get() =
            weight
                .trim()
                .replace(',', '.')
                .toDoubleOrNull()
                ?.takeIf { it.isFinite() && it in 0.0..MAX_WEIGHT }

    val isValid: Boolean get() = name.isNotBlank() && quantity in QUANTITIES && (weight.isBlank() || pounds != null)

    companion object {
        val QUANTITIES = 1..99_999
        private const val MAX_WEIGHT = 1_000_000.0
    }
}

/** Uses the line [key] or puts it away; a weapon put away is in no hand. */
internal fun Inventory.toggleUse(key: Int): Inventory =
    edit(key) { if (it.inUse) it.copy(inUse = false, offHand = false) else it.copy(inUse = true) }

/** Attunes to the line [key], which means wearing or holding it, or ends the attunement. */
internal fun Inventory.toggleAttuned(key: Int): Inventory =
    edit(key) { if (it.attuned) it.copy(attuned = false) else it.copy(attuned = true, inUse = true) }

/** Takes the weapon [key] in the other hand or back in the main one. */
internal fun Inventory.toggleOffHand(key: Int): Inventory =
    edit(key) { if (it.offHand) it.copy(offHand = false) else it.copy(offHand = true, inUse = true) }

/**
 * Writes [text] over the line [key]. [entryName] is the name of its entry: keeping it, or clearing the name,
 * leaves the line without a name of its own.
 */
internal fun Inventory.rewrite(
    key: Int,
    text: ItemText,
    entryName: String?,
): Inventory =
    edit(key) { line ->
        line.copy(
            name = text.name.trim().takeUnless { it == entryName || (it.isEmpty() && line.itemId != null) },
            quantity = text.quantity,
            notes = text.notes.trim(),
            weight = if (line.itemId == null) text.pounds else line.weight,
            attuned = text.attuned,
        )
    }

/** Something the compendium does not have. */
internal fun ItemText.toLine(): InventoryLine =
    InventoryLine(
        key = 0,
        name = name.trim(),
        quantity = quantity,
        notes = notes.trim(),
        weight = pounds,
        attuned = attuned,
    )

// Attacks

private val CharacterLog.attacks: Decision.SetAttacks
    get() = decisions.filterIsInstance<Decision.SetAttacks>().lastOrNull() ?: Decision.SetAttacks()

private fun CharacterLog.withAttacks(attacks: Decision.SetAttacks): CharacterLog {
    val others = decisions.filterNot { it is Decision.SetAttacks }
    return copy(decisions = if (attacks == Decision.SetAttacks()) others else others + attacks)
}

/** The log with [text] over the computed attack [key]; null goes back to what the rules give. */
internal fun CharacterLog.withCorrectedAttack(
    key: String,
    text: AttackText?,
): CharacterLog {
    val others = attacks.corrections - key
    return withAttacks(
        attacks.copy(corrections = if (text == null || text.isEmpty) others else others + (key to text)),
    )
}

/** The log with one more attack, or with [text] in the place of the added attack [index]; null removes that. */
internal fun CharacterLog.withAddedAttack(
    text: AttackText?,
    index: Int? = null,
): CharacterLog {
    val added = attacks.added
    val next =
        when {
            index == null -> added + listOfNotNull(text)
            index !in added.indices -> return this
            else -> added.take(index) + listOfNotNull(text) + added.drop(index + 1)
        }
    return withAttacks(attacks.copy(added = next))
}
