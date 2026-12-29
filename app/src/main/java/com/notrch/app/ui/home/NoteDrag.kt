package com.notrch.app.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.notrch.app.data.Note
import kotlinx.coroutines.delay

internal class NoteDrag(val note: Note, val start: Offset, val origin: IntOffset, val size: IntSize) {
    var pointer by mutableStateOf(start)
    var moved by mutableStateOf(false)
}

internal fun LazyStaggeredGridState.cardAt(point: Offset) = layoutInfo.visibleItemsInfo.firstOrNull {
    it.key is String && point.x >= it.offset.x && point.x < it.offset.x + it.size.width &&
        point.y >= it.offset.y && point.y < it.offset.y + it.size.height
}

@Composable
internal fun Modifier.arrangeCards(
    grid: LazyStaggeredGridState,
    notes: List<Note>,
    drag: NoteDrag?,
    onDrag: (NoteDrag?) -> Unit,
    onSelect: (String) -> Unit,
    onDrop: (String, String) -> Unit,
): Modifier {
    val haptic = LocalHapticFeedback.current
    val select by rememberUpdatedState(onSelect)
    val drop by rememberUpdatedState(onDrop)
    val edge = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
    LaunchedEffect(drag) {
        if (drag == null) return@LaunchedEffect
        while (true) {
            if (drag.moved) {
                val y = drag.pointer.y
                val bottom = grid.layoutInfo.viewportSize.height - edge
                val distance = when {
                    y < edge -> y - edge
                    y > bottom -> y - bottom
                    else -> 0f
                }
                if (distance != 0f) grid.scrollBy(distance.coerceIn(-edge, edge) * .15f)
            }
            delay(16)
        }
    }
    // Listen on the grid so the gesture survives scrolling its source card offscreen.
    return pointerInput(grid, notes) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val card = grid.cardAt(down.position) ?: return@awaitEachGesture
            val note = notes.find { it.id == card.key } ?: return@awaitEachGesture
            val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            val active = NoteDrag(note, held.position, card.offset, card.size)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onDrag(active)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.singleOrNull() ?: break
                    if (change.isConsumed || change.id != down.id) break
                    change.consume()
                    active.pointer = change.position
                    if ((change.position - active.start).getDistance() > viewConfiguration.touchSlop) active.moved = true
                    if (!change.pressed) {
                        val target = grid.cardAt(change.position)?.key as? String
                        if (!active.moved) select(note.id)
                        else if (target != null && target != note.id &&
                            notes.any { it.id == target && it.pinned == note.pinned }
                        ) {
                            // Keep the viewport at the same slot instead of following the moved key.
                            grid.requestScrollToItem(grid.firstVisibleItemIndex, grid.firstVisibleItemScrollOffset)
                            drop(note.id, target)
                        }
                        break
                    }
                }
            } finally {
                onDrag(null)
            }
        }
    }
}
