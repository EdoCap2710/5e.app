package io.github.edocap2710.fiveeapp.core.model

/** How much of an edition a [BookPreset] turns on, from the least to the most. */
enum class BookScope(
    val id: String,
) {
    /** The core rulebooks. */
    Core("core"),

    /** The core rulebooks and the big official expansions. */
    CorePlus("core-plus"),

    /** Every book with something to build a character with. */
    Expanded("expanded"),

    /** Every book. */
    Full("full"),
}

/** A ready-made choice of the books of one [edition]; the books of the other one are turned off. */
data class BookPreset(
    val edition: Edition,
    val scope: BookScope,
) {
    /** Stored in the user preferences: it must not change. */
    val id: String get() = "${edition.id}:${scope.id}"

    companion object {
        val entries: List<BookPreset> =
            Edition.entries.flatMap { edition -> BookScope.entries.map { BookPreset(edition, it) } }

        /** `null` for an id this version does not know. */
        fun fromId(id: String): BookPreset? = entries.find { it.id == id }
    }
}
