package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.FeatureIds

/**
 * Maps content entries onto the ids of the engine's curated effects
 * ([io.github.edocap2710.fiveeapp.core.rules.CuratedEffects]).
 * Class and subclass features, feats and optional features are recognised by their entry id (contract
 * §2.3: name, class and subclass are part of it, so any book's version maps); species traits have no
 * entries and are recognised by the species' section titles.
 */
object CuratedFeatures {
    /** The curated effect id of a class feature, subclass feature, feat or optional feature, if it has one. */
    fun effectIdOf(id: EntryId): FeatureId? {
        val (kind, rest) = id.value.split(':', limit = 2).takeIf { it.size == 2 } ?: return null
        val parts = rest.split('|')
        val name = parts.first()
        return when (kind) {
            "classfeature" -> parts.getOrNull(1)?.let { classFeatures[name to it] }
            "subclassfeature" -> subclassFeatureOf(name, parts)
            "feat" -> feats[name]
            "optfeature" -> optionalFeatures[name]
            else -> null
        }
    }

    /**
     * The curated effects of a species with the trait names they come from: its traits named by
     * [sectionTitles], plus the 2014 dwarf's speed in heavy armour, which the data gives only as prose
     * under "Speed".
     */
    fun speciesEffects(
        name: String,
        edition: Edition,
        sectionTitles: List<String>,
    ): Map<FeatureId, String> {
        val fromTraits =
            sectionTitles.mapNotNull { title -> speciesTraits[title.lowercase()]?.let { it to title } }.toMap()
        val dwarf = edition == Edition.Classic && name.substringBefore(" (").equals("dwarf", ignoreCase = true)
        return if (dwarf) fromTraits + (FeatureIds.SPECIES_DWARF_HEAVY_ARMOR_SPEED to SPEED_TRAIT) else fromTraits
    }

    private const val SPEED_TRAIT = "Speed"

    private val classFeatures: Map<Pair<String, String>, FeatureId> =
        mapOf(
            ("unarmored defense" to "barbarian") to FeatureIds.BARBARIAN_UNARMORED_DEFENSE,
            ("fast movement" to "barbarian") to FeatureIds.BARBARIAN_FAST_MOVEMENT,
            ("jack of all trades" to "bard") to FeatureIds.BARD_JACK_OF_ALL_TRADES,
            ("unarmored defense" to "monk") to FeatureIds.MONK_UNARMORED_DEFENSE,
            ("unarmored movement" to "monk") to FeatureIds.MONK_UNARMORED_MOVEMENT,
            ("martial arts" to "monk") to FeatureIds.MONK_MARTIAL_ARTS,
            ("magic item adept" to "artificer") to FeatureIds.ATTUNE_TO_FOUR,
            ("magic item savant" to "artificer") to FeatureIds.ATTUNE_TO_FIVE,
            // The 2024 artificer gets the fifth item with another feature.
            ("advanced artifice" to "artificer") to FeatureIds.ATTUNE_TO_FIVE,
            ("magic item master" to "artificer") to FeatureIds.ATTUNE_TO_SIX,
        )

    /** `subclassfeature:<name>|<class>|<class source>|<subclass>|…` */
    private fun subclassFeatureOf(
        name: String,
        parts: List<String>,
    ): FeatureId? {
        val className = parts.getOrNull(1) ?: return null
        val classSource = parts.getOrNull(2) ?: return null
        val subclass = parts.getOrNull(3) ?: return null
        return subclassFeatures
            .firstOrNull { rule ->
                rule.name == name &&
                    rule.className == className &&
                    rule.subclass == subclass &&
                    (rule.classSource == null || rule.classSource == classSource)
            }?.effect
    }

    private data class SubclassFeatureRule(
        val name: String,
        val className: String,
        val subclass: String,
        val effect: FeatureId,
        /** Only for this class source, when the same name means something else in the other edition. */
        val classSource: String? = null,
    )

    /*
     * Some effects are nested in the subclass's first feature (the "Draconic Bloodline" feature holds
     * Draconic Resilience), so the subclass features list names only that wrapper: both are mapped.
     */
    private val subclassFeatures: List<SubclassFeatureRule> =
        listOf(
            SubclassFeatureRule("remarkable athlete", "fighter", "champion", FeatureIds.FIGHTER_REMARKABLE_ATHLETE),
            // 2024: Remarkable Athlete is part of the level 3 "Champion" feature; the 2014 one has no such part.
            SubclassFeatureRule("champion", "fighter", "champion", FeatureIds.FIGHTER_REMARKABLE_ATHLETE, "xphb"),
            // 2024 only: the 2014 feature ignores requirements instead.
            SubclassFeatureRule("use magic device", "rogue", "thief", FeatureIds.ATTUNE_TO_FOUR, "xphb"),
            SubclassFeatureRule("draconic resilience", "sorcerer", "draconic", FeatureIds.SORCERER_DRACONIC_RESILIENCE),
            SubclassFeatureRule("draconic bloodline", "sorcerer", "draconic", FeatureIds.SORCERER_DRACONIC_RESILIENCE),
            SubclassFeatureRule("draconic sorcery", "sorcerer", "draconic", FeatureIds.SORCERER_DRACONIC_RESILIENCE),
        )

    /** 2024 fighting styles are feats; 2014 ones are optional features. */
    private val fightingStyles: Map<String, FeatureId> =
        mapOf(
            "archery" to FeatureIds.FIGHTING_STYLE_ARCHERY,
            "defense" to FeatureIds.FIGHTING_STYLE_DEFENSE,
            "dueling" to FeatureIds.FIGHTING_STYLE_DUELING,
            "thrown weapon fighting" to FeatureIds.FIGHTING_STYLE_THROWN_WEAPONS,
            "two-weapon fighting" to FeatureIds.FIGHTING_STYLE_TWO_WEAPONS,
            "unarmed fighting" to FeatureIds.FIGHTING_STYLE_UNARMED,
        )

    private val feats: Map<String, FeatureId> =
        mapOf(
            "alert" to FeatureIds.FEAT_ALERT,
            "dual wielder" to FeatureIds.FEAT_DUAL_WIELDER,
            "medium armor master" to FeatureIds.FEAT_MEDIUM_ARMOR_MASTER,
            "mobile" to FeatureIds.FEAT_MOBILE,
            "observant" to FeatureIds.FEAT_OBSERVANT,
            "speedy" to FeatureIds.FEAT_SPEEDY,
            "tavern brawler" to FeatureIds.FEAT_TAVERN_BRAWLER,
            "tough" to FeatureIds.FEAT_TOUGH,
        ) + fightingStyles

    private val optionalFeatures: Map<String, FeatureId> get() = fightingStyles

    private val speciesTraits: Map<String, FeatureId> =
        mapOf(
            "dwarven toughness" to FeatureIds.SPECIES_DWARVEN_TOUGHNESS,
            "powerful build" to FeatureIds.SPECIES_POWERFUL_BUILD,
        )
}
