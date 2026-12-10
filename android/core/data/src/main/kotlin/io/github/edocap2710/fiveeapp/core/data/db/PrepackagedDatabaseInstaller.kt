package io.github.edocap2710.fiveeapp.core.data.db

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** The content database bundled in the APK (`assets/databases/5e.sqlite` + `.build_id`). */
internal interface BundledDatabase {
    /** The bundled `build_id` (contract §8.2), or `null` when the file is absent or not a number. */
    fun buildId(): Long?

    /** Opens the bundled database file, or returns `null` when the APK carries none. */
    fun open(): InputStream?
}

/** What the installed database says about itself (`PRAGMA user_version` and `meta.build_id`). */
internal data class InstalledDatabaseInfo(
    val schemaVersion: Int,
    val buildId: Long?,
)

/**
 * Installs the bundled database into [target] (contract §8.2).
 *
 * Room copies a prepackaged asset only when no database file exists, so an app update that bundles
 * a newer database with the same schema would never reach the user. This class decides at startup,
 * before Room opens the file, whether the bundled copy must replace the installed one:
 *
 * - no installed file, an unreadable one, or one of another schema version: install;
 * - otherwise install only when the bundled `build_id` is greater than the installed `meta.build_id`
 *   (a newer database downloaded later, phase 5, is kept).
 *
 * The copy is written next to [target] and moved over it in one atomic rename, so a crash mid-copy
 * leaves the previous database intact. [inspect] reads the installed file and returns `null` when it
 * cannot (corrupt file, no `meta` table).
 */
internal class PrepackagedDatabaseInstaller(
    private val bundled: BundledDatabase,
    private val target: File,
    private val inspect: (File) -> InstalledDatabaseInfo?,
    private val schemaVersion: Int = SCHEMA_VERSION,
) {
    enum class Result {
        /** The bundled database was copied into place. */
        Installed,

        /** The installed database is current and usable. */
        Kept,

        /** No usable database: nothing installed and nothing bundled. The app shows an empty state. */
        Missing,
    }

    fun installIfNeeded(): Result {
        val installed = if (target.exists()) inspect(target)?.takeIf { it.schemaVersion == schemaVersion } else null
        val installedUsable = installed != null
        val bundledBuildId = bundled.buildId()
        val installedBuildId = installed?.buildId
        val replace =
            when {
                installed == null -> true
                bundledBuildId == null -> false
                else -> installedBuildId == null || bundledBuildId > installedBuildId
            }
        if (!replace) return Result.Kept
        val input = bundled.open() ?: return if (installedUsable) Result.Kept else Result.Missing
        input.use(::replaceTarget)
        return Result.Installed
    }

    private fun replaceTarget(input: InputStream) {
        val directory = target.absoluteFile.parentFile ?: error("No parent directory for $target")
        directory.mkdirs()
        val temporary = File(directory, "${target.name}$TEMPORARY_SUFFIX")
        FileOutputStream(temporary).use { output ->
            input.copyTo(output)
            output.fd.sync()
        }
        // A journal left by the old file would be replayed onto the new one: remove it first.
        SIDE_FILE_SUFFIXES.forEach { File(directory, "${target.name}$it").delete() }
        Files.move(
            temporary.toPath(),
            target.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private companion object {
        const val TEMPORARY_SUFFIX = ".installing"
        val SIDE_FILE_SUFFIXES = listOf("-wal", "-shm", "-journal")
    }
}
