package io.github.edocap2710.fiveeapp.core.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

/** One entry of `GET /repos/{owner}/{repo}/releases` (only the keys the app reads). */
@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubAsset> = emptyList(),
) {
    @Serializable
    data class GitHubAsset(
        val name: String,
        @SerialName("browser_download_url") val downloadUrl: String,
        val size: Long = 0,
    )

    companion object {
        /** Parses a release list; throws [UpdateRejectedException] when it is not one. */
        fun parseList(json: String): List<GitHubRelease> =
            try {
                UpdateJson.decodeFromString(ListSerializer(serializer()), json)
            } catch (e: SerializationException) {
                throw UpdateRejectedException(UpdateFailure.InvalidResponse, "Malformed release list", e)
            } catch (e: IllegalArgumentException) {
                throw UpdateRejectedException(UpdateFailure.InvalidResponse, "Malformed release list", e)
            }
    }
}

/**
 * A data release tag, `data-s<schema>-<upstream_tag>-<build_id>` (decision-data-updates.md), e.g.
 * `data-s2-v2.42.0-20261211120000`. The upstream tag may itself contain `-`; the build id is the last
 * segment.
 */
internal data class DataReleaseTag(
    val schemaVersion: Int,
    val upstreamTag: String,
    val buildId: Long,
) {
    companion object {
        private val PATTERN = Regex("""data-s(\d+)-(.+)-(\d+)""")

        fun parse(tag: String): DataReleaseTag? {
            val match = PATTERN.matchEntire(tag) ?: return null
            val (schema, upstream, buildId) = match.destructured
            return DataReleaseTag(
                schemaVersion = schema.toIntOrNull() ?: return null,
                upstreamTag = upstream,
                buildId = buildId.toLongOrNull() ?: return null,
            )
        }
    }
}

/** The newest data release the app can use, with the URLs of its assets. */
internal data class DataRelease(
    val tag: DataReleaseTag,
    val assets: List<GitHubRelease.GitHubAsset>,
) {
    fun asset(name: String): GitHubRelease.GitHubAsset? = assets.firstOrNull { it.name == name }
}

/** Result of [selectDataRelease]. */
internal data class DataReleaseSelection(
    /** Newest published release of the app's schema that has a manifest, or `null`. */
    val latest: DataRelease?,
    /** A published release of a newer schema exists: newer data needs an app update. */
    val newerSchemaPublished: Boolean,
)

/** Name of the manifest asset of every data release. */
internal const val MANIFEST_ASSET_NAME = "manifest.json"

/**
 * Picks the release to install among [releases]: published (not draft, not prerelease), tag of
 * schema [schemaVersion], a `manifest.json` asset, highest `build_id`.
 */
internal fun selectDataRelease(
    releases: List<GitHubRelease>,
    schemaVersion: Int,
): DataReleaseSelection {
    val published =
        releases
            .filter { !it.draft && !it.prerelease }
            .mapNotNull { release -> DataReleaseTag.parse(release.tagName)?.let { DataRelease(it, release.assets) } }
    val latest =
        published
            .filter { it.tag.schemaVersion == schemaVersion && it.asset(MANIFEST_ASSET_NAME) != null }
            .maxByOrNull { it.tag.buildId }
    return DataReleaseSelection(
        latest = latest,
        newerSchemaPublished = published.any { it.tag.schemaVersion > schemaVersion },
    )
}
