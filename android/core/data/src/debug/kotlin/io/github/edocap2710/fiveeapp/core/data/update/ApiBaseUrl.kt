package io.github.edocap2710.fiveeapp.core.data.update

import android.content.Context
import java.io.File

/** Name of the debug-only override file in the app's internal files directory. */
private const val OVERRIDE_FILE_NAME = "update-api-base-url.txt"

/**
 * Debug builds read the API base URL from `files/update-api-base-url.txt` when present, so a fake
 * release server can be used end to end:
 *
 * ```
 * adb reverse tcp:8765 tcp:8765
 * adb shell "run-as <package> sh -c 'echo http://localhost:8765 > files/update-api-base-url.txt'"
 * ```
 *
 * (`run-as` writes as the app's user; a file pushed to external storage by the shell is not
 * readable by the app.) Release builds always use [UpdateEndpoint.DEFAULT_API_BASE_URL].
 */
internal fun apiBaseUrl(context: Context): String =
    File(context.filesDir, OVERRIDE_FILE_NAME)
        .takeIf { it.isFile }
        ?.readText()
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: UpdateEndpoint.DEFAULT_API_BASE_URL
