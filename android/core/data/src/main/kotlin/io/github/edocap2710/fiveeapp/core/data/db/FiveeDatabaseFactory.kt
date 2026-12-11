package io.github.edocap2710.fiveeapp.core.data.db

import android.content.Context
import android.content.res.AssetManager
import android.os.SystemClock
import android.util.Log
import androidx.room3.Room
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.edocap2710.fiveeapp.core.data.update.ZstdDecompressor
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Opens the content database, first installing a downloaded update or the bundled asset when it is
 * newer (contract §8.2, see [PrepackagedDatabaseInstaller]).
 *
 * The asset `databases/5e.sqlite.zst` (the release file of contract §8.1, zstd-compressed) is produced
 * by the pipeline and is not committed: without it (and
 * without an installed copy) [open] returns `null` and the app shows an empty state instead of
 * crashing. Room validates the installed file against the entities on first open (the pipeline does
 * not write `room_master_table`), exactly as it would for `createFromAsset`.
 *
 * Call [open] off the main thread: it may decompress tens of megabytes.
 */
object FiveeDatabaseFactory {
    /** File name of the installed copy inside the app's database directory. */
    const val DATABASE_NAME = "5e.sqlite"

    /** Asset path of the prepackaged database, zstd-compressed. */
    const val ASSET_PATH = "databases/$DATABASE_NAME.zst"

    /** Asset path of the one-line `build_id` of the prepackaged database. */
    const val BUILD_ID_ASSET_PATH = "databases/$DATABASE_NAME.build_id"

    /** File name of a verified downloaded update waiting for the next start, next to the installed copy. */
    const val STAGED_DATABASE_NAME = "$DATABASE_NAME.staged"

    private const val TAG = "FiveeDatabase"

    fun open(context: Context): FiveeDatabase? {
        val appContext = context.applicationContext
        val target = appContext.getDatabasePath(DATABASE_NAME)
        val started = SystemClock.elapsedRealtime()
        val result = installer(appContext).installIfNeeded()
        Log.i(TAG, "Content database: $result in ${SystemClock.elapsedRealtime() - started} ms")
        if (result == PrepackagedDatabaseInstaller.Result.Missing) return null
        return Room
            .databaseBuilder<FiveeDatabase>(context = appContext, name = target.absolutePath)
            // Bundled SQLite: the same engine on every device; the framework one on API 26 is 3.18.
            .setDriver(BundledSQLiteDriver())
            .build()
    }

    /** The installer of the app's content database: installed file, staged update and bundled asset. */
    internal fun installer(context: Context): PrepackagedDatabaseInstaller {
        val appContext = context.applicationContext
        return PrepackagedDatabaseInstaller(
            bundled = AssetBundledDatabase(appContext.assets),
            decompressor = ZstdDecompressor,
            target = appContext.getDatabasePath(DATABASE_NAME),
            inspect = ::inspectDatabaseFile,
            staged = stagedFile(appContext),
        )
    }

    /** Where the data updater leaves a verified download for [PrepackagedDatabaseInstaller]. */
    internal fun stagedFile(context: Context): File = context.applicationContext.getDatabasePath(STAGED_DATABASE_NAME)
}

private class AssetBundledDatabase(
    private val assets: AssetManager,
) : BundledDatabase {
    override fun buildId(): Long? =
        openOrNull(FiveeDatabaseFactory.BUILD_ID_ASSET_PATH)
            ?.bufferedReader()
            ?.use { it.readText() }
            ?.trim()
            ?.toLongOrNull()

    override fun open(): InputStream? = openOrNull(FiveeDatabaseFactory.ASSET_PATH)

    private fun openOrNull(path: String): InputStream? =
        try {
            assets.open(path)
        } catch (_: IOException) {
            null
        }
}

/** Reads `PRAGMA user_version` and `meta`; `null` when the file is not a readable content database. */
internal fun inspectDatabaseFile(file: File): InstalledDatabaseInfo? =
    try {
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            val schemaVersion =
                connection.prepare("PRAGMA user_version").use { statement ->
                    statement.step()
                    statement.getLong(0).toInt()
                }
            val meta =
                connection.prepare("SELECT key, value FROM meta WHERE key IN (?, ?, ?)").use { statement ->
                    statement.bindText(1, "build_id")
                    statement.bindText(2, "schema_version")
                    statement.bindText(3, "data_version")
                    buildMap { while (statement.step()) put(statement.getText(0), statement.getText(1)) }
                }
            InstalledDatabaseInfo(
                schemaVersion = schemaVersion,
                buildId = meta["build_id"]?.trim()?.toLongOrNull(),
                metaSchemaVersion = meta["schema_version"]?.trim()?.toIntOrNull(),
                dataVersion = meta["data_version"],
            )
        }
    } catch (_: SQLiteException) {
        null
    }
