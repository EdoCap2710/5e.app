package io.github.edocap2710.fiveeapp.core.model

import kotlinx.serialization.json.Json

/**
 * The [Json] configuration for every JSON column of the database (contract §4.1): unknown keys are
 * ignored so additive pipeline changes never break the app, and defaults are not written back.
 */
val FiveeJson: Json =
    Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }
