package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Light or dark appearance: following the system setting or forced by the user. */
enum class ThemeMode(
    /** Stable value stored in DataStore; never rename it. */
    val id: String,
) {
    System("system"),
    Light("light"),
    Dark("dark"),
    ;

    /** Whether the UI is dark under this mode, given the system's current setting. */
    fun isDark(systemDark: Boolean): Boolean =
        when (this) {
            System -> systemDark
            Light -> false
            Dark -> true
        }

    companion object {
        /** The mode stored as [id], or `null` for an unknown value. */
        fun fromId(id: String): ThemeMode? = entries.firstOrNull { it.id == id }
    }
}

/** How the app looks. */
data class AppearancePreferences(
    val themeMode: ThemeMode = ThemeMode.System,
    /**
     * Use the device's wallpaper colours (Material You, Android 12+) instead of the brand palette.
     * Off by default so the app looks the same everywhere.
     */
    val useDeviceColors: Boolean = false,
)

interface AppearancePreferencesRepository {
    val appearance: Flow<AppearancePreferences>

    suspend fun setThemeMode(mode: ThemeMode)

    suspend fun setUseDeviceColors(enabled: Boolean)
}

/** Appearance settings in their own DataStore file, so the activity can read them alone at start. */
internal class DataStoreAppearancePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : AppearancePreferencesRepository {
    override val appearance: Flow<AppearancePreferences> =
        dataStore.data.map { prefs ->
            AppearancePreferences(
                themeMode = prefs[THEME_MODE]?.let(ThemeMode::fromId) ?: ThemeMode.System,
                useDeviceColors = prefs[USE_DEVICE_COLORS] ?: false,
            )
        }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.id }
    }

    override suspend fun setUseDeviceColors(enabled: Boolean) {
        dataStore.edit { it[USE_DEVICE_COLORS] = enabled }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DEVICE_COLORS = booleanPreferencesKey("use_device_colors")
    }
}
