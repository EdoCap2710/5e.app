package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.user.CharacterDao
import io.github.edocap2710.fiveeapp.core.data.user.CharacterEntity
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoomCharacterRepositoryTest {
    private val dao = FakeCharacterDao()
    private var now = 1_000L
    private val repository = RoomCharacterRepository(dao, clock = { now })
    private val log =
        CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel("class:wizard|xphb")))
    private val names = mapOf(EntryId("class:wizard|xphb") to "Wizard")

    @Test
    fun aCreatedCharacterIsListedWithItsLogAndNames() =
        runTest {
            val id = repository.create("  Elminster ", log, names)

            val saved = repository.characters().first().single()
            assertEquals(id, saved.id)
            assertEquals("Elminster", saved.name)
            assertEquals(log, saved.log)
            assertEquals(names, saved.names)
            assertEquals(1_000L, saved.createdAt)
        }

    @Test
    fun theMostRecentlyChangedCharacterComesFirst() =
        runTest {
            val first = repository.create("First", log, names)
            now = 2_000
            repository.create("Second", log, names)
            now = 3_000
            repository.rename(first, "First again")

            assertEquals(listOf("First again", "Second"), repository.characters().first().map { it.name })
        }

    @Test
    fun updatingReplacesTheLog() =
        runTest {
            val id = repository.create("Elminster", log, names)
            val longer = log + Decision.ChooseBackground("background:sage|xphb")

            now = 5_000
            repository.update(id, "Elminster", longer, names)

            val saved = repository.character(id).first()
            assertEquals(longer, saved?.log)
            assertEquals(5_000L, saved?.updatedAt)
        }

    @Test
    fun aDeletedCharacterCanBeRestoredWithItsIdAndDates() =
        runTest {
            val id = repository.create("Elminster", log, names)

            val deleted = repository.delete(id)
            assertEquals(emptyList<SavedCharacter>(), repository.characters().first())
            repository.restore(checkNotNull(deleted))

            assertEquals(deleted, repository.character(id).first())
        }

    @Test
    fun aDocumentOfANewerAppIsListedWithoutALog() =
        runTest {
            dao.insert(CharacterEntity(7, "From the future", """{"version":99,"edition":"2024"}""", 1, 1))

            val saved = repository.character(7).first()
            assertEquals("From the future", saved?.name)
            assertNull(saved?.log)
        }
}

/** In-memory [CharacterDao] with the ordering of the real queries. */
private class FakeCharacterDao : CharacterDao {
    private val rows = MutableStateFlow<Map<Long, CharacterEntity>>(emptyMap())
    private var nextId = 1L

    override fun observeAll(): Flow<List<CharacterEntity>> =
        rows.map { all ->
            all.values.sortedWith(compareByDescending<CharacterEntity> { it.updatedAt }.thenByDescending { it.id })
        }

    override fun observe(id: Long): Flow<CharacterEntity?> = rows.map { it[id] }

    override suspend fun get(id: Long): CharacterEntity? = rows.value[id]

    override suspend fun insert(character: CharacterEntity): Long {
        val id = if (character.id == 0L) nextId++ else character.id
        rows.value += id to character.copy(id = id)
        return id
    }

    override suspend fun update(
        id: Long,
        name: String,
        document: String,
        now: Long,
    ) {
        rows.value[id]?.let { rows.value += id to it.copy(name = name, document = document, updatedAt = now) }
    }

    override suspend fun rename(
        id: Long,
        name: String,
        now: Long,
    ) {
        rows.value[id]?.let { rows.value += id to it.copy(name = name, updatedAt = now) }
    }

    override suspend fun delete(id: Long) {
        rows.value -= id
    }
}
