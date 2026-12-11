package io.github.edocap2710.fiveeapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import kotlin.system.exitProcess

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FiveeTheme {
                FiveeApp(onRestartApp = ::restartApp)
            }
        }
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
}
