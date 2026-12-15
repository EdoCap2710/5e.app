package io.github.edocap2710.fiveeapp.core.data.files

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Files that go between the app and the user: those picked with the system file picker (as content URIs) and those
 * the app makes for the user to save or share.
 */
interface UserFiles {
    /** The content of a picked file; null when it is gone. Blocking. */
    fun open(uri: String): InputStream?

    /** The text of a picked file; null when it cannot be read or is longer than [maxBytes]. */
    suspend fun readText(
        uri: String,
        maxBytes: Int,
    ): String?

    /** An empty file called [name], instead of any made before. */
    suspend fun create(name: String): File

    /** The file [name] as last made with [create], if it is still there. */
    suspend fun find(name: String): File?

    /** Copies [file] to the place picked by the user; false when it cannot be written. */
    suspend fun save(
        file: File,
        uri: String,
    ): Boolean

    /** The address under which another app can read [file], which must come from [create]. */
    fun shareUri(file: File): String

    companion object {
        private const val MAX_NAME_LENGTH = 80
        private val forbidden = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")

        /** A file name for something called [title], which may hold any character. */
        fun nameFor(
            title: String,
            extension: String,
        ): String {
            val name = title.replace(forbidden, " ").replace(Regex("\\s+"), " ").trim(' ', '.')
            return "${name.take(MAX_NAME_LENGTH).trim().ifEmpty { "Character" }}.$extension"
        }
    }
}

/** [UserFiles] over the content resolver; made files wait in the cache directory, where the system may clear them. */
internal class AndroidUserFiles(
    private val context: Context,
) : UserFiles {
    private val directory = File(context.cacheDir, "exports")

    override fun open(uri: String): InputStream? = context.contentResolver.openInputStream(Uri.parse(uri))

    override suspend fun readText(
        uri: String,
        maxBytes: Int,
    ): String? =
        withContext(Dispatchers.IO) {
            try {
                val bytes = open(uri)?.use { it.readAtMost(maxBytes + 1) }
                bytes?.takeIf { it.size <= maxBytes }?.toString(Charsets.UTF_8)
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }

    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val buffer = ByteArray(limit)
        var length = 0
        while (length < limit) {
            val count = read(buffer, length, limit - length)
            if (count < 0) break
            length += count
        }
        return buffer.copyOf(length)
    }

    override suspend fun create(name: String): File =
        withContext(Dispatchers.IO) {
            directory.deleteRecursively()
            directory.mkdirs()
            File(directory, name)
        }

    override suspend fun find(name: String): File? =
        withContext(Dispatchers.IO) { File(directory, name).takeIf(File::isFile) }

    override suspend fun save(
        file: File,
        uri: String,
    ): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val output = context.contentResolver.openOutputStream(Uri.parse(uri), "wt") ?: return@withContext false
                output.use { target -> file.inputStream().use { it.copyTo(target) } }
                true
            } catch (_: IOException) {
                false
            } catch (_: SecurityException) {
                false
            }
        }

    override fun shareUri(file: File): String =
        FileProvider.getUriForFile(context, "${context.packageName}.exports", file).toString()
}
