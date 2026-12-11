package io.github.edocap2710.fiveeapp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DataManifestTest {
    private val sha = "0123456789abcdef".repeat(4)

    /** The §8.1 example of docs/data-format.md, with a key the app does not know. */
    private val example =
        """
        {
          "schema_version": 2,
          "build_id": 20261210190000,
          "data_version": "v2.42.0+20261210190000",
          "upstream_tag": "v2.42.0",
          "built_at": "2026-12-10T19:00:00Z",
          "db": {"size": 41234567, "sha256": "$sha"},
          "file": {
            "name": "5e.sqlite.zst",
            "url": "https://example.test/releases/download/data-s2-v2.42.0-20261210190000/5e.sqlite.zst",
            "compression": "zstd",
            "size": 9876543,
            "sha256": "$sha"
          },
          "counts": {"spell": 1038, "monster": 4980},
          "future_key": true
        }
        """.trimIndent()

    @Test
    fun exampleManifestIsParsed() {
        val manifest = DataManifest.parse(example)

        assertEquals(2, manifest.schemaVersion)
        assertEquals(20261210190000, manifest.buildId)
        assertEquals("v2.42.0+20261210190000", manifest.dataVersion)
        assertEquals("v2.42.0", manifest.upstreamTag)
        assertEquals("2026-12-10T19:00:00Z", manifest.builtAt)
        assertEquals(DataManifest.DatabaseDigest(41234567, sha), manifest.db)
        assertEquals("5e.sqlite.zst", manifest.file.name)
        assertEquals("zstd", manifest.file.compression)
        assertEquals(9876543, manifest.file.size)
    }

    @Test
    fun malformedManifestsAreInvalidResponses() {
        listOf(
            "not json",
            example.replace("\"build_id\": 20261210190000,", ""),
            example.replace("\"size\": 9876543", "\"size\": 0"),
            example.replace("\"sha256\": \"$sha\"\n  }", "\"sha256\": \"XYZ\"\n  }"),
            example.replace("\"name\": \"5e.sqlite.zst\"", "\"name\": \"../5e.sqlite.zst\""),
        ).forEach { json ->
            val error = assertThrows(UpdateRejectedException::class.java) { DataManifest.parse(json) }
            assertEquals(UpdateFailure.InvalidResponse, error.failure)
        }
    }
}
