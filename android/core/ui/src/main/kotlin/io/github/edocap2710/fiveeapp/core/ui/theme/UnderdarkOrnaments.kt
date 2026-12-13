package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The ornaments of the Underdark theme. Like Wyrm's, each is drawn in "card units" (dp scaled by the
 * ornament's size) in local coordinates measured from the corner or edge it grows from: `u` along the
 * edge inward from the anchor side (negative values lie outside the card's side), `v` outward from the
 * anchor edge (negative values lie inside the card). In the dark the fungi, webs and water glow with the
 * scheme's primary (foxfire), secondary (amber) and tertiary (glow-worm) colours; in the light the same
 * shapes are drawn as plain ochre and verdigris fungi, grey stone and green moss. Colours come from the
 * scheme passed in, so device colours work too.
 */
internal object UnderdarkOrnaments {
    /**
     * The fungus groves, from the showpiece on the header card to the sprouts of small cards; a cluster
     * is a small grove that holds still (no spores), for cards that come and go in scrolling lists.
     */
    enum class Grove { Tall, Small, Cluster, Sprouts }

    /**
     * A grove of mushrooms rising from behind a top corner, leaning out over the card's side, on a
     * cushion of moss. Their caps glow and shed spores in the dark (the sprouts of small cards hold still).
     */
    fun fungusGrove(
        colors: ColorScheme,
        dark: Boolean,
        grove: Grove,
        end: Boolean,
    ): CardOrnament {
        val spec = groveSpec(grove)
        return CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = spec.outset(end),
            pivot = TransformOrigin(if (end) 1f else 0f, 0f),
            ambientPeriodMillis = if (spec.spores > 0) SPORE_PERIOD_MILLIS else 0,
            builder = OrnamentBuilder { grovePainter(colors, dark, spec, end) },
        )
    }

    /**
     * Stalactites hanging from the card's lower edge, wet at the tips; with [drip], a drop of water
     * gathers on the longest one and falls.
     */
    fun stalactites(
        colors: ColorScheme,
        dark: Boolean,
        drip: Boolean,
        size: Float = 1f,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(bottom = ((STALACTITE_MAX_LENGTH + if (drip) DRIP_FALL + 3f else 1f) * size).dp),
            pivot = TransformOrigin(0.5f, 1f),
            ambientPeriodMillis = if (drip) DRIP_PERIOD_MILLIS else 0,
            builder = OrnamentBuilder { stalactitePainter(colors, dark, drip, size) },
        )

    /** A cave spider let down on its thread from under the card's lower edge, swaying slowly. */
    fun spider(
        colors: ColorScheme,
        dark: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(bottom = SPIDER_REACH.dp),
            pivot = TransformOrigin(0f, 1f),
            ambientPeriodMillis = SPIDER_PERIOD_MILLIS,
            builder = OrnamentBuilder { spiderPainter(colors, dark) },
        )

    /** A cobweb strung across a corner of the card, dew on its threads (lit by the fungi in the dark). */
    fun cobweb(
        colors: ColorScheme,
        dark: Boolean,
        end: Boolean,
        top: Boolean,
        size: Float = 1f,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            inwardReach = (WEB_SPAN * WEB_SAG_REACH * size).dp,
            pivot = TransformOrigin(if (end) 1f else 0f, if (top) 0f else 1f),
            builder = OrnamentBuilder { cobwebPainter(colors, dark, end, top, size) },
        )

    /**
     * Shelves of bracket fungus growing out of a side of the card, near its top on the start side and
     * near its bottom on the end side; their lips glow in the dark and spores sift down from them.
     */
    fun brackets(
        colors: ColorScheme,
        dark: Boolean,
        end: Boolean,
    ): CardOrnament {
        val shelves = if (end) LowerShelves else UpperShelves
        val reach = shelves.maxOf { it.width } + SPORE_SIFT_OUT + 3f
        return CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = if (end) OrnamentOutset(end = reach.dp) else OrnamentOutset(start = reach.dp),
            pivot = TransformOrigin(if (end) 1f else 0f, if (end) 1f else 0f),
            ambientPeriodMillis = SPORE_PERIOD_MILLIS,
            builder = OrnamentBuilder { bracketPainter(colors, dark, end, shelves) },
        )
    }

    /**
     * A clump of moss heaped over the card's bottom-start corner, creeping along both edges, spore stalks
     * leaning out from the side.
     */
    fun moss(
        colors: ColorScheme,
        dark: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Front,
            outset = OrnamentOutset(start = MOSS_SIDE_REACH.dp, bottom = MOSS_HANG.dp),
            inwardReach = MOSS_INWARD.dp,
            pivot = TransformOrigin(0f, 1f),
            builder = OrnamentBuilder { mossPainter(colors, dark) },
        )

    /**
     * A ledge of moss along the card's top edge between the corner groves, lichen crusted, with pinhead
     * fungi glowing in it here and there in the dark.
     */
    fun mossLedge(
        colors: ColorScheme,
        dark: Boolean,
    ): CardOrnament =
        CardOrnament(
            layer = OrnamentLayer.Behind,
            outset = OrnamentOutset(top = LEDGE_REACH.dp),
            pivot = TransformOrigin(0.5f, 0f),
            builder = OrnamentBuilder { ledgePainter(colors, dark) },
        )

    /**
     * Cave rock under the content: sediment strata, cracks and grit; lichen rosettes in the light,
     * glinting mineral flecks and a wash of fungus light from the top in the dark. Its two tiles (rock, and
     * lichen or flecks, of unrelated sizes so the repeat hides) are drawn once per decor and density and
     * shared by every card.
     */
    fun rock(
        colors: ColorScheme,
        dark: Boolean,
    ): CardTexture {
        val tiles = RockTiles(colors, dark)
        val ink =
            if (dark) {
                colors.primary.copy(alpha = GLINT_ALPHA + GLOW_WASH_ALPHA)
            } else {
                colors.onSurface.copy(alpha = STRATA_ALPHA)
            }
        return CardTexture(ink = ink, builder = OrnamentBuilder { rockPainter(tiles, colors, dark) })
    }
}

/**
 * Maps local ornament coordinates (in dp at [scale]) onto the card: `u` runs from the anchor side inward,
 * `v` from the anchor edge outward (negative values are inside the card).
 */
