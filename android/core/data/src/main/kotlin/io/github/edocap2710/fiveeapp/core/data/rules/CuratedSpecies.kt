package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.rules.RaceRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorCategory
import io.github.edocap2710.fiveeapp.core.rules.EffectContext
import io.github.edocap2710.fiveeapp.core.rules.FeatureEffect
import io.github.edocap2710.fiveeapp.core.rules.RuleModifier
import io.github.edocap2710.fiveeapp.core.rules.SpeedMode

/**
 * What the body of a species does to the numbers: its speeds besides walking, and its natural armour. The data gives
 * the speeds in feet (contract §11.5) but neither which of them are "equal to your walking speed" nor in what armour
 * they are lost, and natural armour only in prose; every species of v2.42.0 with either was checked against its text.
 * What a species only has for a while (Celestial Revelation, Shifting, Draconic Flight) or picks without the data
 * offering the choice (Simic hybrid) is left out.
 *
 * Species go by `<name>|<book>`, without what tells subraces, lineages and other versions apart.
 */
internal object CuratedSpecies {
    /** The effect of the species [entry], or null if it has none. */
    fun effectOf(
        entry: RulesEntry,
        rules: RaceRules,
    ): FeatureEffect? {
        val key = keyOf(entry)
        val speeds = speedsOf(key, rules)
        val armor = naturalArmor[key] ?: versionArmor[entry.id.value]
        if (speeds.isEmpty() && armor == null) return null
        return FeatureEffect { context ->
            speeds.filter { it.isPossibleIn(context) }.map { it.speed } + armor?.invoke(context).orEmpty()
        }
    }

    /**
     * The senses of the species [entry], in feet. The data gives the Abyssal tiefling a darkvision of 120 feet; its text,
     * like the table of the legacies, leaves it at the 60 of every tiefling.
     */
    fun sensesOf(
        entry: RulesEntry,
        rules: RaceRules,
    ): Map<String, Int> = if (entry.id.value == ABYSSAL) rules.senses + ("darkvision" to 60) else rules.senses

    private const val ABYSSAL = "race:tiefling; abyssal legacy|xphb"

    private fun keyOf(entry: RulesEntry): String {
        val (name, source) =
            entry.id.value.substringAfter(':').let {
                it.substringBefore('|') to
                    it.substringAfterLast('|')
            }
        return "${name.substringBefore(" (").substringBefore(';')}|$source"
    }

    private class Speed(
        val speed: RuleModifier.SpecialSpeed,
        /** The heaviest armour it can be used in; null for any. */
        private val heaviest: ArmorCategory?,
    ) {
        fun isPossibleIn(context: EffectContext): Boolean {
            val worn = context.armor?.category
            return worn == null || heaviest == null || worn <= heaviest
        }
    }

    private fun speedsOf(
        key: String,
        rules: RaceRules,
    ): List<Speed> {
        val feet = rules.speed + listOfNotNull(missingSpeeds[key])
        return feet.mapNotNull { (id, value) ->
            val mode = SpeedMode.fromId(id) ?: return@mapNotNull null
            Speed(RuleModifier.SpecialSpeed(mode, value.takeUnless { key in asWalking }), heaviestArmor[key])
        }
    }

    /** "You have a flying speed equal to your walking speed": it grows with that. */
    private val asWalking =
        setOf(
            "aarakocra|mpmm",
            "dhampir|rhw",
            "dhampir|vrgr",
            "faerie|lfl",
            "fairy|mpmm",
            "fairy|wbtw",
            "genasi|mpmm",
            "giff|aag",
            "hadozee|aag",
            "lizardfolk|mpmm",
            "owlin|scc",
            "sea elf|mpmm",
            "tabaxi|mpmm",
            "triton|mpmm",
        )

    /** "You can't use this flying speed if you're wearing medium or heavy armor", or only heavy armour. */
    private val heaviestArmor =
        mapOf(
            "aarakocra|eepc" to ArmorCategory.Light,
            "aarakocra|mpmm" to ArmorCategory.Light,
            "aven|psa" to ArmorCategory.Light,
            "aven|psd" to ArmorCategory.Light,
            "faerie|lfl" to ArmorCategory.Light,
            "fairy|mpmm" to ArmorCategory.Light,
            "fairy|wbtw" to ArmorCategory.Light,
            "goblin|psx" to ArmorCategory.Light,
            "kor|psz" to ArmorCategory.Medium,
            "owlin|scc" to ArmorCategory.Light,
            "siren|psx" to ArmorCategory.Light,
            "tiefling|scag" to ArmorCategory.Medium,
        )

    /** Speeds the data leaves out: Agile Climber of the goblins of Ixalan. */
    private val missingSpeeds = mapOf("goblin|psx" to ("climb" to 25))

    private fun formula(
        base: Int,
        vararg abilities: Ability,
    ) = RuleModifier.ArmorClassFormula(base, abilities.toList(), allowsShield = true)

    /** "You can use your natural armor to determine your AC if the armor you wear would leave you with a lower AC." */
    private fun always(vararg modifiers: RuleModifier): (EffectContext) -> List<RuleModifier> = { modifiers.toList() }

    /** Only "while you aren't wearing armor"; a shield is no suit of armour. */
    private fun unarmored(modifier: RuleModifier): (EffectContext) -> List<RuleModifier> =
        { context -> if (context.armor == null) listOf(modifier) else emptyList() }

    /** 17, whatever the Dexterity; armour is of no use, a shield is. */
    private val shell = always(formula(17), RuleModifier.NoArmorBenefit)
    private val integratedProtection = always(RuleModifier.ArmorClassBonus(1))

    private val naturalArmor: Map<String, (EffectContext) -> List<RuleModifier>> =
        mapOf(
            "autognome|aag" to unarmored(formula(13, Ability.Dexterity)),
            "goblin|psx" to unarmored(formula(11, Ability.Dexterity)),
            "goblin|psz" to unarmored(formula(11, Ability.Dexterity)),
            "lizardfolk|dmg" to always(RuleModifier.ArmorClassBonus(3)),
            "lizardfolk|mpmm" to always(formula(13, Ability.Dexterity)),
            "lizardfolk|vgm" to always(formula(13, Ability.Dexterity)),
            "locathah|lr" to always(formula(12, Ability.Dexterity)),
            "loxodon|ggr" to always(formula(12, Ability.Constitution)),
            "thri-kreen|aag" to unarmored(formula(13, Ability.Dexterity)),
            "tortle|mpmm" to shell,
            "tortle|ttp" to shell,
            "troglodyte|dmg" to always(RuleModifier.ArmorClassBonus(1)),
            "warforged|efa" to integratedProtection,
            "warforged|erlw" to integratedProtection,
        )

    /** Natural armour of one version only. */
    private val versionArmor: Map<String, (EffectContext) -> List<RuleModifier>> =
        mapOf("race:tauren; taunka lineage|wow" to always(RuleModifier.ArmorClassBonus(1)))
}
