package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class CardTiltTest {
    private val tilt = CardTilt(maxDegrees = 1.2f, maxCornerShift = 4.dp)

    @Test
    fun sameSeedGivesTheSameAngle() {
        assertEquals(tilt.degrees(42L, 900f, 600f, 2.75f), tilt.degrees(42L, 900f, 600f, 2.75f), 0f)
    }

    @Test
    fun smallCardsLeanBetweenAThirdAndAllOfTheMaximum() {
        val angles = (0L until 200L).map { tilt.degrees(it, 300f, 200f, 1f) }
        val range = tilt.maxDegrees / 3f - EPSILON..tilt.maxDegrees + EPSILON
        angles.forEach { assertTrue("angle $it", abs(it) in range) }
        assertTrue("both directions", angles.any { it > 0f } && angles.any { it < 0f })
        assertTrue("varied angles", angles.map { abs(it) }.distinct().size > 100)
    }

    @Test
    fun longCardsMoveNoCornerFurtherThanTheCap() {
        val density = 2.75f
        val width = 360f * density
        val height = 1800f * density
        val radius = hypot(width, height) / 2f
        (0L until 200L).forEach { seed ->
            val radians = Math.toRadians(tilt.degrees(seed, width, height, density).toDouble())
            val shift = radius * abs(radians)
            assertTrue("seed $seed shifts a corner by ${shift / density}dp", shift <= 4f * density + EPSILON)
        }
    }

    private companion object {
        const val EPSILON = 1e-3f
    }
}
