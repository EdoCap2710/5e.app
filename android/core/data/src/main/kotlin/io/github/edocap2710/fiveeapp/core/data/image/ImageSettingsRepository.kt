package io.github.edocap2710.fiveeapp.core.data.image

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.edocap2710.fiveeapp.core.model.image.Connection
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import io.github.edocap2710.fiveeapp.core.model.image.imageAccess
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * The "Load images" setting and what it allows right now.
 *
 * [settings] combines the setting with the current connection and `meta.image_base_url` of the installed
 * content database (read once: a data update is applied only at the next start).
 */
interface ImageSettingsRepository {
    val loading: Flow<ImageLoading>

    val settings: Flow<ImageSettings>

    suspend fun setLoading(loading: ImageLoading)
}

internal class DataStoreImageSettingsRepository(
    private val dataStore: DataStore<Preferences>,
    connection: Flow<Connection>,
    baseUrl: suspend () -> String?,
) : ImageSettingsRepository {
    override val loading: Flow<ImageLoading> =
        dataStore.data.map { ImageLoading.fromId(it[IMAGE_LOADING]) }.distinctUntilChanged()

    override val settings: Flow<ImageSettings> = imageSettings(loading, connection, baseUrl)

    override suspend fun setLoading(loading: ImageLoading) {
        dataStore.edit { it[IMAGE_LOADING] = loading.id }
    }

    private companion object {
        /** Lives in the user preferences file, so it is backed up with the other settings. */
        val IMAGE_LOADING = stringPreferencesKey("image_loading")
    }
}

/** The [ImageSettings] for every change of [loading] or [connection]; [baseUrl] is read once. */
internal fun imageSettings(
    loading: Flow<ImageLoading>,
    connection: Flow<Connection>,
    baseUrl: suspend () -> String?,
): Flow<ImageSettings> =
    combine(loading, connection.distinctUntilChanged(), flow { emit(baseUrl()) }) { setting, network, base ->
        ImageSettings(baseUrl = base, access = imageAccess(setting, network))
    }.distinctUntilChanged()
