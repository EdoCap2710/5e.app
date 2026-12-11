package io.github.edocap2710.fiveeapp.core.data.db

import android.content.Context
import android.content.res.AssetManager
import android.os.SystemClock
import android.util.Log
import androidx.room3.Room
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Opens the content database, installing the bundled asset first when needed (contract §8.2, see
 * [PrepackagedDatabaseInstaller]).
 *
 * The asset `databases/5e.sqlite` is produced by the pipeline and is not committed: without it (and
 * without an installed copy) [open] returns `null` and the app shows an empty state instead of
 * crashing. Room validates the installed file against the entities on first open (the pipeline does
 * not write `room_master_table`), exactly as it would for `createFromAsset`.
 *
 * Call [open] off the main thread: it may copy tens of megabytes.
 */
object FiveeDatabaseFactory {
    /** Asset path of the prepackaged database. */
    const val ASSET_PATH = "databases/5e.sqlite"

    /** Asset path of the one-line `build_id` of the prepackaged database. */
    const val BUILD_ID_ASSET_PATH = "$ASSET_PATH.build_id"

    /** File name of the installed copy inside the app's database directory. */
    const val DATABASE_NAME = "5e.sqlite"

    private const val TAG = "FiveeDatabase"

    fun open(context: Context): FiveeDatabase? {
        val appContext = context.applicationContext
        val target = appContext.getDatabasePath(DATABASE_NAME)
        val started = SystemClock.elapsedRealtime()
        val result =
            PrepackagedDatabaseInstaller(
                bundled = AssetBundledDatabase(appContext.assets),
                target = target,
                inspect = ::inspectInstalledDatabase,
            ).installIfNeeded()
        Log.i(TAG, "Content database: $result in ${SystemClock.elapsedRealtime() - started} ms")
        if (result == PrepackagedDatabaseInstaller.Result.Missing) return null
        return Room
            .databaseBuilder<FiveeDatabase>(context = appContext, name = target.absolutePath)
            // Bundled SQLite: the same engine on every device; the framework one on API 26 is 3.18.
            .setDriver(BundledSQLiteDriver())
            .build()
    }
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

/** Reads `PRAGMA user_version` and `meta.build_id`; `null` when the file is not a readable content database. */
private fun inspectInstalledDatabase(file: File): InstalledDatabaseInfo? =
    try {
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            val schemaVersion =
                connection.prepare("PRAGMA user_version").use { statement ->
                    statement.step()
                    statement.getLong(0).toInt()
                }
            val buildId =
                connection.prepare("SELECT value FROM meta WHERE key = 'build_id'").use { statement ->
                    if (statement.step()) statement.getText(0).trim().toLongOrNull() else null
                }
            InstalledDatabaseInfo(schemaVersion = schemaVersion, buildId = buildId)
        }
    } catch (_: SQLiteException) {
        null
    }
