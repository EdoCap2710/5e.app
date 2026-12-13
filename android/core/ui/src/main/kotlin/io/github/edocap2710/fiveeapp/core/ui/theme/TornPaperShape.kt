package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

/**
 * A sheet of hand-made paper: deckled edges that wander up to [DECKLE_DEPTH] dp inward, never outward (so
 * the sheet stays inside its bounds), and optionally one bottom corner torn off along a ragged diagonal
 * that stays clear of a 16dp content padding. The pattern depends only on the position along each edge,
 * so a given size always gets the same outline.
 */
internal data class TornPaperShape(
    val tornCorner: Corner,
) : Shape {
    /** Which corner, if any, is torn off; start and end follow the layout direction. */
    enum class Corner { None, BottomStart, BottomEnd }

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val unit = density.density
        val depth = DECKLE_DEPTH * unit
        val pitch = DECKLE_PITCH * unit
        val rtl = layoutDirection == LayoutDirection.Rtl
        val tornLeft = (tornCorner == Corner.BottomStart && !rtl) || (tornCorner == Corner.BottomEnd && rtl)
        val tornRight = tornCorner != Corner.None && !tornLeft
        val tearX = TEAR_WIDTH * unit
        val tearY = TEAR_HEIGHT * unit
        val path = Path()
        val edge = Deckle(path, depth, pitch)
        path.moveTo(0f, depth * noise(0, SALT_LEFT))
        // Clockwise: top, right, bottom, left; x and y are physical.
        edge.run(0f, 0f, w, 0f, inX = 0f, inY = 1f, salt = SALT_TOP)
        edge.run(w, 0f, w, if (tornRight) h - tearY else h, inX = -1f, inY = 0f, salt = SALT_RIGHT)
        if (tornRight) tear(path, w, h - tearY, w - tearX, h, unit, w, h)
        edge.run(if (tornRight) w - tearX else w, h, if (tornLeft) tearX else 0f, h, 0f, -1f, SALT_BOTTOM)
        if (tornLeft) tear(path, tearX, h, 0f, h - tearY, unit, w, h)
        edge.run(0f, if (tornLeft) h - tearY else h, 0f, 0f, inX = 1f, inY = 0f, salt = SALT_LEFT)
        path.close()
        return Outline.Generic(path)
    }

    /** Lays deckled points along one edge, displaced toward the inside of the sheet. */
    private class Deckle(
        val path: Path,
        val depth: Float,
        val pitch: Float,
    ) {
        fun run(
            x0: Float,
            y0: Float,
            x1: Float,
            y1: Float,
            inX: Float,
            inY: Float,
            salt: Int,
        ) {
            val length = max(abs(x1 - x0), abs(y1 - y0))
            val steps = max(1, ceil(length / pitch).toInt())
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                // Points are indexed by their distance along the edge, so the pattern does not stretch.
                val along = t * length / pitch
                val d = depth * deckle(along, salt)
                path.lineTo(x0 + (x1 - x0) * t + inX * d, y0 + (y1 - y0) * t + inY * d)
            }
        }
    }

    private fun tear(
        path: Path,
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        unit: Float,
        w: Float,
        h: Float,
    ) {
        val dx = x1 - x0
        val dy = y1 - y0
        val length = sqrt(dx * dx + dy * dy)
        val steps = max(2, (length / (TEAR_PITCH * unit)).toInt())
        // Unit normal of the tear line; the jag swings to both sides of it.
        val nx = -dy / length
        val ny = dx / length
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val swing = if (i == steps) 0f else (noise(i, SALT_TEAR) * 2f - 1f) * TEAR_JAG * unit
            val x = (x0 + dx * t + nx * swing).coerceIn(0f, w)
            val y = (y0 + dy * t + ny * swing).coerceIn(0f, h)
            path.lineTo(x, y)
        }
    }

    private companion object {
        const val DECKLE_DEPTH = 1.5f
        const val DECKLE_PITCH = 2.2f
        const val TEAR_WIDTH = 18f
        const val TEAR_HEIGHT = 12f
        const val TEAR_PITCH = 1.6f
        const val TEAR_JAG = 1.1f
        const val SALT_TOP = 11
        const val SALT_RIGHT = 23
        const val SALT_BOTTOM = 37
        const val SALT_LEFT = 53
        const val SALT_TEAR = 71

        /** A slow wander plus fine fibres, from 0 (on the edge) to 1 (deepest). */
        fun deckle(
            along: Float,
            salt: Int,
        ): Float {
            val slow = along / SLOW_PERIOD
            val k = floor(slow).toInt()
            val f = slow - k
            val wander = noise(k, salt) + (noise(k + 1, salt) - noise(k, salt)) * f * f * (3f - 2f * f)
            return WANDER_WEIGHT * wander + (1f - WANDER_WEIGHT) * noise(along.toInt(), salt + 1)
        }

        const val SLOW_PERIOD = 5f
        const val WANDER_WEIGHT = 0.55f
    }
}

/** A stable pseudo-random value in [0, 1] for integer [i] and [salt]. */
internal fun noise(
    i: Int,
    salt: Int,
): Float {
    var h = i * NOISE_PRIME_1 + salt * NOISE_PRIME_2
    h = (h xor (h ushr 13)) * NOISE_PRIME_3
    h = h xor (h ushr 16)
    return (h and NOISE_MASK) / NOISE_MASK.toFloat()
}

private const val NOISE_PRIME_1 = 374761393
private const val NOISE_PRIME_2 = 668265263
private const val NOISE_PRIME_3 = 1274126177
private const val NOISE_MASK = 0xFFFF
