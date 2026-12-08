package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for drag-to-launch geometry: when a drag starts, where a drop
 * lands (free window / snap zone / cancelled) and the clamping that keeps a
 * dropped window on screen.
 *
 * Usable area in these tests: left 0, top 50 (status bar), 1000 x 700, so
 * the dock starts at y = 750.
 */
class DragLaunchTest {
    private fun target(x: Int, y: Int, w: Int = 400, h: Int = 300, threshold: Int = 48) =
        DragLaunch.targetFor(0, 50, 1000, 700, x, y, w, h, threshold)

    // --- drag start ---

    @Test fun dragStartsOnlyUpward() {
        assertTrue(DragLaunch.shouldStartDrag(800f, 760f, 40))
        assertFalse(DragLaunch.shouldStartDrag(800f, 770f, 40))
        assertFalse(DragLaunch.shouldStartDrag(800f, 900f, 40))
    }

    @Test fun zeroThresholdNeverStarts() {
        assertFalse(DragLaunch.shouldStartDrag(800f, 0f, 0))
    }

    // --- cancel ---

    @Test fun dropOnDockCancels() {
        assertNull(target(500, 750))
        assertNull(target(500, 790))
    }

    @Test fun emptyAreaCancels() {
        assertNull(DragLaunch.targetFor(0, 0, 0, 700, 10, 10, 400, 300, 48))
    }

    // --- free window ---

    @Test fun middleDropCentersWindowOnPoint() {
        val t = target(500, 400)!!
        assertNull(t.zone)
        assertEquals(SnapZones.SnapRect(300, 250, 700, 550), t.bounds)
    }

    @Test fun windowIsClampedInsideUsableArea() {
        // Near (but not inside) the left edge zone: the window would hang
        // off the left side, so it is pushed back in.
        val t = target(100, 400)!!
        assertNull(t.zone)
        assertEquals(0, t.bounds.left)
        assertEquals(400, t.bounds.right)
        // Just above the dock: pushed up so the bottom sits on the dock.
        val b = target(500, 740)!!
        assertNull(b.zone)
        assertEquals(750, b.bounds.bottom)
        assertEquals(450, b.bounds.top)
    }

    @Test fun oversizedWindowShrinksToArea() {
        val t = target(500, 400, w = 5000, h = 5000)!!
        assertEquals(SnapZones.SnapRect(0, 50, 1000, 750), t.bounds)
    }

    @Test fun bottomEdgeIsNotAZone() {
        // Inside the bottom threshold but away from the corners.
        val t = target(500, 730)!!
        assertNull(t.zone)
    }

    // --- zones ---

    @Test fun sideEdgesTileHalves() {
        val l = target(10, 400)!!
        assertEquals(SnapZones.SnapZone.LEFT_HALF, l.zone)
        assertEquals(SnapZones.SnapRect(0, 50, 500, 750), l.bounds)
        val r = target(995, 400)!!
        assertEquals(SnapZones.SnapZone.RIGHT_HALF, r.zone)
        assertEquals(SnapZones.SnapRect(500, 50, 1000, 750), r.bounds)
    }

    @Test fun topEdgeTilesTopHalf() {
        val t = target(500, 60)!!
        assertEquals(SnapZones.SnapZone.TOP_HALF, t.zone)
    }

    @Test fun cornersTileQuadrants() {
        assertEquals(SnapZones.SnapZone.QUADRANT_TL, target(5, 55)!!.zone)
        assertEquals(SnapZones.SnapZone.QUADRANT_BR, target(995, 745)!!.zone)
    }

    @Test fun pointOutsideAreaIsClampedBeforeClassifying() {
        // A drop over the status bar counts as the top edge, not a cancel.
        val t = target(500, 10)
        assertNotNull(t)
        assertEquals(SnapZones.SnapZone.TOP_HALF, t!!.zone)
    }
}
