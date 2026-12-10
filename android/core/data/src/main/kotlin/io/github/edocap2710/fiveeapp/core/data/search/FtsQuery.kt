package io.github.edocap2710.fiveeapp.core.data.search

/**
 * The two FTS4 `MATCH` strings for a user query (contract §3.3).
 *
 * @property name column-restricted prefix query for name hits, e.g. `name:fire* name:bol*`.
 * @property anywhere prefix query over name and body text, e.g. `fire* bol*`.
 */
data class FtsQuery(
    val name: String,
    val anywhere: String,
) {
    companion object {
        private val token = Regex("[\\p{L}\\p{N}]+")

        /**
         * Splits [input] into letter/digit runs, suffixes each with `*` (prefix match) and joins
         * them with spaces (implicit AND). Returns `null` when [input] has no searchable token, so
         * punctuation such as quotes or `-` can never reach the FTS parser.
         */
        fun parse(input: String): FtsQuery? {
            val tokens = token.findAll(input).map { it.value }.toList()
            if (tokens.isEmpty()) return null
            return FtsQuery(
                name = tokens.joinToString(" ") { "name:$it*" },
                anywhere = tokens.joinToString(" ") { "$it*" },
            )
        }
    }
}
