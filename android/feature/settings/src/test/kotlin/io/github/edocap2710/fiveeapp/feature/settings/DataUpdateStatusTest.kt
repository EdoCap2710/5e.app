package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import io.github.edocap2710.fiveeapp.core.data.update.UpdateFailure
import io.github.edocap2710.fiveeapp.core.data.update.UpdateOutcome
import io.github.edocap2710.fiveeapp.core.data.update.UpdateProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DataUpdateStatusTest {
    @Test
    fun runningCheckWinsOverEverythingElse() {
        val state =
            DataUpdateState(
                progress = UpdateProgress.Downloading(bytesRead = 50, totalBytes = 200),
                pendingDataVersion = "v1",
                lastOutcome = UpdateOutcome.Failed(UpdateFailure.Network),
            )

        assertEquals(DataUpdateStatus.Downloading(25), state.status())
        assertTrue(state.status().isBusy)
    }

    @Test
    fun pendingUpdateWinsOverTheLastOutcome() {
        val state = DataUpdateState(pendingDataVersion = "v2", lastOutcome = UpdateOutcome.UpToDate)

        assertEquals(DataUpdateStatus.ReadyToApply("v2"), state.status())
        assertFalse(state.status().isBusy)
    }

    @Test
    fun appliedStagedUpdateReadsAsUpToDate() {
        assertEquals(DataUpdateStatus.UpToDate, DataUpdateState(lastOutcome = UpdateOutcome.Staged("v2")).status())
    }

    @Test
    fun failuresAreGroupedForTheUser() {
        val expected =
            mapOf(
                UpdateFailure.Network to DataUpdateStatus.FailedNetwork,
                UpdateFailure.Storage to DataUpdateStatus.FailedStorage,
                UpdateFailure.InvalidResponse to DataUpdateStatus.FailedResponse,
                UpdateFailure.SchemaMismatch to DataUpdateStatus.FailedResponse,
                UpdateFailure.NotNewer to DataUpdateStatus.FailedResponse,
                UpdateFailure.SizeMismatch to DataUpdateStatus.FailedVerification,
                UpdateFailure.ChecksumMismatch to DataUpdateStatus.FailedVerification,
                UpdateFailure.CorruptFile to DataUpdateStatus.FailedVerification,
                UpdateFailure.InvalidDatabase to DataUpdateStatus.FailedVerification,
            )

        expected.forEach { (failure, status) ->
            assertEquals(status, DataUpdateState(lastOutcome = UpdateOutcome.Failed(failure)).status())
        }
    }

    @Test
    fun neverCheckedSaysNothingAndWaitingIsBusy() {
        assertEquals(DataUpdateStatus.None, DataUpdateState().status())
        assertTrue(DataUpdateState(waitingForNetwork = true).status().isBusy)
    }
}
