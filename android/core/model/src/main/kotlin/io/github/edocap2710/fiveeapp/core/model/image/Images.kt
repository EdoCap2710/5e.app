package io.github.edocap2710.fiveeapp.core.model.image

/** The "Load images" setting: when the app may download images (fluff pictures, monster tokens). */
enum class ImageLoading(
    val id: String,
) {
    Always("always"),

    /** Only on an unmetered connection (Wi-Fi, Ethernet); already cached images still show elsewhere. */
    WifiOnly("wifi_only"),

    /** No images at all. */
    Never("never"),
    ;

    companion object {
        /** The default: images are large, so they are not downloaded over mobile data. */
        val Default = WifiOnly

        /** Maps a stored [id]; an unknown value falls back to [Default]. */
        fun fromId(id: String?): ImageLoading = entries.firstOrNull { it.id == id } ?: Default
    }
}

/** The kind of network the device is on, as far as image downloads care. */
enum class Connection {
    Unmetered,
    Metered,
    Offline,
}

/** What the renderer may do with an image. */
enum class ImageAccess {
    /** Download it (or take it from the cache). */
    Network,

    /** Show it only if it is already cached; never download. */
    CacheOnly,

    /** Do not show images at all. */
    Off,
}

/** Applies the [setting] to the current [connection]. */
fun imageAccess(
    setting: ImageLoading,
    connection: Connection,
): ImageAccess =
    when (setting) {
        ImageLoading.Never -> ImageAccess.Off
        ImageLoading.Always -> ImageAccess.Network
        ImageLoading.WifiOnly -> if (connection == Connection.Unmetered) ImageAccess.Network else ImageAccess.CacheOnly
    }

/**
 * Where images come from and whether they may be loaded: everything the renderer needs to turn an image
 * `path` (contract §4.3, §5.3) into a request.
 */
data class ImageSettings(
    /** `meta.image_base_url` of the installed database, `null` when unknown. */
    val baseUrl: String?,
    val access: ImageAccess,
) {
    /** False when images must not be shown at all (setting "never", or no base URL). */
    val enabled: Boolean get() = access != ImageAccess.Off && !baseUrl.isNullOrBlank()

    /** The URL of [path], or `null` when images are not [enabled]. */
    fun url(path: String): String? = if (enabled) imageUrl(baseUrl.orEmpty(), path) else null

    companion object {
        /** No images (no database, previews, tests). */
        val Disabled = ImageSettings(baseUrl = null, access = ImageAccess.Off)
    }
}

/**
 * Joins [baseUrl] and an image [path] of the contract, which is not URL-encoded: every `/`-separated
 * segment is percent-encoded as UTF-8 (`Aberrant Heir.webp` → `Aberrant%20Heir.webp`, `+1 Weapon.webp`
 * → `%2B1%20Weapon.webp`), keeping only RFC 3986 unreserved characters.
 */
fun imageUrl(
    baseUrl: String,
    path: String,
): String {
    val base = if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/"
    return base + path.trimStart('/').split('/').joinToString("/", transform = ::encodeSegment)
}

private fun encodeSegment(segment: String): String =
    buildString {
        segment.toByteArray(Charsets.UTF_8).forEach { byte ->
            val c = (byte.toInt() and BYTE_MASK).toChar()
            if (c.isUnreserved()) {
                append(c)
            } else {
                append('%')
                append(HEX[(byte.toInt() shr NIBBLE) and NIBBLE_MASK])
                append(HEX[byte.toInt() and NIBBLE_MASK])
            }
        }
    }

private fun Char.isUnreserved(): Boolean = this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9' || this in "-._~"

private const val HEX = "0123456789ABCDEF"
private const val BYTE_MASK = 0xFF
private const val NIBBLE = 4
private const val NIBBLE_MASK = 0x0F