private class CaveMap(
    scope: CacheDrawScope,
    end: Boolean,
    private val top: Boolean,
    scale: Float = 1f,
) {
    val unit = scope.density * scale
    private val width = scope.size.width
    private val height = scope.size.height
    private val right = end != scope.isRtl

    fun x(u: Float): Float = if (right) width - u * unit else u * unit

    fun y(v: Float): Float = if (top) -v * unit else height + v * unit

    fun at(
        u: Float,
        v: Float,
    ): Offset = Offset(x(u), y(v))

    fun len(d: Float): Float = d * unit

    /** [v] moved by [d] towards the top of the screen, whichever edge the map is anchored to. */
    fun lift(
        v: Float,
        d: Float,
    ): Float = if (top) v + d else v - d

    fun Path.move(
        u: Float,
        v: Float,
    ) = moveTo(x(u), y(v))

    fun Path.line(
        u: Float,
        v: Float,
    ) = lineTo(x(u), y(v))

    fun Path.quad(
        cu: Float,
        cv: Float,
        u: Float,
        v: Float,
    ) = quadraticTo(x(cu), y(cv), x(u), y(v))

    fun Path.cubic(
        u1: Float,
        v1: Float,
        u2: Float,
        v2: Float,
        u: Float,
        v: Float,
    ) = cubicTo(x(u1), y(v1), x(u2), y(v2), x(u), y(v))

    fun oval(
        cu: Float,
        cv: Float,
        ru: Float,
        rv: Float,
    ): Rect {
        val a = at(cu - ru, cv - rv)
        val b = at(cu + ru, cv + rv)
        return Rect(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y))
    }
}

/** A repeatable pseudo-random number in [0, 1) for index [k]: layouts look hand-placed but never change. */
private fun noise(
    k: Int,
    salt: Float,
): Float {
    val s = sin(k * 12.9898f + salt * 78.233f) * 43758.547f
    return s - floor(s)
}

private const val TWO_PI = (2 * PI).toFloat()

/** Fades a particle in over the first part of its life [t] and out over the rest. */
private fun lifeFade(t: Float): Float = min(1f, t * 6f) * (1f - t)

// ---------------------------------------------------------------------------------------------------
// Fungus groves

/**
 * One mushroom: its stem rises from [baseU] (under the card) to [topU] at height [height], where its cap
 * of radii [rx] and [ry] sits, tilted by [tilt] (its start rim that much higher); [amber] picks the
 * secondary glow over the primary one.
 */
private class Mushroom(
    val baseU: Float,
    val topU: Float,
    val height: Float,
    val rx: Float,
    val ry: Float,
    val tilt: Float,
    val amber: Boolean,
)

private class GroveSpec(
    val mushrooms: List<Mushroom>,
    val scale: Float,
    val spores: Int,
) {
    fun outset(end: Boolean): OrnamentOutset {
        val top = mushrooms.maxOf { it.height + it.ry + abs(it.tilt) } + if (spores > 0) SPORE_RISE else 2f
        val side = max(0f, -mushrooms.minOf { it.topU - it.rx }) + GLOW_MARGIN
        val o = OrnamentOutset(top = (top * scale).dp)
        return if (end) o.copy(end = (side * scale).dp) else o.copy(start = (side * scale).dp)
    }
}

private val TallGrove =
    GroveSpec(
        mushrooms =
            listOf(
                Mushroom(baseU = 5f, topU = -3f, height = 13f, rx = 6.5f, ry = 4.8f, tilt = -2.5f, amber = true),
                Mushroom(baseU = 18f, topU = 6f, height = 27f, rx = 14f, ry = 9.5f, tilt = -2.5f, amber = false),
                Mushroom(baseU = 33f, topU = 36f, height = 16f, rx = 9f, ry = 6.2f, tilt = 1f, amber = true),
                Mushroom(baseU = 46f, topU = 50f, height = 8f, rx = 5.2f, ry = 3.8f, tilt = 1f, amber = false),
                Mushroom(baseU = 56f, topU = 59f, height = 3.5f, rx = 3.2f, ry = 2.4f, tilt = 0.5f, amber = true),
            ),
        scale = 1.25f,
        spores = 9,
    )

private val SmallGrove =
    GroveSpec(
        mushrooms =
            listOf(
                Mushroom(baseU = 5f, topU = -6f, height = 8f, rx = 4f, ry = 3f, tilt = -2f, amber = false),
                Mushroom(baseU = 15f, topU = 11f, height = 16f, rx = 8f, ry = 5.5f, tilt = -1.5f, amber = true),
                Mushroom(baseU = 27f, topU = 30f, height = 9f, rx = 5.5f, ry = 4f, tilt = 1f, amber = false),
            ),
        scale = 1.1f,
        spores = 4,
    )

private val Cluster = GroveSpec(SmallGrove.mushrooms, scale = 1f, spores = 0)

private val Sprouts =
    GroveSpec(
        mushrooms =
            listOf(
                Mushroom(baseU = 12f, topU = 9f, height = 10f, rx = 6f, ry = 4f, tilt = -1f, amber = false),
                Mushroom(baseU = 22f, topU = 24f, height = 6f, rx = 4f, ry = 3f, tilt = 0.5f, amber = true),
                Mushroom(baseU = 30f, topU = 31f, height = 3.5f, rx = 2.8f, ry = 2f, tilt = 0f, amber = false),
            ),
        scale = 1.05f,
        spores = 0,
    )

private fun groveSpec(grove: UnderdarkOrnaments.Grove): GroveSpec =
    when (grove) {
        UnderdarkOrnaments.Grove.Tall -> TallGrove
        UnderdarkOrnaments.Grove.Small -> SmallGrove
        UnderdarkOrnaments.Grove.Cluster -> Cluster
        UnderdarkOrnaments.Grove.Sprouts -> Sprouts
    }

private const val SPORE_PERIOD_MILLIS = 9000
private const val SPORE_RISE = 7f
private const val SPORE_RADIUS = 1.1f
private const val SPORE_HALO = 3.2f
private const val SPORE_HALO_ALPHA = 0.28f
private const val GLOW_MARGIN = 3f
private const val HALO_SPREAD = 1.5f
private const val HALO_ALPHA = 0.55f
private const val HALO_REST = 0.75f
private const val HALO_SWING = 0.25f
private const val STEM_BASE = -10f
private const val GILLS = 6
private const val MOSS_BUMP = 3.2f

/** The caps, stems, gills and spots of a grove, by glow colour; built once per card size. */
private class GrovePaths {
    val stems = Path()
    val greenCaps = Path()
    val amberCaps = Path()
    val gills = Path()
    val spots = Path()
    val moss = Path()
    val mossTips = Path()
    val mossStalks = Path()
    val rims = Path()
}

