package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.runtime.Immutable
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Inline

/** Interactions the renderer reports to its host; the renderer itself never navigates. */
@Immutable
data class RenderCallbacks(
    /** An internal link (`Inline.Link`) was tapped. */
    val onLinkClick: (EntryId) -> Unit = {},
    /** A rollable dice span was tapped; the argument is the normalised expression (contract §4.7). */
    val onDiceClick: (expression: String) -> Unit = {},
    /** An external `http(s)` link was tapped. */
    val onUrlClick: (href: String) -> Unit = {},
    /**
     * A rollable dice span was tapped; receives the whole span (multiplier, alternatives, mode,
     * target, scaling) for hosts that need more than the expression. Called together with [onDiceClick].
     */
    val onDiceSpanClick: (Inline.Dice) -> Unit = {},
    /** False where a roll would have nowhere to show: dice are then part of the text, not tappable. */
    val rollableDice: Boolean = true,
)
