package io.github.edocap2710.fiveeapp.core.ui.filter

import io.github.edocap2710.fiveeapp.core.model.Kind

/** How a facet is filtered and shown. */
enum class FacetType {
    /** Multi-select of the facet's values (strings or string arrays). */
    Values,

    /** A boolean facet: one chip that selects the entries where it is `true`. */
    Flag,

    /** A numeric facet filtered by an inclusive range over its distinct values. */
    Range,
}

/**
 * One filterable facet of a kind (contract §6.2).
 *
 * @param key the §6 facet key.
 * @param quick shown as a chip above the list, not only in the filter sheet.
 * @param order preferred order of values; values not listed follow, sorted by number then label.
 */
data class FacetSpec(
    val key: String,
    val type: FacetType,
    val quick: Boolean = false,
    val order: List<String> = emptyList(),
)

/**
 * The facets offered for each kind, quick ones first. Only contract §6.2 keys; duplicates of
 * another key (monster `cr` of `crValue`, item `rarityRank` of `rarity`) are left out.
 */
object FacetCatalog {
    private val sizes = listOf("tiny", "small", "medium", "large", "huge", "gargantuan", "varies")

    /** In the order of the `rarityRank` facet, then those without a rank. */
    internal val rarities =
        listOf(
            "none",
            "common",
            "uncommon",
            "rare",
            "very rare",
            "legendary",
            "artifact",
            "varies",
            "unknown",
            "unknown (magic)",
        )
    private val abilities = listOf("str", "dex", "con", "int", "wis", "cha")
    private val saves = listOf("strength", "dexterity", "constitution", "intelligence", "wisdom", "charisma")
    private val times = listOf("action", "bonus", "reaction", "minute", "hour", "round", "special")

    private fun values(
        key: String,
        quick: Boolean = false,
        order: List<String> = emptyList(),
    ) = FacetSpec(key, FacetType.Values, quick, order)

    private fun flag(
        key: String,
        quick: Boolean = false,
    ) = FacetSpec(key, FacetType.Flag, quick)

    private fun range(
        key: String,
        quick: Boolean = false,
    ) = FacetSpec(key, FacetType.Range, quick)

    private val specs: Map<Kind, List<FacetSpec>> =
        mapOf(
            Kind.Spell to
                listOf(
                    range("level", quick = true),
                    values("school", quick = true),
                    values("classes", quick = true),
                    flag("concentration", quick = true),
                    flag("ritual", quick = true),
                    values("castingTime", order = times),
                    values(
                        "rangeType",
                        order = listOf("self", "touch", "feet", "miles", "sight", "unlimited", "special"),
                    ),
                    range("rangeFeet"),
                    values("area"),
                    values("components", order = listOf("v", "s", "m", "r")),
                    flag("materialCost"),
                    flag("materialConsumed"),
                    values("duration", order = listOf("instant", "timed", "permanent", "special")),
                    values("classesOptional"),
                    values("subclasses"),
                    values("damage"),
                    values("saves", order = saves),
                    values("conditions"),
                    values("attack"),
                ),
            Kind.Monster to
                listOf(
                    range("crValue", quick = true),
                    values("type", quick = true),
                    values("size", quick = true, order = sizes),
                    values("typeTags"),
                    values(
                        "alignment",
                        order = listOf("lawful", "neutral", "chaotic", "good", "evil", "unaligned", "any"),
                    ),
                    values("environment"),
                    values("speeds", order = listOf("walk", "fly", "hover", "swim", "climb", "burrow")),
                    values("senses"),
                    values("resist"),
                    values("immune"),
                    values("vulnerable"),
                    values("conditionImmune"),
                    values("damage"),
                    values("conditions"),
                    flag("legendary"),
                    flag("mythic"),
                    flag("lair"),
                    flag("spellcaster"),
                    flag("npc"),
                    flag("named"),
                    values("languages"),
                ),
            Kind.Item to
                listOf(
                    values("rarity", quick = true, order = rarities),
                    values("type", quick = true),
                    flag("attunement", quick = true),
                    flag("magic", quick = true),
                    values("origin", order = listOf("base", "item", "group", "generic", "variant")),
                    flag("wondrous"),
                    flag("weapon"),
                    flag("armor"),
                    flag("shield"),
                    flag("tattoo"),
                    flag("sentient"),
                    flag("curse"),
                    flag("poison"),
                    flag("firearm"),
                    flag("charges"),
                    values("attunementBy"),
                    values("weaponCategory", order = listOf("simple", "martial")),
                    values("damage"),
                    values("properties"),
                    values("mastery"),
                    values("tier", order = listOf("minor", "major")),
                    range("valueCp"),
                    range("weightLb"),
                    values("focus"),
                ),
            Kind.Class to
                listOf(
                    values("casterProgression", quick = true),
                    values("hitDie", quick = true),
                    values("primaryAbility", order = abilities),
                    values("spellcastingAbility", order = abilities),
                ),
            Kind.Subclass to listOf(values("class", quick = true), values("casterProgression")),
            Kind.ClassFeature to listOf(values("class", quick = true), range("level", quick = true)),
            Kind.SubclassFeature to listOf(values("subclass", quick = true), range("level", quick = true)),
            Kind.Race to
                listOf(
                    values("size", quick = true, order = sizes),
                    values("creatureType", quick = true),
                    flag("lineage", quick = true),
                    values("speed"),
                    values("darkvision"),
                    values("abilityBonus", order = abilities),
                ),
            Kind.Background to
                listOf(
                    values("skills", quick = true),
                    values("abilities", quick = true, order = abilities),
                    values("feats"),
                ),
            Kind.Feat to
                listOf(
                    values("category", quick = true, order = listOf("O", "G", "FS", "FS:P", "FS:R", "EB", "D", "DG")),
                    values("abilityIncrease", quick = true, order = abilities),
                    flag("hasPrerequisite", quick = true),
                    values("prereqLevel"),
                    flag("repeatable"),
                ),
            Kind.OptFeature to listOf(values("featureType", quick = true), values("prereqLevel", quick = true)),
            Kind.VariantRule to listOf(values("ruleType", quick = true)),
            Kind.Action to listOf(values("time", quick = true, order = times)),
            Kind.Skill to listOf(values("ability", quick = true, order = abilities)),
            Kind.Trap to listOf(values("trapHazType", quick = true)),
            Kind.Hazard to listOf(values("trapHazType", quick = true)),
            Kind.Language to listOf(values("type", quick = true), values("script")),
            Kind.Deity to
                listOf(
                    values("pantheon", quick = true),
                    values("domains", quick = true),
                    values(
                        "alignment",
                        order = listOf("lawful", "neutral", "chaotic", "good", "evil", "unaligned", "any"),
                    ),
                    values("category"),
                ),
        )

    /** The facets of [kind]; empty for kinds without facets (conditions, tables, …). */
    fun forKind(kind: Kind): List<FacetSpec> = specs[kind].orEmpty()
}
