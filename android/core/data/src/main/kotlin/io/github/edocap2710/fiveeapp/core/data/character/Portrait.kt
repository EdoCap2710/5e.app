package io.github.edocap2710.fiveeapp.core.data.character

/** The picture of a character: a square JPEG of at most [MAX_SIDE] pixels a side, made by the app. */
class Portrait(
    val jpeg: ByteArray,
) {
    override fun equals(other: Any?): Boolean = other is Portrait && jpeg.contentEquals(other.jpeg)

    override fun hashCode(): Int = jpeg.contentHashCode()

    companion object {
        /** Sharp at the size of the box of the printed sheet, and around 100 kB. */
        const val MAX_SIDE = 640
    }
}

/**
 * Names the portrait of a saved character without holding its bytes: a list shows many. A portrait that changes
 * gets another [changedAt], so whatever is cached under an old reference is never shown for the new one.
 */
data class PortraitRef(
    val characterId: Long,
    /** Epoch milliseconds. */
    val changedAt: Long,
)
