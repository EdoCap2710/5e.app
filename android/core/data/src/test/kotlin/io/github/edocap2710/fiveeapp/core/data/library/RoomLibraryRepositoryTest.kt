package io.github.edocap2710.fiveeapp.core.data.library

import io.github.edocap2710.fiveeapp.core.data.db.EntrySummaryRow
import io.github.edocap2710.fiveeapp.core.data.user.CollectionEntity
import io.github.edocap2710.fiveeapp.core.data.user.CollectionItemEntity
import io.github.edocap2710.fiveeapp.core.data.user.CollectionRow
import io.github.edocap2710.fiveeapp.core.data.user.FavoriteEntity
import io.github.edocap2710.fiveeapp.core.data.user.UserDao
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomLibraryRepositoryTest {
    private val dao = FakeUserDao()
    private var now = 1_000L
    private var installed = mutableMapOf("spell:fireball|xphb" to "Fireball", "spell:shield|xphb" to "Shield")
    private val lookupCalls = mutableListOf<List<String>>()
    private val repository =
        RoomLibraryRepository(
            dao = dao,
            lookup = { ids ->
                lookupCalls += ids
                ids.mapNotNull { id -> installed[id]?.let { row(id, it) } }
            },
            clock = { now },
        )

    private val fireball = EntryId("spell:fireball|xphb")
    private val shield = EntryId("spell:shield|xphb")
    private val gone = EntryId("spell:removed|xphb")

    @Test
    fun favoritesAreNewestFirstAndResolved() =
        runTest {
            repository.setFavorite(fireball, true)
            now = 2_000
            repository.setFavorite(shield, true)

            val items = repository.favorites().first()

            assertEquals(listOf(shield, fireball), items.map { it.entryId })
            assertEquals("Shield", items[0].entry?.name)
            assertEquals(Kind.Spell, items[0].entry?.kind)
        }

    @Test
    fun favoriteWhoseEntryDisappearedIsKeptAsUnavailable() =
        runTest {
            repository.setFavorite(gone, true)

            val item = repository.favorites().first().single()

            assertEquals(gone, item.entryId)
            assertNull(item.entry)
            assertFalse(item.isAvailable)
        }

    @Test
    fun starringTwiceKeepsTheFirstTimeAndUnstarringRemoves() =
        runTest {
            repository.setFavorite(fireball, true)
            now = 5_000
            repository.setFavorite(fireball, true)
            assertEquals(
                1_000L,
                repository
                    .favorites()
                    .first()
                    .single()
                    .addedAt,
            )
            assertTrue(repository.isFavorite(fireball).first())

            repository.setFavorite(fireball, false)

            assertTrue(repository.favorites().first().isEmpty())
            assertFalse(repository.isFavorite(fireball).first())
        }

    @Test
    fun restoringAFavoriteKeepsItsOriginalPlace() =
        runTest {
            repository.setFavorite(fireball, true)
            now = 2_000
            repository.setFavorite(shield, true)
            repository.setFavorite(fireball, false)
            now = 9_000

            repository.restoreFavorite(fireball, addedAt = 1_000)

            val items = repository.favorites().first()
            assertEquals(listOf(shield, fireball), items.map { it.entryId })
            assertEquals(1_000L, items.last().addedAt)
        }

    @Test
    fun favoritesWithoutAnyIdDoNotQueryTheContentDatabase() =
        runTest {
            repository.favorites().first()

            assertTrue(lookupCalls.isEmpty())
        }

    @Test
    fun lookupIsChunkedForLongLists() =
        runTest {
            (1..1_001).forEach { repository.setFavorite(EntryId("spell:s$it|x"), true) }

            repository.favorites().first()

            assertEquals(listOf(500, 500, 1), lookupCalls.map { it.size })
        }

    @Test
    fun createCollectionTrimsAppendsAndRejectsBlankNames() =
        runTest {
            assertNull(repository.createCollection("   "))
            val first = repository.createCollection("  My warlock ")!!
            now = 2_000
            val second = repository.createCollection("Wizard")!!

            val collections = repository.collections().first()

            assertEquals(listOf(first, second), collections.map { it.id })
            assertEquals(listOf("My warlock", "Wizard"), collections.map { it.name })
            assertEquals(1_000L, collections[0].createdAt)
        }

    @Test
    fun renameKeepsTheCreationTimeAndIgnoresBlank() =
        runTest {
            val id = repository.createCollection("Old")!!
            now = 3_000

            repository.renameCollection(id, "  ")
            repository.renameCollection(id, "New")

            val collection = repository.collections().first().single()
            assertEquals("New", collection.name)
            assertEquals(1_000L, collection.createdAt)
            assertEquals(3_000L, collection.updatedAt)
        }

    @Test
    fun itemsKeepInsertionOrderAndIgnoreDuplicates() =
        runTest {
            val id = repository.createCollection("Spells")!!

            repository.addToCollection(id, shield)
            repository.addToCollection(id, fireball)
            repository.addToCollection(id, shield)

            val detail = repository.collection(id).first()!!
            assertEquals(listOf(shield, fireball), detail.items.map { it.entryId })
            assertEquals(
                2,
                repository
                    .collections()
                    .first()
                    .single()
                    .itemCount,
            )
        }

    @Test
    fun addingToAnUnknownCollectionDoesNothing() =
        runTest {
            repository.addToCollection(42, fireball)

            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun reorderAppliesTheGivenOrderAndKeepsUnlistedItemsAtTheEnd() =
        runTest {
            val id = repository.createCollection("Spells")!!
            listOf("a", "b", "c", "d").forEach { repository.addToCollection(id, EntryId("spell:$it|x")) }

            repository.reorderCollection(id, listOf("c", "a", "zzz").map { EntryId("spell:$it|x") })

            val order =
                repository
                    .collection(id)
                    .first()!!
                    .items
                    .map { it.entryId.value }
            assertEquals(listOf("spell:c|x", "spell:a|x", "spell:b|x", "spell:d|x"), order)
        }

    @Test
    fun removingAnItemClosesTheGap() =
        runTest {
            val id = repository.createCollection("Spells")!!
            listOf("a", "b", "c").forEach { repository.addToCollection(id, EntryId("spell:$it|x")) }

            repository.removeFromCollection(id, EntryId("spell:b|x"))
            repository.addToCollection(id, EntryId("spell:d|x"))

            assertEquals(
                listOf("spell:a|x" to 0, "spell:c|x" to 1, "spell:d|x" to 2),
                dao.items.value
                    .map { it.entryId to it.position }
                    .sortedBy { it.second },
            )
        }

    @Test
    fun collectionKeepsUnavailableItemsAndNotes() =
        runTest {
            val id = repository.createCollection("Spells")!!
            repository.addToCollection(id, gone)
            repository.setItemNote(id, gone, "  was great ")

            val item =
                repository
                    .collection(id)
                    .first()!!
                    .items
                    .single()

            assertEquals(gone, item.entryId)
            assertNull(item.entry)
            assertEquals("was great", item.note)
        }

    @Test
    fun blankNoteClearsIt() =
        runTest {
            val id = repository.createCollection("Spells")!!
            repository.addToCollection(id, fireball)
            repository.setItemNote(id, fireball, "keep")

            repository.setItemNote(id, fireball, "  ")

            assertNull(
                repository
                    .collection(id)
                    .first()!!
                    .items
                    .single()
                    .note,
            )
        }

    @Test
    fun deletingACollectionRemovesItsItemsAndEmitsNull() =
        runTest {
            val id = repository.createCollection("Spells")!!
            repository.addToCollection(id, fireball)

            repository.deleteCollection(id)

            assertNull(repository.collection(id).first())
            assertTrue(repository.collections().first().isEmpty())
            assertTrue(dao.items.value.isEmpty())
        }

    @Test
    fun collectionsContainingListsOnlyTheCollectionsWithTheEntry() =
        runTest {
            val a = repository.createCollection("A")!!
            val b = repository.createCollection("B")!!
            repository.addToCollection(a, fireball)
            repository.addToCollection(b, shield)

            assertEquals(setOf(a), repository.collectionsContaining(fireball).first())
        }

    @Test
    fun entryReturningAfterAContentUpdateResolvesAgain() =
        runTest {
            repository.setFavorite(gone, true)
            assertNull(
                repository
                    .favorites()
                    .first()
                    .single()
                    .entry,
            )

            installed["spell:removed|xphb"] = "Back again"

            assertEquals(
                "Back again",
                repository
                    .favorites()
                    .first()
                    .single()
                    .entry
                    ?.name,
            )
        }

    private fun row(
        id: String,
        name: String,
    ) = EntrySummaryRow(id = id, kind = "spell", name = name, source = "XPHB", subtitle = null)
}

/** In-memory [UserDao]: implements the primitive queries only, so the `@Transaction` logic of the base class is exercised. */
private class FakeUserDao : UserDao() {
    val favorites = MutableStateFlow<List<FavoriteEntity>>(emptyList())
    val collections = MutableStateFlow<List<CollectionEntity>>(emptyList())
    val items = MutableStateFlow<List<CollectionItemEntity>>(emptyList())
    private var nextId = 1L

    override fun observeFavorites(): Flow<List<FavoriteEntity>> =
        favorites.map { list ->
            list.sortedWith(compareByDescending<FavoriteEntity> { it.addedAt }.thenBy { it.entryId })
        }

    override fun observeIsFavorite(entryId: String): Flow<Boolean> =
        favorites.map { list ->
            list.any {
                it.entryId ==
                    entryId
            }
        }

    override suspend fun insertFavorite(favorite: FavoriteEntity) {
        if (favorites.value.none { it.entryId == favorite.entryId }) favorites.value += favorite
    }

    override suspend fun deleteFavorite(entryId: String) {
        favorites.value = favorites.value.filterNot { it.entryId == entryId }
    }

    override fun observeCollections(): Flow<List<CollectionRow>> =
        combine(collections, items) { collections, items ->
            collections.sortedWith(compareBy({ it.position }, { it.id })).map { c ->
                CollectionRow(
                    c.id,
                    c.name,
                    c.position,
                    c.createdAt,
                    c.updatedAt,
                    items.count { it.collectionId == c.id },
                )
            }
        }

    override fun observeCollection(id: Long): Flow<CollectionEntity?> =
        collections.map { list ->
            list.firstOrNull {
                it.id ==
                    id
            }
        }

    override fun observeItems(collectionId: Long): Flow<List<CollectionItemEntity>> =
        items.map { list ->
            list.filter { it.collectionId == collectionId }.sortedWith(compareBy({ it.position }, { it.entryId }))
        }

    override fun observeCollectionIdsContaining(entryId: String): Flow<List<Long>> =
        items.map { list -> list.filter { it.entryId == entryId }.map { it.collectionId } }

    override suspend fun insertCollection(collection: CollectionEntity): Long {
        val id = nextId++
        collections.value += collection.copy(id = id)
        return id
    }

    override suspend fun nextCollectionPosition(): Int = (collections.value.maxOfOrNull { it.position } ?: -1) + 1

    override suspend fun renameCollection(
        id: Long,
        name: String,
        now: Long,
    ) {
        collections.value = collections.value.map { if (it.id == id) it.copy(name = name, updatedAt = now) else it }
    }

    override suspend fun touchCollection(
        id: Long,
        now: Long,
    ) {
        collections.value = collections.value.map { if (it.id == id) it.copy(updatedAt = now) else it }
    }

    override suspend fun deleteCollection(id: Long) {
        collections.value = collections.value.filterNot { it.id == id }
        items.value = items.value.filterNot { it.collectionId == id }
    }

    override suspend fun collectionExists(id: Long): Int = collections.value.count { it.id == id }

    override suspend fun insertItem(item: CollectionItemEntity): Long {
        if (items.value.any { it.collectionId == item.collectionId && it.entryId == item.entryId }) return -1
        items.value += item
        return items.value.size.toLong()
    }

    override suspend fun nextItemPosition(collectionId: Long): Int =
        (items.value.filter { it.collectionId == collectionId }.maxOfOrNull { it.position } ?: -1) + 1

    override suspend fun deleteItem(
        collectionId: Long,
        entryId: String,
    ): Int {
        val before = items.value.size
        items.value = items.value.filterNot { it.collectionId == collectionId && it.entryId == entryId }
        return before - items.value.size
    }

    override suspend fun itemIds(collectionId: Long): List<String> =
        items.value
            .filter { it.collectionId == collectionId }
            .sortedWith(compareBy({ it.position }, { it.entryId }))
            .map { it.entryId }

    override suspend fun setItemPosition(
        collectionId: Long,
        entryId: String,
        position: Int,
    ) {
        items.value =
            items.value.map {
                if (it.collectionId == collectionId && it.entryId == entryId) it.copy(position = position) else it
            }
    }

    override suspend fun setItemNote(
        collectionId: Long,
        entryId: String,
        note: String?,
    ) {
        items.value =
            items.value.map {
                if (it.collectionId == collectionId && it.entryId == entryId) it.copy(note = note) else it
            }
    }
}
