package io.github.edocap2710.fiveeapp.core.data.update

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** How the app looks for new data. */
data class DataUpdateSettings(
    /** Check once a day in the background and download what is new. */
    val automatic: Boolean = true,
    /** Background checks only on unmetered networks. */
    val wifiOnly: Boolean = true,
)

/** The persisted result of the last check. */
internal data class LastCheck(
    val at: Instant,
    val outcome: UpdateOutcome,
)

/** Settings and last check result of the data updater, in their own DataStore file. */
internal class DataUpdateStore(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<DataUpdateSettings> =
        dataStore.data.map { prefs ->
            DataUpdateSettings(
                automatic = prefs[AUTOMATIC] ?: true,
                wifiOnly = prefs[WIFI_ONLY] ?: true,
            )
        }

    val lastCheck: Flow<LastCheck?> =
        dataStore.data.map { prefs ->
            val at = prefs[LAST_CHECK_AT] ?: return@map null
            val outcome = prefs[LAST_OUTCOME]?.let(::decodeOutcome) ?: return@map null
            LastCheck(Instant.ofEpochMilli(at), outcome)
        }

    suspend fun setAutomatic(enabled: Boolean) {
        dataStore.edit { it[AUTOMATIC] = enabled }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        dataStore.edit { it[WIFI_ONLY] = enabled }
    }

    suspend fun recordCheck(check: LastCheck) {
        dataStore.edit {
            it[LAST_CHECK_AT] = check.at.toEpochMilli()
            it[LAST_OUTCOME] = encodeOutcome(check.outcome)
        }
    }

    internal companion object {
        private val AUTOMATIC = booleanPreferencesKey("automatic")
        private val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        private val LAST_CHECK_AT = longPreferencesKey("last_check_at")
        private val LAST_OUTCOME = stringPreferencesKey("last_outcome")

        private const val UP_TO_DATE = "up_to_date"
        private const val APP_UPDATE_REQUIRED = "app_update_required"
        private const val STAGED_PREFIX = "staged:"
        private const val FAILED_PREFIX = "failed:"

        fun encodeOutcome(outcome: UpdateOutcome): String =
            when (outcome) {
                UpdateOutcome.UpToDate -> UP_TO_DATE
                UpdateOutcome.AppUpdateRequired -> APP_UPDATE_REQUIRED
                is UpdateOutcome.Staged -> STAGED_PREFIX + outcome.dataVersion
                is UpdateOutcome.Failed -> FAILED_PREFIX + outcome.failure.name
            }

        /** Decodes [encodeOutcome]; `null` for a value this version does not know. */
        fun decodeOutcome(value: String): UpdateOutcome? =
            when {
                value == UP_TO_DATE -> {
                    UpdateOutcome.UpToDate
                }

                value == APP_UPDATE_REQUIRED -> {
                    UpdateOutcome.AppUpdateRequired
                }

                value.startsWith(STAGED_PREFIX) -> {
                    UpdateOutcome.Staged(value.removePrefix(STAGED_PREFIX))
                }

                value.startsWith(FAILED_PREFIX) -> {
                    UpdateFailure.entries
                        .firstOrNull { it.name == value.removePrefix(FAILED_PREFIX) }
                        ?.let(UpdateOutcome::Failed)
                }

                else -> {
                    null
                }
            }
    }
}
