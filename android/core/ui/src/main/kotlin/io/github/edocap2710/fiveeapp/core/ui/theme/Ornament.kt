package io.github.edocap2710.fiveeapp.core.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/*
 * Card ornaments: vector decorations a theme hangs on its cards (horns and claws, fungi, cobwebs,
 * nails, wax seals...). A theme describes them in its FiveeDecor (`cards`), resolved against the active
 * ColorScheme so device colours still work; hosts draw them with OrnamentedCard and Modifier.cardTexture.
 *
 * Rules every ornament follows:
 * - Geometry (Paths, Brushes, shaders) is built in OrnamentBuilder, which runs inside drawWithCache:
 *   only when the card's size or layout direction changes. OrnamentPainter allocates nothing.
 * - An ornament may reach outside its card (OrnamentOutset); hosts reserve that space, so it never
 *   overlaps a neighbour or gets clipped.
 * - A Front ornament reaches at most MaxInwardReach into the card; hosts pad their content by at least
 *   that much, so ornaments never cover text. Ornaments are drawing only: they take no input and never
 *   change the size of touch targets.
 * - Motion (the entrance pop, the ambient phase) is off when the system disables animations.
 */

/** Where an ornament is drawn relative to the card it decorates. */
enum class OrnamentLayer {
    /**
     * Under the card: only what lies outside the card's shape shows, as if rising from behind it (horns,
     * wings, a glow, fungi growing from under an edge).
     */
    Behind,

    /**
     * Over the card, gripping or pinning its edge (claws, nails, a wax seal, a cobweb in a corner). It
     * must stay within [CardOrnament.MaxInwardReach] of the card's edges.
     */
    Front,
}

/** How far an ornament reaches outside each side of its card; start and end follow the layout direction. */
@Immutable
data class OrnamentOutset(
    val start: Dp = 0.dp,
    val top: Dp = 0.dp,
    val end: Dp = 0.dp,
    val bottom: Dp = 0.dp,
) {
    /** The larger reach of this and [other] on each side. */
    fun union(other: OrnamentOutset): OrnamentOutset =
        OrnamentOutset(
            start = maxOf(start, other.start),
            top = maxOf(top, other.top),
            end = maxOf(end, other.end),
            bottom = maxOf(bottom, other.bottom),
        )

    companion object {
        val None = OrnamentOutset()

        /** The same reach on the start and end sides, and on the top and bottom. */
        fun symmetric(
            horizontal: Dp = 0.dp,
            vertical: Dp = 0.dp,
        ): OrnamentOutset = OrnamentOutset(horizontal, vertical, horizontal, vertical)
    }
}

/**
 * Draws an ornament whose geometry an [OrnamentBuilder] has already prepared. Runs every time the card is
 * drawn (every frame while an ambient ornament moves), so it must not allocate: only draw the cached
 * paths and brushes, with transforms and alphas computed from [phase].
 */
fun interface OrnamentPainter {
    /**
     * [phase] runs from 0 to 1 once per [CardOrnament.ambientPeriodMillis] and wraps around; it stays 0
     * for a static ornament and whenever the system disables animations, so phase 0 must be a good
     * resting frame.
     */
    fun DrawScope.paint(phase: Float)
}

/**
 * Prepares an ornament for one card size. It runs inside [CacheDrawScope] (`size`, `density` and
 * `layoutDirection` are the card's) only when one of them changes: allocate every Path, Brush and shader
 * here and return the [OrnamentPainter] that draws them.
 */
fun interface OrnamentBuilder {
    fun CacheDrawScope.build(): OrnamentPainter
}

/**
 * One vector ornament of a card.
 *
 * @property layer whether it is drawn under or over the card.
 * @property outset how far it reaches outside the card on each side.
 * @property inwardReach how far it reaches inside the card from the nearest edge; at most
 *   [MaxInwardReach] for a [OrnamentLayer.Front] ornament.
 * @property pivot the point it grows from during the entrance pop, as fractions of the card's size with
 *   x measured from the start edge (mirrored in right-to-left layouts): `TransformOrigin(0f, 0f)` is the
 *   top-start corner.
 * @property ambientPeriodMillis the period of its ambient motion (drifting embers, pulsing glow, falling
 *   spores), or 0 for a static ornament.
 * @property builder builds its geometry; see [OrnamentBuilder].
 */
@Immutable
class CardOrnament(
    val layer: OrnamentLayer,
    val builder: OrnamentBuilder,
    val outset: OrnamentOutset = OrnamentOutset.None,
    val inwardReach: Dp = 0.dp,
    val pivot: TransformOrigin = TransformOrigin.Center,
    val ambientPeriodMillis: Int = 0,
) {
    companion object {
        /**
         * The deepest a [OrnamentLayer.Front] ornament may reach into a card. Every host pads its content
         * by at least this much (the header card, dice card and insets all do), so text stays clear.
         */
        val MaxInwardReach: Dp = 12.dp
    }
}

/**
 * A texture filling a card under its content (scales, wood grain, stone). [ink] is the strongest colour
 * it puts under text, alpha included: `ThemeContrastTest` checks the card's text against it.
 */
@Immutable
class CardTexture(
    val ink: Color,
    val builder: OrnamentBuilder,
)

/** How a theme decorates one kind of card: its ornaments and texture, both optional. */
@Immutable
data class CardDecoration(
    val ornaments: List<CardOrnament> = emptyList(),
    val texture: CardTexture? = null,
    /**
     * The card's background where the host has no card of its own by default (the groups of the browse
     * list); unspecified keeps the host's plain look.
     */
    val container: Color = Color.Unspecified,
) {
    /** The space all ornaments together need outside the card. */
    val outset: OrnamentOutset = ornaments.fold(OrnamentOutset.None) { acc, it -> acc.union(it.outset) }

    companion object {
        val None = CardDecoration()
    }
}

/**
 * The decorations of every kind of card a theme can ornament. Hosts pick theirs; a theme leaves the
 * others [CardDecoration.None].
 */
@Immutable
data class CardDecorations(
    /** The header card (stat block) at the top of a detail page; the theme's showpiece. */
    val header: CardDecoration = CardDecoration.None,
    /** Boxed sidebars in a rendered body: notes, read-aloud text, variant rules. */
    val inset: CardDecoration = CardDecoration.None,
    /** Cards floating over the content, such as the dice roll result. */
    val floating: CardDecoration = CardDecoration.None,
    /** A group of list rows shown as one card, such as a category of the browse list. */
    val group: CardDecoration = CardDecoration.None,
)

/** Fills the node with [texture] under its content (put it inside the card's clip); no-op for `null`. */
fun Modifier.cardTexture(texture: CardTexture?): Modifier =
    if (texture == null) {
        this
    } else {
        drawWithCache {
            val painter = with(texture.builder) { build() }
            onDrawBehind { with(painter) { paint(0f) } }
        }
    }

/** Whether a builder runs for a right-to-left layout, where start-anchored ornaments are mirrored. */
val CacheDrawScope.isRtl: Boolean get() = layoutDirection == LayoutDirection.Rtl