private fun CacheDrawScope.grovePainter(
    colors: ColorScheme,
    dark: Boolean,
    spec: GroveSpec,
    end: Boolean,
): OrnamentPainter {
    val map = CaveMap(this, end, top = true, scale = spec.scale)
    val paths = GrovePaths()
    spec.mushrooms.forEach { addMushroom(map, it, paths) }
    addMossCushion(map, spec, paths)

    val tallest = spec.mushrooms.maxOf { it.height + it.ry }
    val greenCap: Brush
    val amberCap: Brush
    val stemFill: Brush
    if (dark) {
        // Foxfire: the whole cap glows, brightest towards the rim where the light spills from the gills.
        greenCap = Brush.verticalGradient(listOf(colors.primary, colors.onPrimaryContainer), map.y(tallest), map.y(8f))
        amberCap =
            Brush.verticalGradient(
                listOf(colors.secondary, colors.onSecondaryContainer),
                map.y(tallest * 0.7f),
                map.y(6f),
            )
        stemFill = Brush.verticalGradient(listOf(colors.onSurfaceVariant, colors.surfaceVariant), map.y(20f), map.y(0f))
    } else {
        greenCap = Brush.verticalGradient(listOf(colors.tertiary, colors.tertiaryContainer), map.y(tallest), map.y(6f))
        amberCap =
            Brush.verticalGradient(
                listOf(colors.secondary, colors.secondaryContainer),
                map.y(tallest * 0.7f),
                map.y(4f),
            )
        stemFill =
            Brush.verticalGradient(listOf(colors.surfaceContainerLowest, colors.surfaceVariant), map.y(20f), map.y(0f))
    }
    val gillColor = if (dark) colors.primaryContainer.copy(alpha = 0.75f) else colors.onSurface.copy(alpha = 0.3f)
    val spotColor = if (dark) colors.primaryContainer.copy(alpha = 0.55f) else colors.surfaceContainerLowest
    val rimColor = if (dark) colors.inverseOnSurface.copy(alpha = 0.5f) else colors.onSurface.copy(alpha = 0.25f)
    val outline = colors.onSurface.copy(alpha = if (dark) 0.25f else 0.5f)
    val mossColor = if (dark) colors.primaryContainer else colors.primary
    val mossTipColor = if (dark) colors.primary.copy(alpha = 0.8f) else colors.primaryContainer
    val thin = Stroke(width = map.len(0.7f), cap = StrokeCap.Round)
    val hair = Stroke(width = map.len(0.5f), cap = StrokeCap.Round)

    val halos = if (dark) GroveHalos(map, spec, colors) else null
    val spores = if (spec.spores > 0) GroveSpores(map, spec, colors, dark) else null
    return OrnamentPainter { phase ->
        halos?.draw(this, phase)
        drawPath(paths.stems, stemFill)
        drawPath(paths.stems, outline, style = hair)
        drawPath(paths.mossStalks, mossTipColor, style = hair)
        drawPath(paths.moss, mossColor)
        drawPath(paths.mossTips, mossTipColor)
        drawPath(paths.greenCaps, greenCap)
        drawPath(paths.amberCaps, amberCap)
        drawPath(paths.greenCaps, outline, style = thin)
        drawPath(paths.amberCaps, outline, style = thin)
        drawPath(paths.gills, gillColor, style = hair)
        drawPath(paths.rims, rimColor, style = thin)
        drawPath(paths.spots, spotColor)
        spores?.draw(this, phase)
    }
}

private fun addMushroom(
    map: CaveMap,
    m: Mushroom,
    paths: GrovePaths,
) = with(map) {
    // A tapering stem, bowed as it leans from its base towards the cap.
    val baseHalf = max(1.2f, m.rx * 0.2f)
    val topHalf = max(0.9f, m.rx * 0.14f)
    val bendU = (m.baseU + m.topU) / 2f + (m.baseU - m.topU) * 0.25f
    paths.stems.apply {
        move(m.baseU - baseHalf, STEM_BASE)
        quad(bendU - baseHalf, m.height * 0.5f, m.topU - topHalf, m.height)
        line(m.topU + topHalf, m.height)
        quad(bendU + baseHalf, m.height * 0.5f, m.baseU + baseHalf, STEM_BASE)
        close()
    }
    // The cap: a dome over a shallow, gilled underside; tilted by raising one rim.
    val su = m.topU - m.rx
    val eu = m.topU + m.rx
    val sv = m.height + m.tilt / 2f
    val ev = m.height - m.tilt / 2f
    val crown = m.height + m.ry
    val cap = if (m.amber) paths.amberCaps else paths.greenCaps
    cap.apply {
        move(su, sv)
        cubic(su, sv + m.ry * 0.75f, m.topU - m.rx * 0.6f, crown, m.topU, crown)
        cubic(m.topU + m.rx * 0.6f, crown, eu, ev + m.ry * 0.75f, eu, ev)
        quad(m.topU, m.height - m.ry * 0.45f, su, sv)
        close()
    }
    paths.rims.move(su, sv)
    paths.rims.quad(m.topU, m.height - m.ry * 0.45f, eu, ev)
    // Gills: fine lines fanning from under the crown to the rim.
    for (k in 1 until GILLS) {
        val f = k / GILLS.toFloat()
        val ru = su + (eu - su) * f
        val rv = sv + (ev - sv) * f - m.ry * 0.36f * sin(PI.toFloat() * f)
        paths.gills.move(m.topU + (ru - m.topU) * 0.25f, m.height - m.ry * 0.08f)
        paths.gills.line(ru, rv + m.ry * 0.12f)
    }
    // Spots on the larger caps.
    if (m.rx >= 5.5f) {
        val spots = (m.rx / 3f).toInt()
        for (k in 0 until spots) {
            val f = (k + 0.5f) / spots
            val su2 = m.topU + m.rx * 0.75f * (f * 2f - 1f)
            val sv2 = m.height + m.ry * (0.45f + 0.35f * sin(PI.toFloat() * f))
            val r = m.rx * (0.07f + 0.04f * noise(k, m.rx))
            paths.spots.addOval(oval(su2, sv2, r * 1.3f, r))
        }
    }
}

private fun addMossCushion(
    map: CaveMap,
    spec: GroveSpec,
    paths: GrovePaths,
) = with(map) {
    val from = spec.mushrooms.minOf { it.baseU } - 4f
    val to = spec.mushrooms.maxOf { it.baseU } + 7f
    var u = from
    var k = 0
    while (u < to) {
        // Bumps of uneven size and height, so the cushion reads as moss and not as a row of beads.
        val r = MOSS_BUMP * (0.55f + 0.8f * noise(k, 3.1f))
        val lift = r * (0.4f * noise(k, 4.2f) - 0.1f)
        paths.moss.addOval(oval(u, lift, r, r * 0.85f))
        // Every other bump puts up a spore stalk with its capsule.
        if (k % 2 == 0) {
            val top = lift + r * 0.7f + 2f + 2.5f * noise(k, 6.3f)
            val lean = 1.6f * noise(k, 7.4f) - 0.8f
            paths.mossStalks.move(u, lift + r * 0.5f)
            paths.mossStalks.quad(u + lean * 0.2f, (lift + top) / 2f, u + lean, top)
            paths.mossTips.addOval(oval(u + lean, top + 0.5f, 0.55f, 0.8f))
        }
        u += r * 0.95f
        k++
    }
}

/** The glow around each cap in the dark, breathing out of step from cap to cap. */
private class GroveHalos(
    map: CaveMap,
    spec: GroveSpec,
    colors: ColorScheme,
) {
    private val centers = spec.mushrooms.map { map.at(it.topU, it.height + it.ry * 0.3f) }
    private val radii = spec.mushrooms.map { map.len(it.rx * HALO_SPREAD + 2f) }
    private val brushes =
        spec.mushrooms.mapIndexed { i, m ->
            val glow = if (m.amber) colors.secondary else colors.primary
            Brush.radialGradient(
                0f to glow.copy(alpha = HALO_ALPHA),
                0.5f to glow.copy(alpha = HALO_ALPHA * 0.45f),
                1f to Color.Transparent,
                center = centers[i],
                radius = radii[i],
            )
        }
    private val animated = spec.spores > 0

    fun draw(
        scope: DrawScope,
        phase: Float,
    ) {
        for (i in brushes.indices) {
            val pulse = if (animated) HALO_REST + HALO_SWING * sin(TWO_PI * (2f * phase + i * 0.37f)) else HALO_REST
            scope.drawCircle(brushes[i], radii[i], centers[i], alpha = pulse)
        }
    }
}

