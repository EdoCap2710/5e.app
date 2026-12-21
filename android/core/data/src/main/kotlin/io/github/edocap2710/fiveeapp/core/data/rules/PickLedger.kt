package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.rules.ChoiceId

/**
 * The options a character holds in each group of picks that levels add to and replace ("the sorcerer's
 * spells", "the warlock's invocations"), as the levels are read in order.
 */
internal class PickLedger {
    /** [option] picked in the choice [choiceId]. */
    data class Pick(
        val choiceId: ChoiceId,
        val option: String,
        /** For a subclass limited to some schools: picked free of that limit, and so is what replaces it. */
        val anySchool: Boolean = true,
        /** For a Mystic Arcanum: the spell level, which what replaces it must have. */
        val spellLevel: Int? = null,
        /** An artificer's plan that must be an armour, and so must what replaces it. */
        val armorOnly: Boolean = false,
    )

    private val groups = mutableMapOf<String, MutableList<Pick>>()

    /** Picks given up at a later level, by the choice they were made in. */
    val replaced = mutableMapOf<ChoiceId, Set<String>>()

    fun held(group: String): List<Pick> = groups[group].orEmpty().toList()

    fun add(
        group: String,
        picks: List<Pick>,
    ) {
        groups.getOrPut(group) { mutableListOf() } += picks
    }

    /** Gives up [pick]. */
    fun replace(
        group: String,
        pick: Pick,
    ) {
        groups[group]?.remove(pick)
        replaced[pick.choiceId] = replaced[pick.choiceId].orEmpty() + pick.option
    }

    /** How many times [option] is held, for the options that may be taken more than once. */
    fun count(option: String): Int = groups.values.sumOf { picks -> picks.count { it.option == option } }

    /** The options held in every group whose name starts with [prefix] and ends with [suffix]. */
    fun heldIn(
        prefix: String,
        suffix: String,
    ): Set<String> =
        groups
            .filterKeys { it.startsWith(prefix) && it.endsWith(suffix) }
            .values
            .flatten()
            .map { it.option }
            .toSet()
}
