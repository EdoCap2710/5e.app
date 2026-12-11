package io.github.edocap2710.fiveeapp.core.model.header

import io.github.edocap2710.fiveeapp.core.model.body.Inline
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The `entry.header` JSON (contract §5): the top of a detail page and of link previews.
 *
 * Field values are already rendered English text; the app only localises the labels of [HeaderField.key].
 */
@Serializable
data class Header(
    val subtitle: List<Inline> = emptyList(),
    val fields: List<HeaderField> = emptyList(),
    /** Monsters only. */
    val abilities: Abilities? = null,
    /** Monsters only: the token image, a path relative to `meta.image_base_url` (contract §5.3). */
    val token: String? = null,
) {
    companion object {
        val Empty = Header()
    }
}

/** One labelled value; an unknown [key] is shown as its own label. */
@Serializable
data class HeaderField(
    @SerialName("k") val key: String,
    @SerialName("v") val value: List<Inline>,
)

/** Monster ability scores (contract §5.2). */
@Serializable
data class Abilities(
    val str: AbilityScore? = null,
    val dex: AbilityScore? = null,
    val con: AbilityScore? = null,
    val int: AbilityScore? = null,
    val wis: AbilityScore? = null,
    val cha: AbilityScore? = null,
)

/** A numeric ability ([score], [mod], optional [save] such as `+9`) or a [special] text. */
@Serializable
data class AbilityScore(
    val score: Int? = null,
    val mod: Int? = null,
    val save: String? = null,
    val special: List<Inline>? = null,
)
