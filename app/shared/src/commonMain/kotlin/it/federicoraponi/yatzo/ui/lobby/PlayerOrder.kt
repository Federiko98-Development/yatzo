package it.federicoraponi.yatzo.ui.lobby

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import it.federicoraponi.yatzo.ui.LocalStrings
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Width of the area with the handle, where dragging starts at once. Elsewhere it takes a long press. */
private val HandleArea = 52.dp

/** Moves [id] to the place where its top edge falls, given the height of every row. */
internal fun reorder(order: List<String>, id: String, top: Float, gap: Float, height: (String) -> Float): List<String> {
    val others = order - id
    var y = 0f
    val index = others.count { other ->
        val middle = y + height(other) / 2
        y += height(other) + gap
        middle < top
    }
    return others.toMutableList().apply { add(index, id) }
}

/**
 * Rows that can be dragged into another order. The gesture belongs to the whole
 * list, which stays still, so rows can move under the finger without disturbing it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerOrder(
    ids: List<String>,
    enabled: Boolean,
    vibration: Boolean,
    name: (String) -> String,
    onOrder: (List<String>) -> Boolean,
    row: @Composable (id: String, index: Int) -> Unit,
) {
    val strings = LocalStrings.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val gap = with(LocalDensity.current) { ListItemDefaults.SegmentedGap.toPx() }
    val motion = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    val heights = remember { mutableStateMapOf<String, Float>() }
    val viewer = remember { BringIntoViewRequester() }
    var order by remember { mutableStateOf(ids) }
    var dragged by remember { mutableStateOf<String?>(null) }
    var dragTop by remember { mutableFloatStateOf(0f) }
    val latestIds by rememberUpdatedState(ids)
    val latestOnOrder by rememberUpdatedState(onOrder)

    // Someone may join or leave while a row is in the air: put everything down.
    LaunchedEffect(ids) {
        if (dragged == null || ids.toSet() != order.toSet()) {
            dragged = null
            order = ids
        }
    }

    fun height(id: String) = heights[id] ?: 0f
    fun top(id: String) = order.takeWhile { it != id }.fold(0f) { y, other -> y + height(other) + gap }
    fun buzz(type: HapticFeedbackType) {
        if (vibration) haptics.performHapticFeedback(type)
    }

    /** Sends the order; without a connection the old one comes back. */
    fun commit(next: List<String>) {
        if (next == latestIds) return
        order = if (latestOnOrder(next)) next else latestIds
    }

    val gesture = Modifier.pointerInput(enabled, ids.toSet()) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown()
            val id = order.find { down.position.y in top(it)..(top(it) + height(it)) } ?: return@awaitEachGesture
            val onHandle = down.position.x < HandleArea.toPx()
            if (onHandle) down.consume() else awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
            val grab = down.position.y - top(id)
            var follow: Job? = null
            dragged = id
            dragTop = top(id)
            buzz(HapticFeedbackType.LongPress)
            val finished = try {
                drag(down.id) { change ->
                    change.consume()
                    if (dragged != id) return@drag
                    dragTop = (change.position.y - grab).coerceIn(-height(id) / 2, size.height - height(id) / 2)
                    val next = reorder(order, id, dragTop, gap, ::height)
                    if (next != order) {
                        order = next
                        buzz(HapticFeedbackType.SegmentTick)
                    }
                    follow?.cancel()
                    follow = scope.launch {
                        val margin = height(id)
                        viewer.bringIntoView(Rect(0f, dragTop - margin, size.width.toFloat(), dragTop + 2 * margin))
                    }
                }
            } finally {
                follow?.cancel()
            }
            if (dragged != id) return@awaitEachGesture
            if (finished) commit(order) else order = latestIds
            scope.launch {
                animate(dragTop, top(id), animationSpec = motion) { value, _ -> dragTop = value }
                if (dragged == id) dragged = null
            }
        }
    }

    Column(
        Modifier.fillMaxWidth().bringIntoViewRequester(viewer).then(gesture),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        order.forEachIndexed { index, id ->
            key(id) {
                val natural = top(id)
                // Rows glide to their new place during a drag; otherwise they are simply there.
                val animated by animateFloatAsState(natural, if (dragged != null) motion else snap())
                val lifted = dragged == id
                val lift by animateFloatAsState(if (lifted) 1f else 0f, motion)
                val shape = MaterialTheme.shapes.large
                val actions = if (!enabled) emptyList() else listOfNotNull(
                    (index - 1).takeIf { it >= 0 }?.let { strings.moveUp(name(id)) to it },
                    (index + 1).takeIf { it < order.size }?.let { strings.moveDown(name(id)) to it },
                ).map { (label, target) ->
                    CustomAccessibilityAction(label) {
                        commit((order - id).toMutableList().apply { add(target, id) })
                        true
                    }
                }
                Column(
                    Modifier
                        .zIndex(if (lifted) 1f else 0f)
                        .onSizeChanged { heights[id] = it.height.toFloat() }
                        .graphicsLayer {
                            translationY = (if (lifted) dragTop else animated) - natural
                            scaleX = 1 + lift * 0.03f
                            scaleY = 1 + lift * 0.03f
                            shadowElevation = lift * 8.dp.toPx()
                            this.shape = shape
                        }
                        .semantics { if (actions.isNotEmpty()) customActions = actions },
                ) { row(id, index) }
            }
        }
    }
}
