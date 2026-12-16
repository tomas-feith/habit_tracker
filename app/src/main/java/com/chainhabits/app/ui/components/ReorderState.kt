package com.chainhabits.app.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import kotlinx.coroutines.flow.collectLatest

/** The share of the visible list, at each end, in which a held row scrolls it. */
private const val EDGE_SHARE = 0.12f

/** Visible lists scrolled per second with the finger right at the end. */
private const val TOP_SPEED = 1.1f

/** Seconds a row is held at an end before the list moves, so that dropping it there is possible. */
private const val SCROLL_DELAY = 0.45f

/** Seconds the scroll then takes to reach full speed. */
private const val SCROLL_RAMP = 0.8f

/** The share of its own height a row must be dragged before it can be dropped on a zone. */
private const val TAKEN_SHARE = 0.2f

private const val NANOS_PER_SECOND = 1_000_000_000f

/**
 * How fast to scroll, in pixels a second, for a finger at [finger] in a list showing
 * [top]..[bottom]. Positive runs on down the list, negative goes back up.
 *
 * Faster the closer to the end, so that a row can be placed precisely as well as carried far.
 * Only towards the end the finger has moved to since [started]: a card picked up near the top
 * of the screen must not run off before it has been taken anywhere.
 */
internal fun edgeScrollSpeed(
    finger: Float,
    started: Float,
    top: Float,
    bottom: Float,
): Float {
    val height = bottom - top
    if (height <= 0f) return 0f
    val edge = height * EDGE_SHARE
    val slop = edge / 4
    val depth =
        when {
            finger > bottom - edge && finger > started + slop -> (finger - (bottom - edge)) / edge
            finger < top + edge && finger < started - slop -> (finger - (top + edge)) / edge
            else -> 0f
        }
    return depth.coerceIn(-1f, 1f) * TOP_SPEED * height
}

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
 *
 * Where the dragged row is drawn follows from the finger alone, never from adding up what
 * has happened to it. Both a swap and a scroll move the row's resting place under it, a
 * frame or more after they were asked for, and any running total would be wrong in between.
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

    /** The drop zone under the finger that would take the row, or null. */
    var hoveredZone: String? by mutableStateOf(null)
        private set

    /** Whether the drag began in the lower half of the list, so a tray can stay clear of it. */
    var startedLow: Boolean by mutableStateOf(false)
        private set

    /** The finger, in the root's coordinates, which is what [DropZones] are measured in. */
    internal var finger: Offset by mutableStateOf(Offset.Zero)
        private set

    private var started = Offset.Zero

    /** How far below the row's top edge it was picked up. */
    private var grip = 0f

    /** Where the list's own zero is in the root, which turns the finger into a list offset. */
    private var listOrigin = 0f

    /**
     * The index a swap has moved the row away from, until the list is laid out to match.
     *
     * The new order comes back through a flow. Judging another swap against the old layout
     * in the meantime would undo the first one.
     */
    private var leaving: Int? = null

    private val coordinates = mutableMapOf<Long, LayoutCoordinates>()

    internal fun onPositioned(
        key: Long,
        layout: LayoutCoordinates,
    ) {
        coordinates[key] = layout
    }

    private val draggedItem: LazyListItemInfo?
        get() = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingKey }

    /** The top edge of the row as drawn, as an offset in the list. */
    private val draggedTop: Float get() = finger.y - grip - listOrigin

    /** How far the dragged row is drawn from its resting place, in pixels. */
    internal val draggingOffset: Float
        get() = draggedItem?.let { draggedTop - it.offset } ?: 0f

    /** [touch] is where the finger landed, within the row. */
    fun onDragStart(
        key: Long,
        touch: Offset,
    ) {
        val item = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return
        val layout = coordinates[key]?.takeIf { it.isAttached } ?: return
        finger = layout.localToRoot(touch)
        started = finger
        grip = touch.y
        listOrigin = finger.y - grip - item.offset
        leaving = null
        val viewport = listState.layoutInfo
        val middle = (viewport.viewportStartOffset + viewport.viewportEndOffset) / 2f
        startedLow = item.offset + touch.y > middle
        draggingKey = key
    }

    fun onDrag(delta: Offset) {
        if (draggingKey == null) return
        finger += delta
        settle()
    }

    /** Works out what the row is over now, whether the finger moved or the list did. */
    private fun settle() {
        val key = draggingKey ?: return
        // A tall tray can open under the finger. Until the row has really been taken
        // somewhere, letting go of it there must not count as a choice.
        val taken = (finger - started).getDistance() > (draggedItem?.size ?: 0) * TAKEN_SHARE
        hoveredZone = if (taken) drops?.run { zones.at(finger) { accepts(key, it) } } else null
        // Over a zone the row is on its way out of its section, so the cards beneath it
        // should hold still rather than shuffle to make room.
        if (hoveredZone == null) swapPastNeighbours(key)
    }

    /**
     * Swaps with the furthest row whose middle the dragged one's leading edge has passed.
     *
     * Edge against middle, rather than middle against the whole row, because the rows differ
     * in height: a short row swapped with a tall one would find itself still over it, and
     * swap straight back, for as long as it was held there.
     */
    private fun swapPastNeighbours(key: Long) {
        val dragged = draggedItem ?: return
        if (dragged.index == leaving) return
        leaving = null

        val top = draggedTop
        val bottom = top + dragged.size
        val rows = listState.layoutInfo.visibleItemsInfo.filter { it.key is Long }
        val passed =
            rows.filter { it.index > dragged.index && bottom > it.middle }.asReversed() +
                rows.filter { it.index < dragged.index && top < it.middle }
        // Furthest first, but a move can be refused (into another section, say), and a
        // nearer row may still be fair game.
        if (passed.any { onMove(key, it.key as Long) }) leaving = dragged.index
    }

    private val LazyListItemInfo.middle: Float get() = offset + size / 2f

    /** Whether the row is held near an end of the list that has more beyond it. */
    internal val atEdge: Boolean
        get() {
            val speed = scrollSpeed()
            return (speed > 0 && listState.canScrollForward) ||
                (speed < 0 && listState.canScrollBackward)
        }

    /** Scrolls for one frame lasting [seconds], the row having been [held] at the edge so far. */
    internal fun scrollAtEdge(
        seconds: Float,
        held: Float,
    ) {
        val ramp = ((held - SCROLL_DELAY) / SCROLL_RAMP).coerceIn(0f, 1f)
        val distance = withinReach(scrollSpeed() * ramp * seconds)
        if (distance == 0f) return
        // Raw rather than an animated scroll: that would take the list's scroll lock, which
        // holding the list in place across a swap then has to break.
        listState.dispatchRawDelta(distance)
        settle()
    }

    private fun scrollSpeed(): Float {
        if (draggingKey == null) return 0f
        // On a tray the finger is choosing a chip, so the list keeps still.
        if (drops?.zones?.overlay()?.contains(finger) == true) return 0f
        val layout = listState.layoutInfo
        return edgeScrollSpeed(
            finger = finger.y,
            started = started.y,
            top = listOrigin + layout.viewportStartOffset,
            bottom = listOrigin + layout.viewportEndOffset,
        )
    }

    /**
     * [distance], cut short so that the row's resting place stays partly on screen.
     *
     * The gesture belongs to the row, and a lazy list disposes what it scrolls away: past the
     * end of its section, where nothing more will swap with it, the row would be left behind
     * and the drag would die in the user's hand.
     */
    private fun withinReach(distance: Float): Float {
        val item = draggedItem ?: return 0f
        val layout = listState.layoutInfo
        val keep = item.size / 4f
        return if (distance > 0) {
            val room = item.offset + item.size - keep - layout.viewportStartOffset
            distance.coerceAtMost(room.coerceAtLeast(0f))
        } else {
            val room = layout.viewportEndOffset - keep - item.offset
            distance.coerceAtLeast(-room.coerceAtLeast(0f))
        }
    }

    fun onDragEnd(key: Long) {
        if (key != draggingKey) return
        val zone = hoveredZone
        reset()
        if (zone != null) drops?.onDropInto?.invoke(key, zone) else onDrop()
    }

    /**
     * The gesture was taken away rather than finished, so it changes no section.
     *
     * Every row that has ever been touched reports this as it leaves the screen, dragged or
     * not. Only the one being dragged counts: otherwise scrolling such a row away would end
     * the drag of another, or save an old order again when there is no drag at all.
     */
    fun onDragCancel(key: Long) {
        if (key != draggingKey) return
        reset()
        onDrop()
    }

    private fun reset() {
        draggingKey = null
        hoveredZone = null
        leaving = null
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
 * [order] is the rows' keys as the list is about to draw them.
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
    order: List<Long>,
    onMove: (fromKey: Long, toKey: Long) -> Boolean,
    onDrop: () -> Unit,
    drops: ZoneDrops? = null,
): ReorderState {
    val currentMove by rememberUpdatedState(onMove)
    val currentDrop by rememberUpdatedState(onDrop)
    val currentDrops by rememberUpdatedState(drops)
    val zones = drops?.zones
    val state =
        remember(listState, zones) {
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
    HoldScrollAcrossSwaps(state, order)
    LaunchedEffect(state, state.draggingKey) {
        if (state.draggingKey == null) return@LaunchedEffect
        // Keyed on being at the edge rather than on where exactly: a finger is never quite
        // still, and starting over with every twitch would stall the scroll.
        snapshotFlow { state.atEdge }.collectLatest { atEdge ->
            if (!atEdge) return@collectLatest
            val start = withFrameNanos { time -> time }
            var last = start
            while (state.atEdge) {
                val now = withFrameNanos { time -> time }
                state.scrollAtEdge(
                    seconds = (now - last) / NANOS_PER_SECOND,
                    held = (now - start) / NANOS_PER_SECOND,
                )
                last = now
            }
        }
    }
    return state
}

/**
 * Keeps the list where it is when a drag reorders it.
 *
 * A lazy list holds on to its first visible row by key. When the dragged row swaps with that
 * one the list follows it, jumping by a row and, going up, carrying the dragged row off the
 * screen. Asking for the same index instead has to happen in the very pass that brings the
 * new order, since the next layout ties the list to a key again.
 */
@Composable
private fun HoldScrollAcrossSwaps(
    state: ReorderState,
    order: List<Long>,
) {
    val drawn = remember { arrayOf(order) }
    SideEffect {
        if (drawn[0] != order && state.draggingKey != null) {
            val list = state.listState
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        drawn[0] = order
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
                onDragEnd = { state.onDragEnd(key) },
                onDragCancel = { state.onDragCancel(key) },
            )
        }
}
