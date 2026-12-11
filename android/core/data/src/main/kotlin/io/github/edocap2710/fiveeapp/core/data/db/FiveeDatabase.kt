package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase

/** Schema version of the prepackaged database; equals `PRAGMA user_version` (contract §8.2). */
const val SCHEMA_VERSION = 2

/**
 * Read-only content database shipped as the `databases/5e.sqlite.zst` asset. Favorites and other
 * user data live in a separate database so they survive content updates.
 */
@Database(
    entities = [
        EntryEntity::class,
        EntryFtsEntity::class,
        EntryFacetEntity::class,
        ReprintEntity::class,
        LinkEntity::class,
        SourceEntity::class,
        MetaEntity::class,
    ],
    version = SCHEMA_VERSION,
    exportSchema = true,
)
abstract class FiveeDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao

    abstract fun metaDao(): MetaDao

    abstract fun lookupDao(): EntryLookupDao
}
