package io.github.edocap2710.fiveeapp.core.data.explain

import io.github.edocap2710.fiveeapp.core.data.sheet.field
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.rules.AbilityGrant
import io.github.edocap2710.fiveeapp.core.model.rules.BackgroundRules
import io.github.edocap2710.fiveeapp.core.model.rules.GrantRules
import io.github.edocap2710.fiveeapp.core.model.rules.decodeRules
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Writes the [EntryDigest] of an entry from its text and rules data.
 *
 * The books open most feats with the same line ("You gain the following benefits."), so a digest is made of
 * the benefits themselves: the first sentence of each while they fit, then the names of the others. Lines
 * every entry of a kind has (the ability increase, "Repeatable") are left out, or shown from the rules data.
 */
internal object DigestWriter {
    /**
     * The digest of an entry of [kind]. [names] gives the names of the entries it refers to
     * ([referenced]).
     */
    fun write(
        kind: Kind,
        blocks: List<Block>,
        rules: JsonObject?,
        names: Map<EntryId, String> = emptyMap(),
    ): EntryDigest =
        when (kind) {
            Kind.Background -> EntryDigest(background = gifts(blocks, rules, names))
            Kind.Race -> EntryDigest(more = traits(blocks), increases = increases(rules))
            Kind.Subclass, Kind.SubclassFeature -> subclass(readText(blocks))
            Kind.ClassFeature -> feature(readText(blocks))
            Kind.Feat -> benefits(readText(blocks), wholeLead = true).copy(increases = increases(rules))
            else -> benefits(readText(blocks), wholeLead = false)
        }

    /**
     * What tells a creature from another when a druid picks a form: "CR 1/4 · AC 12 · HP 11 · Speed 40 ft.". The
     * [header] has these numbers, the text only its traits and actions.
     */
    fun creature(header: Header): EntryDigest {
        val number = { key: String -> header.field(key)?.substringBefore(" (") }
        val parts =
            listOf(
                "CR" to number("cr"),
                "AC" to number("ac"),
                "HP" to number("hp"),
                "Speed" to header.field("speed"),
            )
        val summary = parts.mapNotNull { (label, value) -> value?.let { "$label $it" } }.joinToString(" · ")
        return EntryDigest(summary = summary)
    }

    /** The entries a digest names that its text does not: the feats of backgrounds that only list them as data. */
    fun referenced(
        kind: Kind,
        rules: JsonObject?,
    ): List<EntryId> =
        if (kind != Kind.Background || rules == null) emptyList() else decodeRules<GrantRules>(rules).featIds()

    /** The blocks of the section or list item of [blocks] titled [title], at any depth. */
    fun section(
        blocks: List<Block>,
        title: String,
    ): List<Block>? =
        blocks.firstNotNullOfOrNull { block ->
            when (block) {
                is Block.Section -> {
                    if (cleanTitle(block.title).equals(title, ignoreCase = true)) {
                        block.blocks
                    } else {
                        section(block.blocks, title)
                    }
                }

                is Block.ListBlock -> {
                    block.items.firstNotNullOfOrNull { item ->
                        if (cleanTitle(item.title).equals(title, ignoreCase = true)) {
                            item.blocks
                        } else {
                            section(item.blocks, title)
                        }
                    }
                }

                is Block.Inset -> {
                    section(block.blocks, title)
                }

                else -> {
                    null
                }
            }
        }

    /** A titled or listed part of an entry: what it is called and its opening paragraph, in sentences. */
    private class Benefit(
        val title: String,
        val sentences: List<String>,
    )

    /** An entry's text as a digest reads it: an optional motto, the paragraphs before the benefits, the benefits. */
    private class Text(
        val motto: String?,
        /** The sentences of each paragraph. */
        val intro: List<List<String>>,
        val benefits: List<Benefit>,
    )

    private fun readText(blocks: List<Block>): Text {
        var motto: String? = null
        val intro = mutableListOf<List<String>>()
        val benefits = mutableListOf<Benefit>()
        blocks.forEach { block ->
            when (block) {
                is Block.Paragraph -> {
                    val text = block.content.plainText().trim()
                    when {
                        text.isEmpty() || (benefits.isEmpty() && intro.isEmpty() && LEVEL_NOTE.matches(text)) -> {}

                        benefits.isNotEmpty() -> {
                            benefits += Benefit("", sentences(text))
                        }

                        motto == null && intro.isEmpty() && block.isMotto() -> {
                            motto = text
                        }

                        else -> {
                            intro += sentences(text)
                        }
                    }
                }

                is Block.Section -> {
                    benefits += Benefit(cleanTitle(block.title), sentences(opening(block.blocks)))
                }

                is Block.ListBlock -> {
                    block.items.mapTo(benefits) { Benefit(cleanTitle(it.title), sentences(opening(it.blocks))) }
                }

                // Tables, boxes and quotes say nothing a row could show.
                else -> {}
            }
        }
        return Text(motto, intro, benefits.filterNot { it.title.isEmpty() && it.sentences.isEmpty() })
    }

