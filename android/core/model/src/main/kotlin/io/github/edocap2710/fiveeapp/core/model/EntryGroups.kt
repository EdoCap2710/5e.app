package io.github.edocap2710.fiveeapp.core.model

/**
 * How lists and searches merge same-name entries into one row, and in which order a row offers its
 * versions (the "Merged rows" rule of contract §2.6).
 *
 * Among the entries visible under the display rule, those with the same kind and the same name (ignoring
 * ASCII case) are one row. Subclasses, class features and subclass features must also share their
 * subtitle, which names the class and level (`Fighter Feature, Level 4`) or the class's subclass title,
 * so that features of different classes or levels never merge.
 */
object EntryGroups {
    /** Kinds whose rows also need the same subtitle to merge. */
    val subtitleKeyedKinds: Set<Kind> = setOf(Kind.Subclass, Kind.ClassFeature, Kind.SubclassFeature)

    /**
     * [versions] in display order: books of the core rules first, then supplements, settings and the
     * rest ([SourceType] order); within a tier the [edition] the user chose, then the earliest
     * published book, then the source id. A source missing from [sources] counts as [SourceType.Other]
     * without a date.
     */
    fun rank(
        versions: List<EntryVersion>,
        edition: Edition,
        sources: Map<String, SourceBook>,
    ): List<EntryVersion> =
        versions.sortedWith(
            compareBy<EntryVersion> { (sources[it.source]?.type ?: SourceType.Other).ordinal }
                .thenBy { if (it.edition == edition) 0 else 1 }
                .thenBy { sources[it.source]?.published ?: NO_DATE }
                .thenBy { it.source.lowercase() }
                .thenBy { it.id.value },
        )

    /** Sorts after every ISO date. */
    private const val NO_DATE = "9999"
}
