package io.github.edocap2710.fiveeapp.core.data.prefs

import android.app.LocaleManager
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.icu.util.ULocale
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.app.AppLocalesMetadataHolderService
import androidx.core.app.LocaleManagerCompat
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart

/**
 * The languages the app can be shown in, offered by the in-app language picker. This is the one list
 * of them in code; the system's list comes from the translated `values-*` folders
 * (`generateLocaleConfig`), so a new language needs both.
 */
enum class AppLanguage(
    /** BCP 47 language subtag of the option, or `null` to follow the phone's language. */
    val tag: String?,
) {
    System(null),
    English("en"),
    Italian("it"),
    French("fr"),
    German("de"),
    Spanish("es"),
    ;

    /**
     * The locale to apply for this option, or `null` to follow the phone. A language alone (`it`) is not
     * enough: Android's own App language page marks a choice only with its region. The phone's own locale
     * in this language is kept when it has one ([phoneLocaleTags], preferred first, so `de-CH` stays
     * Swiss); otherwise [likelyLocaleTag] adds the language's most likely region (`it` -> `it-IT`).
     */
    fun localeTag(
        phoneLocaleTags: List<String>,
        likelyLocaleTag: (String) -> String,
    ): String? {
        val language = tag ?: return null
        return phoneLocaleTags.firstOrNull { languageOf(it) == language } ?: likelyLocaleTag(language)
    }

    companion object {
        /**
         * The option matching the app locales stored by the system, given as comma-separated language
         * tags (`LocaleListCompat.toLanguageTags()`): [System] when none is set. Only the first locale's
         * language counts, so a regional variant such as `it-CH` picked in the system settings shows as
         * Italian; a language the app does not offer shows as [System].
         */
        fun fromLanguageTags(tags: String): AppLanguage {
            val language = languageOf(tags.substringBefore(','))
            if (language.isEmpty()) return System
            return entries.firstOrNull { it.tag == language } ?: System
        }

        private fun languageOf(localeTag: String): String =
            localeTag
                .substringBefore('-')
                .substringBefore('_')
                .trim()
                .lowercase()
    }
}

/** The app's own language, independent of the phone's (per-app language preference). */
interface AppLanguageRepository {
    /** The current choice; emits again when it changes, here or in the system settings (Android 13+). */
    val language: Flow<AppLanguage>

    /** Applies [language] to the whole app; open activities are recreated in the new language. */
    fun setLanguage(language: AppLanguage)
}

/**
 * Stores the choice with AndroidX's per-app language API: the system keeps it on Android 13+ (and shows
 * it under Apps → Language); below, AppCompat stores it and applies it to every `AppCompatActivity`
 * (`autoStoreLocales` in the app manifest). Both read and write need an `AppCompatActivity` created
 * first, which is always the case for a screen asking.
 */
internal class AppCompatLanguageRepository(
    private val context: Context,
) : AppLanguageRepository {
    /** Below Android 13 the application's configuration does not change with the app locale. */
    private val selections = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override val language: Flow<AppLanguage> =
        merge(configurationChanges(), selections)
            .onStart { emit(Unit) }
            .map { current() }
            .distinctUntilChanged()

    override fun setLanguage(language: AppLanguage) {
        val phoneLocales = LocaleManagerCompat.getSystemLocales(context)
        val phoneLocaleTags = List(phoneLocales.size()) { phoneLocales[it]?.toLanguageTag().orEmpty() }
        val tag = language.localeTag(phoneLocaleTags, ::likelyLocaleTag)
        val locales = tag?.let(LocaleListCompat::forLanguageTags) ?: LocaleListCompat.getEmptyLocaleList()
        AppCompatDelegate.setApplicationLocales(locales)
        selections.tryEmit(Unit)
    }

    /** The language with its most likely region, e.g. `it` -> `it-IT` (ICU likely subtags). */
    private fun likelyLocaleTag(language: String): String {
        val likely = ULocale.addLikelySubtags(ULocale.forLanguageTag(language))
        return ULocale(likely.language, likely.country).toLanguageTag()
    }

    private fun current(): AppLanguage =
        AppLanguage.fromLanguageTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())

    private fun configurationChanges(): Flow<Unit> =
        callbackFlow {
            val callbacks =
                object : ComponentCallbacks {
                    override fun onConfigurationChanged(newConfig: Configuration) {
                        trySend(Unit)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onLowMemory() = Unit
                }
            context.registerComponentCallbacks(callbacks)
            awaitClose { context.unregisterComponentCallbacks(callbacks) }
        }
}

/**
 * Keeps the app language the system already holds on Android 13+ (restored with the phone's backup, or
 * picked in the system settings before the app first ran). Call it from `Application.onCreate`.
 *
 * On its first start on Android 13+, AppCompat copies the language it stored below Android 13 to the
 * system, unless the system already has one; that check runs on a background thread before the
 * activity is registered (appcompat 1.8.0), so it always sees none and clears the system's choice.
 * When the system has a language, this marks that one-time copy as done, which is AppCompat's own rule
 * (the `AppLocalesMetadataHolderService` enabled state is its marker), read here without the race.
 */
fun keepSystemAppLanguage(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val marker = ComponentName(context, AppLocalesMetadataHolderService::class.java)
    val packageManager = context.packageManager
    val enabled = PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    if (packageManager.getComponentEnabledSetting(marker) == enabled) return
    if (context.getSystemService(LocaleManager::class.java).applicationLocales.isEmpty) return
    packageManager.setComponentEnabledSetting(marker, enabled, PackageManager.DONT_KILL_APP)
}
