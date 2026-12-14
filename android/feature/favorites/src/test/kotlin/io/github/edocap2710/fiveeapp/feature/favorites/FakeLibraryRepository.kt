package io.github.edocap2710.fiveeapp.feature.favorites

import io.github.edocap2710.fiveeapp.core.data.library.CollectionDetail
import io.github.edocap2710.fiveeapp.core.data.library.CollectionItem
import io.github.edocap2710.fiveeapp.core.data.library.CollectionSummary
import io.github.edocap2710.fiveeapp.core.data.library.FavoriteItem
import io.github.edocap2710.fiveeapp.core.data.library.LibraryRepository
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [LibraryRepository]: favorites and collections without entry names. */
internal class FakeLibraryRepository : LibraryRepository {
    val favoriteIds = MutableStateFlow<List<EntryId>>(emptyList())

    /** Collection id to (name, entry ids in order). */
    val collectionData = MutableStateFlow<Map<Long, Pair<String, List<EntryId>>>>(emptyMap())
    private var nextId = 1L

    /** Ids missing from the content database: they resolve to a `null` entry. */
    val unavailable = mutableSetOf<EntryId>()
    val notes = mutableMapOf<Pair<Long, EntryId>, String?>()

    private fun summary(id: EntryId): EntrySummary? =
        if (id in
            unavailable
        ) {
            null
        } else {
            EntrySummary(id, Kind.Spell, id.value.substringAfter(':').substringBefore('|'), "XPHB", null)
        }

    override fun favorites(): Flow<List<FavoriteItem>> =
        favoriteIds.map { ids -> ids.map { FavoriteItem(it, summary(it), addedAt = 0) } }

    override fun isFavorite(id: EntryId): Flow<Boolean> = favoriteIds.map { id in it }

    override suspend fun setFavorite(
        id: EntryId,
        favorite: Boolean,
    ) {
        favoriteIds.value = if (favorite) (favoriteIds.value - id) + id else favoriteIds.value - id
    }

    /** Original times passed to [restoreFavorite], by id. */
    val restoredAt = mutableMapOf<EntryId, Long>()

    override suspend fun restoreFavorite(
        id: EntryId,
        addedAt: Long,
    ) {
        restoredAt[id] = addedAt
        setFavorite(id, true)
    }

    override fun collections(): Flow<List<CollectionSummary>> =
        collectionData.map { data ->
            data.map { (id, value) -> CollectionSummary(id, value.first, value.second.size, 0, 0) }
        }

    override fun collection(id: Long): Flow<CollectionDetail?> =
        collectionData.map { data ->
            data[id]?.let { (name, ids) ->
                CollectionDetail(id, name, ids.map { CollectionItem(it, summary(it), notes[id to it]) })
            }
        }

    override fun collectionsContaining(id: EntryId): Flow<Set<Long>> =
        collectionData.map { data -> data.filterValues { id in it.second }.keys }

    override suspend fun createCollection(name: String): Long? {
        if (name.isBlank()) return null
        val id = nextId++
        collectionData.value += id to (name.trim() to emptyList())
        return id
    }

    override suspend fun renameCollection(
        collectionId: Long,
        name: String,
    ) = update(collectionId) { _, ids -> name.trim() to ids }

    override suspend fun deleteCollection(collectionId: Long) {
        collectionData.value -= collectionId
    }

    override suspend fun addToCollection(
        collectionId: Long,
        id: EntryId,
    ) = update(collectionId) { name, ids -> name to (if (id in ids) ids else ids + id) }

    override suspend fun removeFromCollection(
        collectionId: Long,
        id: EntryId,
    ) = update(collectionId) { name, ids -> name to ids - id }

    override suspend fun reorderCollection(
        collectionId: Long,
        orderedIds: List<EntryId>,
    ) = update(
        collectionId,
    ) { name, ids -> name to (orderedIds.filter { it in ids } + ids.filter { it !in orderedIds }) }

    override suspend fun setItemNote(
        collectionId: Long,
        id: EntryId,
        note: String?,
    ) {
        notes[collectionId to id] = note?.trim()?.ifEmpty { null }
    }

    private fun update(
        collectionId: Long,
        change: (String, List<EntryId>) -> Pair<String, List<EntryId>>,
    ) {
        val current = collectionData.value[collectionId] ?: return
        collectionData.value += collectionId to change(current.first, current.second)
    }
}
