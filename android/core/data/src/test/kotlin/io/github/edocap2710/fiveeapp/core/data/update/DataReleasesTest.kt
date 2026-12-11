package io.github.edocap2710.fiveeapp.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DataReleasesTest {
    private fun release(
        tag: String,
        draft: Boolean = false,
        prerelease: Boolean = false,
        assets: List<String> = listOf(MANIFEST_ASSET_NAME, "5e.sqlite.zst"),
    ) = GitHubRelease(
        tagName = tag,
        draft = draft,
        prerelease = prerelease,
        assets = assets.map { GitHubRelease.GitHubAsset(it, "https://example.test/$tag/$it", 1) },
    )

    @Test
    fun tagIsSplitIntoSchemaUpstreamTagAndBuildId() {
        assertEquals(
            DataReleaseTag(schemaVersion = 2, upstreamTag = "v2.42.0", buildId = 20261211120000),
            DataReleaseTag.parse("data-s2-v2.42.0-20261211120000"),
        )
        assertEquals("v2.42.0-rc1", DataReleaseTag.parse("data-s2-v2.42.0-rc1-20261211120000")?.upstreamTag)
    }

    @Test
    fun tagsOfOtherShapesAreNotDataReleases() {
        listOf("v0.1.0", "data-s2-20261211120000", "data-sX-v2.42.0-1", "data-s2-v2.42.0-abc", "xdata-s2-v1-1")
            .forEach { assertNull(it, DataReleaseTag.parse(it)) }
    }

    @Test
    fun releaseListIsParsedIgnoringUnknownKeys() {
        val json =
            """
            [{"tag_name": "data-s2-v2.42.0-20261211120000", "draft": false, "prerelease": false,
              "author": {"login": "someone"}, "body": "notes",
              "assets": [{"name": "manifest.json", "size": 512, "content_type": "application/json",
                          "browser_download_url": "https://example.test/manifest.json"}]}]
            """.trimIndent()

        val release = GitHubRelease.parseList(json).single()

        assertEquals("data-s2-v2.42.0-20261211120000", release.tagName)
        assertEquals("https://example.test/manifest.json", release.assets.single().downloadUrl)
    }

    @Test
    fun malformedReleaseListIsAnInvalidResponse() {
        val error =
            assertThrows(UpdateRejectedException::class.java) { GitHubRelease.parseList("""{"message": "x"}""") }
        assertEquals(UpdateFailure.InvalidResponse, error.failure)
    }

    @Test
    fun newestPublishedReleaseOfTheAppSchemaIsSelected() {
        val releases =
            listOf(
                release("data-s2-v2.41.0-20261201000000"),
                release("data-s2-v2.42.0-20261211000000"),
                release("data-s2-v2.42.0-20261212000000", draft = true),
                release("data-s2-v2.42.0-20261213000000", prerelease = true),
                release("data-s2-v2.42.0-20261214000000", assets = listOf("5e.sqlite.zst")),
                release("data-s1-v2.43.0-20261215000000"),
                release("v1.0.0"),
            )

        val selection = selectDataRelease(releases, schemaVersion = 2)

        assertEquals(20261211000000, selection.latest?.tag?.buildId)
        assertFalse(selection.newerSchemaPublished)
    }

    @Test
    fun releaseOfANewerSchemaIsReported() {
        val selection = selectDataRelease(listOf(release("data-s3-v2.50.0-20270101000000")), schemaVersion = 2)

        assertNull(selection.latest)
        assertTrue(selection.newerSchemaPublished)
    }

    @Test
    fun noReleasesSelectsNothing() {
        assertEquals(
            DataReleaseSelection(latest = null, newerSchemaPublished = false),
            selectDataRelease(emptyList(), 2),
        )
    }
}
