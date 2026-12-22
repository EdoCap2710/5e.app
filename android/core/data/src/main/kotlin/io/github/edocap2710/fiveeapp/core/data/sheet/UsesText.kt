package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.rules.Ability

/** How often a feature can be used: [max] times, [shortRest] of which come back with a short rest and all with a long one. */
internal data class Uses(
    val max: Int,
    val shortRest: Int = 0,
    /** The die each use rolls, `d8`. */
    val die: String? = null,
) {
    companion object {
        /** A short rest gives every use back. */
        const val ALL = Int.MAX_VALUE
    }
}

/** The numbers uses are counted with. */
internal class UsesNumbers(
    val proficiencyBonus: Int,
    private val modifiers: Map<Ability, Int>,
) {
    /** An ability modifier as a number of uses, "minimum of once". */
    fun atLeastOnce(ability: Ability): Int = maxOf(1, modifiers[ability] ?: 0)

    fun modifier(ability: Ability): Int = modifiers[ability] ?: 0
}

/**
 * Reads the uses of a feature in its text, which says them with few and regular words: "a number of times equal to
 * your Proficiency Bonus", "once you use this feature, you can't use it again until you finish a Long Rest".
 */
internal object UsesText {
    private const val REST = """(?:finish|complete)(?:es)? an? (?:short|long)"""
    private const val AGAIN = """(?:again|restore)"""
    private val counted =
        Regex(
            """number of times equal to (twice )?(?:(\d+|one) (?:\+|plus) )?(?:your|the) (proficiency bonus|(\w+) modifier)""",
        )
    private val several = Regex("""\b(?:use|do so|do this|take|invoke|cast)\b[^.]{0,60}\b(twice|three times)\b""")
    private val once =
        Regex(
            """(?:can't|cannot) [^.]*\b$AGAIN\b[^.]* until (?:you|he or she)(?:'ve)? $REST""" +
                """|must [^.]*$REST[^.]* before you [^.]*\b$AGAIN\b""" +
                """|must [^.]*$REST[^.]* to [^.]*\b$AGAIN\b""" +
                """|regain the ability to [^.]*when you $REST""",
        )

    /** A limit for each target, not for the character. */
    private val perTarget = Regex("""\bon (?:it|that creature|the same creature|the target) again\b""")
    private val regained = Regex("""regains? (?:all|any|the|your|its|one)?[^.]*when you $REST[^.]*""")
    private val oneOnShort = Regex("""regain one [^.]*short rest""")
    private val short = Regex("""short (?:rest )?or (?:a )?long rest|(?:finish|complete) a short rest""")

    /** How far after its number a text says when the uses come back. */
    private const val NEARBY = 500

    /** The uses [text] tells, or null when it sets no limit that a rest lifts. */
    fun read(
        text: String,
        numbers: UsesNumbers,
    ): Uses? {
        val words = text.lowercase().replace('’', '\'').replace('\n', ' ')
        return countedUses(words, numbers) ?: onceUses(words)
    }

    private fun countedUses(
        words: String,
        numbers: UsesNumbers,
    ): Uses? {
        val match = counted.find(words) ?: several.find(words) ?: return null
        val max = if (match.groups.size > 2) amount(match, numbers) else severalTimes.getValue(match.groupValues[1])
        val recharge = regained.find(words.drop(match.range.first).take(NEARBY))?.value ?: return null
        val shortRest =
            when {
                oneOnShort.containsMatchIn(recharge) -> 1
                short.containsMatchIn(recharge) -> Uses.ALL
                else -> 0
            }
        return Uses(max ?: return null, shortRest)
    }

    private val severalTimes = mapOf("twice" to 2, "three times" to 3)

    private fun amount(
        match: MatchResult,
        numbers: UsesNumbers,
    ): Int? {
        val (twice, plus, what, abilityName) = match.destructured
        if (what == "proficiency bonus") return numbers.proficiencyBonus * if (twice.isEmpty()) 1 else 2
        val ability = Ability.entries.firstOrNull { it.name.lowercase() == abilityName } ?: return null
        val added = if (plus == "one") 1 else plus.toIntOrNull() ?: 0
        return maxOf(1, added + numbers.modifier(ability))
    }

    private fun onceUses(words: String): Uses? {
        val match = once.findAll(words).firstOrNull { !perTarget.containsMatchIn(it.value) } ?: return null
        val sentence = words.substring(match.range.first).substringBefore('.')
        return Uses(1, if (short.containsMatchIn(sentence)) Uses.ALL else 0)
    }
}
