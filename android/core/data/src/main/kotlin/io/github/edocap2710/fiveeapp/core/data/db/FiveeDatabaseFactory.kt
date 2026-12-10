package io.github.edocap2710.fiveeapp.core.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

/**
 * Builds the content database from the prepackaged asset.
 *
 * The asset `databases/5e.sqlite` is produced by the pipeline at build time and is not committed;
 * the app compiles and launches without it, and the database only fails when first queried.
 *
 * TODO(phase 2): contract §8.2. Room copies the asset only when no database file exists yet, so an
 *  app update that bundles a newer database (same `schema_version`) is not picked up. At startup,
 *  compare `assets/databases/5e.sqlite.build_id` with the installed `meta.build_id` and, when the
 *  bundled one is newer, replace the installed file atomically before opening it. The same swap
 *  will install downloaded databases (phase 5). This is the single place to add that step.
 */
object FiveeDatabaseFactory {
    /** Asset path of the prepackaged database. */
    const val ASSET_PATH = "databases/5e.sqlite"

    /** File name of the installed copy inside the app's database directory. */
    const val DATABASE_NAME = "5e.sqlite"

    fun create(context: Context): FiveeDatabase {
        val appContext = context.applicationContext
        return Room
            .databaseBuilder<FiveeDatabase>(
                context = appContext,
                name = appContext.getDatabasePath(DATABASE_NAME).absolutePath,
            ).createFromAsset(ASSET_PATH)
            // Bundled SQLite: the same engine on every device; the framework one on API 26 is 3.18.
            .setDriver(BundledSQLiteDriver())
            .build()
    }
}
