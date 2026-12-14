package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.user.CharacterDao
import io.github.edocap2710.fiveeapp.core.data.user.CharacterEntity
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * A saved character. [log] is null when the stored document cannot be read by this app version (written
 * by a newer one); such a character is listed but cannot be opened.
 */
data class SavedCharacter(
    val id: Long,
    val name: String,
    val log: CharacterLog?,
    /** Names of the entries the log refers to, as when the character was last saved. */
    val names: Map<EntryId, String>,
    /** Epoch milliseconds. */
    val createdAt: Long,
    /** Epoch milliseconds. */
    val updatedAt: Long,
)

/**
 * The user's characters, stored in the user database (with favorites and collections, so content updates
 * never touch them) as their decision logs. All functions are main-safe; the flows re-emit on every change.
 */
interface CharacterRepository {
    /** Most recently changed first. */
    fun characters(): Flow<List<SavedCharacter>>

    fun character(id: Long): Flow<SavedCharacter?>

    /** Saves a new character; returns its id. */
    suspend fun create(
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    ): Long

    /** Replaces the name and log of the character [id]. */
    suspend fun update(
        id: Long,
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    )

    suspend fun rename(
        id: Long,
        name: String,
    )

    /** Deletes the character [id] and returns it, to [restore] it on undo. */
    suspend fun delete(id: Long): SavedCharacter?

    /** Puts a deleted character back with its id and dates. */
    suspend fun restore(character: SavedCharacter)
}

internal class RoomCharacterRepository(
    private val dao: CharacterDao,
    private val clock: () -> Long = System::currentTimeMillis,
) : CharacterRepository {
    /** The stored documents of deleted characters, so a restore writes back exactly what was there. */
    private val deletedDocuments = mutableMapOf<Long, String>()

    override fun characters(): Flow<List<SavedCharacter>> =
        dao.observeAll().map { rows -> rows.map { it.toCharacter() } }

    override fun character(id: Long): Flow<SavedCharacter?> = dao.observe(id).map { it?.toCharacter() }

    override suspend fun create(
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    ): Long {
        val now = clock()
        return dao.insert(
            CharacterEntity(
                name = name.trim(),
                document = CharacterDocument.of(log, names).encode(),
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    override suspend fun update(
        id: Long,
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    ) {
        dao.update(id, name.trim(), CharacterDocument.of(log, names).encode(), clock())
    }

    override suspend fun rename(
        id: Long,
        name: String,
    ) {
        dao.rename(id, name.trim(), clock())
    }

    override suspend fun delete(id: Long): SavedCharacter? {
        val entity = dao.get(id) ?: return null
        dao.delete(id)
        deletedDocuments[id] = entity.document
        return entity.toCharacter()
    }

    override suspend fun restore(character: SavedCharacter) {
        val document =
            deletedDocuments.remove(character.id)
                ?: character.log?.let { CharacterDocument.of(it, character.names).encode() }
                ?: return
        dao.insert(CharacterEntity(character.id, character.name, document, character.createdAt, character.updatedAt))
    }

    private fun CharacterEntity.toCharacter(): SavedCharacter {
        val document = CharacterDocument.decode(document)
        return SavedCharacter(
            id = id,
            name = name,
            log = document?.toLog(),
            names = document?.names.orEmpty().mapKeys { EntryId(it.key) },
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }
}
