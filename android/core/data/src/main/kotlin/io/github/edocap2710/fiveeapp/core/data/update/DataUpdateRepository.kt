package io.github.edocap2710.fiveeapp.core.data.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.time.Instant

/** The content database the app runs on (its `meta`, contract §3.4). */
data class InstalledData(
    val dataVersion: String,
    val upstreamTag: String?,
    val builtAt: Instant?,
)

/** Everything the settings screen shows about data updates. */
data class DataUpdateState(
    /** `null` when no content database is installed. */
    val installed: InstalledData? = null,
    val settings: DataUpdateSettings = DataUpdateSettings(),
    /** When the last check finished, `null` before the first one. */
    val lastCheckAt: Instant? = null,
    val lastOutcome: UpdateOutcome? = null,
    /** What a running check is doing; `null` when none runs. */
    val progress: UpdateProgress? = null,
    /** A manual check is waiting for a network connection. */
    val waitingForNetwork: Boolean = false,
    /** A verified update waiting for the next start of the app: its `data_version`. */
    val pendingDataVersion: String? = null,
)

/** In-app data updates (decision-data-updates.md, "App side"). */
interface DataUpdateRepository {
    val state: Flow<DataUpdateState>

    suspend fun setAutomatic(enabled: Boolean)

    suspend fun setWifiOnly(enabled: Boolean)

    /** Starts a check now, on any network; the result shows up in [state]. */
    fun checkNow()
}

/**
 * [DataUpdateRepository] over WorkManager. Keeps the periodic job in line with the settings for as
 * long as [scope] lives (the process). [installedData] opens the content database first, which
 * applies a staged update, so [pendingDataVersion] is read after it and only names an update that
 * really waits for a restart.
 */
internal class WorkManagerDataUpdateRepository(
    private val store: DataUpdateStore,
    private val runner: DataUpdateRunner,
    private val scheduler: DataUpdateScheduler,
    private val installedData: suspend () -> InstalledData?,
    private val pendingDataVersion: suspend () -> String?,
    scope: CoroutineScope,
) : DataUpdateRepository {
    init {
        scope.launch { store.settings.distinctUntilChanged().collect(scheduler::apply) }
    }

    override val state: Flow<DataUpdateState> =
        combine(
            flow { emit(installedData()) },
            store.settings,
            store.lastCheck,
            runner.progress,
            scheduler.manualCheckWaiting(),
        ) { installed, settings, lastCheck, progress, waiting ->
            DataUpdateState(
                installed = installed,
                settings = settings,
                lastCheckAt = lastCheck?.at,
                lastOutcome = lastCheck?.outcome,
                progress = progress,
                waitingForNetwork = waiting && progress == null,
                pendingDataVersion = if (progress == null) pendingDataVersion() else null,
            )
        }

    override suspend fun setAutomatic(enabled: Boolean) = store.setAutomatic(enabled)

    override suspend fun setWifiOnly(enabled: Boolean) = store.setWifiOnly(enabled)

    override fun checkNow() = scheduler.checkNow()
}
