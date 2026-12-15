package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability

/** What the compendium says of a cantrip that deals damage. */
data class CantripFacts(
    /** The text of the entry: the dice are only there. */
    val text: String,
    /** Damage types; more than one is the caster's choice. */
    val damageTypes: List<String>,
    /** The caster makes a spell attack roll. */
    val spellAttack: Boolean,
    /** The saving throw of the target, if there is one. */
    val save: Ability? = null,
)

/** The attack with a damage cantrip at some character level. */
internal data class CantripAttack(
    /** `2d10`, for each beam. */
    val dice: String,
    /** Separate attack rolls (Eldritch Blast). */
    val beams: Int = 1,
    /** The spellcasting ability modifier adds to the damage. */
    val addsAbility: Boolean = false,
) {
    companion object {
        private val die = Regex("""\b(\d+)d(\d+)\b""")

        /** Their damage comes on top of a weapon's, which has its own row. */
        private val weaponCantrips = setOf("booming blade", "green-flame blade", "shillelagh", "true strike")

        /** "Equal to 1d6 + your spellcasting ability modifier." */
        private const val MAGIC_STONE = "magic stone"
        private const val ELDRITCH_BLAST = "eldritch blast"

        /** Cantrips grow at these character levels (both editions). */
        private val growth = listOf(5, 11, 17)

        /**
         * The attack of the cantrip [id] for a character of [level], or null when it is none. A text that does not
         * name the larger dice keeps the first ones.
         */
        fun of(
            id: EntryId,
            facts: CantripFacts,
            level: Int,
        ): CantripAttack? {
            val name = id.value.substringAfter(':').substringBefore('|')
            if (name in weaponCantrips || (!facts.spellAttack && facts.save == null)) return null
            val dice = die.findAll(facts.text).map { it.value }.toList()
            val first = dice.firstOrNull() ?: return null
            val tier = 1 + growth.count { level >= it }
            if (name == ELDRITCH_BLAST) return CantripAttack(first, beams = tier)
            val grown = "$tier${first.dropWhile(Char::isDigit)}"
            return CantripAttack(if (grown in dice) grown else first, addsAbility = name == MAGIC_STONE)
        }
    }
}
