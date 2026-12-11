package io.github.edocap2710.fiveeapp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DataUpdateStoreTest {
    @Test
    fun everyOutcomeSurvivesEncoding() {
        val outcomes =
            listOf(
                UpdateOutcome.UpToDate,
                UpdateOutcome.AppUpdateRequired,
                UpdateOutcome.Staged("v2.42.0+20261211120000"),
            ) + UpdateFailure.entries.map(UpdateOutcome::Failed)

        outcomes.forEach { outcome ->
            assertEquals(outcome, DataUpdateStore.decodeOutcome(DataUpdateStore.encodeOutcome(outcome)))
        }
    }

    @Test
    fun unknownValuesDecodeToNothing() {
        assertNull(DataUpdateStore.decodeOutcome("failed:SomethingNew"))
        assertNull(DataUpdateStore.decodeOutcome("installed"))
    }
}
