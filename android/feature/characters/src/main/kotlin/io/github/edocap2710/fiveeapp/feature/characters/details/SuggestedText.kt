package io.github.edocap2710.fiveeapp.feature.characters.details

import kotlin.random.Random

/**
 * The text of a field that takes suggestions. A suggestion stands on a line of its own; as soon as the player edits
 * it, it is the player's text like any other. Only untouched suggestions are ever replaced by the next one.
 */
internal class SuggestedText(
    private val text: String,
    private val suggestions: List<String>,
    /** How many suggestions the field takes. */
    private val count: Int,
) {
    /** The suggestions in the text as the background has them. */
    val picked: List<String> = text.lines().map(String::trim).filter { it in suggestions }

    /** The text after tapping [suggestion]: taken away if it was there, otherwise added, in place of the oldest one. */
    fun toggled(suggestion: String): String =
        when {
            suggestion in picked -> with(picked - suggestion)
            else -> with((picked + suggestion).takeLast(count))
        }

    /** The text with suggestions taken at random, others than those it has as long as there are any. */
    fun rolled(random: Random): String {
        val fresh = (suggestions - picked.toSet()).shuffled(random)
        return with((fresh + picked.shuffled(random)).distinct().take(count))
    }

    private fun with(suggested: List<String>): String {
        val kept = suggested.filter { it in picked }.toMutableSet()
        val own = text.lines().filter { line -> line.trim() !in suggestions || kept.remove(line.trim()) }
        val added = suggested.filter { it !in picked }
        return (own.dropLastWhile(String::isBlank) + added).joinToString("\n").trim('\n')
    }
}