    /** The 2024 books open a subclass with a line in italics: "Create Explosive Elemental Effects". */
    private fun Block.Paragraph.isMotto(): Boolean = content.singleOrNull() is Inline.Italic

    /** The first paragraph of [blocks], at any depth. */
    private fun opening(blocks: List<Block>): String =
        blocks
            .firstNotNullOfOrNull { block ->
                when (block) {
                    is Block.Paragraph -> block.content.plainText().takeUnless { LEVEL_NOTE.matches(it.trim()) }
                    is Block.Section -> opening(block.blocks)
                    is Block.ListBlock -> block.items.firstNotNullOfOrNull { item -> opening(item.blocks) }
                    else -> null
                }?.ifBlank { null }
            }.orEmpty()

    /**
     * Feats, optional features and options of features: what they do. With [wholeLead] the paragraph that
     * introduces the benefits goes whole: in a feat what comes before them is colour.
     */
    private fun benefits(
        text: Text,
        wholeLead: Boolean,
    ): EntryDigest {
        val useful = text.benefits.filterNot(::isBoilerplate)
        val intro =
            text.intro
                .filterNot { wholeLead && useful.isNotEmpty() && it.any(LEAD::containsMatchIn) }
                .flatten()
                .filterNot { useful.isNotEmpty() && LEAD.containsMatchIn(it) }
        if (intro.isEmpty() && useful.isEmpty()) {
            // Nothing but boilerplate: better that than an empty row.
            val all = text.intro.flatten() + text.benefits.flatMap { it.sentences }
            return EntryDigest(summary = fill(all).joined)
        }
        val filled = fill(intro + useful.mapNotNull { it.sentences.firstOrNull() })
        val left = useful.filterNot { it.sentences.firstOrNull() in filled.sentences }
        // The only benefit has no other to make room for: its text goes on.
        if (intro.isEmpty() && useful.size == 1) return EntryDigest(summary = fill(useful.single().sentences).joined)
        return EntryDigest(summary = filled.joined, more = left.names())
    }

    /** Class features: how they work, then the names of their parts, which may be options to pick one of. */
    private fun feature(text: Text): EntryDigest {
        val intro = text.intro.flatten().filterNot { text.benefits.isNotEmpty() && LEAD.containsMatchIn(it) }
        if (intro.isEmpty()) return benefits(text, wholeLead = false)
        return EntryDigest(summary = fill(intro).joined, more = text.benefits.filterNot(::isBoilerplate).names())
    }

    /** Subclasses: the motto or the first line, then the features, which tell them apart better than colour does. */
    private fun subclass(text: Text): EntryDigest {
        if (text.benefits.none { it.title.isNotEmpty() }) return feature(text)
        val motto = text.motto?.let { if (it.last() in ".!?") it else "$it." }
        val opening =
            motto
                ?: text.intro.flatten().firstOrNull { !LEAD.containsMatchIn(it) }
                ?: return benefits(text, wholeLead = false)
        return EntryDigest(
            summary = cut(opening, MAX_OPENING),
            more = text.benefits.filterNot(::isBoilerplate).names(),
        )
    }

    /** The names of a species' traits, without what every species has. */
    private fun traits(blocks: List<Block>): List<String> =
        readText(blocks).benefits.filterNot { it.title.lowercase() in COMMON_TRAITS }.names()

    private fun List<Benefit>.names(): List<String> = map { it.title }.filter { it.isNotEmpty() }.distinct()

    private fun isBoilerplate(benefit: Benefit): Boolean =
        benefit.title.lowercase() in BOILERPLATE_TITLES ||
            (benefit.title.isEmpty() && benefit.sentences.firstOrNull()?.let(INCREASE::containsMatchIn) == true)

    private class Filled(
        val sentences: List<String>,
    ) {
        val joined: String get() = cut(sentences.joinToString(" "), MAX_LENGTH)
    }

