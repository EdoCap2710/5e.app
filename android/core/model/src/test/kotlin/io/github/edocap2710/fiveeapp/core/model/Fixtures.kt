package io.github.edocap2710.fiveeapp.core.model

import kotlinx.serialization.json.JsonElement

/** Loads a JSON fixture from `src/test/resources/fixtures` (examples from `docs/data-format.md`). */
internal fun fixture(name: String): String =
    checkNotNull(object {}.javaClass.getResourceAsStream("/fixtures/$name")) { "missing fixture $name" }
        .bufferedReader()
        .use { it.readText() }
        .trim()

internal fun fixtureElement(name: String): JsonElement = FiveeJson.parseToJsonElement(fixture(name))
