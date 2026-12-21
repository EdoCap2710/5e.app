package io.github.edocap2710.fiveeapp.core.data.character

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * The square of a picture that becomes the portrait. [side] is a fraction of the picture's shorter side; [centerX]
 * and [centerY] are fractions of its width and height.
 */
data class PortraitCrop(
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val side: Float = 1f,
)

/** Makes portraits out of pictures. All functions are main-safe. */
interface PortraitCodec {
    /** The part of [picture] inside [crop]. */
    suspend fun crop(
        picture: Bitmap,
        crop: PortraitCrop,
    ): Portrait

    /**
     * The portrait in [bytes], which come from a file anyone may have written: the picture is decoded and encoded
     * anew, so nothing but its pixels is kept. Null when it is not a picture, or one the app would never write.
     */
    suspend fun read(bytes: ByteArray): Portrait?
}

internal class AndroidPortraitCodec : PortraitCodec {
    override suspend fun crop(
        picture: Bitmap,
        crop: PortraitCrop,
    ): Portrait =
        withContext(Dispatchers.Default) {
            val side = (minOf(picture.width, picture.height) * crop.side).toInt().coerceAtLeast(1)
            val left = (picture.width * crop.centerX - side / 2f).toInt().coerceIn(0, picture.width - side)
            val top = (picture.height * crop.centerY - side / 2f).toInt().coerceIn(0, picture.height - side)
            encode(picture, Rect(left, top, left + side, top + side))
        }

    override suspend fun read(bytes: ByteArray): Portrait? =
        withContext(Dispatchers.Default) {
            if (bytes.size > MAX_BYTES) return@withContext null
            // The size comes first: a small file can claim a picture that does not fit in memory.
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
            val sides = 1..MAX_READ_SIDE
            if (size.outWidth !in sides || size.outHeight !in sides) return@withContext null
            val picture = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            crop(picture, PortraitCrop()).also { picture.recycle() }
        }

    /** JPEG has no transparency: what is transparent in [picture] becomes white, as on the printed sheet. */
    private fun encode(
        picture: Bitmap,
        area: Rect,
    ): Portrait {
        val side = minOf(area.width(), Portrait.MAX_SIDE)
        val square = createBitmap(side, side)
        val canvas = Canvas(square)
        canvas.drawColor(Color.WHITE)
        val whole = RectF(0f, 0f, side.toFloat(), side.toFloat())
        canvas.drawBitmap(picture.reduced(area, side), null, whole, Paint(Paint.FILTER_BITMAP_FLAG))
        val output = ByteArrayOutputStream()
        square.compress(Bitmap.CompressFormat.JPEG, QUALITY, output)
        square.recycle()
        return Portrait(output.toByteArray())
    }

    /** [area] of this picture, halved while it is over twice as large as [side]: one big step would look jagged. */
    private fun Bitmap.reduced(
        area: Rect,
        side: Int,
    ): Bitmap {
        var current = Bitmap.createBitmap(this, area.left, area.top, area.width(), area.height())
        while (current.width >= side * 2) {
            current = current.scale(current.width / 2, current.height / 2)
        }
        return current
    }

    companion object {
        private const val QUALITY = 88

        /** The app writes smaller pictures ([Portrait.MAX_SIDE]); a later version may write larger ones. */
        private const val MAX_READ_SIDE = 2048

        /** Several times the largest portrait the app writes. */
        const val MAX_BYTES = 1024 * 1024
    }
}
