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
            "classfeature" -> classFeatureOf(name, parts)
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

    /** `classfeature:<name>|<class>|<class source>|<level>|<source>` */
    private fun classFeatureOf(
        name: String,
        parts: List<String>,
    ): FeatureId? {
        // Two improvements of Deft Explorer have the same name: Roving is the one of level 6.
        if (name == DEFT_EXPLORER_IMPROVEMENT && parts.getOrNull(3) != "6") return null
        return parts.getOrNull(1)?.let { classFeatures[name to it] }
    }

    private const val DEFT_EXPLORER_IMPROVEMENT = "deft explorer improvement"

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
            ("primal champion" to "barbarian") to FeatureIds.BARBARIAN_PRIMAL_CHAMPION,
            ("body and mind" to "monk") to FeatureIds.MONK_BODY_AND_MIND,
            ("divine order" to "cleric") to FeatureIds.CLERIC_DIVINE_ORDER,
            ("primal order" to "druid") to FeatureIds.DRUID_PRIMAL_ORDER,
            ("roving" to "ranger") to FeatureIds.RANGER_ROVING,
            (DEFT_EXPLORER_IMPROVEMENT to "ranger") to FeatureIds.RANGER_DEFT_EXPLORER_ROVING,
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
            SubclassFeatureRule("college of dance", "bard", "dance", FeatureIds.BARD_DANCE_UNARMORED_DEFENSE),
            SubclassFeatureRule("unarmored defense", "bard", "dance", FeatureIds.BARD_DANCE_UNARMORED_DEFENSE),
            SubclassFeatureRule("aura of alacrity", "paladin", "glory", FeatureIds.PALADIN_AURA_OF_ALACRITY),
            SubclassFeatureRule("hex warrior", "warlock", "hexblade", FeatureIds.WARLOCK_HEX_WARRIOR),
            SubclassFeatureRule("the hexblade", "warlock", "hexblade", FeatureIds.WARLOCK_HEX_WARRIOR),
            SubclassFeatureRule("battle ready", "artificer", "battle smith", FeatureIds.ARTIFICER_BATTLE_READY),
            SubclassFeatureRule("battle smith", "artificer", "battle smith", FeatureIds.ARTIFICER_BATTLE_READY),
            SubclassFeatureRule(
                "aspect of the wilds",
                "barbarian",
                "wild heart",
                FeatureIds.BARBARIAN_ASPECT_OF_THE_WILDS,
            ),
            // The feature with the choice of the environment, which Storm Soul goes by.
            SubclassFeatureRule(
                "path of the storm herald",
                "barbarian",
                "storm herald",
                FeatureIds.BARBARIAN_STORM_HERALD,
            ),
            SubclassFeatureRule("aquatic affinity", "druid", "sea", FeatureIds.DRUID_AQUATIC_AFFINITY),
            // 2024 only: the 2014 thief climbs at no extra cost instead.
            SubclassFeatureRule("second-story work", "rogue", "thief", FeatureIds.ROGUE_SECOND_STORY_WORK, "xphb"),
            SubclassFeatureRule("thief", "rogue", "thief", FeatureIds.ROGUE_SECOND_STORY_WORK, "xphb"),
            SubclassFeatureRule("superior mobility", "rogue", "scout", FeatureIds.ROGUE_SUPERIOR_MOBILITY),
            SubclassFeatureRule("wind soul", "sorcerer", "storm", FeatureIds.SORCERER_WIND_SOUL),
            SubclassFeatureRule("gift of the sea", "warlock", "fathomless", FeatureIds.WARLOCK_GIFT_OF_THE_SEA),
            SubclassFeatureRule("the fathomless", "warlock", "fathomless", FeatureIds.WARLOCK_GIFT_OF_THE_SEA),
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
            "athlete" to FeatureIds.FEAT_ATHLETE,
            "boon of speed" to FeatureIds.FEAT_BOON_OF_SPEED,
            "child of the sea" to FeatureIds.FEAT_CHILD_OF_THE_SEA,
            "dual wielder" to FeatureIds.FEAT_DUAL_WIELDER,
            "mark of passage" to FeatureIds.FEAT_MARK_OF_PASSAGE,
            "medium armor master" to FeatureIds.FEAT_MEDIUM_ARMOR_MASTER,
            "mobile" to FeatureIds.FEAT_MOBILE,
            "observant" to FeatureIds.FEAT_OBSERVANT,
            "speedy" to FeatureIds.FEAT_SPEEDY,
            "squat nimbleness" to FeatureIds.FEAT_SQUAT_NIMBLENESS,
            "tavern brawler" to FeatureIds.FEAT_TAVERN_BRAWLER,
            "tough" to FeatureIds.FEAT_TOUGH,
            "transmuted anatomy" to FeatureIds.FEAT_TRANSMUTED_ANATOMY,
        ) + fightingStyles

    private val optionalFeatures: Map<String, FeatureId> =
        mapOf(
            "gift of the depths" to FeatureIds.WARLOCK_GIFT_OF_THE_DEPTHS,
            "improved pact weapon" to FeatureIds.WARLOCK_IMPROVED_PACT_WEAPON,
            "pact of the blade" to FeatureIds.WARLOCK_PACT_OF_THE_BLADE,
        ) + fightingStyles

    private val speciesTraits: Map<String, FeatureId> =
        mapOf(
            "dwarven toughness" to FeatureIds.SPECIES_DWARVEN_TOUGHNESS,
            "powerful build" to FeatureIds.SPECIES_POWERFUL_BUILD,
        )
}
