package io.github.edocap2710.fiveeapp.core.data.library

import io.github.edocap2710.fiveeapp.core.data.db.EntrySummaryRow
import io.github.edocap2710.fiveeapp.core.data.repository.toSummary
import io.github.edocap2710.fiveeapp.core.data.user.FavoriteEntity
import io.github.edocap2710.fiveeapp.core.data.user.UserDao
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * [LibraryRepository] backed by the Room user database.
 *
 * @param dao the user database.
 * @param lookup finds content rows by entry id (any order, unknown ids simply missing); returns an
 *   empty list when no content database is installed.
 * @param clock epoch milliseconds, injectable for tests.
 */
internal class RoomLibraryRepository(
    private val dao: UserDao,
    private val lookup: suspend (List<String>) -> List<EntrySummaryRow>,
    private val clock: () -> Long = System::currentTimeMillis,
) : LibraryRepository {
    override fun favorites(): Flow<List<FavoriteItem>> =
        dao.observeFavorites().map { rows ->
            val summaries = resolve(rows.map { it.entryId })
            rows.map { FavoriteItem(EntryId(it.entryId), summaries[it.entryId], it.addedAt) }
        }

    override fun isFavorite(id: EntryId): Flow<Boolean> = dao.observeIsFavorite(id.value).distinctUntilChanged()

    override suspend fun setFavorite(
        id: EntryId,
        favorite: Boolean,
    ) {
        if (favorite) {
            dao.insertFavorite(FavoriteEntity(entryId = id.value, addedAt = clock()))
        } else {
            dao.deleteFavorite(id.value)
        }
    }

    override suspend fun restoreFavorite(
        id: EntryId,
        addedAt: Long,
    ) {
        dao.insertFavorite(FavoriteEntity(entryId = id.value, addedAt = addedAt))
    }

    override fun collections(): Flow<List<CollectionSummary>> =
        dao.observeCollections().map { rows ->
            rows.map { CollectionSummary(it.id, it.name, it.itemCount, it.createdAt, it.updatedAt) }
        }

    override fun collection(id: Long): Flow<CollectionDetail?> =
        combine(dao.observeCollection(id), dao.observeItems(id)) { collection, items ->
            if (collection == null) {
                null
            } else {
                val summaries = resolve(items.map { it.entryId })
                CollectionDetail(
                    id = collection.id,
                    name = collection.name,
                    items = items.map { CollectionItem(EntryId(it.entryId), summaries[it.entryId], it.note) },
                )
            }
        }

    override fun collectionsContaining(id: EntryId): Flow<Set<Long>> =
        dao.observeCollectionIdsContaining(id.value).map { it.toSet() }.distinctUntilChanged()

    override suspend fun createCollection(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return dao.createCollection(trimmed, clock())
    }

    override suspend fun renameCollection(
        collectionId: Long,
        name: String,
    ) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) dao.renameCollection(collectionId, trimmed, clock())
    }

    override suspend fun deleteCollection(collectionId: Long) = dao.deleteCollection(collectionId)

    override suspend fun addToCollection(
        collectionId: Long,
        id: EntryId,
    ) {
        dao.addItem(collectionId, id.value, clock())
    }

    override suspend fun removeFromCollection(
        collectionId: Long,
        id: EntryId,
    ) = dao.removeItem(collectionId, id.value, clock())

    override suspend fun reorderCollection(
        collectionId: Long,
        orderedIds: List<EntryId>,
    ) = dao.reorderItems(collectionId, orderedIds.map { it.value }, clock())

    override suspend fun setItemNote(
        collectionId: Long,
        id: EntryId,
        note: String?,
    ) = dao.setItemNote(collectionId, id.value, note?.trim()?.ifEmpty { null })

    private suspend fun resolve(ids: List<String>): Map<String, EntrySummary> {
        if (ids.isEmpty()) return emptyMap()
        return ids
            .distinct()
            .chunked(LOOKUP_CHUNK)
            .flatMap { lookup(it) }
            .associate { it.id to it.toSummary() }
    }

    private companion object {
        /** Stays under SQLite's bound-parameter limit on every supported version. */
        const val LOOKUP_CHUNK = 500
    }
}
