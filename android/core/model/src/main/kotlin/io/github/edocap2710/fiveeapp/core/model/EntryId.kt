package io.github.edocap2710.fiveeapp.core.model

import kotlinx.serialization.Serializable

/**
 * Stable identity of an entry, e.g. `spell:fireball|xphb` (contract §2.3).
 *
 * Ids are opaque to the app: they come from the database or from a link span and are never built
 * or parsed here. Favorites and navigation store ids, never the database-local `pk`.
 */
@JvmInline
@Serializable
value class EntryId(
    val value: String,
) {
    override fun toString(): String = value
}
