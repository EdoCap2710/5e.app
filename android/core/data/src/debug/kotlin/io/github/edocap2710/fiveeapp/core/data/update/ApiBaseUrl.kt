package io.github.edocap2710.fiveeapp.core.data.update

import android.content.Context
import java.io.File

/** Name of the debug-only override file in the app's external files directory. */
private const val OVERRIDE_FILE_NAME = "update-api-base-url.txt"

/**
 * Debug builds read the API base URL from `<external files>/update-api-base-url.txt` when present, so
 * a fake release server can be used end to end, e.g.
 * `adb reverse tcp:8765 tcp:8765` and
 * `adb shell 'echo http://localhost:8765 > /sdcard/Android/data/<package>/files/update-api-base-url.txt'`.
 * Release builds always use [UpdateEndpoint.DEFAULT_API_BASE_URL].
 */
internal fun apiBaseUrl(context: Context): String {
    val override = context.getExternalFilesDir(null)?.let { File(it, OVERRIDE_FILE_NAME) }
    return override
        ?.takeIf { it.isFile }
        ?.readText()
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: UpdateEndpoint.DEFAULT_API_BASE_URL
}
