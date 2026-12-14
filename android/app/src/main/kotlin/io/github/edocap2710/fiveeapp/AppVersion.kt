package io.github.edocap2710.fiveeapp

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** The version name of the installed app (shown in the settings), or `null` if the system does not say. */
@Composable
internal fun rememberAppVersion(): String? {
    val context = LocalContext.current
    return remember(context) { context.versionName() }
}

private fun Context.versionName(): String? =
    try {
        val info =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                // The only call before API 33; its replacement does not exist there.
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
        info.versionName
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }
