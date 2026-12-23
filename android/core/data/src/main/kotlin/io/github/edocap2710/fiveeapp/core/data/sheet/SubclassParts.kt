package io.github.edocap2710.fiveeapp.core.data.sheet

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText

/**
 * The first feature of a subclass has its name and holds the features it gives ("Swashbuckler": Fancy Footwork,
 * Rakish Audacity). This names them beside it, from its text in [bodies].
 */
internal fun CharacterSheetModel.withSubclassParts(bodies: Map<EntryId, List<Block>>): CharacterSheetModel =
    copy(
        features =
            features.map { group ->
                if (group.source != FeatureSource.Class) return@map group
                // Listed with what was picked for them.
                val slots = group.features.filter { it.levels.isEmpty() }.mapNotNull { it.detail }
                group.copy(
                    features =
                        group.features.map { feature ->
                            val parts =
                                feature.entryId
                                    ?.let(bodies::get)
                                    .orEmpty()
                                    .subclassFeatures() - slots.toSet()
                            if (feature.detail != null || parts.isEmpty()) {
                                feature
                            } else {
                                feature.copy(detail = parts.joinToString(", "))
                            }
                        },
                )
            },
    )

private fun List<Block>.subclassFeatures(): List<String> =
    filterIsInstance<Block.Section>()
        .filter { it.title.linksToSubclassFeature() }
        .map {
            it.title
                .plainText()
                .replace(levelPrefix, "")
                .trim()
                .trimEnd('.')
        }
        // The text that only lists what can be picked.
        .filterNot { it.endsWith(" Options") }
        .distinct()

private fun List<Inline>.linksToSubclassFeature(): Boolean =
    any { span ->
        when (span) {
            is Inline.Link -> span.kind == "subclassfeature"
            is Inline.Span -> span.content.linksToSubclassFeature()
            else -> false
        }
    }

private val levelPrefix = Regex("""^Level \d+: """)