    /** The sentences of [from] that fit a row; a short start always goes on, even with a long sentence. */
    private fun fill(from: List<String>): Filled {
        val taken = mutableListOf<String>()
        var length = 0
        for (sentence in from) {
            if (length >= SHORT_LENGTH && length + sentence.length > GOOD_LENGTH) break
            taken += sentence
            length += sentence.length + 1
        }
        return Filled(taken)
    }

    private fun cut(
        text: String,
        length: Int,
    ): String = if (text.length <= length) text else text.take(length).substringBeforeLast(' ').trimEnd(',', ';') + "…"

    private fun sentences(text: String): List<String> =
        text
            .trim()
            .split(
                SENTENCE_END,
            ).filterNot { it.isBlank() || it.startsWith("See ") || it.startsWith(VARIANT_NOTE) }

    private fun cleanTitle(title: List<Inline>): String =
        title
            .plainText()
            .trim()
            .replace(LEVEL_PREFIX, "")
            .trimEnd('.', ':')

    @Serializable
    private data class AbilityRules(
        val abilities: List<AbilityGrant> = emptyList(),
    )

    private fun increases(rules: JsonObject?): AbilityGrant? =
        rules?.let { decodeRules<AbilityRules>(it).abilities.singleOrNull() }

    private fun GrantRules.featIds(): List<EntryId> = feats.flatMap { it.fixed }.map(::EntryId)

    /** What a background gives: from the rules data what the app can name, the rest as its text lists it. */
    private fun gifts(
        blocks: List<Block>,
        rules: JsonObject?,
        names: Map<EntryId, String>,
    ): BackgroundGifts {
        val listed =
            blocks
                .filterIsInstance<Block.ListBlock>()
                .firstOrNull()
                ?.items
                .orEmpty()
                .associate { cleanTitle(it.title).lowercase() to opening(it.blocks).trim() }
                .filterValues { it.isNotEmpty() }
        val line = { word: String -> listed.entries.firstOrNull { word in it.key }?.value }
        val grants = rules?.let { decodeRules<GrantRules>(it) } ?: GrantRules()
        val weighted = rules?.let { decodeRules<BackgroundRules>(it) }?.abilities.orEmpty()
        val skills =
            grants.skills
                .singleOrNull()
                ?.takeIf { it.choices.isEmpty() }
                ?.fixed
                .orEmpty()
        val known = skills.mapNotNull { Skill.fromId(it.replace(' ', '-')) }
        return BackgroundGifts(
            abilities =
                weighted
                    .flatMap { grant -> grant.choices.flatMap { it.from } }
                    .distinct()
                    .mapNotNull(Ability::fromId),
            feat =
                line("feat")
                    ?: grants
                        .featIds()
                        .mapNotNull { names[it] }
                        .joinToString(" / ")
                        .ifEmpty { null },
            skills = known,
            skillText = line("skill").takeIf { known.isEmpty() },
            tools = line("tool"),
            languages = listed["languages"],
        )
    }

    /** A sentence that only announces what follows; one that says to pick one of them is worth its place. */
    private val LEAD =
        Regex(
            """(?<!one of )(?<!one of the )\b(following|these)( \w+)? (benefit|feature|trait|effect|option|abilit)|:$""",
            RegexOption.IGNORE_CASE,
        )

    private val INCREASE =
        Regex(
            """^(increase (your|one|an) .*\bby 1\b|.*\bscores? (of your choice )?increases? by 1)""",
            RegexOption.IGNORE_CASE,
        )

    /** "8th-level cleric optional feature, which replaces the Divine Strike feature". */
    private val LEVEL_NOTE = Regex("""\d+(st|nd|rd|th)-level [^.]* feature\b[^.]*""")
    private val LEVEL_PREFIX = Regex("""^Level \d+: """)
    private val SENTENCE_END = Regex("""(?<=[.!?])\s+(?=[\p{Lu}"“])""")

    private val BOILERPLATE_TITLES = setOf("repeatable", "ability score increase")
    private val COMMON_TRAITS =
        setOf(
            "age",
            "alignment",
            "size",
            "speed",
            "language",
            "languages",
            "creature type",
            "ability score increase",
            "ability score increases",
            "ability scores",
        )

    /** A list of the items a generic one ("+1 Weapon") can be follows it. */
    private const val VARIANT_NOTE = "This item variant can be applied to"

    /** Below this a digest takes one more sentence, however long. */
    private const val SHORT_LENGTH = 90

    /** Sentences are added up to this length: about three lines of a phone. */
    private const val GOOD_LENGTH = 170
    private const val MAX_LENGTH = 230

    /** The opening of a subclass leaves room for the names of its features. */
    private const val MAX_OPENING = 110
}
