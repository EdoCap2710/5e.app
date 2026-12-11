package io.github.edocap2710.fiveeapp.core.data.db

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class JsonColumnCodecTest {
    private val codec = JsonColumnCodec.fromBase64(DICTIONARY)

    @Test
    fun decodesWhatThePipelineWrites() {
        // Vector from `fivee_pipeline.jsoncolumns.compress(JSON, dictionary)`.
        assertEquals(JSON, codec.decode(Base64.getDecoder().decode(PIPELINE_VALUE)))
    }

    @Test
    fun encodeRoundTrips() {
        val json = """{"fields":[{"k":"time","v":["Action"]}],"subtitle":["Level 3 Evocation"]}"""

        assertEquals(json, codec.decode(codec.encode(json)))
    }

    @Test
    fun dictionaryMakesValuesShorter() {
        assertTrue(codec.encode(JSON).size < JsonColumnCodec(ByteArray(0)).encode(JSON).size)
    }

    @Test
    fun truncatedValueIsRejected() {
        val bytes = codec.encode(JSON)

        assertThrows(IllegalArgumentException::class.java) { codec.decode(bytes.copyOf(bytes.size - 2)) }
    }

    private companion object {
        const val DICTIONARY =
            "eyJibG9ja3MiOlt7InQiOiJwIiwiYyI6WyJFYWNoIGNyZWF0dXJlIGluIGEgMjAtZm9vdC1yYWRpdXMgU3BoZXJl"
        const val PIPELINE_VALUE = "q6bYBIWSxOzUYgWLFDMFt0wgNyUxNzE9VU8huDKnNO/wSqXY2thaAA=="
        const val JSON =
            """{"blocks":[{"t":"p","c":["Each creature in a 20-foot-radius Sphere takes 8d6 Fire damage. Syluné"]}]}"""
    }
}
