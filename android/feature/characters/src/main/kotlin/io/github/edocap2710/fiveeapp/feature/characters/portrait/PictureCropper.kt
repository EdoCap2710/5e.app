package io.github.edocap2710.fiveeapp.feature.characters.portrait

import android.content.Context
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCodec
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop

/** Cuts portraits out of the pictures the player picks; main-safe. */
fun interface PictureCropper {
    /** The part of the picture at the address [uri] inside [crop]; null when the picture cannot be read. */
    suspend fun crop(
        uri: String,
        crop: PortraitCrop,
    ): Portrait?
}

/** The picture at [uri] as the crop dialog shows it: upright, and no larger than a portrait can need. */
internal fun pictureRequest(
    context: Context,
    uri: String,
): ImageRequest.Builder = ImageRequest.Builder(context).data(uri).size(MAX_PICTURE_SIDE)

/** Leaves room to zoom in on a face before the portrait gets blurred. */
private const val MAX_PICTURE_SIDE = 2048

/** Reads pictures like the crop dialog does, so that what is cut is what the player saw. */
internal class CoilPictureCropper(
    private val context: Context,
    private val codec: PortraitCodec,
) : PictureCropper {
    override suspend fun crop(
        uri: String,
        crop: PortraitCrop,
    ): Portrait? {
        val request = pictureRequest(context, uri).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult ?: return null
        return codec.crop(result.image.toBitmap(), crop)
    }
}
