package io.github.edocap2710.fiveeapp

import android.app.UiModeManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.settings.toThemeStyle
import org.koin.androidx.viewmodel.ext.android.viewModel
import kotlin.system.exitProcess

/**
 * The app's only activity. It is an [AppCompatActivity] so the language chosen in the settings
 * (AppCompat's per-app locale) applies below Android 13 too; Android 13+ applies it system-wide.
 */
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val appearance = (state as? MainUiState.Ready)?.appearance ?: AppearancePreferences()
            val darkTheme = appearance.themeMode.isDark(systemDark = isSystemInDarkTheme())
            SystemBarsFor(darkTheme)
            if (state is MainUiState.Ready) {
                LaunchedEffect(appearance.themeMode) { applyNightModeToSystem(appearance.themeMode) }
            }
            FiveeTheme(
                darkTheme = darkTheme,
                dynamicColor = appearance.useDeviceColors,
                style = appearance.theme.toThemeStyle(),
            ) {
                FiveeApp(onRestartApp = ::restartApp)
            }
        }
    }

    /** Transparent bars with icons that contrast with the app's (possibly forced) light or dark theme. */
    @Composable
    private fun SystemBarsFor(darkTheme: Boolean) {
        DisposableEffect(darkTheme) {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                navigationBarStyle = SystemBarStyle.auto(LightNavigationScrim, DarkNavigationScrim) { darkTheme },
            )
            onDispose {}
        }
    }

    /**
     * Tells the system about a forced light or dark theme (API 31+), so the next launch's system
     * splash screen already uses it instead of flashing the other mode. The manifest handles the
     * resulting `uiMode` change without recreating the activity.
     */
    private fun applyNightModeToSystem(mode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val nightMode =
            when (mode) {
                ThemeMode.System -> UiModeManager.MODE_NIGHT_AUTO
                ThemeMode.Light -> UiModeManager.MODE_NIGHT_NO
                ThemeMode.Dark -> UiModeManager.MODE_NIGHT_YES
            }
        getSystemService(UiModeManager::class.java).setApplicationNightMode(nightMode)
    }

    /**
     * Starts a fresh task and ends this process, so the next start installs a staged data update
     * before Room opens the content database. The update is never swapped under an open Room
     * instance: screens hold DAOs without a lease, and closing Room mid-query is not safe.
     */
    private fun restartApp() {
        startActivity(Intent.makeRestartActivityTask(componentName))
        exitProcess(0)
    }

    private companion object {
        /** The scrims `enableEdgeToEdge` uses by default behind three-button navigation. */
        val LightNavigationScrim = Color.argb(0xE6, 0xFF, 0xFF, 0xFF)
        val DarkNavigationScrim = Color.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}
