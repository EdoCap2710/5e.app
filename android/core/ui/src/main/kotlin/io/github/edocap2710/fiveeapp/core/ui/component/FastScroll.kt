package io.github.edocap2710.fiveeapp.core.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * A handle at the end edge of a long list, there while the list moves and for a moment after: dragging it goes
 * through the whole list, and a label beside it tells the place ([label] of the first row in view).
 *
 * Put it over the list in the same `Box`. It says nothing to screen readers, which have the list itself, the
 * filters and the search.
 */
@Composable
fun BoxScope.FastScroller(
    state: LazyListState,
    contentPadding: PaddingValues = PaddingValues(),
    label: @Composable (index: Int) -> String,
) {
    var dragging by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(false) }
    val moving = state.isScrollInProgress || dragging
    LaunchedEffect(moving) {
        if (!moving) delay(LINGER_MS)
        shown = moving
    }
    val long by remember(state) {
        derivedStateOf {
            val info = state.layoutInfo
            info.totalItemsCount > info.visibleItemsInfo.size * MIN_SCREENS
        }
    }
    AnimatedVisibility(
        visible = long && shown,
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(contentPadding),
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Track(state, dragging, onDragging = { dragging = it }, label)
    }
}

@Composable
private fun Track(
    state: LazyListState,
    dragging: Boolean,
    onDragging: (Boolean) -> Unit,
    label: @Composable (index: Int) -> String,
) {
    BoxWithConstraints(Modifier.fillMaxHeight().width(TrackWidth)) {
        val room = with(LocalDensity.current) { (maxHeight - HandleHeight).toPx() }.coerceAtLeast(1f)
        // While dragged the handle follows the finger, not the list, whose rows are not all as tall.
        var dragged by remember { mutableFloatStateOf(0f) }
        val place by remember(state) { derivedStateOf { state.place() } }
        val first by remember(state) { derivedStateOf { state.firstVisibleItemIndex } }
        val fraction = { if (dragging) dragged else place }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset { IntOffset(0, (fraction() * room).roundToInt()) }
                .size(TrackWidth, HandleHeight)
                // The edge of the screen is also where the back gesture starts.
                .systemGestureExclusion()
                .draggable(
                    state =
                        rememberDraggableState { delta ->
                            dragged = (dragged + delta / room).coerceIn(0f, 1f)
                            state.requestScrollToItem(state.indexAt(dragged))
                        },
                    orientation = Orientation.Vertical,
                    startDragImmediately = true,
                    onDragStarted = {
                        dragged = place
                        onDragging(true)
                    },
                    onDragStopped = { onDragging(false) },
                ).clearAndSetSemantics { testTag = FAST_SCROLL_HANDLE },
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 4.dp)
                    .size(HandleWidth, HandleHeight - 8.dp)
                    .background(
                        if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        CircleShape,
                    ),
            )
        }
        if (dragging) {
            PlaceLabel(label(first)) { IntOffset(0, (fraction() * room).roundToInt()) }
        }
    }
}

/** The place in the list, beside the handle and out of the finger's way. */
@Composable
private fun BoxScope.PlaceLabel(
    text: String,
    position: () -> IntOffset,
) {
    Row(
        Modifier
            .align(Alignment.TopEnd)
            .offset { position() }
            // Wider than the track it hangs from.
            .wrapContentWidth(Alignment.End, unbounded = true)
            .padding(end = TrackWidth)
            .height(HandleHeight)
            .clearAndSetSemantics {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 3.dp,
        ) {
            Box(Modifier.widthIn(min = HandleHeight).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}

/** How far down the list is, from 0 to 1. */
private fun LazyListState.place(): Float {
    val last = lastStart()
    return if (last <= 0) 0f else (firstVisibleItemIndex.toFloat() / last).coerceIn(0f, 1f)
}

/** The bottom of the track is the end of the list, whatever the height of its last rows. */
private fun LazyListState.indexAt(place: Float): Int =
    if (place >= 1f) layoutInfo.totalItemsCount - 1 else (place * lastStart()).roundToInt().coerceAtLeast(0)

/** The index of the first row in view when the list is at its end. */
private fun LazyListState.lastStart(): Int = layoutInfo.totalItemsCount - layoutInfo.visibleItemsInfo.size

/** The test tag of the handle. */
const val FAST_SCROLL_HANDLE = "fast-scroll-handle"

/** A list shorter than this many screens is quicker to scroll by hand. */
private const val MIN_SCREENS = 4
private const val LINGER_MS = 1_500L
private val TrackWidth = 48.dp
private val HandleHeight = 56.dp
private val HandleWidth = 6.dp
