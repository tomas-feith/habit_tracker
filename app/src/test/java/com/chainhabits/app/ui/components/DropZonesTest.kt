package com.chainhabits.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DropZonesTest {
    private val zones =
        DropZones().apply {
            put("card", "cluster-1", overlay = false, Rect(0f, 0f, 100f, 100f))
            put("tray", null, overlay = true, Rect(0f, 50f, 100f, 100f))
            put("chip", "cluster-2", overlay = true, Rect(10f, 60f, 40f, 80f))
        }

    @Test
    fun findsWhatIsUnderTheFinger() {
        assertEquals("cluster-1", zones.at(Offset(5f, 5f)) { true })
        assertEquals("cluster-2", zones.at(Offset(20f, 70f)) { true })
        assertNull(zones.at(Offset(200f, 5f)) { true })
    }

    @Test
    fun theTrayHidesTheCardsBehindIt() {
        // Between the chips. Falling through would move the habit somewhere unseen.
        assertNull(zones.at(Offset(90f, 90f)) { true })
        // On a chip that refuses it, likewise.
        assertNull(zones.at(Offset(20f, 70f)) { it != "cluster-2" })
    }

    @Test
    fun aRemovedZoneTakesNothing() {
        zones.remove("card")
        assertNull(zones.at(Offset(5f, 5f)) { true })
    }
}
