package io.github.edocap2710.fiveeapp.core.data.character

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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

/** [DetailsDrafts] in [directory], which is private to the app and left out of backups. */
internal class FileDetailsDrafts(
    private val directory: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : DetailsDrafts {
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
        withContext(io) {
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
    }

    /** Never leaves half a file: the app can be closed at any moment. */
    private fun File.replaceWith(bytes: ByteArray) {
        val next = File(directory, "$name.tmp")
        next.writeBytes(bytes)
        if (!next.renameTo(this)) throw IOException("cannot write $this")
    }

    /** A builder that was left without saving says nothing: its draft goes once nobody can come back to it. */
    private fun removeForgotten() {
        val oldest = clock() - TimeUnit.DAYS.toMillis(KEPT_DAYS)
        directory
            .listFiles()
            .orEmpty()
            .filter { it.lastModified() < oldest }
            .forEach(File::delete)
    }

    override suspend fun delete(key: String) {
        withContext(io) {
            profileFile(key).delete()
            portraitFile(key).delete()
        }
    }

    private companion object {
        const val KEPT_DAYS = 30L
        val json = Json { ignoreUnknownKeys = true }
    }
}
