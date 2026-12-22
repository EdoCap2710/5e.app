package io.github.edocap2710.fiveeapp.core.data.character

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/** A new character the player has not saved yet. */
@Serializable
data class CharacterDraft(
    /** Names the draft, and its roleplay details among the [DetailsDrafts]. */
    val key: String,
    /** Empty until the player writes it. */
    val name: String,
    val document: CharacterDocument,
    /** The step of the builder it was left at. */
    val step: String,
)

/**
 * The new characters left in the builder. Each stays until the player saves or deletes it, unlike the saved state of
 * a screen, which ends with it. All functions are main-safe, and writes are applied in the order they are asked for.
 */
interface CharacterDrafts {
    /** Every draft that can be read, the last changed first. */
    fun drafts(): Flow<List<CharacterDraft>>

    suspend fun read(key: String): CharacterDraft?

    suspend fun write(draft: CharacterDraft)

    /** Deletes the draft [key] with its roleplay details. */
    suspend fun delete(key: String)
}

/** [CharacterDrafts] in [directory], one file each, with their roleplay details in [details]. */
internal class FileCharacterDrafts(
    private val directory: File,
    private val details: DetailsDrafts,
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : CharacterDrafts {
    private data class Kept(
        val draft: CharacterDraft,
        val changedAt: Long,
    )

    /** Null until the files are read. */
    private val kept = MutableStateFlow<Map<String, Kept>?>(null)
    private val mutex = Mutex()

    override fun drafts(): Flow<List<CharacterDraft>> =
        flow {
            mutex.withLock { load() }
            emitAll(
                kept.filterNotNull().map { all -> all.values.sortedByDescending { it.changedAt }.map { it.draft } },
            )
        }

    override suspend fun read(key: String): CharacterDraft? = mutex.withLock { load()[key]?.draft }

    override suspend fun write(draft: CharacterDraft) =
        mutex.withLock {
            val others = load()
            withContext(io) {
                try {
                    directory.mkdirs()
                    fileOf(draft.key).replaceWith(json.encodeToString(CharacterDraft.serializer(), draft).toByteArray())
                } catch (_: IOException) {
                    // No room left: the draft is still on the screen, and saving the character will tell.
                }
            }
            kept.value = others + (draft.key to Kept(draft, clock()))
        }

    override suspend fun delete(key: String) =
        mutex.withLock {
            val others = load()
            withContext(io) { fileOf(key).delete() }
            details.delete(key)
            kept.value = others - key
        }

    private suspend fun load(): Map<String, Kept> =
        kept.value ?: withContext(io) {
            directory
                .listFiles()
                .orEmpty()
                .filter { it.extension == EXTENSION }
                .mapNotNull { file -> decode(file)?.let { it.key to Kept(it, file.lastModified()) } }
                .toMap()
        }.also { kept.value = it }

    /** Null for a broken file, and for one of a newer version of the app, which stays for when it is back. */
    private fun decode(file: File): CharacterDraft? =
        try {
            json
                .decodeFromString(CharacterDraft.serializer(), file.readText())
                .takeIf { it.document.version <= CharacterDocument.CURRENT_VERSION }
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun fileOf(key: String) = fileOf(directory, key)

    companion object {
        private const val EXTENSION = "json"

        /** The file of the draft [key] in [directory]. */
        fun fileOf(
            directory: File,
            key: String,
        ) = File(directory, "$key.$EXTENSION")

        private val json =
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = false
                classDiscriminator = "type"
            }
    }
}

/** Never leaves half a file: the app can be closed at any moment. */
internal fun File.replaceWith(bytes: ByteArray) {
    val next = File(parentFile, "$name.tmp")
    next.writeBytes(bytes)
    if (!next.renameTo(this)) throw IOException("cannot write $this")
}
