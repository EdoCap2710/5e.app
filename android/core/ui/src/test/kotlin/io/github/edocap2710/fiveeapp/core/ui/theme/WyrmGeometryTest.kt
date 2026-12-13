package io.github.edocap2710.fiveeapp.core.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

/**
 * The Wyrm dragon's geometry keeps the ornament rules at every card width: what lies over the card stays
 * within [CardOrnament.MaxInwardReach], and nothing reaches past the outsets its ornaments declare.
 */
class WyrmGeometryTest {
    /** Card widths in dp: a narrow inset, phones in portrait, a tablet's header at its widest. */
    private val widths = listOf(140f, 220f, 300f, 345f, 412f, 560f, 720f)

    @Test
    fun frontStretchesStayWithinTheSafeInset() {
        widths.forEach { w ->
            val depth = headerSpine(w).frontReach(w, BODY_SHADOW)
            assertTrue("width $w: the body reaches $depth into the card", depth <= DRAGON_FRONT_REACH)
        }
        assertTrue(DRAGON_FRONT_REACH <= CardOrnament.MaxInwardReach.value)
        assertTrue(FORELEG_TALON_REACH <= DRAGON_FRONT_REACH)
        val wyrmling = wyrmlingSpine(1).frontReach(400f, BODY_SHADOW)
        assertTrue("the wyrmling reaches $wyrmling", wyrmling <= DRAGON_FRONT_REACH)
    }

    @Test
    fun theBodyWeavesOverAndUnderTheFrame() {
        widths.forEach { w ->
            val spine = headerSpine(w)
            val ranges = spine.frontRanges
            // At least the tail lies over the card; wider cards add troughs over the frame between dives.
            assertTrue("width $w: no front stretch", ranges.isNotEmpty())
            assertEquals("width $w: the tail range stays open", Float.MAX_VALUE, ranges.last())
            if (w >= 345f) assertTrue("width $w: no trough over the frame", ranges.size >= 4)
            // Somewhere the body dives behind the card, out of sight.
            val dives = (0 until spine.count).any { !spine.front[it] && spine.v[it] + spine.half[it] < 0f }
            assertTrue("width $w: the body never dives behind the card", dives)
        }
    }

    @Test
    fun theTailWrapsTheEndCornerWithinItsOutset() {
        widths.forEach { w ->
            listOf(headerSpine(w), tailSpine(w, min(TAIL_LENGTH, w * TAIL_SHARE))).forEach { spine ->
                var reach = 0f
                var top = 0f
                for (k in 0 until spine.count) {
                    reach = max(reach, spine.u[k] + spine.half[k] - w)
                    top = max(top, spine.v[k] + spine.half[k] * 2f)
                }
                assertTrue("width $w: the tail reaches $reach past the end edge", reach <= TAIL_END_REACH)
                assertTrue("width $w: the body rises $top above the edge", top <= DRAGON_TOP_REACH)
                // Inside the card, the tail only crosses the corner: never more than the safe inset from
                // the end edge, unless it is behind the card.
                for (k in 0 until spine.count) {
                    if (spine.front[k] && spine.v[k] < 0f && spine.u[k] < w) {
                        val inward = min(w - spine.u[k], -spine.v[k])
                        assertTrue("width $w: tail sample $k reaches $inward", inward <= DRAGON_FRONT_REACH)
                    }
                }
            }
        }
        // The group tail starts behind the card, never before the start edge.
        assertTrue(tailSpine(140f, min(TAIL_LENGTH, 140f * TAIL_SHARE)).u[0] >= 0f)
    }

    @Test
    fun theHeadStaysWithinItsOutsets() {
        var minU = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        DragonHead.outlines.forEach { points ->
            for (i in points.indices step 2) {
                val u = DragonHead.placeU(points[i], points[i + 1])
                val v = DragonHead.placeV(points[i], points[i + 1])
                minU = min(minU, u)
                maxV = max(maxV, v)
                if (u > 0f && v < 0f) {
                    val inward = min(u, -v)
                    assertTrue("the head reaches $inward into the card at ($u, $v)", inward <= DRAGON_FRONT_REACH)
                }
            }
        }
        assertTrue("the head reaches $minU past the start edge", -minU <= DRAGON_START_REACH)
        assertTrue("the horns rise to $maxV", maxV <= DRAGON_TOP_REACH)
        val nostril = DragonHead.placeU(DragonHead.NOSTRIL_X, DragonHead.NOSTRIL_Y)
        assertTrue(
            "the breath glow reaches ${nostril - NOSTRIL_GLOW_RADIUS} past the start edge",
            nostril - NOSTRIL_GLOW_RADIUS >= -DRAGON_START_REACH,
        )
        // Embers drift up from the nostril, swaying 1.6 units either way.
        val ember = nostril - SPARK_RISE * SPARK_DRIFT - EMBER_SWAY
        assertTrue("the embers drift to $ember past the start edge", ember >= -DRAGON_START_REACH)
    }

    private companion object {
        const val EMBER_SWAY = 1.6f
    }
}
