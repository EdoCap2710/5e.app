package io.github.edocap2710.fiveeapp.feature.characters.portrait

import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop

/**
 * What a square window shows of a picture whose width is [aspect] times its height. Positions are fractions of the
 * window's side: the picture's shorter side fills it at [zoom] 1, and [x] and [y] move the picture's centre away from
 * the window's. The picture always covers the window.
 */
internal data class CropView(
    val aspect: Float,
    val zoom: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
) {
    /** Size of the whole picture in window sides. */
    val width: Float get() = maxOf(aspect, 1f) * zoom
    val height: Float get() = maxOf(1 / aspect, 1f) * zoom

    /** The view after moving the picture by [dx], [dy] and zooming by [factor] around its point at [pivotX], [pivotY]. */
    fun moved(
        dx: Float = 0f,
        dy: Float = 0f,
        factor: Float = 1f,
        pivotX: Float = 0f,
        pivotY: Float = 0f,
    ): CropView {
        val next = (zoom * factor).coerceIn(1f, MAX_ZOOM)
        val scale = next / zoom
        return copy(
            zoom = next,
            x = pivotX + (x - pivotX) * scale + dx,
            y = pivotY + (y - pivotY) * scale + dy,
        ).covering()
    }

    private fun covering(): CropView {
        val marginX = (width - 1) / 2
        val marginY = (height - 1) / 2
        return copy(x = x.coerceIn(-marginX, marginX), y = y.coerceIn(-marginY, marginY))
    }

    /** The part of the picture in the window. */
    fun crop(): PortraitCrop = PortraitCrop(centerX = 0.5f - x / width, centerY = 0.5f - y / height, side = 1 / zoom)

    companion object {
        const val MAX_ZOOM = 6f
    }
}
