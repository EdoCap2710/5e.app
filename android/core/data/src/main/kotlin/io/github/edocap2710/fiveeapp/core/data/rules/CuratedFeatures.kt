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

    private const val EXTRA_ATTACK = "extra attack"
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
            ("rage" to "barbarian") to FeatureIds.BARBARIAN_RAGE,
            ("brutal strike" to "barbarian") to FeatureIds.BARBARIAN_BRUTAL_STRIKE,
            ("blessed strikes" to "cleric") to FeatureIds.CLERIC_BLESSED_STRIKES,
            ("elemental fury" to "druid") to FeatureIds.DRUID_ELEMENTAL_FURY,
            // It counts the levels: the later features that add attacks need no effect of their own.
            (EXTRA_ATTACK to "fighter") to FeatureIds.FIGHTER_EXTRA_ATTACK,
            ("divine smite" to "paladin") to FeatureIds.PALADIN_DIVINE_SMITE,
            ("improved divine smite" to "paladin") to FeatureIds.PALADIN_RADIANT_STRIKES,
            ("radiant strikes" to "paladin") to FeatureIds.PALADIN_RADIANT_STRIKES,
            ("favored foe" to "ranger") to FeatureIds.RANGER_FAVORED_FOE,
            ("sneak attack" to "rogue") to FeatureIds.ROGUE_SNEAK_ATTACK,
        ) +
            listOf(
                "barbarian",
                "monk",
                "paladin",
                "ranger",
            ).associate { (EXTRA_ATTACK to it) to FeatureIds.EXTRA_ATTACK }

    /** `subclassfeature:<name>|<class>|<class source>|<subclass>|…` */
    private fun subclassFeatureOf(
        name: String,
        parts: List<String>,
    ): FeatureId? {
        val className = parts.getOrNull(1) ?: return null
        val classSource = parts.getOrNull(2) ?: return null
        val subclass = parts.getOrNull(3) ?: return null
        if (name == EXTRA_ATTACK) return FeatureIds.EXTRA_ATTACK
        if (className == "cleric" && name == "divine strike") return FeatureIds.divineStrike(divineStrikeOf(subclass))
        if (className == "cleric" && name == "blessed strikes") return FeatureIds.CLERIC_BLESSED_STRIKES
        return subclassFeatures
            .firstOrNull { rule ->
                rule.name == name &&
                    rule.className == className &&
                    rule.subclass == subclass &&
                    (rule.classSource == null || rule.classSource == classSource)
            }?.effect
    }

    /** The domains of Plane Shift: Amonkhet have the damage of the weapon, as War has. */
    private fun divineStrikeOf(domain: String): String = if (domain.endsWith("(psa)")) "war" else domain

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
        ) + initiativeFeatures() + damageFeatures()

    private fun initiativeFeatures(): List<SubclassFeatureRule> =
        listOf(
            SubclassFeatureRule("rakish audacity", "rogue", "swashbuckler", FeatureIds.INITIATIVE_CHARISMA),
            SubclassFeatureRule("swashbuckler", "rogue", "swashbuckler", FeatureIds.INITIATIVE_CHARISMA),
            SubclassFeatureRule("tactical wit", "wizard", "war", FeatureIds.INITIATIVE_INTELLIGENCE),
            SubclassFeatureRule("war magic", "wizard", "war", FeatureIds.INITIATIVE_INTELLIGENCE),
            SubclassFeatureRule("temporal awareness", "wizard", "chronurgy", FeatureIds.INITIATIVE_INTELLIGENCE),
            SubclassFeatureRule("chronurgy magic", "wizard", "chronurgy", FeatureIds.INITIATIVE_INTELLIGENCE),
            SubclassFeatureRule("aura of the sentinel", "paladin", "watchers", FeatureIds.INITIATIVE_PROFICIENCY),
        )

    /** Those that deal extra damage, by their own name and by that of the first feature, which holds them. */
    private fun damageFeatures(): List<SubclassFeatureRule> =
        listOf(
            SubclassFeatureRule("divine fury", "barbarian", "zealot", FeatureIds.BARBARIAN_DIVINE_FURY),
            SubclassFeatureRule("path of the zealot", "barbarian", "zealot", FeatureIds.BARBARIAN_DIVINE_FURY),
            // 2024 only: the 2014 frenzy is one more attack.
            SubclassFeatureRule("frenzy", "barbarian", "berserker", FeatureIds.BARBARIAN_FRENZY, "xphb"),
            SubclassFeatureRule("path of the berserker", "barbarian", "berserker", FeatureIds.BARBARIAN_FRENZY, "xphb"),
            SubclassFeatureRule("elemental cleaver", "barbarian", "giant", FeatureIds.BARBARIAN_ELEMENTAL_CLEAVER),
            SubclassFeatureRule("psychic blades", "bard", "whispers", FeatureIds.BARD_PSYCHIC_BLADES),
            SubclassFeatureRule("college of whispers", "bard", "whispers", FeatureIds.BARD_PSYCHIC_BLADES),
            SubclassFeatureRule("blade flourish", "bard", "swords", FeatureIds.BARD_BLADE_FLOURISH),
            SubclassFeatureRule("college of swords", "bard", "swords", FeatureIds.BARD_BLADE_FLOURISH),
            SubclassFeatureRule("symbiotic entity", "druid", "spores", FeatureIds.DRUID_SYMBIOTIC_ENTITY),
            SubclassFeatureRule("circle of spores", "druid", "spores", FeatureIds.DRUID_SYMBIOTIC_ENTITY),
            SubclassFeatureRule(
                "combat superiority",
                "fighter",
                "battle master",
                FeatureIds.FIGHTER_COMBAT_SUPERIORITY,
            ),
            SubclassFeatureRule("battle master", "fighter", "battle master", FeatureIds.FIGHTER_COMBAT_SUPERIORITY),
            SubclassFeatureRule("psionic strike", "fighter", "psi warrior", FeatureIds.FIGHTER_PSIONIC_STRIKE),
            SubclassFeatureRule("psi warrior", "fighter", "psi warrior", FeatureIds.FIGHTER_PSIONIC_STRIKE),
            SubclassFeatureRule("giant's might", "fighter", "rune knight", FeatureIds.FIGHTER_GIANTS_MIGHT),
            SubclassFeatureRule("rune knight", "fighter", "rune knight", FeatureIds.FIGHTER_GIANTS_MIGHT),
            SubclassFeatureRule("hunter's prey", "ranger", "hunter", FeatureIds.RANGER_COLOSSUS_SLAYER),
            SubclassFeatureRule("hunter", "ranger", "hunter", FeatureIds.RANGER_COLOSSUS_SLAYER),
            SubclassFeatureRule("dread ambusher", "ranger", "gloom stalker", FeatureIds.RANGER_DREAD_AMBUSHER, "phb"),
            SubclassFeatureRule("gloom stalker", "ranger", "gloom stalker", FeatureIds.RANGER_DREAD_AMBUSHER, "phb"),
            SubclassFeatureRule("dread ambusher", "ranger", "gloom stalker", FeatureIds.RANGER_DREADFUL_STRIKE, "xphb"),
            SubclassFeatureRule("gloom stalker", "ranger", "gloom stalker", FeatureIds.RANGER_DREADFUL_STRIKE, "xphb"),
            SubclassFeatureRule("dreadful strikes", "ranger", "fey wanderer", FeatureIds.RANGER_DREADFUL_STRIKES),
            SubclassFeatureRule("fey wanderer", "ranger", "fey wanderer", FeatureIds.RANGER_DREADFUL_STRIKES),
            SubclassFeatureRule("winter walker", "ranger", "winter walker", FeatureIds.RANGER_POLAR_STRIKES),
            SubclassFeatureRule("gathered swarm", "ranger", "swarmkeeper", FeatureIds.RANGER_GATHERED_SWARM),
            SubclassFeatureRule("swarmkeeper", "ranger", "swarmkeeper", FeatureIds.RANGER_GATHERED_SWARM),
            SubclassFeatureRule("planar warrior", "ranger", "horizon walker", FeatureIds.RANGER_PLANAR_WARRIOR),
            SubclassFeatureRule("horizon walker", "ranger", "horizon walker", FeatureIds.RANGER_PLANAR_WARRIOR),
            SubclassFeatureRule("slayer's prey", "ranger", "monster slayer", FeatureIds.RANGER_SLAYERS_PREY),
            SubclassFeatureRule("monster slayer", "ranger", "monster slayer", FeatureIds.RANGER_SLAYERS_PREY),
            // 2024 only: the 2014 feature makes hits critical instead.
            SubclassFeatureRule("assassinate", "rogue", "assassin", FeatureIds.ROGUE_ASSASSINATE, "xphb"),
            SubclassFeatureRule("assassin", "rogue", "assassin", FeatureIds.ROGUE_ASSASSINATE, "xphb"),
            SubclassFeatureRule("genie's wrath", "warlock", "genie", FeatureIds.WARLOCK_GENIES_WRATH),
            SubclassFeatureRule("the genie", "warlock", "genie", FeatureIds.WARLOCK_GENIES_WRATH),
            SubclassFeatureRule("arcane jolt", "artificer", "battle smith", FeatureIds.ARTIFICER_ARCANE_JOLT),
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
            "charger" to FeatureIds.FEAT_CHARGER,
            "child of the sea" to FeatureIds.FEAT_CHILD_OF_THE_SEA,
            "crossbow expert" to FeatureIds.FEAT_CROSSBOW_EXPERT,
            "dual wielder" to FeatureIds.FEAT_DUAL_WIELDER,
            "great weapon master" to FeatureIds.FEAT_GREAT_WEAPON_MASTER,
            "gunner" to FeatureIds.FEAT_GUNNER,
            "mark of passage" to FeatureIds.FEAT_MARK_OF_PASSAGE,
            "medium armor master" to FeatureIds.FEAT_MEDIUM_ARMOR_MASTER,
            "mobile" to FeatureIds.FEAT_MOBILE,
            "observant" to FeatureIds.FEAT_OBSERVANT,
            "polearm master" to FeatureIds.FEAT_POLEARM_MASTER,
            "sharpshooter" to FeatureIds.FEAT_SHARPSHOOTER,
            "speedy" to FeatureIds.FEAT_SPEEDY,
            "squat nimbleness" to FeatureIds.FEAT_SQUAT_NIMBLENESS,
            "tavern brawler" to FeatureIds.FEAT_TAVERN_BRAWLER,
            "tough" to FeatureIds.FEAT_TOUGH,
            "transmuted anatomy" to FeatureIds.FEAT_TRANSMUTED_ANATOMY,
        ) + fightingStyles +
            listOf("cloud", "fire", "frost", "hill", "stone", "storm").associate {
                "strike of the giants; $it" to FeatureIds.strikeOfTheGiants(it)
            }

    private val optionalFeatures: Map<String, FeatureId> =
        mapOf(
            "devouring blade" to FeatureIds.WARLOCK_DEVOURING_BLADE,
            "eldritch smite" to FeatureIds.WARLOCK_ELDRITCH_SMITE,
            "gift of the depths" to FeatureIds.WARLOCK_GIFT_OF_THE_DEPTHS,
            "improved pact weapon" to FeatureIds.WARLOCK_IMPROVED_PACT_WEAPON,
            "lifedrinker" to FeatureIds.WARLOCK_LIFEDRINKER,
            "thirsting blade" to FeatureIds.WARLOCK_THIRSTING_BLADE,
            "pact of the blade" to FeatureIds.WARLOCK_PACT_OF_THE_BLADE,
        ) + fightingStyles

    private val speciesTraits: Map<String, FeatureId> =
        mapOf(
            "dwarven toughness" to FeatureIds.SPECIES_DWARVEN_TOUGHNESS,
            "hare-trigger" to FeatureIds.SPECIES_HARE_TRIGGER,
            "powerful build" to FeatureIds.SPECIES_POWERFUL_BUILD,
        )
}
