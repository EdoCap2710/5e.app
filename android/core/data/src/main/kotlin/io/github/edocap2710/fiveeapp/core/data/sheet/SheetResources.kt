package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition

enum class ResourceKind { Feature, SpellSlots, PactSlots, HitDice }

/** Something the character spends and gets back by resting. */
data class SheetResource(
    /** What the uses spent are stored under: it stays the same at every level. */
    val key: String,
    val kind: ResourceKind,
    /** `Second Wind`, or the die of hit dice; empty for spell slots, which [slotLevel] tells. */
    val name: String,
    val max: Int,
    /** How many a short rest gives back; a long rest gives them all, unless [halfOnLongRest]. */
    val shortRest: Int = 0,
    /** The die each use rolls, `d8`. */
    val die: String? = null,
    val slotLevel: Int? = null,
    /** The hit dice of 2014: a long rest gives back half of them all. */
    val halfOnLongRest: Boolean = false,
    /** The feature it is a part of, when it is not one itself. */
    val origin: String? = null,
    /** What describes it. */
    val entryId: EntryId? = null,
) {
    fun left(spent: Map<String, Int>): Int = (max - (spent[key] ?: 0)).coerceIn(0, max)

    /** [spent] with [left] uses left of this. */
    fun withLeft(
        spent: Map<String, Int>,
        left: Int,
    ): Map<String, Int> {
        val used = max - left.coerceIn(0, max)
        return if (used == 0) spent - key else spent + (key to used)
    }
}

/** What is still spent after a short rest; hit dice are spent during it, by hand. */
fun List<SheetResource>.afterShortRest(spent: Map<String, Int>): Map<String, Int> =
    fold(spent) { left, resource ->
        if (resource.shortRest == 0) return@fold left
        val now = resource.left(left)
        resource.withLeft(left, now + resource.shortRest.coerceAtMost(resource.max - now))
    }

/** What is still spent after a long rest: nothing but half of the hit dice of 2014, of which the large ones come first. */
fun List<SheetResource>.afterLongRest(spent: Map<String, Int>): Map<String, Int> {
    val hitDice = filter { it.halfOnLongRest }.sortedByDescending { it.die?.drop(1)?.toIntOrNull() ?: 0 }
    var regained = maxOf(1, hitDice.sumOf { it.max } / 2)
    return hitDice.fold(emptyMap()) { still, die ->
        val now = die.left(spent)
        val back = minOf(regained, die.max - now)
        regained -= back
        die.withLeft(still, now + back)
    }
}

