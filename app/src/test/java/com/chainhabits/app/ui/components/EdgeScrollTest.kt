package com.chainhabits.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeScrollTest {
    private fun speed(
        finger: Float,
        started: Float = 500f,
    ) = edgeScrollSpeed(finger, started, top = 0f, bottom = 1_000f)

    @Test
    fun theMiddleOfTheListDoesNotScroll() {
        assertEquals(0f, speed(500f), 0f)
        assertEquals(0f, speed(700f), 0f)
    }

    @Test
    fun eachEndScrollsItsOwnWayAndFasterNearerTheEdge() {
        assertTrue(speed(920f) > 0)
        assertTrue(speed(990f) > speed(920f))
        assertTrue(speed(80f) < 0)
        assertTrue(speed(10f) < speed(80f))
        // Past the edge is no faster than at it.
        assertEquals(speed(1_000f), speed(1_400f), 0f)
    }

    @Test
    fun aRowPickedUpAtTheEdgeStaysPutUntilItIsTakenFurther() {
        assertEquals(0f, speed(finger = 920f, started = 920f), 0f)
        assertEquals(0f, speed(finger = 80f, started = 80f), 0f)
        // Heading away from the end it started at.
        assertEquals(0f, speed(finger = 900f, started = 950f), 0f)
        assertTrue(speed(finger = 990f, started = 920f) > 0)
    }

    @Test
    fun aListWithNoRoomDoesNotScroll() {
        assertEquals(0f, edgeScrollSpeed(5f, 0f, top = 10f, bottom = 10f), 0f)
    }
}
