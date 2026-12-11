package io.github.edocap2710.fiveeapp.core.data.update

import android.content.Context

/** Release builds always talk to GitHub; only debug builds can point the updater elsewhere. */
@Suppress("UNUSED_PARAMETER") // Same signature as the debug variant, which reads an override file.
internal fun apiBaseUrl(context: Context): String = UpdateEndpoint.DEFAULT_API_BASE_URL
