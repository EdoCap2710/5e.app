package io.github.edocap2710.fiveeapp.core.data.user

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The SQL of [UserDao] against a real Room database: ordering, cascade and the atomic operations. */
@RunWith(AndroidJUnit4::class)
class UserDaoTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: UserDatabase
    private lateinit var dao: UserDao

    @Before
    fun setUp() {
        database =
            Room
                .inMemoryDatabaseBuilder<UserDatabase>(context)
                .setDriver(BundledSQLiteDriver())
                .build()
        dao = database.userDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun favoritesAreNewestFirstAndInsertIsIdempotent() =
        runBlocking {
            dao.insertFavorite(FavoriteEntity("spell:a|x", addedAt = 1))
            dao.insertFavorite(FavoriteEntity("spell:b|x", addedAt = 2))
            dao.insertFavorite(FavoriteEntity("spell:a|x", addedAt = 3))

            assertEquals(listOf("spell:b|x", "spell:a|x"), dao.observeFavorites().first().map { it.entryId })
            assertEquals(
                1L,
                dao
                    .observeFavorites()
                    .first()
                    .last()
                    .addedAt,
            )
            assertTrue(dao.observeIsFavorite("spell:a|x").first())
            assertFalse(dao.observeIsFavorite("spell:zzz|x").first())

            dao.deleteFavorite("spell:a|x")
            assertFalse(dao.observeIsFavorite("spell:a|x").first())
        }

    @Test
    fun collectionsAreAppendedAndCountTheirItems() =
        runBlocking {
            val first = dao.createCollection("First", now = 10)
            val second = dao.createCollection("Second", now = 20)
            dao.addItem(second, "spell:a|x", now = 30)
            dao.addItem(second, "spell:b|x", now = 31)

            val rows = dao.observeCollections().first()

            assertEquals(listOf(first, second), rows.map { it.id })
            assertEquals(listOf(0, 1), rows.map { it.position })
            assertEquals(listOf(0, 2), rows.map { it.itemCount })
            assertEquals(31L, rows[1].updatedAt)
            assertEquals(20L, rows[1].createdAt)
        }

    @Test
    fun addItemAppendsOnceAndRejectsUnknownCollections() =
        runBlocking {
            val id = dao.createCollection("C", now = 1)

            assertTrue(dao.addItem(id, "spell:a|x", now = 2))
            assertFalse(dao.addItem(id, "spell:a|x", now = 3))
            assertFalse(dao.addItem(999, "spell:a|x", now = 4))

            assertEquals(listOf("spell:a|x"), dao.itemIds(id))
            assertEquals(
                2L,
                dao
                    .observeCollections()
                    .first()
                    .single()
                    .updatedAt,
            )
        }

    @Test
    fun sameEntryCanBeInSeveralCollections() =
        runBlocking {
            val a = dao.createCollection("A", now = 1)
            val b = dao.createCollection("B", now = 1)
            dao.addItem(a, "spell:x|x", now = 2)
            dao.addItem(b, "spell:x|x", now = 2)

            assertEquals(setOf(a, b), dao.observeCollectionIdsContaining("spell:x|x").first().toSet())
        }

    @Test
    fun reorderWritesTheNewOrder() =
        runBlocking {
            val id = dao.createCollection("C", now = 1)
            listOf("a", "b", "c").forEach { dao.addItem(id, "spell:$it|x", now = 2) }

            dao.reorderItems(id, listOf("spell:c|x", "spell:a|x", "spell:unknown|x"), now = 9)

            assertEquals(listOf("spell:c|x", "spell:a|x", "spell:b|x"), dao.observeItems(id).first().map { it.entryId })
            assertEquals(listOf(0, 1, 2), dao.observeItems(id).first().map { it.position })
            assertEquals(9L, dao.observeCollection(id).first()?.updatedAt)
        }

    @Test
    fun removeItemClosesTheGapAndNoteSurvivesReorder() =
        runBlocking {
            val id = dao.createCollection("C", now = 1)
            listOf("a", "b", "c").forEach { dao.addItem(id, "spell:$it|x", now = 2) }
            dao.setItemNote(id, "spell:c|x", "ritual")

            dao.removeItem(id, "spell:a|x", now = 5)
            dao.reorderItems(id, listOf("spell:c|x", "spell:b|x"), now = 6)

            val items = dao.observeItems(id).first()
            assertEquals(listOf("spell:c|x", "spell:b|x"), items.map { it.entryId })
            assertEquals(listOf(0, 1), items.map { it.position })
            assertEquals("ritual", items.first().note)
        }

    @Test
    fun deletingACollectionCascadesToItsItemsOnly() =
        runBlocking {
            val a = dao.createCollection("A", now = 1)
            val b = dao.createCollection("B", now = 1)
            dao.addItem(a, "spell:x|x", now = 2)
            dao.addItem(b, "spell:x|x", now = 2)
            dao.insertFavorite(FavoriteEntity("spell:x|x", addedAt = 1))

            dao.deleteCollection(a)

            assertTrue(dao.observeItems(a).first().isEmpty())
            assertEquals(listOf("spell:x|x"), dao.observeItems(b).first().map { it.entryId })
            assertEquals(null, dao.observeCollection(a).first())
            assertTrue(dao.observeIsFavorite("spell:x|x").first())
        }

    @Test
    fun deletedCollectionPositionsStayOrderedAndNewOnesGoLast() =
        runBlocking {
            val a = dao.createCollection("A", now = 1)
            val b = dao.createCollection("B", now = 1)
            dao.deleteCollection(a)
            val c = dao.createCollection("C", now = 2)

            assertEquals(listOf(b, c), dao.observeCollections().first().map { it.id })
        }
}
