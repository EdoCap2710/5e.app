package io.github.edocap2710.fiveeapp.core.data.library

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import kotlinx.coroutines.flow.Flow

/**
 * A starred entry. [entry] is `null` when the id is not in the installed content database (it was
 * removed or renamed by a content update): the item is then shown as unavailable, not dropped.
 */
data class FavoriteItem(
    val entryId: EntryId,
    val entry: EntrySummary?,
    /** Epoch milliseconds. */
    val addedAt: Long,
) {
    val isAvailable: Boolean get() = entry != null
}

/** A collection as listed on the collections tab. */
data class CollectionSummary(
    val id: Long,
    val name: String,
    val itemCount: Int,
    /** Epoch milliseconds. */
    val createdAt: Long,
    /** Epoch milliseconds; bumped by renames and item changes. */
    val updatedAt: Long,
)

/** An entry of a collection; [entry] is `null` when it is unavailable, as in [FavoriteItem]. */
data class CollectionItem(
    val entryId: EntryId,
    val entry: EntrySummary?,
    val note: String?,
) {
    val isAvailable: Boolean get() = entry != null
}

/** A collection with its items in the user's order. */
data class CollectionDetail(
    val id: Long,
    val name: String,
    val items: List<CollectionItem>,
)

/**
 * The user's favorites and collections, stored in their own database (separate from the content
 * database, so they survive content updates) and keyed by stable entry ids. All functions are
 * main-safe; the `Flow`s re-emit on every change.
 *
 * Items are resolved against the content database on every emission; ids that no longer exist
 * come back with a `null` entry instead of failing or disappearing.
 */
interface LibraryRepository {
    /** Favorites, most recently added first. */
    fun favorites(): Flow<List<FavoriteItem>>

    fun isFavorite(id: EntryId): Flow<Boolean>

    /** Stars or un-stars [id]; starring twice keeps the original time. */
    suspend fun setFavorite(
        id: EntryId,
        favorite: Boolean,
    )

    /** Stars [id] again with its original [addedAt] time, so an undone removal puts it back where it was. */
    suspend fun restoreFavorite(
        id: EntryId,
        addedAt: Long,
    )

    /** Collections in the user's order. */
    fun collections(): Flow<List<CollectionSummary>>

    /** The collection [id], or `null` while it does not exist (also after it was deleted). */
    fun collection(id: Long): Flow<CollectionDetail?>

    /** Ids of the collections that contain [id]. */
    fun collectionsContaining(id: EntryId): Flow<Set<Long>>

    /** Creates a collection at the end of the list; `null` when [name] is blank. Returns its id otherwise. */
    suspend fun createCollection(name: String): Long?

    /** Renames the collection; a blank [name] is ignored. */
    suspend fun renameCollection(
        collectionId: Long,
        name: String,
    )

    /** Deletes the collection and its items; favorites and entries are untouched. */
    suspend fun deleteCollection(collectionId: Long)

    /** Appends [id] to the collection; no-op when it is already there or the collection is gone. */
    suspend fun addToCollection(
        collectionId: Long,
        id: EntryId,
    )

    suspend fun removeFromCollection(
        collectionId: Long,
        id: EntryId,
    )

    /**
     * Sets the order of the collection's items to [orderedIds]. Ids not in the collection are
     * ignored; items not listed follow the listed ones in their current order.
     */
    suspend fun reorderCollection(
        collectionId: Long,
        orderedIds: List<EntryId>,
    )

    /** Sets or clears (blank [note]) the note of an item. */
    suspend fun setItemNote(
        collectionId: Long,
        id: EntryId,
        note: String?,
    )
}
