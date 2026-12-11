package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import io.github.edocap2710.fiveeapp.core.data.update.UpdateFailure
import io.github.edocap2710.fiveeapp.core.data.update.UpdateOutcome
import io.github.edocap2710.fiveeapp.core.data.update.UpdateProgress

/** The one status line of the data section, in priority order of what the user needs to know. */
sealed interface DataUpdateStatus {
    data object Checking : DataUpdateStatus

    data class Downloading(
        /** 0..100. */
        val percent: Int,
    ) : DataUpdateStatus

    data object Verifying : DataUpdateStatus

    data object WaitingForNetwork : DataUpdateStatus

    /** A verified update is applied at the next start; the user can restart now. */
    data class ReadyToApply(
        val dataVersion: String,
    ) : DataUpdateStatus

    data object UpToDate : DataUpdateStatus

    data object AppUpdateRequired : DataUpdateStatus

    data object FailedNetwork : DataUpdateStatus

    data object FailedStorage : DataUpdateStatus

    /** The server answered with something unusable (malformed list or manifest, wrong schema). */
    data object FailedResponse : DataUpdateStatus

    /** The download failed a check (size, SHA-256, decoding, database validation) and was discarded. */
    data object FailedVerification : DataUpdateStatus

    /** Never checked: nothing to say. */
    data object None : DataUpdateStatus

    /** A check is running or about to: "Check now" is pointless meanwhile. */
    val isBusy: Boolean get() =
        this is Checking || this is Downloading || this is Verifying ||
            this is WaitingForNetwork
}

/** Derives the status line from the repository state. */
fun DataUpdateState.status(): DataUpdateStatus {
    progress?.let { return it.status() }
    if (waitingForNetwork) return DataUpdateStatus.WaitingForNetwork
    pendingDataVersion?.let { return DataUpdateStatus.ReadyToApply(it) }
    return when (val outcome = lastOutcome) {
        null -> DataUpdateStatus.None

        // A staged update that is no longer pending has been applied: the app is current.
        UpdateOutcome.UpToDate, is UpdateOutcome.Staged -> DataUpdateStatus.UpToDate

        UpdateOutcome.AppUpdateRequired -> DataUpdateStatus.AppUpdateRequired

        is UpdateOutcome.Failed -> outcome.failure.status()
    }
}

private fun UpdateProgress.status(): DataUpdateStatus =
    when (this) {
        UpdateProgress.Checking -> {
            DataUpdateStatus.Checking
        }

        UpdateProgress.Verifying -> {
            DataUpdateStatus.Verifying
        }

        is UpdateProgress.Downloading -> {
            val percent = (bytesRead * PERCENT / totalBytes.coerceAtLeast(1)).toInt()
            DataUpdateStatus.Downloading(percent.coerceIn(0, PERCENT))
        }
    }

private fun UpdateFailure.status(): DataUpdateStatus =
    when (this) {
        UpdateFailure.Network -> {
            DataUpdateStatus.FailedNetwork
        }

        UpdateFailure.Storage -> {
            DataUpdateStatus.FailedStorage
        }

        UpdateFailure.InvalidResponse, UpdateFailure.SchemaMismatch, UpdateFailure.NotNewer -> {
            DataUpdateStatus.FailedResponse
        }

        UpdateFailure.SizeMismatch, UpdateFailure.ChecksumMismatch, UpdateFailure.CorruptFile,
        UpdateFailure.InvalidDatabase,
        -> {
            DataUpdateStatus.FailedVerification
        }
    }

private const val PERCENT = 100
