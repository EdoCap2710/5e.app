package io.github.edocap2710.fiveeapp.core.ui.theme

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.currentCompositeKeyHashCode
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastForEachIndexed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis as infiniteFrameMillis

/** Scale an ornament pops from: small but visible, so the spring reads as growth, not a fade. */
private const val POP_FROM_SCALE = 0.25f

/** Delay between ornaments popping in, so a pair of horns lands as one-two rather than at once. */
private const val POP_STAGGER_MILLIS = 70L

/** Bouncy but settled within about half a second. */
private val PopSpring = spring<Float>(dampingRatio = 0.42f, stiffness = Spring.StiffnessMediumLow)

/**
 * A card wrapped in the ornaments of [decoration]: [OrnamentLayer.Behind] ornaments under it,
 * [OrnamentLayer.Front] ornaments over it, each on its own graphics layer so the card's content is never
 * redrawn for them. [content] is the card itself (a `Surface`, sized by [modifier]); give its inner
 * container [Modifier.cardTexture] for the decoration's texture.
 *
 * With [reserveOutset], the space ornaments reach outside the card is added around it as padding, so
 * they never overlap a neighbour or get clipped; pass `false` where the surroundings already leave that
 * room (the page margin around a header card). With [entrance], ornaments pop in with a spring the first
 * time the card appears (once per saved state, so not again when a list scrolls it back into view).
 * Pops and ambient motion are off when the system disables animations ("Remove animations").
 *
 * A decoration with a [CardDecoration.tilt] turns the card and its [CardOrnament.tilted] ornaments about
 * the card's centre by an angle of its own, derived from the card's place in the composition (a list item's
 * key, a block's position), so it stays put across recompositions and scrolling. The rotation is a layer
 * property: the content is neither redrawn nor rasterised for it, and input follows it.
 */
@Composable
fun OrnamentedCard(
    decoration: CardDecoration,
    modifier: Modifier = Modifier,
    entrance: Boolean = false,
    reserveOutset: Boolean = true,
    content: @Composable () -> Unit,
) {
    val ornaments = decoration.ornaments
    // The composition's key hash at the card: stable for its place on screen (a list item's key, a block's
    // position), so every card keeps its own lean across recompositions and scrolling.
    val seed = currentCompositeKeyHashCode
    val tilt = remember(decoration.tilt, seed) { Modifier.tilt(decoration.tilt, seed) }
    val outset = decoration.outset
    val padding =
        if (reserveOutset && outset != OrnamentOutset.None) {
            Modifier.padding(start = outset.start, top = outset.top, end = outset.end, bottom = outset.bottom)
        } else {
            Modifier
        }
    val tilted = decoration.tilt != null
    if (ornaments.isEmpty()) {
        Box(modifier.then(padding), propagateMinConstraints = true) { CardContent(tilted, content, tilt) }
        return
    }
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    val pops = rememberPops(ornaments, popIn = entrance && motion)
    val elapsed = rememberAmbientClock(ornaments, running = motion)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier.then(padding), propagateMinConstraints = true) {
        ornaments.fastForEachIndexed { index, ornament ->
            if (ornament.layer == OrnamentLayer.Behind) {
                OrnamentLayerBox(
                    ornament,
                    pops?.get(index),
                    elapsed,
                    rtl,
                    modifier = if (ornament.tilted) tilt else Modifier,
                )
            }
        }
        CardContent(tilted, content, tilt)
        ornaments.fastForEachIndexed { index, ornament ->
            if (ornament.layer == OrnamentLayer.Front) {
                OrnamentLayerBox(
                    ornament,
                    pops?.get(index),
                    elapsed,
                    rtl,
                    modifier = if (ornament.tilted) tilt else Modifier,
                )
            }
        }
    }
}

/** The card itself, on a layer of its own only when it leans. */
@Composable
private fun CardContent(
    tilted: Boolean,
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tilted) {
        Box(modifier, propagateMinConstraints = true) { content() }
    } else {
        content()
    }
}

/**
 * Turns the node about its centre by the angle [tilt] gives a card of the node's size for [seed]; no-op for
 * `null`. The angle is computed inside the layer block, so a resize changes it without recomposing.
 */
private fun Modifier.tilt(
    tilt: CardTilt?,
    seed: Long,
): Modifier =
    if (tilt == null) {
        this
    } else {
        graphicsLayer { rotationZ = tilt.degrees(seed, size.width, size.height, density) }
    }

/** One ornament on its own layer, the size of the card; drawing outside it is not clipped. */
@Composable
private fun BoxScope.OrnamentLayerBox(
    ornament: CardOrnament,
    pop: Animatable<Float, *>?,
    elapsed: MutableLongState?,
    rtl: Boolean,
    modifier: Modifier = Modifier,
) {
    val pivot = ornament.pivot
    val origin = if (rtl) TransformOrigin(1f - pivot.pivotFractionX, pivot.pivotFractionY) else pivot
    val period = ornament.ambientPeriodMillis
    Spacer(
        modifier
            .matchParentSize()
            .graphicsLayer {
                transformOrigin = origin
                if (pop != null) {
                    val p = pop.value
                    val scale = POP_FROM_SCALE + (1f - POP_FROM_SCALE) * p
                    scaleX = scale
                    scaleY = scale
                    alpha = (p * 2f).coerceIn(0f, 1f)
                }
            }.drawWithCache {
                val painter = with(ornament.builder) { build() }
                onDrawBehind {
                    val phase =
                        if (period > 0 && elapsed != null) (elapsed.longValue % period).toFloat() / period else 0f
                    with(painter) { paint(phase) }
                }
            },
    )
}

/**
 * Pop progress per ornament (0 to 1, overshooting), or `null` when the card shows its ornaments at once:
 * no entrance asked, animations off, or the card already appeared.
 */
@Composable
private fun rememberPops(
    ornaments: List<CardOrnament>,
    popIn: Boolean,
): List<Animatable<Float, *>>? {
    val popped = rememberSaveable { mutableStateOf(!popIn) }
    // Decided once, when the card enters the composition; later changes of `popped` do not matter.
    val pops = remember(ornaments) { if (popped.value) null else List(ornaments.size) { Animatable(0f) } }
    LaunchedEffect(pops) {
        if (pops == null) return@LaunchedEffect
        // Saved as soon as it starts, so a card left mid-pop shows its ornaments whole on return.
        popped.value = true
        pops.fastForEachIndexed { index, anim ->
            launch {
                delay((ornaments[index].popStep ?: index) * POP_STAGGER_MILLIS)
                anim.animateTo(1f, PopSpring)
            }
        }
    }
    return pops
}

/**
 * Milliseconds since the card appeared, advanced every frame while any ornament has ambient motion and
 * [running]; `null` otherwise, which leaves every phase at 0.
 */
@Composable
private fun rememberAmbientClock(
    ornaments: List<CardOrnament>,
    running: Boolean,
): MutableLongState? {
    val animated = running && ornaments.any { it.ambientPeriodMillis > 0 }
    if (!animated) return null
    val elapsed = remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) {
            infiniteFrameMillis { now -> elapsed.longValue = now - start }
        }
    }
    return elapsed
}
