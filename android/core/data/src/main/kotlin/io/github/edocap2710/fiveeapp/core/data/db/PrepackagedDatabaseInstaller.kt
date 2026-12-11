package io.github.edocap2710.fiveeapp.core.data.db

import io.github.edocap2710.fiveeapp.core.data.update.Decompressor
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * The content database bundled in the APK: `assets/databases/5e.sqlite.zst`, zstd-compressed, and
 * `5e.sqlite.build_id` (contract §8.2).
 */
internal interface BundledDatabase {
    /** The bundled `build_id` (contract §8.2), or `null` when the file is absent or not a number. */
    fun buildId(): Long?

    /** Opens the bundled file as stored (compressed), or returns `null` when the APK carries none. */
    fun open(): InputStream?
}

/** What a content database file says about itself (`PRAGMA user_version` and `meta`). */
internal data class InstalledDatabaseInfo(
    val schemaVersion: Int,
    val buildId: Long?,
    /** `meta.schema_version`, `null` when absent or not a number. */
    val metaSchemaVersion: Int? = null,
    /** `meta.data_version`, `null` when absent. */
    val dataVersion: String? = null,
)

/**
 * Puts the newest usable content database into [target] before Room opens it (contract §8.2).
 *
 * Three copies can compete: the installed file, a downloaded update waiting in [staged] (written by
 * the data updater, already verified), and the database bundled in the APK. The highest `build_id`
 * wins:
 *
 * - a staged file of the right schema whose `build_id` beats the installed one and is not older than
 *   the bundled one is moved into place (a rename, no copy); otherwise it is obsolete and deleted;
 * - with no usable installed file (missing, unreadable, another schema version) the bundled copy is
 *   installed;
 * - otherwise the bundled copy replaces the installed one only when its `build_id` is greater (Room
 *   copies an asset only when no file exists, so an app update with newer data needs this).
 *
 * The bundled copy is streamed through [decompressor] into a temporary file next to [target], which
 * is then moved over it in one atomic rename, so a crash or a decoding error mid-copy leaves the
 * previous database intact. [inspect] reads a database file and returns `null` when it cannot
 * (corrupt file, no `meta` table).
 */
internal class PrepackagedDatabaseInstaller(
    private val bundled: BundledDatabase,
    private val decompressor: Decompressor,
    private val target: File,
    private val inspect: (File) -> InstalledDatabaseInfo?,
    private val staged: File? = null,
    private val schemaVersion: Int = SCHEMA_VERSION,
) {
    enum class Result {
        /** The bundled database was copied into place. */
        Installed,

        /** A downloaded update was moved into place. */
        AppliedUpdate,

        /** The installed database is current and usable. */
        Kept,

        /** No usable database: nothing installed and nothing bundled. The app shows an empty state. */
        Missing,
    }

    fun installIfNeeded(): Result {
        val installed = usableInfo(target)
        val bundledBuildId = bundled.buildId()
        val stagedBuildId = staged?.let(::usableInfo)?.buildId
        if (staged != null && stagedBuildId != null && installed.isOlderThan(stagedBuildId) &&
            (bundledBuildId == null || stagedBuildId >= bundledBuildId)
        ) {
            moveIntoPlace(staged)
            return Result.AppliedUpdate
        }
        staged?.let(::deleteWithSideFiles)
        val replace =
            when {
                installed == null -> true
                bundledBuildId == null -> false
                else -> installed.isOlderThan(bundledBuildId)
            }
        if (!replace) return Result.Kept
        val input = bundled.open() ?: return if (installed != null) Result.Kept else Result.Missing
        input.use { decompressor.decompress(it).use(::copyIntoPlace) }
        return Result.Installed
    }

    /**
     * The highest `build_id` among the installed, staged and bundled databases of this schema: what
     * the app runs, or will run after the next start. A download must be newer than this.
     */
    fun currentBuildId(): Long? =
        listOfNotNull(
            usableInfo(target)?.buildId,
            staged?.let(::usableInfo)?.buildId,
            bundled.buildId(),
        ).maxOrNull()

    private fun usableInfo(file: File): InstalledDatabaseInfo? =
        if (file.exists()) inspect(file)?.takeIf { it.schemaVersion == schemaVersion } else null

    /** `true` when [buildId] is newer than this database; a database without a `build_id` is the oldest. */
    private fun InstalledDatabaseInfo?.isOlderThan(buildId: Long): Boolean {
        val own = this?.buildId ?: return true
        return buildId > own
    }

    private fun copyIntoPlace(input: InputStream) {
        val directory = target.absoluteFile.parentFile ?: error("No parent directory for $target")
        directory.mkdirs()
        val temporary = File(directory, "${target.name}$TEMPORARY_SUFFIX")
        try {
            FileOutputStream(temporary).use { output ->
                input.copyTo(output, COPY_BUFFER_BYTES)
                output.fd.sync()
            }
        } catch (e: IOException) {
            temporary.delete()
            throw e
        }
        moveIntoPlace(temporary)
    }

    private fun moveIntoPlace(source: File) {
        // A journal left by the old file would be replayed onto the new one: remove it first.
        deleteSideFiles(target)
        deleteSideFiles(source)
        Files.move(
            source.toPath(),
            target.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private companion object {
        const val TEMPORARY_SUFFIX = ".installing"

        /** Large enough that the JNI zstd stream is not called once per 8 KiB. */
        const val COPY_BUFFER_BYTES = 256 * 1024
    }
}

/** Journal files SQLite may keep next to a database file, and the `.lck` lock file of Room 3. */
internal val SQLITE_SIDE_FILE_SUFFIXES = listOf("-wal", "-shm", "-journal", ".lck")

/** Deletes the SQLite journal and Room lock files next to [file], not the file itself. */
internal fun deleteSideFiles(file: File) {
    SQLITE_SIDE_FILE_SUFFIXES.forEach { File(file.path + it).delete() }
}

/** Deletes [file] and its side files. */
internal fun deleteWithSideFiles(file: File) {
    file.delete()
    deleteSideFiles(file)
}
