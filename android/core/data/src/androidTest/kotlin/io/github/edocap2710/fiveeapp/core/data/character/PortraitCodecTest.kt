package io.github.edocap2710.fiveeapp.core.data.character

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32

/** Portraits made and read with the device's own decoders, among them files made to do harm. */
@RunWith(AndroidJUnit4::class)
class PortraitCodecTest {
    private val codec = AndroidPortraitCodec()

    /** Red on the left half, blue on the right one. */
    private fun picture(
        width: Int,
        height: Int,
    ): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            bitmap.eraseColor(Color.RED)
            val right = Paint().apply { color = Color.BLUE }
            Canvas(bitmap).drawRect(width / 2f, 0f, width.toFloat(), height.toFloat(), right)
        }

    private fun Bitmap.encoded(format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG): ByteArray =
        ByteArrayOutputStream().also { compress(format, 90, it) }.toByteArray()

    private fun Portrait.decoded(): Bitmap = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)

    private fun read(bytes: ByteArray): Portrait? = runBlocking { codec.read(bytes) }

    @Test
    fun theCropTakesTheSquareOfThePicture() =
        runBlocking {
            val left = codec.crop(picture(2000, 1000), PortraitCrop(centerX = 0.1f, side = 0.8f)).decoded()

            assertEquals(Portrait.MAX_SIDE, left.width)
            assertEquals(Portrait.MAX_SIDE, left.height)
            assertTrue("all red", Color.red(left.getPixel(630, 320)) > 200 && Color.blue(left.getPixel(630, 320)) < 60)
            val middle = codec.crop(picture(2000, 1000), PortraitCrop()).decoded()
            assertTrue(Color.red(middle.getPixel(10, 320)) > 200)
            assertTrue(Color.blue(middle.getPixel(630, 320)) > 200)
        }

    @Test
    fun aSmallPictureIsNotEnlargedAndTransparencyTurnsWhite() =
        runBlocking {
            val clear = Bitmap.createBitmap(40, 60, Bitmap.Config.ARGB_8888)

            val portrait = codec.crop(clear, PortraitCrop()).decoded()

            assertEquals(40, portrait.width)
            assertEquals(40, portrait.height)
            assertEquals(Color.WHITE, portrait.getPixel(20, 20))
        }

    @Test
    fun aPortraitOfTheAppIsReadBack() {
        val portrait = runBlocking { codec.crop(picture(900, 900), PortraitCrop()) }

        val read = checkNotNull(read(portrait.jpeg)).decoded()

        assertEquals(Portrait.MAX_SIDE, read.width)
        assertTrue(Color.red(read.getPixel(10, 10)) > 200)
    }

    /** Only the pixels are kept: not what else the file carries. */
    @Test
    fun aPictureIsEncodedAnew() {
        val hidden = "<script>".toByteArray()

        val read = checkNotNull(read(picture(100, 100).encoded() + hidden))

        assertTrue("<script>" !in String(read.jpeg, Charsets.ISO_8859_1))
    }

    @Test
    fun whatIsNoPictureIsRefused() {
        val jpeg = picture(300, 300).encoded()
        assertNull(read(ByteArray(0)))
        assertNull(read("not a picture".toByteArray()))
        assertNull("only the header", read(jpeg.copyOf(20)))
        assertNull("a fake header", read(jpeg.copyOf(4) + ByteArray(5000) { (it * 31).toByte() }))
        assertNull("too many bytes", read(picture(300, 300).encoded() + ByteArray(AndroidPortraitCodec.MAX_BYTES)))
        assertNull("too many pixels", read(picture(2100, 100).encoded()))
    }

    /** A cut picture may still decode in part; either way it must not crash. */
    @Test
    fun aCutPictureNeverFails() {
        val jpeg = picture(300, 300).encoded()
        (0 until jpeg.size step 97).forEach { read(jpeg.copyOf(it)) }
    }

    /** A few bytes that claim four billion pixels. */
    @Test
    fun aPictureThatClaimsToBeHugeIsRefusedBeforeItIsDecoded() {
        val png = picture(8, 8).encoded(Bitmap.CompressFormat.PNG)
        val header = ByteBuffer.wrap(png)
        header.putInt(WIDTH_OFFSET, 65_535).putInt(WIDTH_OFFSET + 4, 65_535)
        val crc = CRC32().apply { update(png, WIDTH_OFFSET - 4, HEADER_LENGTH) }
        header.putInt(WIDTH_OFFSET - 4 + HEADER_LENGTH, crc.value.toInt())

        assertNull(read(png))
    }

    private companion object {
        /** In a PNG: after the signature, and the length and name of the header chunk. */
        const val WIDTH_OFFSET = 16

        /** Name and content of the header chunk, which its checksum covers. */
        const val HEADER_LENGTH = 17
    }
}
