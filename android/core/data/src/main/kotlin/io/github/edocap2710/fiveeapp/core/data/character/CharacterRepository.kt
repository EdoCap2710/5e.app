package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.user.CharacterDao
import io.github.edocap2710.fiveeapp.core.data.user.CharacterEntity
import io.github.edocap2710.fiveeapp.core.data.user.CharacterPortraitEntity
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    val profile: CharacterProfile = CharacterProfile(),
    /** Null without a portrait; see [CharacterRepository.portrait]. */
    val portrait: PortraitRef? = null,
    /** Uses spent since the last rest, by the key of the resource. */
    val spent: Map<String, Int> = emptyMap(),
)

/**
 * The user's characters, stored in the user database (with favorites and collections, so content updates
 * never touch them) as their decision logs, profiles and portraits. All functions are main-safe; the flows re-emit
 * on every change.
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
        profile: CharacterProfile = CharacterProfile(),
        portrait: Portrait? = null,
    ): Long

    /** Replaces the name and log of the character [id]; its profile, portrait and spent uses stay. */
    suspend fun update(
        id: Long,
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    )

    /** Replaces the profile of the character [id]; the rest stays. */
    suspend fun updateProfile(
        id: Long,
        profile: CharacterProfile,
    )

    /** Replaces the spent uses of the character [id] with what [change] makes of them; the rest stays. */
    suspend fun updateSpent(
        id: Long,
        change: (Map<String, Int>) -> Map<String, Int>,
    )

    suspend fun portrait(id: Long): Portrait?

    /** Replaces the portrait of the character [id], or removes it. */
    suspend fun setPortrait(
        id: Long,
        portrait: Portrait?,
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
    /** The stored data of deleted characters, so a restore writes back exactly what was there. */
    private val deleted = mutableMapOf<Long, Deleted>()

    private class Deleted(
        val document: String,
        val portrait: Portrait?,
    )

    /** The log and the profile share a document and change apart: one change at a time, so neither undoes the other. */
    private val changes = Mutex()

    override fun characters(): Flow<List<SavedCharacter>> =
        dao.observeAll().combine(dao.observePortraits()) { rows, portraits ->
            val refs = portraits.associate { it.characterId to PortraitRef(it.characterId, it.changedAt) }
            rows.map { it.toCharacter(refs[it.id]) }
        }

    override fun character(id: Long): Flow<SavedCharacter?> =
        dao.observe(id).combine(dao.observePortraits()) { row, portraits ->
            row?.toCharacter(portraits.firstOrNull { it.characterId == id }?.let { PortraitRef(id, it.changedAt) })
        }

    override suspend fun create(
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
        profile: CharacterProfile,
        portrait: Portrait?,
    ): Long {
        val now = clock()
        val character =
            CharacterEntity(
                name = name.trim(),
                document = CharacterDocument.of(log, names, profile).encode(),
                createdAt = now,
                updatedAt = now,
            )
        return dao.insert(character, portrait?.jpeg, now)
    }

    override suspend fun update(
        id: Long,
        name: String,
        log: CharacterLog,
        names: Map<EntryId, String>,
    ) = change(id) { _, document ->
        val changed = CharacterDocument.of(log, names, document.profile).copy(spent = document.spent)
        dao.update(id, name.trim(), changed.encode(), clock())
    }

    override suspend fun updateProfile(
        id: Long,
        profile: CharacterProfile,
    ) = change(id) { row, document ->
        if (document.profile != profile) {
            val changed = document.copy(version = CharacterDocument.CURRENT_VERSION, profile = profile)
            dao.update(id, row.name, changed.encode(), clock())
        }
    }

    override suspend fun updateSpent(
        id: Long,
        change: (Map<String, Int>) -> Map<String, Int>,
    ) = change(id) { row, document ->
        val spent = change(document.spent)
        if (spent != document.spent) dao.update(id, row.name, document.copy(spent = spent).encode(), clock())
    }

    /** Runs [write] on the character [id] as it is stored; nothing happens when it is gone or of a newer version. */
    private suspend fun change(
        id: Long,
        write: suspend (CharacterEntity, CharacterDocument) -> Unit,
    ) = changes.withLock {
        val row = dao.get(id) ?: return@withLock
        val document = CharacterDocument.decode(row.document) ?: return@withLock
        write(row, document)
    }

    override suspend fun portrait(id: Long): Portrait? = dao.portrait(id)?.let { Portrait(it.image) }

    override suspend fun setPortrait(
        id: Long,
        portrait: Portrait?,
    ) = changes.withLock {
        val current = dao.portrait(id)
        when {
            portrait == null -> {
                dao.deletePortrait(id)
            }

            // The character may have been deleted while the picture was being made.
            dao.get(id) != null && (current == null || !current.image.contentEquals(portrait.jpeg)) -> {
                // Two changes in the same millisecond still need references that differ.
                val changedAt = maxOf(clock(), (current?.changedAt ?: 0) + 1)
                dao.insertPortrait(CharacterPortraitEntity(id, portrait.jpeg, changedAt))
            }
        }
    }

    override suspend fun rename(
        id: Long,
        name: String,
    ) = changes.withLock { dao.rename(id, name.trim(), clock()) }

    override suspend fun delete(id: Long): SavedCharacter? =
        changes.withLock {
            val entity = dao.get(id) ?: return@withLock null
            val portrait = dao.portrait(id)
            dao.delete(id)
            deleted[id] = Deleted(entity.document, portrait?.let { Portrait(it.image) })
            entity.toCharacter(portrait?.let { PortraitRef(id, it.changedAt) })
        }

    override suspend fun restore(character: SavedCharacter) {
        val stored = deleted.remove(character.id)
        val document =
            stored?.document
                ?: character.log
                    ?.let { CharacterDocument.of(it, character.names, character.profile).copy(spent = character.spent) }
                    ?.encode()
                ?: return
        dao.insert(
            CharacterEntity(character.id, character.name, document, character.createdAt, character.updatedAt),
            stored?.portrait?.jpeg,
            character.portrait?.changedAt ?: clock(),
        )
    }

    private fun CharacterEntity.toCharacter(portrait: PortraitRef?): SavedCharacter {
        val document = CharacterDocument.decode(document)
        return SavedCharacter(
            id = id,
            name = name,
            log = document?.toLog(),
            names = document?.names.orEmpty().mapKeys { EntryId(it.key) },
            createdAt = createdAt,
            updatedAt = updatedAt,
            profile = document?.profile ?: CharacterProfile(),
            spent = document?.spent.orEmpty(),
            portrait = portrait,
        )
    }
}
