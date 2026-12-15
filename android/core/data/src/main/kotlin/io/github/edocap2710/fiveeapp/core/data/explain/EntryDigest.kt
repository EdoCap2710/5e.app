package io.github.edocap2710.fiveeapp.core.data.explain

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.rules.AbilityGrant
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.Skill

/**
 * Something the compendium explains: the entry [id] or, with a [title], the section of its text with that
 * title, such as the option "Protector" in the text of the feature Divine Order.
 */
data class EntryPart(
    val id: EntryId,
    val title: String? = null,
)

/**
 * What an entry gives, short enough for a row of a list. The words of the entry stay in the language of the
 * content; what the app can name itself (abilities, skills) stays typed.
 */
data class EntryDigest(
    /** One or two sentences that say what the entry does; empty when [more] or [background] say it all. */
    val summary: String = "",
    /** Names of the benefits, traits or features that [summary] leaves out. */
    val more: List<String> = emptyList(),
    /** The ability scores it raises, when there is only one way to do so. */
    val increases: AbilityGrant? = null,
    val background: BackgroundGifts? = null,
)

/** What a background gives; a value is null when the background has none, or says nothing of it. */
data class BackgroundGifts(
    /** 2024: the three abilities it can raise. */
    val abilities: List<Ability> = emptyList(),
    val feat: String? = null,
    /** The skills, when they are all given. */
    val skills: List<Skill> = emptyList(),
    /** The skills in the words of the book, when some are to be chosen. */
    val skillText: String? = null,
    val tools: String? = null,
    val languages: String? = null,
)

/** The text of an [EntryPart] as its page shows it. */
data class EntryText(
    val kind: Kind,
    val header: Header,
    val blocks: List<Block>,
)
