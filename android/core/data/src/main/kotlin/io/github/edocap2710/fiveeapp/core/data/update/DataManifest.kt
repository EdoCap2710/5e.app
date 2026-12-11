package io.github.edocap2710.fiveeapp.core.data.update

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** `manifest.json` of a data release (contract §8.1). Unknown keys are ignored. */
@Serializable
internal data class DataManifest(
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("build_id") val buildId: Long,
    @SerialName("data_version") val dataVersion: String,
    @SerialName("upstream_tag") val upstreamTag: String,
    @SerialName("built_at") val builtAt: String,
    val db: DatabaseDigest,
    val file: CompressedFile,
) {
    /** Size and SHA-256 of the uncompressed `5e.sqlite`. */
    @Serializable
    data class DatabaseDigest(
        val size: Long,
        val sha256: String,
    )

    /** The compressed database published next to the manifest. */
    @Serializable
    data class CompressedFile(
        val name: String,
        val url: String,
        val compression: String,
        val size: Long,
        val sha256: String,
    )

    companion object {
        /** The only `file.compression` the app can decode. */
        const val COMPRESSION_ZSTD = "zstd"

        /** Parses [json]; throws [UpdateRejectedException] when it is not a valid manifest. */
        fun parse(json: String): DataManifest =
            try {
                UpdateJson.decodeFromString(serializer(), json).also { it.requireWellFormed() }
            } catch (e: SerializationException) {
                throw UpdateRejectedException(UpdateFailure.InvalidResponse, "Malformed manifest", e)
            } catch (e: IllegalArgumentException) {
                throw UpdateRejectedException(UpdateFailure.InvalidResponse, "Malformed manifest", e)
            }

        private val SHA256_HEX = Regex("[0-9a-f]{64}")
    }

    private fun requireWellFormed() {
        val problem =
            when {
                db.size <= 0 || file.size <= 0 -> "non-positive size"
                !SHA256_HEX.matches(db.sha256) || !SHA256_HEX.matches(file.sha256) -> "bad SHA-256"
                file.name.isBlank() || '/' in file.name -> "bad file name"
                else -> null
            }
        if (problem != null) throw UpdateRejectedException(UpdateFailure.InvalidResponse, "Manifest: $problem")
    }
}

/** JSON of the updater: GitHub responses and manifests carry many keys the app does not read. */
internal val UpdateJson: Json = Json { ignoreUnknownKeys = true }
