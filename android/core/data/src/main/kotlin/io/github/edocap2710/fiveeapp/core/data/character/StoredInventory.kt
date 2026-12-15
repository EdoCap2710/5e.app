package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import kotlinx.serialization.Serializable

/** One line of a stored inventory: a compendium entry ([item]) or something written by hand ([name]). */
@Serializable
data class StoredItem(
    val key: Int,
    /** Entry id. */
    val item: String? = null,
    val name: String? = null,
    val quantity: Int = 1,
    /** Worn, wielded or otherwise in use. */
    val inUse: Boolean = false,
    val offHand: Boolean = false,
    val attuned: Boolean = false,
    val notes: String = "",
    /** Pounds of one piece, when the entry does not say. */
    val weight: Double? = null,
)

@Serializable
data class StoredCoins(
    val cp: Int = 0,
    val sp: Int = 0,
    val ep: Int = 0,
    val gp: Int = 0,
    val pp: Int = 0,
)

/** An attack as the player wrote it; in a correction an absent text is the computed one. */
@Serializable
data class StoredAttack(
    val name: String? = null,
    val toHit: String? = null,
    val damage: String? = null,
    val damageType: String? = null,
    val notes: String? = null,
) {
    fun toText(): AttackText = AttackText(name, toHit, damage, damageType, notes)

    companion object {
        fun of(text: AttackText): StoredAttack =
            StoredAttack(text.name, text.toHit, text.damage, text.damageType, text.notes)
    }
}

internal fun toInventory(stored: StoredDecision.Inventory): Inventory =
    Inventory(
        lines =
            stored.items.map {
                InventoryLine(
                    key = it.key,
                    itemId = it.item,
                    name = it.name,
                    quantity = it.quantity,
                    inUse = it.inUse,
                    offHand = it.offHand,
                    attuned = it.attuned,
                    notes = it.notes,
                    weight = it.weight,
                )
            },
        coins = stored.coins.run { Coins(cp, sp, ep, gp, pp) },
    )

internal fun stored(inventory: Inventory): StoredDecision.Inventory =
    StoredDecision.Inventory(
        items =
            inventory.lines.map {
                StoredItem(
                    key = it.key,
                    item = it.itemId,
                    name = it.name,
                    quantity = it.quantity,
                    inUse = it.inUse,
                    offHand = it.offHand,
                    attuned = it.attuned,
                    notes = it.notes,
                    weight = it.weight,
                )
            },
        coins = inventory.coins.run { StoredCoins(copper, silver, electrum, gold, platinum) },
    )
