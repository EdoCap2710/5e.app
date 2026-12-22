package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.user.CharacterDao
import io.github.edocap2710.fiveeapp.core.data.user.CharacterEntity
import io.github.edocap2710.fiveeapp.core.data.user.CharacterPortraitEntity
import io.github.edocap2710.fiveeapp.core.data.user.CharacterPortraitRow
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
import org.junit.Assert.assertNotEquals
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
    fun theLogAndTheProfileChangeApart() =
        runTest {
            val id = repository.create("Elminster", log, names, CharacterProfile(age = "1300"))
            val longer = log + Decision.ChooseBackground("background:sage|xphb")

            repository.update(id, "Elminster", longer, names)
            assertEquals(
                "1300",
                repository
                    .character(id)
                    .first()
                    ?.profile
                    ?.age,
            )

            repository.updateProfile(id, CharacterProfile(eyes = "Blue"))
            val saved = repository.character(id).first()
            assertEquals(CharacterProfile(eyes = "Blue"), saved?.profile)
            assertEquals(longer, saved?.log)
            assertEquals(names, saved?.names)
        }

    @Test
    fun spentUsesOutliveTheOtherChanges() =
        runTest {
            val id = repository.create("Elminster", log, names)

            repository.updateSpent(id) { it + ("slots:1" to 2) }
            repository.update(id, "Elminster", log + Decision.ChooseBackground("background:sage|xphb"), names)
            repository.updateProfile(id, CharacterProfile(eyes = "Blue"))
            repository.updateSpent(id) { it + ("slots:2" to 1) }
            repository.restore(checkNotNull(repository.delete(id)))

            assertEquals(mapOf("slots:1" to 2, "slots:2" to 1), repository.character(id).first()?.spent)
        }

    @Test
    fun aPortraitIsKeptReplacedAndRemoved() =
        runTest {
            val id = repository.create("Elminster", log, names, portrait = portrait(1))
            val first =
                repository
                    .characters()
                    .first()
                    .single()
                    .portrait
            assertEquals(portrait(1), repository.portrait(id))

            repository.setPortrait(id, portrait(2))
            val second = repository.character(id).first()?.portrait
            assertEquals(portrait(2), repository.portrait(id))
            assertNotEquals("the same reference would show the cached picture", first, second)

            repository.setPortrait(id, null)
            assertNull(repository.character(id).first()?.portrait)
            assertNull(repository.portrait(id))
        }

    @Test
    fun aMissingCharacterTakesNoPortraitAndNoProfile() =
        runTest {
            repository.setPortrait(9, portrait(1))
            repository.updateProfile(9, CharacterProfile(age = "30"))

            assertNull(repository.portrait(9))
            assertNull(repository.character(9).first())
        }

    @Test
    fun aRestoredCharacterHasItsProfileAndPortraitAgain() =
        runTest {
            val id = repository.create("Elminster", log, names, CharacterProfile(age = "1300"), portrait(1))

            val deleted = checkNotNull(repository.delete(id))
            assertNull(repository.portrait(id))
            repository.restore(deleted)

            assertEquals(deleted, repository.character(id).first())
            assertEquals(portrait(1), repository.portrait(id))
        }

    private fun portrait(content: Int) = Portrait(byteArrayOf(content.toByte()))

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
        portraits.value -= id
    }

    private val portraits = MutableStateFlow<Map<Long, CharacterPortraitEntity>>(emptyMap())

    override fun observePortraits(): Flow<List<CharacterPortraitRow>> =
        portraits.map { all -> all.values.map { CharacterPortraitRow(it.characterId, it.changedAt) } }

    override suspend fun portrait(characterId: Long): CharacterPortraitEntity? = portraits.value[characterId]

    override suspend fun insertPortrait(portrait: CharacterPortraitEntity) {
        portraits.value += portrait.characterId to portrait
    }

    override suspend fun deletePortrait(characterId: Long) {
        portraits.value -= characterId
    }
}
