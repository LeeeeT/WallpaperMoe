package dev.leeeet.wallpapermoe.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.leeeet.wallpapermoe.R
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
@Composable
fun ReorderableCollectionItemScope.DragHandle(
    list: LazyListState,
    key: Any,
    group: List<Any>,
    interactionSource: MutableInteractionSource,
    onDragStopped: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val keys by rememberUpdatedState(group.toSet())
    val detector = remember(list, key) { GroupDrag(list, key) { keys } }
    Icon(
        painterResource(R.drawable.ic_drag_handle),
        null,
        Modifier
            .draggableHandle(
                interactionSource = interactionSource,
                onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                onDragStopped = {
                    haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                    onDragStopped()
                },
                dragGestureDetector = detector,
            )
            .clearAndSetSemantics {}
            .padding(12.dp),
    )
}

private class GroupDrag(
    private val list: LazyListState,
    private val key: Any,
    private val group: () -> Set<Any>,
) : DragGestureDetector {
    override suspend fun PointerInputScope.detect(
        onDragStart: (Offset) -> Unit,
        onDragEnd: () -> Unit,
        onDragCancel: () -> Unit,
        onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
    ) {
        var start = 0f
        var size = 0
        var pointer = 0f
        var shown = 0f
        detectDragGestures(
            onDragStart = { position ->
                list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.let {
                    start = it.offset.toFloat()
                    size = it.size
                }
                pointer = 0f
                shown = 0f
                onDragStart(position)
            },
            onDragEnd = onDragEnd,
            onDragCancel = onDragCancel,
            onDrag = { change, amount ->
                pointer += amount.y
                val span = list.layoutInfo.span(group())
                val target = (start + pointer).coerceIn(span.start, maxOf(span.start, span.endInclusive - size)) - start
                onDrag(change, Offset(amount.x, target - shown))
                shown = target
            },
        )
    }
}

private fun LazyListLayoutInfo.span(keys: Set<Any>): ClosedFloatingPointRange<Float> {
    val items = visibleItemsInfo.filter { it.key in keys }
    val first = items.firstOrNull() ?: return Float.NEGATIVE_INFINITY..Float.POSITIVE_INFINITY
    val last = items.last()
    val topShown = first.index == 0 || visibleItemsInfo.first().index < first.index
    val bottomShown = last.index == totalItemsCount - 1 || visibleItemsInfo.last().index > last.index
    val top = if (topShown) first.offset.toFloat() else Float.NEGATIVE_INFINITY
    val bottom = if (bottomShown) (last.offset + last.size).toFloat() else Float.POSITIVE_INFINITY
    return top..bottom
}

class MoveLabels(val earlier: String, val later: String)

@Composable
fun moveLabels() = MoveLabels(stringResource(R.string.action_move_earlier), stringResource(R.string.action_move_later))

fun Modifier.moveActions(labels: MoveLabels, index: Int, lastIndex: Int, onMove: (Int) -> Unit): Modifier = semantics {
    customActions = listOfNotNull(
        CustomAccessibilityAction(labels.earlier) {
            onMove(index - 1)
            true
        }.takeIf { index > 0 },
        CustomAccessibilityAction(labels.later) {
            onMove(index + 1)
            true
        }.takeIf { index < lastIndex },
    )
}

fun <T> List<T>.moved(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
