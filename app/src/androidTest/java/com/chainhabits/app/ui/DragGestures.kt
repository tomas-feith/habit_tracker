package com.chainhabits.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput

private const val LONG_PRESS_MS = 1_000L
private const val DRAG_STEPS = 10
private const val HOLD_FRAMES = 400
private const val FRAME_MS = 8L
private const val EDGE_INSET = 30f

/** Drags [name] to one end of the screen and keeps it there long enough to cross the list. */
fun ComposeTestRule.holdAtEdge(
    name: String,
    down: Boolean,
) {
    val from = onNodeWithText(name).fetchSemanticsNode().boundsInRoot
    // Through the root, since the card's own node moves and scrolls as it is dragged.
    val screen = onAllNodes(isRoot())[0]
    val root = screen.fetchSemanticsNode().boundsInRoot
    val list = onNode(hasScrollToIndexAction()).fetchSemanticsNode().boundsInRoot
    val to = if (down) root.bottom - EDGE_INSET else list.top + EDGE_INSET

    mainClock.autoAdvance = false
    screen.performTouchInput { down(from.center) }
    mainClock.advanceTimeBy(LONG_PRESS_MS)
    repeat(DRAG_STEPS) { step ->
        val y = from.center.y + (to - from.center.y) * (step + 1) / DRAG_STEPS
        screen.performTouchInput { moveTo(Offset(from.center.x, y)) }
        mainClock.advanceTimeByFrame()
    }
    repeat(HOLD_FRAMES) { frame ->
        // Never quite still, as a real finger is not.
        screen.performTouchInput { moveTo(Offset(from.center.x, to + frame % 2)) }
        mainClock.advanceTimeByFrame()
        // The new order comes back through a real dispatcher the test clock does not run.
        Thread.sleep(FRAME_MS)
    }
    screen.performTouchInput { up() }
    mainClock.autoAdvance = true
}
