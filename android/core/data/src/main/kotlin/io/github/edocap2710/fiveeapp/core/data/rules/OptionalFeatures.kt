package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.FeatureRef

/**
 * What the data says of optional class features (`optional` in contract §11.4, mostly Tasha's) only in prose,
 * checked against their text: which standard features each one replaces, which come along with another one, who can
 * take them, and which picks the "versatility" ones let the player change.
 */
internal object OptionalFeatures {
    private class Rule(
        val name: String,
        val className: String,
        /** Standard features the character then lacks, by name; the first one is the feature it stands for. */
        val replaces: List<String> = emptyList(),
        /** The optional feature that brings this one: it is not picked by itself. */
        val comesWith: String? = null,
        /** Only for these class ids and this subclass, when the text says so. */
        val onlyFor: String? = null,
        val subclassName: String? = null,
        /** Groups of picks of which an Ability Score Improvement level may change one. */
        val versatility: List<String> = emptyList(),
        /** Listed for reference only: its options are already among those of the standard feature. */
        val listOnly: Boolean = false,
        /** The class book, when versions of the class differ. */
        val classSource: String? = null,
    )

    const val CANTRIPS = "cantrips"
    const val ARCANUM = "arcanum"
    const val EXPERTISE = "expertise"
    const val MANEUVERS = "Maneuvers"
    const val PACT_BOON = "Pact Boon"

    private val rules =
        listOf(
            Rule("bardic versatility", "bard", versatility = listOf(EXPERTISE, CANTRIPS)),
            Rule("cantrip versatility", "cleric", versatility = listOf(CANTRIPS)),
            Rule("cantrip versatility", "druid", versatility = listOf(CANTRIPS)),
            Rule("blessed strikes", "cleric", replaces = listOf("divine strike", "potent spellcasting")),
            Rule("martial versatility", "fighter", versatility = listOf("Fighting Style", MANEUVERS)),
            Rule("martial versatility", "paladin", versatility = listOf("Fighting Style")),
            Rule("martial versatility", "ranger", versatility = listOf("Fighting Style")),
            Rule("favored foe", "ranger", replaces = listOf(FAVORED_ENEMY, "favored enemy improvement")),
            Rule(
                "deft explorer",
                "ranger",
                replaces = listOf(NATURAL_EXPLORER, "natural explorer improvement"),
                classSource = "phb",
            ),
            Rule("deft explorer improvement", "ranger", comesWith = "deft explorer"),
            Rule("primal awareness", "ranger", replaces = listOf("primeval awareness")),
            Rule("nature's veil", "ranger", replaces = listOf("hide in plain sight"), classSource = "phb"),
            Rule("primal companion", "ranger", replaces = listOf("ranger's companion")),
            // Hunters of the Warcraft book who are Beast Masters.
            Rule(
                "pet specialization",
                "ranger",
                replaces = listOf("roving"),
                onlyFor = "class:hunter|",
                subclassName = "beast master",
            ),
            Rule("totems", "barbarian", replaces = listOf("primal knowledge")),
            // Seeking Spell and Transmuted Spell are in the pool of Metamagic with the others.
            Rule("metamagic options", "sorcerer", listOnly = true),
            Rule("sorcerous versatility", "sorcerer", versatility = listOf("Metamagic", CANTRIPS)),
            Rule("eldritch versatility", "warlock", versatility = listOf(CANTRIPS, PACT_BOON, ARCANUM)),
        )

    private fun ruleOf(id: String): Rule? {
        val parts = id.substringAfter(':').split('|')
        return rules.firstOrNull {
            it.name == parts.first() &&
                it.className == parts.getOrNull(1) &&
                it.classSource in setOf(null, parts.getOrNull(2))
        }
    }

    /** True if the player of [ownerId], with the subclass [subclassId], can take the optional feature [id]. */
    fun isOffered(
        id: String,
        ownerId: EntryId,
        subclassId: String?,
    ): Boolean {
        val rule = ruleOf(id) ?: return true
        return !rule.listOnly &&
            rule.comesWith == null &&
            (rule.onlyFor == null || ownerId.value.startsWith(rule.onlyFor)) &&
            (rule.subclassName == null || subclassId?.startsWith("subclass:${rule.subclassName}|") == true)
    }

    /** True if [id] comes with one of the optional features [taken]. */
    fun comesWith(
        id: String,
        taken: Collection<String>,
    ): Boolean = ruleOf(id)?.comesWith?.let { needed -> taken.any { nameOf(it) == needed } } == true

    /** The names of the standard features that [id] replaces, the one it stands for first. */
    fun replacedBy(id: String): List<String> = ruleOf(id)?.replaces.orEmpty()

    /** The standard feature that [id] stands for: one of [standard], those of the same level, or one of its text. */
    fun standsFor(
        id: String,
        standard: List<String>,
    ): String? {
        val names = replacedBy(id)
        val name = names.firstOrNull() ?: return null
        // The subclass feature inside another one has an entry of its own.
        return standard.firstOrNull { nameOf(it) in names }
            ?: id.replaceFirst(nameOf(id), name).replaceAfterLast('|', "phb")
    }

    /** The groups of picks [id] lets an Ability Score Improvement level change, one of them each time. */
    fun versatilityOf(id: String): List<String> = ruleOf(id)?.versatility.orEmpty()

    /** Optional features the data has only inside the text of the subclass [subclassId]. */
    fun nestedIn(subclassId: String): List<FeatureRef> =
        when (subclassId) {
            "subclass:beast master|ranger|phb|phb" -> {
                listOf(FeatureRef(3, "subclassfeature:primal companion|ranger|phb|beast master|phb|3|tce", true))
            }

            else -> {
                emptyList()
            }
        }

    /** What is left of a standard feature that improves two others, of which [replaced] names some. */
    class Remainder(
        /** The entry that names and explains what is left. */
        val shownAs: EntryId,
        val grant: FeatureGrant,
    )

    /** What is left of the feature [id] without the features [replaced]; null when that changes nothing in it. */
    fun remainderOf(
        id: String,
        replaced: Set<String>,
    ): Remainder? {
        if (nameOf(id) != BOTH_IMPROVEMENTS) return null
        val grant = CuratedGrants.of(EntryId(id)) ?: return null
        val enemy = FAVORED_ENEMY !in replaced
        val terrain = NATURAL_EXPLORER !in replaced
        return when {
            enemy && terrain -> {
                null
            }

            enemy -> {
                Remainder(
                    EntryId("classfeature:favored enemy improvement|ranger|phb|14|phb"),
                    grant.copy(picks = grant.picks.filter { it.path == "enemy" }),
                )
            }

            else -> {
                Remainder(
                    EntryId("classfeature:natural explorer improvement|ranger|phb|10|phb"),
                    FeatureGrant(picks = grant.picks.filter { it.path == "terrain" }),
                )
            }
        }
    }

    /** True if the standard feature [id] is gone when [replaced] are. */
    fun isReplaced(
        id: String,
        replaced: Set<String>,
    ): Boolean =
        nameOf(id) in replaced ||
            (nameOf(id) == BOTH_IMPROVEMENTS && FAVORED_ENEMY in replaced && NATURAL_EXPLORER in replaced)

    private fun nameOf(id: String): String = id.substringAfter(':').substringBefore('|')

    private const val FAVORED_ENEMY = "favored enemy"
    private const val NATURAL_EXPLORER = "natural explorer"
    private const val BOTH_IMPROVEMENTS = "favored enemy and natural explorer improvements"
}
