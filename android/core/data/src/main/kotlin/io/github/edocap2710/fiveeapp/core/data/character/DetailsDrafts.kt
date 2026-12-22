package io.github.edocap2710.fiveeapp.core.data.character

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** The details of a character that is not saved yet. */
data class DetailsDraft(
    val profile: CharacterProfile = CharacterProfile(),
    val portrait: Portrait? = null,
)

/**
 * Keeps the details written in the builder until the character is saved, so they are still there when the system
 * closes the app meanwhile. They are files because a backstory and a picture are too large for a saved state, which
 * holds their key instead. All functions are main-safe.
 */
interface DetailsDrafts {
    suspend fun read(key: String): DetailsDraft?

    suspend fun write(
        key: String,
        draft: DetailsDraft,
    )

    suspend fun delete(key: String)
}

/**
 * [DetailsDrafts] in [directory], which is private to the app and left out of backups. Those of a character still
 * [inUse] are never forgotten.
 */
internal class FileDetailsDrafts(
    private val directory: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val inUse: (String) -> Boolean = { false },
) : DetailsDrafts {
    /** One write at a time: a screen that goes away may write once more while the last one is still going. */
    private val mutex = Mutex()

    private fun profileFile(key: String) = File(directory, "$key.json")

    private fun portraitFile(key: String) = File(directory, "$key.jpg")

    override suspend fun read(key: String): DetailsDraft? =
        withContext(io) {
            try {
                val profile = json.decodeFromString(CharacterProfile.serializer(), profileFile(key).readText())
                DetailsDraft(profile, portraitFile(key).takeIf(File::isFile)?.let { Portrait(it.readBytes()) })
            } catch (_: IOException) {
                null
            } catch (_: SerializationException) {
                null
            }
        }

    override suspend fun write(
        key: String,
        draft: DetailsDraft,
    ) {
        mutex.withLock {
            withContext(io) { writeFiles(key, draft) }
        }
    }

    private fun writeFiles(
        key: String,
        draft: DetailsDraft,
    ) {
        try {
            directory.mkdirs()
            if (!profileFile(key).exists()) removeForgotten()
            if (draft.portrait == null) {
                portraitFile(key).delete()
            } else {
                portraitFile(key).replaceWith(draft.portrait.jpeg)
            }
            val text = json.encodeToString(CharacterProfile.serializer(), draft.profile)
            profileFile(key).replaceWith(text.toByteArray())
        } catch (_: IOException) {
            // No room left: the details are still on the screen, and saving the character will tell.
        }
    }

    /** Changes to a saved character that were left unsaved say nothing: they go once nobody can come back to them. */
    private fun removeForgotten() {
        val oldest = clock() - TimeUnit.DAYS.toMillis(KEPT_DAYS)
        directory
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < oldest && !inUse(it.name.substringBefore('.')) }
            .forEach(File::delete)
    }

    override suspend fun delete(key: String) {
        mutex.withLock {
            withContext(io) {
                profileFile(key).delete()
                portraitFile(key).delete()
            }
        }
    }

    private companion object {
        const val KEPT_DAYS = 30L
        val json = Json { ignoreUnknownKeys = true }
    }
}
