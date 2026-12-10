package io.github.edocap2710.fiveeapp.core.model

/** Home-screen grouping of a [Kind] (contract §2.2). */
enum class HomeGroup { Character, GameMaster, Rules }

/**
 * The `entry.kind` enum (contract §2.2).
 *
 * [id] is the lowercase string stored in the database. A kind the app does not know (added by a
 * newer pipeline without a schema bump) maps to [Unknown]: hide it from browse lists and open it
 * with the generic renderer.
 */
enum class Kind(
    val id: String,
    val groups: Set<HomeGroup> = emptySet(),
) {
    Spell("spell", setOf(HomeGroup.Character)),
    Monster("monster", setOf(HomeGroup.GameMaster)),
    Item("item", setOf(HomeGroup.Character, HomeGroup.GameMaster)),
    ItemProperty("itemproperty", setOf(HomeGroup.Rules)),
    ItemMastery("itemmastery", setOf(HomeGroup.Rules)),
    Class("class", setOf(HomeGroup.Character)),
    Subclass("subclass"),
    ClassFeature("classfeature"),
    SubclassFeature("subclassfeature"),
    Race("race", setOf(HomeGroup.Character)),
    Background("background", setOf(HomeGroup.Character)),
    Feat("feat", setOf(HomeGroup.Character)),
    OptFeature("optfeature", setOf(HomeGroup.Character)),
    Condition("condition", setOf(HomeGroup.Rules)),
    Disease("disease", setOf(HomeGroup.Rules)),
    Status("status", setOf(HomeGroup.Rules)),
    VariantRule("variantrule", setOf(HomeGroup.Rules)),
    Action("action", setOf(HomeGroup.Rules)),
    Sense("sense", setOf(HomeGroup.Rules)),
    Skill("skill", setOf(HomeGroup.Rules)),
    Table("table", setOf(HomeGroup.GameMaster)),
    Trap("trap", setOf(HomeGroup.GameMaster)),
    Hazard("hazard", setOf(HomeGroup.GameMaster)),
    Language("language", setOf(HomeGroup.Rules)),
    Deity("deity", setOf(HomeGroup.GameMaster)),
    Unknown("unknown"),
    ;

    /** True when browse lists should offer this kind (it has a home group). */
    val isBrowsable: Boolean get() = groups.isNotEmpty()

    companion object {
        private val byId: Map<String, Kind> = entries.filter { it != Unknown }.associateBy { it.id }

        /** Maps a database `kind` string to a [Kind]; unrecognised strings map to [Unknown]. */
        fun fromId(id: String): Kind = byId[id] ?: Unknown
    }
}
