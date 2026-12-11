package io.github.edocap2710.fiveeapp.core.model

/**
 * The settings that decide which entries lists, searches and counts show (contract §2.6): the
 * rules [edition] and the books the user turned off. Entries of a disabled source are never listed,
 * and a disabled source does not hide its older versions through the reprint rule.
 *
 * Disabled (not enabled) sources are stored, so that books added by a content update are on by default.
 */
data class ContentVisibility(
    val edition: Edition = Edition.Modern,
    /** `source.id` values (upstream casing, e.g. `XPHB`) whose entries are hidden. */
    val disabledSources: Set<String> = emptySet(),
) {
    /** True when entries of [source] are shown. */
    fun isEnabled(source: String): Boolean = source !in disabledSources
}

/** A rules source book of the `source` table (contract §3.2). */
data class SourceBook(
    val id: String,
    val name: String,
    val abbreviation: String,
    val edition: Edition,
    /** ISO date `YYYY-MM-DD`, or `null` when unknown. */
    val published: String?,
    val type: SourceType,
    val entryCount: Int,
)

/** How the books screen groups sources (from `source.group_name` and `source.is_adventure`). */
enum class SourceType {
    Core,
    Supplement,
    Setting,
    Adventure,
    Screen,
    Other,
    ;

    companion object {
        /** Adventures first (they are also tagged with a supplement group upstream), then `group_name`. */
        fun of(
            groupName: String,
            isAdventure: Boolean,
        ): SourceType =
            when {
                isAdventure -> Adventure
                groupName == "core" -> Core
                groupName.startsWith("supplement") -> Supplement
                groupName.startsWith("setting") -> Setting
                groupName == "screen" -> Screen
                else -> Other
            }
    }
}
