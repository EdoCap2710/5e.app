package io.github.edocap2710.fiveeapp.feature.characters.portrait

import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import org.junit.Assert.assertEquals
import org.junit.Test

class CropViewTest {
    private fun assertCrop(
        expected: PortraitCrop,
        view: CropView,
    ) {
        val crop = view.crop()
        assertEquals(expected.centerX, crop.centerX, 0.001f)
        assertEquals(expected.centerY, crop.centerY, 0.001f)
        assertEquals(expected.side, crop.side, 0.001f)
    }

    @Test
    fun thePictureStartsWithItsMiddleInTheWindow() {
        assertCrop(PortraitCrop(0.5f, 0.5f, 1f), CropView(aspect = 1.5f))
    }

    @Test
    fun thePictureMovesUntilItsEdgeReachesTheWindow() {
        // Twice as wide as high: the left edge of the picture is half a window away.
        assertCrop(PortraitCrop(0.25f, 0.5f, 1f), CropView(aspect = 2f).moved(dx = 3f, dy = 3f))
        assertCrop(PortraitCrop(0.5f, 0.75f, 1f), CropView(aspect = 0.5f).moved(dx = -3f, dy = -3f))
    }

    @Test
    fun zoomingKeepsThePointUnderTheFingers() {
        // The corner of a square picture stays in the corner of the window.
        val corner = CropView(aspect = 1f).moved(factor = 2f, pivotX = -0.5f, pivotY = -0.5f)
        assertCrop(PortraitCrop(0.25f, 0.25f, 0.5f), corner)
        assertCrop(PortraitCrop(0.5f, 0.5f, 0.5f), CropView(aspect = 1f).moved(factor = 2f))
    }

    @Test
    fun zoomingOutCoversTheWindowAgain() {
        val corner = CropView(aspect = 1f).moved(factor = 4f, pivotX = 0.5f, pivotY = 0.5f)
        assertCrop(PortraitCrop(0.5f, 0.5f, 1f), corner.moved(factor = 0.01f))
        assertEquals(CropView.MAX_ZOOM, corner.moved(factor = 100f).zoom, 0f)
    }
}
