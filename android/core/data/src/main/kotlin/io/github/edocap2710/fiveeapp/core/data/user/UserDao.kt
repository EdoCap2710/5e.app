package io.github.edocap2710.fiveeapp.core.data.user

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Queries of the user database. The multi-statement operations are `@Transaction` methods written
 * on top of the primitive queries, so they are atomic and testable with a fake that implements only
 * the primitives.
 */
@Dao
abstract class UserDao {
    @Query("SELECT * FROM favorite ORDER BY added_at DESC, entry_id")
    abstract fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite WHERE entry_id = :entryId)")
    abstract fun observeIsFavorite(entryId: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorite WHERE entry_id = :entryId")
    abstract suspend fun deleteFavorite(entryId: String)

    @Query(
        """
        SELECT c.id, c.name, c.position, c.created_at AS createdAt, c.updated_at AS updatedAt,
               (SELECT count(*) FROM collection_item i WHERE i.collection_id = c.id) AS itemCount
        FROM collection c
        ORDER BY c.position, c.id
        """,
    )
    abstract fun observeCollections(): Flow<List<CollectionRow>>

    @Query("SELECT * FROM collection WHERE id = :id")
    abstract fun observeCollection(id: Long): Flow<CollectionEntity?>

    @Query("SELECT * FROM collection_item WHERE collection_id = :collectionId ORDER BY position, entry_id")
    abstract fun observeItems(collectionId: Long): Flow<List<CollectionItemEntity>>

    @Query("SELECT collection_id FROM collection_item WHERE entry_id = :entryId")
    abstract fun observeCollectionIdsContaining(entryId: String): Flow<List<Long>>

    @Insert
    abstract suspend fun insertCollection(collection: CollectionEntity): Long

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM collection")
    abstract suspend fun nextCollectionPosition(): Int

    @Query("UPDATE collection SET name = :name, updated_at = :now WHERE id = :id")
    abstract suspend fun renameCollection(
        id: Long,
        name: String,
        now: Long,
    )

    @Query("UPDATE collection SET updated_at = :now WHERE id = :id")
    abstract suspend fun touchCollection(
        id: Long,
        now: Long,
    )

    @Query("DELETE FROM collection WHERE id = :id")
    abstract suspend fun deleteCollection(id: Long)

    @Query("SELECT count(*) FROM collection WHERE id = :id")
    abstract suspend fun collectionExists(id: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertItem(item: CollectionItemEntity): Long

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM collection_item WHERE collection_id = :collectionId")
    abstract suspend fun nextItemPosition(collectionId: Long): Int

    @Query("DELETE FROM collection_item WHERE collection_id = :collectionId AND entry_id = :entryId")
    abstract suspend fun deleteItem(
        collectionId: Long,
        entryId: String,
    ): Int

    @Query("SELECT entry_id FROM collection_item WHERE collection_id = :collectionId ORDER BY position, entry_id")
    abstract suspend fun itemIds(collectionId: Long): List<String>

    @Query(
        "UPDATE collection_item SET position = :position WHERE collection_id = :collectionId AND entry_id = :entryId",
    )
    abstract suspend fun setItemPosition(
        collectionId: Long,
        entryId: String,
        position: Int,
    )

    @Query("UPDATE collection_item SET note = :note WHERE collection_id = :collectionId AND entry_id = :entryId")
    abstract suspend fun setItemNote(
        collectionId: Long,
        entryId: String,
        note: String?,
    )

    /** Appends a collection named [name] after the existing ones; returns its id. */
    @Transaction
    open suspend fun createCollection(
        name: String,
        now: Long,
    ): Long =
        insertCollection(
            CollectionEntity(name = name, position = nextCollectionPosition(), createdAt = now, updatedAt = now),
        )

    /** Appends [entryId] to the collection; `false` when the collection is unknown or already has it. */
    @Transaction
    open suspend fun addItem(
        collectionId: Long,
        entryId: String,
        now: Long,
    ): Boolean {
        if (collectionExists(collectionId) == 0) return false
        val item =
            CollectionItemEntity(
                collectionId = collectionId,
                entryId = entryId,
                position = nextItemPosition(collectionId),
                note = null,
                addedAt = now,
            )
        if (insertItem(item) == -1L) return false
        touchCollection(collectionId, now)
        return true
    }

    /** Removes [entryId] from the collection and closes the gap in the positions. */
    @Transaction
    open suspend fun removeItem(
        collectionId: Long,
        entryId: String,
        now: Long,
    ) {
        if (deleteItem(collectionId, entryId) == 0) return
        renumberItems(collectionId, itemIds(collectionId))
        touchCollection(collectionId, now)
    }

    /**
     * Applies [orderedEntryIds] as the order of the collection. Ids that are not in the collection
     * are ignored; items that are not listed keep their relative order after the listed ones.
     */
    @Transaction
    open suspend fun reorderItems(
        collectionId: Long,
        orderedEntryIds: List<String>,
        now: Long,
    ) {
        val current = itemIds(collectionId)
        val members = current.toSet()
        val listed = orderedEntryIds.filter { it in members }.distinct()
        val unlisted = current.filter { it !in listed }
        renumberItems(collectionId, listed + unlisted)
        touchCollection(collectionId, now)
    }

    private suspend fun renumberItems(
        collectionId: Long,
        orderedEntryIds: List<String>,
    ) {
        orderedEntryIds.forEachIndexed { index, entryId -> setItemPosition(collectionId, entryId, index) }
    }
}
