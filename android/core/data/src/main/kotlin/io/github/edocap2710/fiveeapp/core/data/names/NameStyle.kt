package io.github.edocap2710.fiveeapp.core.data.names

import kotlin.random.Random

/** Which given names a style draws from, where it tells them apart. */
enum class NameGender { Any, Feminine, Masculine }

/**
 * How a people names its own: [lists] of names and the patterns that join them. In a pattern `{list}` stands for
 * a pick from that list and `{given}` for a given name.
 */
data class NameStyle(
    val name: String,
    /** The species that use it, in lower case. */
    val species: List<String>,
    /** Patterns of a name alone. */
    val short: List<String>,
    /** Patterns with surnames, clans, nicknames or titles. */
    val full: List<String>,
    val lists: Map<String, List<String>>,
) {
    /** Whether it has feminine and masculine names apart. */
    val gendered: Boolean = FEMININE in lists && MASCULINE in lists

    /** [count] different names, or fewer if the style runs out. */
    fun names(
        count: Int,
        gender: NameGender = NameGender.Any,
        withSurname: Boolean = true,
        random: Random = Random.Default,
    ): List<String> =
        generateSequence { name(gender, withSurname, random) }
            .take(count * ATTEMPTS)
            .distinct()
            .take(count)
            .toList()

    private fun name(
        gender: NameGender,
        withSurname: Boolean,
        random: Random,
    ): String {
        val pattern = (if (withSurname) full else short).random(random)
        return generateSequence { fill(pattern, gender, random) }.take(ATTEMPTS).let { tries ->
            tries.firstOrNull(::readsWell) ?: fill(pattern, gender, random)
        }
    }

    /** Fills [pattern], never with the same word twice: no `Stonestone`, no `Anna Anna`. */
    private fun fill(
        pattern: String,
        gender: NameGender,
        random: Random,
    ): String {
        val used = mutableSetOf<String>()
        return slot.replace(pattern) { match ->
            val options = options(match.groupValues[1], gender)
            val left = options.filter { it.lowercase() !in used }.ifEmpty { options }
            left.random(random).also { used += it.lowercase() }
        }
    }

    private fun options(
        list: String,
        gender: NameGender,
    ): List<String> {
        if (list != GIVEN) return lists.getValue(list)
        val wanted =
            when (gender) {
                NameGender.Any -> listOf(FEMININE, MASCULINE)
                NameGender.Feminine -> listOf(FEMININE)
                NameGender.Masculine -> listOf(MASCULINE)
            }
        return (wanted + NAMES).flatMap { lists[it].orEmpty() }
    }

    internal companion object {
        const val GIVEN = "given"
        const val FEMININE = "feminine"
        const val MASCULINE = "masculine"
        const val NAMES = "names"
        val slot = Regex("""\{(\w+)\}""")
        private const val ATTEMPTS = 20
        private val tripled = Regex("""([a-z])\1\1""")

        /** False for a compound with three equal letters in a row, such as `Mosssong`. */
        private fun readsWell(name: String) = !tripled.containsMatchIn(name)
    }
}
