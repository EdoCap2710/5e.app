package io.github.edocap2710.fiveeapp.core.data.names

/** Every naming style of the name generator, read from `assets/names/names.txt`, whose header describes the format. */
class NameBook(
    /** In alphabetical order. */
    val styles: List<NameStyle>,
) {
    /**
     * The style of a species by its id (`race:elf; drow lineage|xphb`): the one with the longest species name in it,
     * so that a lineage wins over its species. The human one without a species or a match.
     */
    fun styleOf(speciesId: String?): NameStyle {
        val species =
            speciesId
                .orEmpty()
                .substringAfter(':')
                .substringBefore('|')
                .lowercase()
        return styles
            .flatMap { style -> style.species.map { it to style } }
            .filter { (name, _) -> containsWords(species, name) }
            .maxByOrNull { (name, _) -> name.length }
            ?.second
            ?: styles.first { it.name == FALLBACK }
    }

    private fun containsWords(
        text: String,
        words: String,
    ): Boolean =
        text.indexOf(words).let { start ->
            start >= 0 &&
                text.getOrNull(start - 1)?.isLetter() != true &&
                text.getOrNull(start + words.length)?.isLetter() != true
        }

    internal companion object {
        const val ASSET_PATH = "names/names.txt"
        private const val FALLBACK = "Human"
        private val settings = setOf("species", "short", "full")

        fun parse(lines: Sequence<String>): NameBook {
            val sections = mutableMapOf<String, MutableMap<String, String>>()
            var section = mutableMapOf<String, String>()
            lines.filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
                if (line.startsWith("[")) {
                    section = sections.getOrPut(line.trim('[', ']')) { mutableMapOf() }
                } else {
                    section[line.substringBefore(": ")] = line.substringAfter(": ").trim()
                }
            }
            val shared = sections.mapKeys { it.key.removePrefix("=") }
            return NameBook(
                sections
                    .filterKeys { !it.startsWith("=") }
                    .map { (name, values) -> style(name, values, shared) }
                    .sortedBy { it.name },
            )
        }

        private fun style(
            name: String,
            values: Map<String, String>,
            sections: Map<String, Map<String, String>>,
        ) = NameStyle(
            name = name,
            species = values.getValue("species").split(", "),
            short = values.getValue("short").split(" | "),
            full = values.getValue("full").split(" | "),
            lists = (values.keys - settings).associateWith { list(values.getValue(it), sections) },
        )

        /** The names of a list, with those of the lists it takes in (`@Human.family`). */
        private fun list(
            value: String,
            sections: Map<String, Map<String, String>>,
        ): List<String> =
            value
                .split(", ")
                .flatMap { item ->
                    if (!item.startsWith("@")) return@flatMap listOf(item)
                    val (section, key) = item.drop(1).split('.')
                    list(sections.getValue(section).getValue(key), sections)
                }.distinct()
    }
}
