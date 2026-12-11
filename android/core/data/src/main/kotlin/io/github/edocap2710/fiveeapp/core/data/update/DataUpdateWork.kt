package io.github.edocap2710.fiveeapp.core.data.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.util.concurrent.TimeUnit

/**
 * Background data update check. Periodic runs re-read the settings (the toggle may have changed
 * since scheduling) and retry a network failure with WorkManager's backoff; a manual run reports
 * its result once and does not retry.
 */
internal class DataUpdateWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters),
    KoinComponent {
    override suspend fun doWork(): Result {
        val periodic = inputData.getBoolean(KEY_PERIODIC, false)
        if (periodic && !get<DataUpdateStore>().settings.first().automatic) return Result.success()
        val outcome = get<DataUpdateRunner>().run()
        val networkFailure = outcome == UpdateOutcome.Failed(UpdateFailure.Network)
        return if (periodic && networkFailure && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    companion object {
        const val KEY_PERIODIC = "periodic"
        private const val MAX_RETRIES = 3
    }
}

/** Schedules [DataUpdateWorker]: one unique periodic job that follows the settings, one manual job. */
internal class DataUpdateScheduler(
    private val workManager: () -> WorkManager,
) {
    /** Daily check on the allowed network when automatic updates are on; none otherwise. */
    fun apply(settings: DataUpdateSettings) {
        if (!settings.automatic) {
            workManager().cancelUniqueWork(PERIODIC_WORK)
            return
        }
        val constraints =
            Constraints
                .Builder()
                .setRequiredNetworkType(if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .setRequiresStorageNotLow(true)
                .build()
        val request =
            PeriodicWorkRequestBuilder<DataUpdateWorker>(1, TimeUnit.DAYS)
                .setConstraints(constraints)
                .setInputData(workDataOf(DataUpdateWorker.KEY_PERIODIC to true))
                .build()
        // UPDATE keeps the running schedule and only swaps the constraints.
        workManager().enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** A check asked for by the user: any network, as soon as there is one. */
    fun checkNow() {
        val request =
            OneTimeWorkRequestBuilder<DataUpdateWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
        workManager().enqueueUniqueWork(MANUAL_WORK, ExistingWorkPolicy.KEEP, request)
    }

    /** `true` while a manual check is enqueued but not started (typically: no network yet). */
    fun manualCheckWaiting(): Flow<Boolean> =
        workManager()
            .getWorkInfosForUniqueWorkFlow(MANUAL_WORK)
            .map { infos -> infos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED } }

    private companion object {
        const val PERIODIC_WORK = "data-update-periodic"
        const val MANUAL_WORK = "data-update-manual"
    }
}
