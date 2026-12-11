package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageLayoutTest {
    private val viewport = Size(1000f, 2000f)

    @Test
    fun ratioComesFromTheContractSize() {
        assertEquals(792f / 1000f, imageRatio(792, 1000), 0.0001f)
    }

    @Test
    fun ratioFallsBackWhenTheSizeIsMissingOrZero() {
        assertEquals(4f / 3f, imageRatio(null, 300), 0.0001f)
        assertEquals(4f / 3f, imageRatio(300, 0), 0.0001f)
    }

    @Test
    fun extremeRatiosAreClamped() {
        assertEquals(6f, imageRatio(10_000, 10), 0.0001f)
        assertEquals(0.25f, imageRatio(10, 10_000), 0.0001f)
    }

    @Test
    fun zoomStaysBetweenOneAndTheMaximum() {
        assertEquals(1f, ZoomState().transformed(0.2f, Offset.Zero, viewport).scale)
        assertEquals(MAX_ZOOM, ZoomState().transformed(50f, Offset.Zero, viewport).scale)
    }

    @Test
    fun panIsImpossibleAtScaleOneAndBoundedWhenZoomed() {
        assertEquals(Offset.Zero, ZoomState().transformed(1f, Offset(300f, 300f), viewport).offset)
        val zoomed = ZoomState(scale = 2f).transformed(1f, Offset(5_000f, -5_000f), viewport)
        assertEquals(Offset(500f, -1000f), zoomed.offset)
    }

    @Test
    fun doubleTapZoomsInThenResets() {
        val zoomed = ZoomState().toggled()
        assertEquals(DOUBLE_TAP_ZOOM, zoomed.scale)
        assertEquals(ZoomState(), zoomed.transformed(1f, Offset(10f, 0f), viewport).toggled())
    }
}