/** Finds the resources of a sheet: its hit dice, its slots, and what the texts and tables of its features limit. */
internal class ResourceRows(
    private val sheet: CharacterSheetModel,
    /** The bodies of the entries of the features. */
    private val bodies: Map<EntryId, List<Block>>,
) {
    private val numbers =
        UsesNumbers(
            proficiencyBonus = sheet.proficiencyBonus.value,
            modifiers = sheet.abilities.associate { it.ability to Math.floorDiv(it.score.value - BASE_SCORE, 2) },
        )

    private val classic = sheet.edition == RulesEdition.Edition2014

    /** The [sheet] with its resources, also beside the features that give them and the damage that spends them. */
    fun addTo(): CharacterSheetModel {
        val known = mutableSetOf<String>()
        val groups =
            sheet.features.map { group ->
                val owner = ownerOf(group)
                group.copy(
                    features =
                        group.features.map { feature ->
                            feature.copy(resources = ofFeature(feature, group, owner).filter { known.add(it.key) })
                        },
                )
            }
        val ofFeatures = groups.flatMap { group -> group.features.flatMap { it.resources } }
        return sheet.copy(
            features = groups,
            attacks =
                sheet.attacks.map { attack ->
                    attack.copy(extras = attack.extras.map { it.spending(ofFeatures) })
                },
            resources = ofFeatures + slots() + hitDice(),
        )
    }

    private fun SheetExtra.spending(resources: List<SheetResource>): SheetExtra {
        if (fromSpell || name == null) return this
        val spent = spentBy[name] ?: name
        // Those of Superior Technique alone, `Superiority Dice (Superior Technique)`, only without dice of that name.
        val own = resources.firstOrNull { it.name == spent } ?: resources.firstOrNull { it.name.startsWith("$spent (") }
        return copy(resource = own)
    }

    private fun hitDice() =
        sheet.hitDice.map {
            val die = "d${it.die.sides}"
            SheetResource(
                "hitDice:$die",
                ResourceKind.HitDice,
                die,
                it.count.value,
                die = die,
                halfOnLongRest = classic,
            )
        }

    private fun slots(): List<SheetResource> {
        val slots =
            sheet.spellSlots.map {
                SheetResource("slots:${it.level}", ResourceKind.SpellSlots, "", it.count.value, slotLevel = it.level)
            }
        val pact =
            sheet.pactSlots?.let {
                SheetResource("pact", ResourceKind.PactSlots, "", it.count.value, Uses.ALL, slotLevel = it.level)
            }
        return (slots + listOfNotNull(pact)).filter { it.max > 0 }
    }

    private fun ownerOf(group: SheetFeatureGroup): Owner {
        val classId = group.entry?.id?.takeIf { group.source == FeatureSource.Class }
        return Owner(
            key = classId?.let { classNameOf(it) } ?: group.source.name.lowercase(),
            className = classId?.let { classNameOf(it) }.orEmpty(),
            level = sheet.classes.firstOrNull { it.entry.id == classId }?.level ?: sheet.characterLevel,
        )
    }

    private fun ofFeature(
        feature: SheetFeature,
        group: SheetFeatureGroup,
        owner: Owner,
    ): List<SheetResource> {
        val blocks = feature.entryId?.let(bodies::get).orEmpty()
        // A trait is a section of its species' text, a background's feature likewise.
        val own = if (group.source.hasSections) blocks.sectionNamed(feature.name) else blocks
        return read(feature.name, own, feature.entryId, owner)
    }

    private class Owner(
        val key: String,
        val className: String,
        val level: Int,
    )

    /** The resources of a feature and of the features and options its text holds. */
    private fun read(
        name: String,
        blocks: List<Block>,
        id: EntryId?,
        owner: Owner,
    ): List<SheetResource> {
        val modern =
            id?.value?.let { source -> MODERN.any { it in source } } ?: !classic
        val curatedOwner = CuratedUses.Owner(owner.className, owner.level, modern, numbers)
        // The Lucky of a halfling is another thing than the feat, and a background only names the feat it gives.
        val curated = if (owner.key == SPECIES || owner.key == BACKGROUND) null else CuratedUses.of(name, curatedOwner)
        val (titled, own) = blocks.partition { it is Block.Section && it.title.isNotEmpty() }
        // A feature holds every option it offers; those picked are features of the sheet themselves.
        val sections = titled.filterIsInstance<Block.Section>().filterNot { it.title.isOption() }
        val uses =
            curated?.map { resource(it.name, it.uses, id, owner) }
                ?: listOfNotNull(UsesText.read(own.plainText(), numbers)?.let { resource(name, it, id, owner) })
        if (curated != null && curated.none { it.hasOthers }) return uses
        return uses +
            sections.flatMap { section ->
                val title =
                    section.title
                        .plainText()
                        .replace(levelPrefix, "")
                        .trim()
                        .trimEnd('.')
                val isPart = title.lowercase() in partTitles
                read(if (isPart) name else title, section.blocks, section.title.linkedFeature() ?: id, owner)
                    .map { if (isPart || it.origin != null) it else it.copy(origin = name) }
            }
    }

    private fun resource(
        name: String,
        uses: Uses,
        id: EntryId?,
        owner: Owner,
    ) = SheetResource(
        key = "${owner.key}/${name.lowercase()}",
        kind = ResourceKind.Feature,
        name = name,
        max = uses.max,
        shortRest = uses.shortRest,
        die = uses.die,
        entryId = id,
    )

    private val FeatureSource.hasSections get() = this == FeatureSource.Species || this == FeatureSource.Background

    private fun List<Block>.sectionNamed(name: String): List<Block> =
        filterIsInstance<Block.Section>()
            .firstOrNull {
                it.title
                    .plainText()
                    .trim()
                    .trimEnd('.')
                    .endsWith(name.trimEnd('.'), ignoreCase = true)
            }?.blocks
            .orEmpty()

    /** The title of an embedded invocation, fighting style, rune or feat links to its entry. */
    private fun List<Inline>.isOption(): Boolean =
        any { span ->
            when (span) {
                is Inline.Link -> span.kind in optionKinds
                is Inline.Span -> span.content.isOption()
                else -> false
            }
        }

    private fun List<Inline>.linkedFeature(): EntryId? =
        firstNotNullOfOrNull { span ->
            when (span) {
                is Inline.Link -> span.id.takeIf { span.kind.endsWith("feature") }
                is Inline.Span -> span.content.linkedFeature()
                else -> null
            }
        }

    /** `fighter` of `class:fighter|xphb`. */
    private fun classNameOf(id: EntryId): String = id.value.substringAfter(':').substringBefore('|')

    private companion object {
        const val BASE_SCORE = 10
        const val SPECIES = "species"
        const val BACKGROUND = "background"

        /** The books of 2024 whose features are also in one of 2014, by a part of the ids of their entries. */
        val MODERN = listOf("|xphb", "|efa")

        val optionKinds = setOf("optfeature", "feat")

        /** What damage of another name than its resource spends. */
        val spentBy =
            mapOf(
                "Superiority Die" to "Superiority Dice",
                "Psionic Strike" to "Psionic Energy Dice",
                "Psychic Blades" to "Bardic Inspiration",
                "Blade Flourish" to "Bardic Inspiration",
            )

        /** Titles that say nothing without the name of their feature. */
        val partTitles = setOf("number of uses", "temporary hit points", "level 1 spell", "effect")
        val levelPrefix = Regex("""^Level \d+: """)
    }
}
