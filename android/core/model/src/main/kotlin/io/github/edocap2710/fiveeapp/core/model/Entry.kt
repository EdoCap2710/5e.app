package io.github.edocap2710.fiveeapp.core.model

import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.facets.Facets
import io.github.edocap2710.fiveeapp.core.model.header.Header

/** Rules edition of an entry (contract §2.4). */
enum class Edition(
    val id: String,
) {
    Classic("2014"),
    Modern("2024"),
    ;

    companion object {
        /** Maps `entry.edition`; anything but `"2024"` is treated as the 2014 rules. */
        fun fromId(id: String): Edition = if (id == Modern.id) Modern else Classic
    }
}

/** Bit set of `entry.flags` (contract §3.2). */
@JvmInline
value class EntryFlags(
    val bits: Int,
) {
    val isSrd: Boolean get() = has(SRD)
    val isSrd52: Boolean get() = has(SRD_52)
    val isBasicRules: Boolean get() = has(BASIC_RULES)
    val isBasicRules2024: Boolean get() = has(BASIC_RULES_2024)
    val isGenerated: Boolean get() = has(GENERATED)
    val hasFluffImages: Boolean get() = has(FLUFF_IMAGES)

    private fun has(mask: Int): Boolean = bits and mask != 0

    companion object {
        const val SRD = 1
        const val SRD_52 = 2
        const val BASIC_RULES = 4
        const val BASIC_RULES_2024 = 8
        const val GENERATED = 16
        const val FLUFF_IMAGES = 32
    }
}

/** One row of a list or search result: everything a list item needs, no JSON parsing. */
data class EntrySummary(
    val id: EntryId,
    val kind: Kind,
    val name: String,
    val source: String,
    val subtitle: String?,
)

/** A full entry as shown on a detail page. */
data class Entry(
    val id: EntryId,
    val kind: Kind,
    val name: String,
    val source: String,
    val page: Int?,
    val edition: Edition,
    val parentId: EntryId?,
    val subtitle: String?,
    val flags: EntryFlags,
    val header: Header,
    val facets: Facets,
    val body: Body,
)
