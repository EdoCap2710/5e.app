package io.github.edocap2710.fiveeapp.core.data.image

import io.github.edocap2710.fiveeapp.core.model.image.Connection
import io.github.edocap2710.fiveeapp.core.model.image.ImageAccess
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImageSettingsTest {
    private val base = "https://example.org/img/"

    @Test
    fun connectionIsOfflineWithoutInternetEvenWhenUnmetered() {
        assertEquals(Connection.Offline, connectionOf(connected = false, unmetered = true))
        assertEquals(Connection.Unmetered, connectionOf(connected = true, unmetered = true))
        assertEquals(Connection.Metered, connectionOf(connected = true, unmetered = false))
    }

    @Test
    fun settingsFollowTheSettingAndTheConnection() =
        runTest {
            val loading = MutableStateFlow(ImageLoading.WifiOnly)
            val connection = MutableStateFlow(Connection.Unmetered)
            var baseUrlReads = 0
            val seen = mutableListOf<ImageSettings>()
            val job =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    imageSettings(loading, connection) {
                        baseUrlReads++
                        base
                    }.toList(seen)
                }

            connection.value = Connection.Metered
            loading.value = ImageLoading.Always
            loading.value = ImageLoading.Never
            job.cancel()

            assertEquals(
                listOf(ImageAccess.Network, ImageAccess.CacheOnly, ImageAccess.Network, ImageAccess.Off),
                seen.map { it.access },
            )
            assertEquals(setOf(base), seen.map { it.baseUrl }.toSet())
            assertEquals(1, baseUrlReads)
        }

    @Test
    fun aDatabaseWithoutBaseUrlDisablesImages() =
        runTest {
            val seen = mutableListOf<ImageSettings>()
            val job =
                launch(UnconfinedTestDispatcher(testScheduler)) {
                    imageSettings(
                        MutableStateFlow(ImageLoading.Always),
                        MutableStateFlow(Connection.Unmetered),
                    ) { null }
                        .toList(seen)
                }
            job.cancel()

            assertEquals(false, seen.single().enabled)
        }
}
