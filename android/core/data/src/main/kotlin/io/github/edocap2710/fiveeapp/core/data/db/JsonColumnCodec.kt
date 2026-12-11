package io.github.edocap2710.fiveeapp.core.data.db

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * The storage format of the JSON columns `entry.header`, `entry.facets` and `entry.body` (contract
 * §3.5): UTF-8 JSON compressed as raw DEFLATE (no zlib header) with the preset [dictionary] stored
 * base64-encoded in `meta.json_dictionary`.
 *
 * Instances are stateless and thread-safe: every call uses its own [Inflater]/[Deflater].
 */
internal class JsonColumnCodec(
    private val dictionary: ByteArray,
) {
    /** The JSON text of a compressed column value; throws [IllegalArgumentException] if it is corrupt. */
    fun decode(bytes: ByteArray): String {
        val inflater = Inflater(true)
        try {
            inflater.setDictionary(dictionary)
            inflater.setInput(bytes)
            val output = ByteArrayOutputStream(bytes.size * EXPANSION_GUESS)
            val buffer = ByteArray(BUFFER_SIZE)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                require(count > 0 || !inflater.needsInput()) { "Truncated compressed JSON" }
                output.write(buffer, 0, count)
            }
            return output.toString(Charsets.UTF_8.name())
        } catch (error: DataFormatException) {
            throw IllegalArgumentException("Corrupt compressed JSON", error)
        } finally {
            inflater.end()
        }
    }

    /** Compresses [json] the way the pipeline does (used by tests that write content databases). */
    fun encode(json: String): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
        try {
            deflater.setDictionary(dictionary)
            deflater.setInput(json.toByteArray(Charsets.UTF_8))
            deflater.finish()
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            while (!deflater.finished()) {
                output.write(buffer, 0, deflater.deflate(buffer))
            }
            return output.toByteArray()
        } finally {
            deflater.end()
        }
    }

    companion object {
        /** `meta` key of the base64-encoded dictionary. */
        const val META_KEY = "json_dictionary"

        private const val BUFFER_SIZE = 8192
        private const val EXPANSION_GUESS = 4

        /** The codec of a database whose `meta.json_dictionary` is [base64]. */
        fun fromBase64(base64: String): JsonColumnCodec = JsonColumnCodec(Base64.getDecoder().decode(base64))
    }
}
