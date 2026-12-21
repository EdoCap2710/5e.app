package io.github.edocap2710.fiveeapp.core.data.rules

/** The kinds of proficiency that can come from two sources. */
internal enum class HeldKind { Skill, Tool, SavingThrow, Language, Cantrip }

/**
 * What a character is given without asking, from every source, to find what comes twice: "If you already have this
 * proficiency, you gain another". The later of two sources gives something else; at the same level it is the one
 * further from birth: species, class, background, then feats.
 */
internal class HeldProficiencies {
    /** Where something comes from, in the order that decides which of two keeps it. */
    enum class Source { Species, Class, Background, Feat }

    /** [value] given by [source] at the character level [level]; [replace] offers something in its place. */
    class Given(
        val kind: HeldKind,
        val value: String,
        val source: Source,
        val level: Int,
        val replace: (suspend () -> Unit)?,
    )

    private class Picked(
        val kind: HeldKind,
        val value: String,
        val level: Int,
    )

    private val given = mutableListOf<Given>()
    private val picked = mutableListOf<Picked>()

    fun give(entry: Given) {
        given += entry
    }

    /** The player picked [value] at the character level [level]. */
    fun pick(
        kind: HeldKind,
        value: String,
        level: Int,
    ) {
        picked += Picked(kind, value, level)
    }

    /** What the character is given although it already has it. */
    fun repeated(): List<Given> {
        val ordered = given.sortedWith(compareBy({ it.level }, { it.source }))
        return ordered.filterIndexed { index, entry ->
            ordered.take(index).any { it.isSame(entry.kind, entry.value) } ||
                picked.any { it.level <= entry.level && it.kind == entry.kind && same(it.value, entry.value) }
        }
    }

    /** True if [value] was given, by any source and at any level. */
    fun isGiven(
        kind: HeldKind,
        value: String,
    ): Boolean = given.any { it.isSame(kind, value) }

    /** How many choices picked [value]. */
    fun timesPicked(
        kind: HeldKind,
        value: String,
    ): Int = picked.count { it.kind == kind && same(it.value, value) }

    private fun Given.isSame(
        otherKind: HeldKind,
        otherValue: String,
    ): Boolean = kind == otherKind && same(value, otherValue)

    /** A reprint of a tool or cantrip is the same tool or cantrip. */
    private fun same(
        one: String,
        other: String,
    ): Boolean = one.substringBefore('|') == other.substringBefore('|')
}
