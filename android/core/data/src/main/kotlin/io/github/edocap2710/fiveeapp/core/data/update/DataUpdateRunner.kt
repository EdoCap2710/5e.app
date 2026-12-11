package io.github.edocap2710.fiveeapp.core.data.update

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Runs one [DataUpdater] check at a time for the whole process (periodic and manual work can
 * overlap), publishes its [progress] and records the outcome in the [store].
 */
internal class DataUpdateRunner(
    private val updater: () -> DataUpdater,
    private val store: DataUpdateStore,
    private val clock: () -> Instant = Instant::now,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val mutex = Mutex()
    private val running = MutableStateFlow<UpdateProgress?>(null)

    /** What the running check is doing; `null` when idle. */
    val progress: StateFlow<UpdateProgress?> = running.asStateFlow()

    /** Runs a check; returns `null` without checking when another one is already running. */
    suspend fun run(): UpdateOutcome? {
        if (!mutex.tryLock()) return null
        return try {
            running.value = UpdateProgress.Checking
            val outcome = withContext(ioDispatcher) { updater().run { running.value = it } }
            store.recordCheck(LastCheck(at = clock(), outcome = outcome))
            outcome
        } finally {
            running.value = null
            mutex.unlock()
        }
    }
}
