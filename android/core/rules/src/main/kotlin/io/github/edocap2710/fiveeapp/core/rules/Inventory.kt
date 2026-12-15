package io.github.edocap2710.fiveeapp.core.rules

/** One line of the inventory: a compendium item ([itemId]) or something written by hand ([name] only). */
data class InventoryLine(
    /** Identifies the line in its inventory, whatever its position. */
    val key: Int,
    val itemId: String? = null,
    /** What the player calls it; null for the item's own name. */
    val name: String? = null,
    val quantity: Int = 1,
    /** Worn, wielded or otherwise in use: only then it changes numbers. */
    val inUse: Boolean = false,
    /** A weapon held in the other hand, for the extra attack of two-weapon fighting. */
    val offHand: Boolean = false,
    val attuned: Boolean = false,
    val notes: String = "",
    /** Weight in pounds of one piece, for what the catalog does not know. */
    val weight: Double? = null,
)

/** The five coins of both editions. */
data class Coins(
    val copper: Int = 0,
    val silver: Int = 0,
    val electrum: Int = 0,
    val gold: Int = 0,
    val platinum: Int = 0,
) {
    /** Fifty coins weigh a pound (both editions). */
    val weight: Double get() = (copper + silver + electrum + gold + platinum) / COINS_PER_POUND

    val isEmpty: Boolean get() = this == Coins()

    companion object {
        private const val COINS_PER_POUND = 50.0
        private const val CP_PER_GP = 100
        private const val CP_PER_SP = 10

        /** [copper] pieces as the fewest gold, silver and copper pieces. */
        fun ofCopper(copper: Int): Coins =
            Coins(
                gold = copper / CP_PER_GP,
                silver = copper % CP_PER_GP / CP_PER_SP,
                copper = copper % CP_PER_SP,
            )
    }
}

/** Everything a character carries. Immutable: every edit returns the changed inventory. */
data class Inventory(
    val lines: List<InventoryLine> = emptyList(),
    val coins: Coins = Coins(),
) {
    operator fun get(key: Int): InventoryLine? = lines.firstOrNull { it.key == key }

    /** The key [add] gives to the next line. */
    val nextKey: Int get() = (lines.maxOfOrNull { it.key } ?: 0) + 1

    /**
     * Adds [line] under a new key. One more of something that is already there unchanged (arrows, torches) adds
     * to its quantity instead; what is in use stays apart.
     */
    fun add(line: InventoryLine): Inventory {
        val same =
            lines.firstOrNull {
                !it.inUse && !it.attuned && it.copy(key = line.key, quantity = line.quantity) == line
            }
        return if (same == null) {
            copy(lines = lines + line.copy(key = nextKey))
        } else {
            edit(same.key) { it.copy(quantity = it.quantity + line.quantity) }
        }
    }

    fun edit(
        key: Int,
        change: (InventoryLine) -> InventoryLine,
    ): Inventory = copy(lines = lines.map { if (it.key == key) change(it).copy(key = key) else it })

    fun remove(key: Int): Inventory = copy(lines = lines.filterNot { it.key == key })

    /** Puts [line] back at [index], to undo [remove]; under a new key if another line has taken its own since. */
    fun restore(
        line: InventoryLine,
        index: Int,
    ): Inventory {
        val at = index.coerceIn(0, lines.size)
        val back = if (get(line.key) == null) line else line.copy(key = nextKey)
        return copy(lines = lines.take(at) + back + lines.drop(at))
    }
}

/** The inventory the player keeps by hand, or null while it still is the starting equipment. */
val CharacterLog.inventory: Inventory?
    get() = decisions.filterIsInstance<Decision.SetInventory>().lastOrNull()?.inventory

/** The log with [inventory] as what the character carries; it replaces what the starting equipment gave. */
fun CharacterLog.withInventory(inventory: Inventory): CharacterLog =
    copy(
        decisions =
            decisions.filterNot { it is Decision.SetInventory || it is Decision.Equip } +
                Decision.SetInventory(inventory),
    )

/** The log of the character without anything it carries: what prerequisites are checked against. */
fun CharacterLog.withoutEquipment(): CharacterLog =
    copy(decisions = decisions.filterNot { it is Decision.SetInventory || it is Decision.Equip })

/** An attack as written on a sheet. In a correction, null is what the rules give; in an added attack, unknown. */
data class AttackText(
    val name: String? = null,
    /** `+5`, or `DC 15 Dex` for an attack the target saves against. */
    val toHit: String? = null,
    /** `1d8+3`. */
    val damage: String? = null,
    val damageType: String? = null,
    val notes: String? = null,
) {
    val isEmpty: Boolean get() = this == AttackText()
}
