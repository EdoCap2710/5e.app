package io.github.edocap2710.fiveeapp.core.data.db

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Opens the content database once, lazily and off the main thread.
 *
 * [open] returns `null` when no database is available (no asset, no installed copy); the result is
 * remembered either way, so a missing database costs one check per process.
 */
internal class ContentDatabase(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val open: () -> FiveeDatabase?,
) {
    private val mutex = Mutex()
    private var opened = false
    private var database: FiveeDatabase? = null

    suspend fun get(): FiveeDatabase? =
        mutex.withLock {
            if (!opened) {
                database = withContext(ioDispatcher) { open() }
                opened = true
            }
            database
        }

    suspend fun entryDao(): EntryDao? = get()?.entryDao()

    suspend fun lookupDao(): EntryLookupDao? = get()?.lookupDao()
}
