package com.chainhabits.app.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex

/**
 * Long-press drag reordering for a [androidx.compose.foundation.lazy.LazyColumn].
 *
 * The gesture detector lives on each **item**, not on the list. Putting it on the list
 * means competing with the list's own scroll gesture for the same pointer stream, and the
 * scroll wins the drag once the long press releases its claim.
 *
 * Only items with a `Long` key take part, so headers and banners keyed by strings stay
 * where they are.
 *
 * Items are tracked by **key**, not index: the list reorders underneath the finger while
 * the drag is in progress, so an index captured at drag start would point at the wrong
 * row a moment later.
 */
class ReorderState internal constructor(
    val listState: LazyListState,
    private val onMove: (fromKey: Long, toKey: Long) -> Boolean,
    private val onDrop: () -> Unit,
    private val drops: ZoneDrops? = null,
) {
    /** Key of the row currently being dragged, or null. */
    var draggingKey: Long? by mutableStateOf(null)
        private set

    /** How far the dragged row has travelled from its resting place, in pixels. */
    var draggingOffset: Float by mutableFloatStateOf(0f)
        private set

    /** The drop zone under the finger that would take the row, or null. */
    var hoveredZone: String? by mutableStateOf(null)
        private set

    /** Whether the drag began in the lower half of the list, so a tray can stay clear of it. */
    var startedLow: Boolean by mutableStateOf(false)
        private set

    /** The finger in the root's coordinates, which is what [DropZones] are measured in. */
    private var finger = Offset.Zero

    private val coordinates = mutableMapOf<Long, LayoutCoordinates>()

    internal fun onPositioned(
        key: Long,
        layout: LayoutCoordinates,
    ) {
        coordinates[key] = layout
    }

    private val itemInfo
        get() = listState.layoutInfo.visibleItemsInfo

    /** [touch] is where the finger landed, within the row. */
    fun onDragStart(
        key: Long,
        touch: Offset,
    ) {
        finger = coordinates[key]?.takeIf { it.isAttached }?.localToRoot(touch) ?: Offset.Zero
        val layout = listState.layoutInfo
        val top = itemInfo.firstOrNull { it.key == key }?.offset ?: 0
        startedLow = top + touch.y > (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
        draggingKey = key
        draggingOffset = 0f
    }

    fun onDrag(delta: Offset) {
        val key = draggingKey ?: return
        draggingOffset += delta.y
        finger += delta

        hoveredZone = drops?.run { zones.at(finger) { accepts(key, it) } }
        // Over a zone the row is on its way out of its section, so the cards beneath it
        // should hold still rather than shuffle to make room.
        if (hoveredZone == null) swapWithRowUnder(key)
    }

    private fun swapWithRowUnder(key: Long) {
        val dragged = itemInfo.firstOrNull { it.key == key } ?: return
        val middle = dragged.offset + draggingOffset + dragged.size / 2f

        val target =
            itemInfo.firstOrNull { other ->
                other.key is Long &&
                    other.key != key &&
                    middle.toInt() in other.offset..(other.offset + other.size)
            } ?: return

        // A refused move (into another section, say) leaves the row where it is, so the
        // offset must not be corrected for a swap that never happened - doing so would
        // snap the row away from the finger.
        if (!onMove(key, target.key as Long)) return
        // The rows have swapped places, so shift the visual offset by the same amount to
        // keep the dragged row sitting under the finger instead of jumping.
        draggingOffset += dragged.offset - target.offset
    }

    fun onDragEnd() {
        val key = draggingKey
        val zone = hoveredZone
        reset()
        if (key != null && zone != null) drops?.onDropInto?.invoke(key, zone) else onDrop()
    }

    /** The gesture was taken away rather than finished, so it changes no section. */
    fun onDragCancel() {
        reset()
        onDrop()
    }

    private fun reset() {
        draggingKey = null
        draggingOffset = 0f
        hoveredZone = null
    }
}

/** Lets a row be dropped onto [zones] as well as reordered. */
class ZoneDrops(
    val zones: DropZones,
    /** Whether the row with this key can be dropped on this target. */
    val accepts: (key: Long, target: String) -> Boolean,
    val onDropInto: (key: Long, target: String) -> Unit,
)

/**
 * Remembers the drag state for a list.
 *
 * The callbacks are read through [rememberUpdatedState] rather than captured: the state
 * survives recomposition (it is keyed only on [listState]), so a directly captured lambda
 * would be the one from first composition forever. Harmless while the callers only close
 * over a view model, and a silent, very hard to find bug the moment one closes over
 * anything that changes.
 */
@Composable
fun rememberReorderState(
    listState: LazyListState,
    onMove: (fromKey: Long, toKey: Long) -> Boolean,
    onDrop: () -> Unit,
    drops: ZoneDrops? = null,
): ReorderState {
    val currentMove by rememberUpdatedState(onMove)
    val currentDrop by rememberUpdatedState(onDrop)
    val currentDrops by rememberUpdatedState(drops)
    val zones = drops?.zones
    return remember(listState, zones) {
        ReorderState(
            listState = listState,
            onMove = { from, to -> currentMove(from, to) },
            onDrop = { currentDrop() },
            drops =
                zones?.let {
                    ZoneDrops(
                        zones = it,
                        accepts = { key, target ->
                            currentDrops?.accepts?.invoke(key, target) == true
                        },
                        onDropInto = { key, target ->
                            currentDrops?.onDropInto?.invoke(key, target)
                        },
                    )
                },
        )
    }
}

/**
 * Makes one row draggable. Handles the gesture, the lift and the follow-the-finger offset.
 */
fun Modifier.reorderableItem(
    state: ReorderState,
    key: Long,
): Modifier {
    val dragging = state.draggingKey == key
    return this
        .zIndex(if (dragging) 1f else 0f)
        .graphicsLayer { translationY = if (dragging) state.draggingOffset else 0f }
        .onGloballyPositioned { state.onPositioned(key, it) }
        .pointerInput(key) {
            detectDragGesturesAfterLongPress(
                onDragStart = { state.onDragStart(key, it) },
                onDrag = { change, dragAmount ->
                    change.consume()
                    state.onDrag(dragAmount)
                },
                onDragEnd = { state.onDragEnd() },
                onDragCancel = { state.onDragCancel() },
            )
        }
}
