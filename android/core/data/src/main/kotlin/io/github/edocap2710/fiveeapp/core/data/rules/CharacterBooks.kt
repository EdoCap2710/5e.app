package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Improvement

/**
 * These settings with the books [log] is built from turned on: a character keeps its books when the user
 * turns them off, or what it already picked would no longer be among its options. Its equipment does not
 * count, since anyone can carry an item from any book.
 */
fun ContentVisibility.withBooksOf(log: CharacterLog): ContentVisibility {
    if (disabledSources.isEmpty()) return this
    val used =
        log.decisions
            .flatMap { it.references() }
            .mapNotNull(::bookOf)
            .toSet()
    val kept = disabledSources.filterNot { it.lowercase() in used }.toSet()
    return if (kept.size == disabledSources.size) this else copy(disabledSources = kept)
}

/** The source at the end of an entry id such as `feat:tough|xphb`; null for what is no entry. */
private fun bookOf(id: String): String? = id.substringAfterLast('|', "").takeIf { ':' in id && it.isNotEmpty() }

private fun Decision.references(): List<String> =
    when (this) {
        is Decision.ChooseSpecies -> listOf(speciesId)
        is Decision.ChooseBackground -> listOf(backgroundId)
        is Decision.GainClassLevel -> listOf(classId)
        is Decision.ChooseSubclass -> listOf(subclassId)
        is Decision.MakeChoice -> options
        is Decision.ImproveAbilities -> improvement.references()
        else -> emptyList()
    }

private fun Improvement.references(): List<String> =
    when (this) {
        is Improvement.Feat -> listOf(featId.value) + choices.values.flatten()
        is Improvement.Increase -> emptyList()
    }