/** Spores shed from under the caps, drifting up and outward on the cave's air. */
private class GroveSpores(
    private val map: CaveMap,
    spec: GroveSpec,
    colors: ColorScheme,
    private val dark: Boolean,
) {
    private val count = spec.spores
    private val startU = FloatArray(count)
    private val startV = FloatArray(count)
    private val offset = FloatArray(count) { noise(it, 5.7f) }
    private val speed = IntArray(count) { 1 + (noise(it, 9.1f) * 2f).toInt() }
    private val sway = FloatArray(count) { 1.5f + 2.5f * noise(it, 2.3f) }
    private val color = Array(count) { if (it % 3 == 1) colors.secondary else colors.primary }
    private val radius = map.len(SPORE_RADIUS)

    init {
        for (k in 0 until count) {
            val m = spec.mushrooms[k % spec.mushrooms.size]
            startU[k] = m.topU + m.rx * (noise(k, 1.9f) * 1.6f - 0.8f)
            startV[k] = m.height + m.ry * 0.2f
        }
    }

    fun draw(
        scope: DrawScope,
        phase: Float,
    ) {
        for (k in 0 until count) {
            val t = (phase * speed[k] + offset[k]) % 1f
            val fade = lifeFade(t)
            val u = startU[k] - t * 4f + sway[k] * sin(TWO_PI * (t + offset[k]))
            val v = startV[k] + t * (SPORE_RISE + 6f)
            val c = map.at(u, v)
            if (dark) scope.drawCircle(color[k], radius * SPORE_HALO, c, alpha = fade * SPORE_HALO_ALPHA)
            scope.drawCircle(color[k], radius, c, alpha = fade * if (dark) 1f else 0.55f)
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Stalactites

private const val STALACTITE_MAX_LENGTH = 22f
private const val STALACTITE_PITCH = 13f
private const val DRIP_FALL = 11f
private const val DRIP_PERIOD_MILLIS = 5200
private const val DRIP_RADIUS = 1.7f
private const val DRIP_GROW = 0.6f
private const val DRIP_LAND = 0.82f

private fun CacheDrawScope.stalactitePainter(
    colors: ColorScheme,
    dark: Boolean,
    drip: Boolean,
    size: Float,
): OrnamentPainter {
    val map = CaveMap(this, end = false, top = false, scale = size)
    val widthUnits = this.size.width / map.unit
    val rock = Path()
    val sheen = Path()
    val rings = Path()
    val first = widthUnits * 0.2f
    val last = widthUnits * 0.88f
    val count = max(0, floor((last - first) / STALACTITE_PITCH).toInt())
    val tips = ArrayList<Offset>(count)
    var dripTip = Offset.Zero
    var longest = 0f
    for (k in 0 until count) {
        // Gaps here and there, so they hang in clusters rather than as a comb.
        if (noise(k, 4.4f) < 0.22f) continue
        val u = first + k * STALACTITE_PITCH + noise(k, 7.7f) * 3f
        val w = 6f + noise(k, 1.3f) * 6f
        val l = 4f + noise(k, 8.8f) * (STALACTITE_MAX_LENGTH - 4f)
        val tipU = u + w * (0.4f + noise(k, 2.6f) * 0.2f)
        with(map) {
            // Flanks that pinch in under a rounded root, like dripstone.
            rock.move(u, -3f)
            rock.cubic(u + w * 0.05f, l * 0.25f, tipU - w * 0.16f, l * 0.6f, tipU, l)
            rock.cubic(tipU + w * 0.12f, l * 0.55f, u + w * 0.95f, l * 0.3f, u + w, -3f)
            rock.close()
            // Growth rings where the mineral was laid down.
            for (f in floatArrayOf(0.25f, 0.5f)) {
                val half = w * (0.42f - 0.5f * f) * (1f - f)
                val cu = u + (tipU - u) * (0.5f + f * 0.5f) + w * (0.5f - 0.5f * f) * (1f - f) * 0f
                rings.move(cu - half, l * f)
                rings.quad(cu, l * f + 1.2f, cu + half, l * f)
            }
            // Wet sheen down one flank.
            sheen.move(u + w * 0.3f, 1f)
            sheen.quad(u + w * 0.42f, l * 0.5f, tipU - 0.2f, l - 1.2f)
        }
        val tip = map.at(tipU, l)
        tips += tip
        if (l > longest) {
            longest = l
            dripTip = tip
        }
    }
    val fill =
        if (dark) {
            Brush.verticalGradient(
                listOf(colors.surfaceVariant, colors.outline),
                map.y(0f),
                map.y(STALACTITE_MAX_LENGTH),
            )
        } else {
            Brush.verticalGradient(
                listOf(colors.surfaceContainer, colors.outline),
                map.y(0f),
                map.y(STALACTITE_MAX_LENGTH),
            )
        }
    val edge = colors.onSurface.copy(alpha = if (dark) 0.2f else 0.35f)
    val sheenColor = if (dark) colors.tertiary.copy(alpha = 0.45f) else colors.surfaceContainerLowest.copy(alpha = 0.8f)
    val water = colors.tertiary
    val hair = Stroke(width = map.len(0.6f))
    val sheenStroke = Stroke(width = map.len(0.8f), cap = StrokeCap.Round)
    val tipRadius = map.len(0.9f)
    val dropRadius = map.len(DRIP_RADIUS)
    val fall = map.len(DRIP_FALL)
    return OrnamentPainter { phase ->
        drawPath(rock, fill)
        drawPath(rock, edge, style = hair)
        drawPath(rings, edge, style = hair)
        drawPath(sheen, sheenColor, style = sheenStroke)
        for (i in tips.indices) {
            if (dark) drawCircle(water, tipRadius * 3f, tips[i], alpha = 0.18f)
            drawCircle(water, tipRadius, tips[i], alpha = if (dark) 0.85f else 0.5f)
        }
        if (drip && phase > 0f) {
            // The drop swells at the tip, then falls and fades; phase 0 (animations off) shows none.
            val r: Float
            val dy: Float
            val alpha: Float
            if (phase < DRIP_GROW) {
                r = dropRadius * (phase / DRIP_GROW)
                dy = r * 0.6f
                alpha = 1f
            } else if (phase < DRIP_LAND) {
                val f = (phase - DRIP_GROW) / (DRIP_LAND - DRIP_GROW)
                r = dropRadius * (1f - 0.3f * f)
                dy = dropRadius * 0.6f + fall * f * f
                alpha = 1f - f
            } else {
                r = 0f
                dy = 0f
                alpha = 0f
            }
            if (alpha > 0f) {
                val c = Offset(dripTip.x, dripTip.y + dy)
                if (dark) drawCircle(water, r * 2.6f, c, alpha = alpha * 0.25f)
                drawCircle(water, r, c, alpha = alpha)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Spider

private const val SPIDER_U = 26f
private const val SPIDER_DROP = 12f
private const val SPIDER_SCALE = 1.3f
private const val SPIDER_REACH = 25f * SPIDER_SCALE
private const val SPIDER_PERIOD_MILLIS = 6400
private const val SPIDER_SWAY_DEGREES = 6f
private const val SPIDER_BOB = 1.6f

// Leg joints of one side, relative to the cephalothorax: knee then foot, front leg first.
private val SpiderKnees = floatArrayOf(4.5f, -3.8f, 5.6f, -1.6f, 5.6f, 1.0f, 4.6f, 3.2f)
private val SpiderFeet = floatArrayOf(7.0f, -0.8f, 8.8f, 0.8f, 8.6f, 3.6f, 6.6f, 6.8f)

private fun CacheDrawScope.spiderPainter(
    colors: ColorScheme,
    dark: Boolean,
): OrnamentPainter {
    val map = CaveMap(this, end = false, top = false, scale = SPIDER_SCALE)
    val headV = SPIDER_DROP + 2.2f
    val legs = Path()
    with(map) {
        for (side in intArrayOf(-1, 1)) {
            for (k in 0 until 4) {
                legs.move(SPIDER_U, headV)
                legs.line(SPIDER_U + side * SpiderKnees[2 * k], headV + SpiderKnees[2 * k + 1])
                legs.line(SPIDER_U + side * SpiderFeet[2 * k], headV + SpiderFeet[2 * k + 1])
            }
        }
    }
    val body =
        Path().apply {
            addOval(map.oval(SPIDER_U, headV, 2.2f, 2f))
            addOval(map.oval(SPIDER_U, headV + 4.6f, 3.3f, 4f))
        }
    // A chevron on the abdomen and two eye glints: the only colour on a grey spider.
    val mark =
        Path().apply {
            with(map) {
                move(SPIDER_U - 1.6f, headV + 3.4f)
                line(SPIDER_U, headV + 5.2f)
                line(SPIDER_U + 1.6f, headV + 3.4f)
            }
        }
    val anchor = map.at(SPIDER_U, 0f)
    val threadEnd = map.y(SPIDER_DROP)
    val bodyColor = if (dark) colors.onSurfaceVariant else colors.onSurface
    val threadColor = colors.onSurface.copy(alpha = if (dark) 0.45f else 0.55f)
    val accent = colors.secondary
    val eyeL = map.at(SPIDER_U - 0.8f, headV + 1.2f)
    val eyeR = map.at(SPIDER_U + 0.8f, headV + 1.2f)
    val legStroke = Stroke(width = map.len(0.85f), cap = StrokeCap.Round)
    val markStroke = Stroke(width = map.len(0.8f), cap = StrokeCap.Round)
    val threadWidth = map.len(0.5f)
    val eyeRadius = map.len(0.45f)
    val bob = map.len(SPIDER_BOB)
    return OrnamentPainter { phase ->
        val swing = SPIDER_SWAY_DEGREES * sin(TWO_PI * phase)
        val dy = bob * sin(TWO_PI * 2f * phase)
        rotate(swing, anchor) {
            drawLine(threadColor, anchor, Offset(anchor.x, threadEnd + dy), strokeWidth = threadWidth)
            translate(top = dy) {
                drawPath(legs, bodyColor, style = legStroke)
                drawPath(body, bodyColor)
                drawPath(mark, accent, style = markStroke)
                drawCircle(accent, eyeRadius, eyeL)
                drawCircle(accent, eyeRadius, eyeR)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Cobweb

/** How far along each edge the web is anchored from its corner. */
private const val WEB_SPAN = 32f

/** Where the frame thread's control point sits on the diagonal, as a fraction of [WEB_SPAN]. */
private const val WEB_FRAME_PULL = 0.25f

/**
 * The deepest point of the frame from either edge, as a fraction of [WEB_SPAN]: the middle of the
 * quadratic, `0.25 * span + 0.5 * pull * span`. Every ring and radial lies inside the frame.
 */
private const val WEB_SAG_REACH = 0.25f + 0.5f * WEB_FRAME_PULL
private const val WEB_RADIALS = 6
private val WebRings = floatArrayOf(0.22f, 0.4f, 0.57f, 0.73f, 0.87f)

private fun CacheDrawScope.cobwebPainter(
    colors: ColorScheme,
    dark: Boolean,
    end: Boolean,
    top: Boolean,
    size: Float,
): OrnamentPainter {
    val map = CaveMap(this, end, top, size)
    // The frame thread sags from one edge to the other towards the corner (a quadratic through C).
    val c = WEB_SPAN * WEB_FRAME_PULL
    val frameU = FloatArray(WEB_RADIALS)
    val frameV = FloatArray(WEB_RADIALS)
    for (i in 0 until WEB_RADIALS) {
        val t = i / (WEB_RADIALS - 1f)
        val s = 1f - t
        frameU[i] = s * s * WEB_SPAN + 2f * s * t * c
        frameV[i] = -(2f * s * t * c + t * t * WEB_SPAN)
    }
    val web = Path()
    val dew = ArrayList<Offset>()
    with(map) {
        web.move(WEB_SPAN, 0f)
        web.quad(c, -c, 0f, -WEB_SPAN)
        for (i in 0 until WEB_RADIALS) {
            web.move(0f, 0f)
            web.line(frameU[i], frameV[i])
        }
        WebRings.forEachIndexed { r, f ->
            for (i in 0 until WEB_RADIALS - 1) {
                val au = frameU[i] * f
                val av = frameV[i] * f
                val bu = frameU[i + 1] * f
                val bv = frameV[i + 1] * f
                // Each strand sags a little towards the corner, as silk does.
                web.move(au, av)
                web.quad((au + bu) * 0.43f, (av + bv) * 0.43f, bu, bv)
                if ((i + r) % 4 == 1) dew += at((au + bu) * 0.45f, (av + bv) * 0.45f)
            }
        }
        // A torn strand hanging loose from the frame, close along the side edge.
        val loose = WEB_RADIALS - 2
        web.move(frameU[loose], frameV[loose])
        web.quad(frameU[loose] + 1f, map.lift(frameV[loose], -3f), frameU[loose] * 0.6f, map.lift(frameV[loose], -6f))
    }
    val silk = colors.onSurface.copy(alpha = if (dark) 0.55f else 0.5f)
    val dewColor = if (dark) colors.tertiary else colors.surfaceContainerLowest
    val dewRim = colors.onSurface.copy(alpha = 0.35f)
    val strand = Stroke(width = max(1f, map.len(0.55f)), cap = StrokeCap.Round)
    val dewRadius = map.len(0.9f)
    val rim = Stroke(width = max(1f, map.len(0.4f)))
    return OrnamentPainter {
        drawPath(web, silk, style = strand)
        for (i in dew.indices) {
            if (dark) drawCircle(dewColor, dewRadius * 2.6f, dew[i], alpha = 0.3f)
            drawCircle(dewColor, dewRadius, dew[i])
            if (!dark) drawCircle(dewRim, dewRadius, dew[i], style = rim)
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Bracket fungi

/**
 * One shelf of bracket fungus, [depth] along the side from the anchor edge, jutting [width] out and
 * [thickness] high above and below its middle.
 */
private class Shelf(
    val depth: Float,
    val width: Float,
    val thickness: Float,
)

private val UpperShelves = listOf(Shelf(22f, 15f, 9f), Shelf(37f, 11f, 7f), Shelf(48f, 7f, 4.5f))
private val LowerShelves = listOf(Shelf(42f, 8.5f, 5.5f), Shelf(28f, 13f, 8.5f))

/**
 * Adds the outline of [shelf] at [f] of its size: from the edge above, round its lip and back to the
 * edge below; [closed] along the edge for a fill, open for a band or the lip.
 */
private fun Path.fan(
    map: CaveMap,
    shelf: Shelf,
    f: Float,
    closed: Boolean,
) = with(map) {
    val v = -shelf.depth
    val w = shelf.width * f
    val t = shelf.thickness * f
    move(if (closed) 1.5f else 0f, lift(v, t))
    cubic(-w * 0.55f, lift(v, t), -w, lift(v, t * 0.55f), -w, v)
    cubic(-w, lift(v, -t * 0.55f), -w * 0.55f, lift(v, -t), if (closed) 1.5f else 0f, lift(v, -t))
    if (closed) close()
}

private const val SPORE_SIFT_OUT = 4f
private const val SPORE_SIFT_DOWN = 16f
private const val SPORES_PER_SHELF = 2

private fun CacheDrawScope.bracketPainter(
    colors: ColorScheme,
    dark: Boolean,
    end: Boolean,
    shelves: List<Shelf>,
): OrnamentPainter {
    // The start side grows down from the top edge, the end side up from the bottom edge.
    val map = CaveMap(this, end, top = !end)
    // Each shelf is a fan seen from the front: a half-ellipse jutting from the edge, banded in zones
    // like a turkey tail, its lip the brightest (glowing in the dark).
    val bodies = shelves.map { s -> Path().apply { fan(map, s, 1f, closed = true) } }
    val bands = Path()
    val lips = Path()
    shelves.forEach { s ->
        for (f in floatArrayOf(0.42f, 0.7f)) bands.fan(map, s, f, closed = false)
        lips.fan(map, s, 1f, closed = false)
    }
    val zones =
        if (dark) {
            listOf(colors.surfaceVariant, colors.secondaryContainer, colors.secondary)
        } else {
            listOf(colors.secondary, colors.secondary, colors.secondaryContainer)
        }
    val fills = shelves.map { s -> Brush.radialGradient(zones, map.at(0f, -s.depth), map.len(s.width)) }
    val bandColor = if (dark) colors.secondary.copy(alpha = 0.5f) else colors.onSecondaryContainer.copy(alpha = 0.35f)
    val lipColor = if (dark) colors.secondary else colors.surfaceContainerLowest
    val outline = colors.onSurface.copy(alpha = if (dark) 0.25f else 0.45f)
    val hair = Stroke(width = map.len(0.6f))
    val bandStroke = Stroke(width = map.len(0.7f), cap = StrokeCap.Round)
    val lipStroke = Stroke(width = map.len(1.5f), cap = StrokeCap.Round)
    val haloCenters = shelves.map { map.at(-it.width * 0.75f, -it.depth) }
    val haloRadii = shelves.map { map.len(it.width * 0.8f + 3f) }
    val halos =
        if (dark) {
            shelves.indices.map { i ->
                Brush.radialGradient(
                    listOf(colors.secondary.copy(alpha = HALO_ALPHA), Color.Transparent),
                    haloCenters[i],
                    haloRadii[i],
                )
            }
        } else {
            emptyList()
        }
    val sporeCount = shelves.size * SPORES_PER_SHELF
    val sporeU = FloatArray(sporeCount) { -shelves[it / SPORES_PER_SHELF].width * (0.35f + 0.4f * noise(it, 6.6f)) }
    val sporeV =
        FloatArray(sporeCount) {
            val s = shelves[it / SPORES_PER_SHELF]
            map.lift(-s.depth, -s.thickness * 0.8f)
        }
    val sporeOffset = FloatArray(sporeCount) { noise(it, 3.3f) }
    val sporeColor = if (dark) colors.secondary else colors.secondary.copy(alpha = 0.6f)
    val sporeRadius = map.len(SPORE_RADIUS * 0.9f)
    return OrnamentPainter { phase ->
        for (i in halos.indices) {
            drawCircle(
                halos[i],
                haloRadii[i],
                haloCenters[i],
                alpha =
                    HALO_REST + HALO_SWING * sin(TWO_PI * (phase + i * 0.3f)),
            )
        }
        for (i in bodies.indices) {
            drawPath(bodies[i], fills[i])
            drawPath(bodies[i], outline, style = hair)
        }
        drawPath(bands, bandColor, style = bandStroke)
        drawPath(lips, lipColor, style = lipStroke)
        for (k in 0 until sporeCount) {
            val t = (phase + sporeOffset[k]) % 1f
            val fade = lifeFade(t)
            val u = sporeU[k] - t * SPORE_SIFT_OUT
            val v = map.lift(sporeV[k], -t * SPORE_SIFT_DOWN)
            val c = map.at(u + 1.2f * sin(TWO_PI * (2f * t + sporeOffset[k])), v)
            if (dark) drawCircle(sporeColor, sporeRadius * SPORE_HALO, c, alpha = fade * SPORE_HALO_ALPHA)
            drawCircle(sporeColor, sporeRadius, c, alpha = fade)
        }
    }
}

// ---------------------------------------------------------------------------------------------------
// Moss

private const val MOSS_HANG = 9f
private const val MOSS_SIDE_REACH = 10f
private const val MOSS_INWARD = 5f
private const val MOSS_BOTTOM_SPAN = 38f
private const val MOSS_SIDE_SPAN = 28f

/** The bumps of a moss clump: centre (u, v) and radius, in card units; built once per card size. */
private class MossClump {
    val cushion = Path()
    val shade = Path()
    val lights = Path()
    val stalks = Path()
    val capsules = Path()

    fun bump(
        map: CaveMap,
        u: Float,
        v: Float,
        r: Float,
        k: Int,
    ) = with(map) {
        // Never deeper than MOSS_INWARD inside the card from the nearer edge.
        // A bump may sit deep along one edge as long as it stays near the other.
        val radius = min(r, max(MOSS_INWARD - u, MOSS_INWARD + v)).coerceAtLeast(0.8f)
        cushion.addOval(oval(u, v, radius, radius * 0.9f))
        shade.addOval(oval(u + 0.3f, v + 0.7f, radius, radius * 0.9f))
        if (k % 3 == 0) lights.addOval(oval(u - radius * 0.3f, v - radius * 0.4f, radius * 0.3f, radius * 0.18f))
    }
}

private fun CacheDrawScope.mossPainter(
    colors: ColorScheme,
    dark: Boolean,
): OrnamentPainter {
    val map = CaveMap(this, end = false, top = false)
    val clump = MossClump()
    var k = 0
    // The heart of the clump, heaped over the corner.
    for (i in 0 until 7) {
        clump.bump(map, -3f + noise(i, 1.1f) * 5f, 2.5f - noise(i, 2.2f) * 4f, 4f + 2f * noise(i, 3.3f), k++)
    }
    // An arm along the lower edge and one up the side, thinning out as they creep away from the corner.
    var u = 2f
    while (u < MOSS_BOTTOM_SPAN) {
        val w = 1f - u / MOSS_BOTTOM_SPAN
        clump.bump(map, u, 1.6f + noise(k, 4.4f), 1.4f + 2.6f * w * (0.6f + 0.4f * noise(k, 5.5f)), k++)
        if (w > 0.45f) clump.bump(map, u + 1.5f, -1.2f, 1.2f + 2.2f * w, k++)
        u += 1.1f + 1.5f * w
    }
    var v = -2f
    while (v > -MOSS_SIDE_SPAN) {
        val w = 1f + v / MOSS_SIDE_SPAN
        clump.bump(map, -1.6f - noise(k, 6.6f), v, 1.3f + 2.4f * w * (0.6f + 0.4f * noise(k, 7.7f)), k++)
        if (w > 0.5f) clump.bump(map, 1f, v - 1f, 1.2f + 2f * w, k++)
        v -= 1.1f + 1.5f * w
    }
    with(map) {
        // Spore stalks leaning out from the side.
        for (s in 0 until 4) {
            val sv = -4f - s * 5.5f - noise(s, 8.8f) * 2f
            val tipU = -5f - 2f * noise(s, 9.9f)
            val tipV = sv - 3f - 2f * noise(s, 1.4f)
            clump.stalks.move(-2f, sv)
            clump.stalks.quad(-4f, sv - 0.5f, tipU, tipV)
            clump.capsules.addOval(oval(tipU, tipV, 0.9f, 0.6f))
        }
    }
    val mossColor = if (dark) colors.primaryContainer else colors.primary
    val shadeColor = if (dark) colors.surfaceContainerLowest else colors.onPrimaryContainer.copy(alpha = 0.7f)
    val lightColor = if (dark) colors.primary.copy(alpha = 0.7f) else colors.primaryContainer.copy(alpha = 0.6f)
    val stalkColor = if (dark) colors.primary.copy(alpha = 0.6f) else colors.primary
    val capsuleColor = colors.secondary
    val stalkStroke = Stroke(width = map.len(0.7f), cap = StrokeCap.Round)
    return OrnamentPainter {
        drawPath(clump.stalks, stalkColor, style = stalkStroke)
        drawPath(clump.capsules, capsuleColor)
        drawPath(clump.shade, shadeColor)
        drawPath(clump.cushion, mossColor)
        drawPath(clump.lights, lightColor)
    }
}

// ---------------------------------------------------------------------------------------------------
// Moss ledge

private const val LEDGE_REACH = 12f
private const val LEDGE_FROM = 62f
private const val LEDGE_TO = 40f
private const val PINHEAD_PITCH = 34f

private fun CacheDrawScope.ledgePainter(
    colors: ColorScheme,
    dark: Boolean,
): OrnamentPainter {
    val map = CaveMap(this, end = false, top = true)
    val widthUnits = size.width / map.unit
    val cushion = Path()
    val tips = Path()
    val lichen = Path()
    val stalks = Path()
    val caps = Path()
    val glows = ArrayList<Offset>()
    with(map) {
        var u = LEDGE_FROM
        var k = 0
        while (u < widthUnits - LEDGE_TO) {
            // Thin in places and heaped up in others, never a regular hem.
            val swell = 0.5f + 0.5f * sin(u * 0.09f + noise(k / 6, 2.4f) * 6f)
            val r = 1.2f + 2.4f * swell * (0.6f + 0.4f * noise(k, 8.6f))
            cushion.addOval(oval(u, r * 0.3f - 0.6f, r, r * 0.8f))
            if (k % 3 == 0) tips.addOval(oval(u - r * 0.3f, r * 0.8f, r * 0.3f, r * 0.22f))
            if (noise(k, 5.9f) < 0.12f) lichen.addOval(oval(u, r * 0.6f, r * 0.45f, r * 0.3f))
            u += r * 0.9f
            k++
        }
        var p = LEDGE_FROM + 10f
        var j = 0
        while (p < widthUnits - LEDGE_TO - 6f) {
            // Pinhead fungi: one or two at a time, a stalk and a bead of a cap.
            val n = 1 + (noise(j, 3.7f) * 2f).toInt()
            for (q in 0 until n) {
                val pu = p + q * 3.2f
                val h = 3.5f + 4.5f * noise(j * 3 + q, 6.1f)
                val lean = 1.4f * noise(j * 3 + q, 9.3f) - 0.7f
                stalks.move(pu, 0f)
                stalks.quad(pu, h * 0.5f, pu + lean, h)
                caps.addOval(oval(pu + lean, h + 0.6f, 1.6f, 1.1f))
                glows += at(pu + lean, h + 0.6f)
            }
            p += PINHEAD_PITCH * (0.7f + 0.6f * noise(j, 1.5f))
            j++
        }
    }
    val mossColor = if (dark) colors.primaryContainer else colors.primary
    val lichenColor = if (dark) colors.secondary.copy(alpha = 0.6f) else colors.secondaryContainer
    val tipColor = if (dark) colors.primary.copy(alpha = 0.8f) else colors.primaryContainer
    val stalkColor = if (dark) colors.onSurfaceVariant else colors.outline
    val capColor = if (dark) colors.primary else colors.secondary
    val stalkStroke = Stroke(width = map.len(0.6f), cap = StrokeCap.Round)
    val glowRadius = map.len(4f)
    val glow =
        if (dark) {
            glows.map {
                Brush.radialGradient(
                    listOf(colors.primary.copy(alpha = 0.4f), Color.Transparent),
                    it,
                    glowRadius,
                )
            }
        } else {
            emptyList()
        }
    return OrnamentPainter {
        for (i in glow.indices) drawCircle(glow[i], glowRadius, glows[i])
        drawPath(stalks, stalkColor, style = stalkStroke)
        drawPath(cushion, mossColor)
        drawPath(tips, tipColor)
        drawPath(lichen, lichenColor)
        drawPath(caps, capColor)
    }
}

// ---------------------------------------------------------------------------------------------------
// Rock texture

private const val ROCK_TILE = 128f
private const val SPECK_TILE = 181f

/** The strongest ink of the light texture under text: where strata, cracks and grit overlap. */
private const val STRATA_ALPHA = 0.12f
private const val GRAIN_ALPHA = 0.065f
private const val LICHEN_ALPHA = 0.1f
private const val GLINT_ALPHA = 0.16f
private const val GLOW_WASH_ALPHA = 0.06f
private const val GLOW_WASH_DEPTH = 140f
private const val GRIT = 90
private const val STRATA = 4
private const val CRACKS = 3
private const val GLINTS = 12
private const val LICHENS = 4

/**
 * The rock tile of one decor, drawn once per density and shared by every card that uses the texture.
 * Only touched from the draw pass, which runs on the main thread.
 */
private class RockTiles(
    private val colors: ColorScheme,
    private val dark: Boolean,
) {
    private var density = 0f
    private var rock: ImageBitmap? = null
    private var specks: ImageBitmap? = null

    /** The rock tile and the specks tile (lichen or glints) for [density], drawn on first use. */
    fun get(
        density: Density,
        layoutDirection: LayoutDirection,
    ): Pair<ImageBitmap, ImageBitmap> {
        val r = rock
        val s = specks
        if (r != null && s != null && this.density == density.density) return r to s
        val newRock = drawTile(density, layoutDirection, ROCK_TILE) { size -> rockLayer(colors, size) }
        val newSpecks =
            drawTile(density, layoutDirection, SPECK_TILE) { size ->
                if (dark) glintLayer(colors, size) else lichenLayer(colors, size)
            }
        rock = newRock
        specks = newSpecks
        this.density = density.density
        return newRock to newSpecks
    }
}

private fun drawTile(
    density: Density,
    layoutDirection: LayoutDirection,
    sizeDp: Float,
    content: DrawScope.(Float) -> Unit,
): ImageBitmap {
    val px = max(8, (sizeDp * density.density).roundToInt())
    val size = px.toFloat()
    val bitmap = ImageBitmap(px, px)
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(size, size)) { content(size) }
    return bitmap
}

/** Strata, cracks and grit, in [colors]' onSurface; every element wraps across the tile's edges. */
private fun DrawScope.rockLayer(
    colors: ColorScheme,
    size: Float,
) {
    val d = density
    val ink = colors.onSurface
    // Strata: sediment lines whose waves repeat exactly once per tile, so the tile wraps.
    val strata = Path()
    for (layer in 0 until STRATA) {
        val base = size * (0.12f + 0.25f * layer + 0.05f * noise(layer, 1.2f))
        val amp = d * (1f + 1.5f * noise(layer, 2.1f))
        val phase = layer * 1.7f

        // A slow swell plus a ragged ripple: bedding planes, not waves.
        fun yAt(a: Float): Float =
            base + amp * sin(a + phase) + amp * 0.5f * sin(2f * a + phase * 3f) + d * 0.6f * sin(7f * a + phase)
        strata.moveTo(0f, yAt(0f))
        var x = 0f
        while (x < size) {
            x += size / 48f
            strata.lineTo(x, yAt(TWO_PI * x / size))
        }
    }
    drawPath(strata, ink, alpha = GRAIN_ALPHA, style = Stroke(width = 0.8f * d))
    // Cracks, kept off the tile's border so they never break at a seam.
    val cracks = Path()
    for (k in 0 until CRACKS) {
        var cx = size * (0.15f + 0.45f * noise(k, 1.1f))
        var cy = size * (0.15f + 0.6f * noise(k, 2.2f))
        cracks.moveTo(cx, cy)
        for (j in 0 until 5) {
            cx += d * (3f + 4f * noise(k * 7 + j, 3.3f))
            cy += d * (4f * noise(k * 7 + j, 4.4f) - 1.5f) * 1.6f
            cracks.lineTo(cx, cy)
            // A hair-thin branch off the middle of the crack.
            if (j == 2) {
                cracks.lineTo(cx + d * 3f, cy - d * 4f * noise(k, 5.6f))
                cracks.moveTo(cx, cy)
            }
        }
    }
    drawPath(cracks, ink, alpha = GRAIN_ALPHA, style = Stroke(width = 0.7f * d, cap = StrokeCap.Round))
    for (k in 0 until GRIT) {
        val r = d * (0.4f + 0.8f * noise(k, 7.7f))
        wrapped(size, size * noise(k, 5.5f), size * noise(k, 6.6f)) { drawCircle(ink, r, it, alpha = GRAIN_ALPHA) }
    }
}

/** Flecks of mineral catching the fungus light (dark schemes). */
private fun DrawScope.glintLayer(
    colors: ColorScheme,
    size: Float,
) {
    for (k in 0 until GLINTS) {
        val color = if (k % 3 == 0) colors.tertiary else colors.primary
        val r = density * (0.6f + 0.6f * noise(k, 1.4f))
        wrapped(size, size * noise(k, 8.1f), size * noise(k, 9.2f)) { drawCircle(color, r, it, alpha = GLINT_ALPHA) }
    }
}

/** Lichen rosettes, rings of tiny lobes round a crusted centre, in ochre and moss (light schemes). */
private fun DrawScope.lichenLayer(
    colors: ColorScheme,
    size: Float,
) {
    for (k in 0 until LICHENS) {
        val radius = density * (3.5f + 4.5f * noise(k, 4.7f))
        val color = if (k % 2 == 0) colors.secondary else colors.primary
        val lobes = 7 + k % 4
        wrapped(size, size * noise(k, 2.9f), size * noise(k, 3.8f)) { center ->
            drawCircle(color, radius * 0.45f, center, alpha = LICHEN_ALPHA)
            for (j in 0 until lobes) {
                val a = TWO_PI * j / lobes + noise(k, 5.1f)
                val rr = radius * (0.8f + 0.25f * noise(k * 11 + j, 6.2f))
                val lobe = Offset(center.x + rr * cos(a), center.y + rr * sin(a))
                drawCircle(color, density * (0.9f + 0.8f * noise(k * 11 + j, 7.3f)), lobe, alpha = LICHEN_ALPHA)
            }
        }
    }
}

/** Runs [draw] at ([x], [y]) and at its copies one tile away, so marks crossing an edge wrap. */
private inline fun wrapped(
    size: Float,
    x: Float,
    y: Float,
    draw: (Offset) -> Unit,
) {
    for (dx in -1..1) {
        for (dy in -1..1) draw(Offset(x + dx * size, y + dy * size))
    }
}

private fun CacheDrawScope.rockPainter(
    tiles: RockTiles,
    colors: ColorScheme,
    dark: Boolean,
): OrnamentPainter {
    val (rockTile, speckTile) = tiles.get(this, layoutDirection)
    // Two tiles of unrelated sizes, so their repeats line up only every few hundred dp.
    val rock = ShaderBrush(ImageShader(rockTile, TileMode.Repeated, TileMode.Repeated))
    val specks = ShaderBrush(ImageShader(speckTile, TileMode.Repeated, TileMode.Repeated))
    // In the dark, the light of the grove above the card spills down over its upper part.
    val wash =
        if (dark) {
            Brush.verticalGradient(
                listOf(colors.primary.copy(alpha = GLOW_WASH_ALPHA), Color.Transparent),
                endY = GLOW_WASH_DEPTH * density,
            )
        } else {
            null
        }
    return OrnamentPainter {
        drawRect(rock)
        drawRect(specks)
        if (wash != null) drawRect(wash)
    }
}
