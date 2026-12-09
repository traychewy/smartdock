package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for drag-to-launch geometry: when a drag starts, where a drop
 * lands (split half / floating window / cancelled) and the clamping that
 * keeps a floating window on screen.
 *
 * Usable area: left 0, top 50 (status bar), 1000 x 700, so the dock starts
 * at y = 750. With EDGE_FRACTION 0.12 the bands are 120 px wide (left /
 * right) and 84 px tall (top / bottom); the 48 px minimum doesn't kick in.
 */
class DragLaunchTest {
    private fun target(x: Int, y: Int, w: Int = 400, h: Int = 300, minBand: Int = 48) =
        DragLaunch.targetFor(0, 50, 1000, 700, x, y, w, h, minBand)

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

    // --- floating window around the centre ---

    @Test fun centreDropFloatsCenteredOnPoint() {
        val t = target(500, 400)!!
        assertNull(t.zone)
        assertEquals(SnapZones.SnapRect(300, 250, 700, 550), t.bounds)
    }

    @Test fun floatingWindowIsClampedOnScreen() {
        // Just outside the left band (120 px): floats, pushed back in.
        val t = target(130, 400)!!
        assertNull(t.zone)
        assertEquals(0, t.bounds.left)
        assertEquals(400, t.bounds.right)
    }

    @Test fun oversizedWindowShrinksToArea() {
        val t = target(500, 400, w = 5000, h = 5000)!!
        assertEquals(SnapZones.SnapRect(0, 50, 1000, 750), t.bounds)
    }

    // --- split halves on all four edges ---

    @Test fun leftAndRightEdgesSplit() {
        val l = target(100, 400)!!
        assertEquals(SnapZones.SnapZone.LEFT_HALF, l.zone)
        assertEquals(SnapZones.SnapRect(0, 50, 500, 750), l.bounds)
        val r = target(900, 400)!!
        assertEquals(SnapZones.SnapZone.RIGHT_HALF, r.zone)
        assertEquals(SnapZones.SnapRect(500, 50, 1000, 750), r.bounds)
    }

    @Test fun topAndBottomEdgesSplit() {
        val t = target(500, 120)!!
        assertEquals(SnapZones.SnapZone.TOP_HALF, t.zone)
        assertEquals(SnapZones.SnapRect(0, 50, 1000, 400), t.bounds)
        // Just above the dock is the bottom band now.
        val b = target(500, 700)!!
        assertEquals(SnapZones.SnapZone.BOTTOM_HALF, b.zone)
        assertEquals(SnapZones.SnapRect(0, 400, 1000, 750), b.bounds)
    }

    @Test fun cornersPickTheNearestEdgeNotAQuarter() {
        // 10 px from the left (0.08 band) vs 30 px from the top (0.36 band).
        assertEquals(SnapZones.SnapZone.LEFT_HALF, target(10, 80)!!.zone)
        // 60 px from the left (0.5 band) vs 5 px from the top (0.06 band).
        assertEquals(SnapZones.SnapZone.TOP_HALF, target(60, 55)!!.zone)
        assertEquals(SnapZones.SnapZone.BOTTOM_HALF, target(990, 748)!!.zone)
    }

    @Test fun pointOverStatusBarCountsAsTopEdge() {
        assertEquals(SnapZones.SnapZone.TOP_HALF, target(500, 10)!!.zone)
    }

    @Test fun minimumBandAppliesOnSmallAreas() {
        // 200 x 200 area: 12 % would be 24 px; the 48 px minimum wins.
        assertEquals(
            SnapZones.SnapZone.LEFT_HALF,
            DragLaunch.edgeZoneFor(200, 200, 40, 100, 48)
        )
        assertNull(DragLaunch.edgeZoneFor(200, 200, 100, 100, 48))
    }

    // --- very edge (split screen) ---
    // Display 1000 x 800, dock top at 750, band 30 px.

    private fun edge(x: Int, y: Int) = DragLaunch.veryEdgeFor(1000, 800, x, y, 30, 750)

    @Test fun veryEdgeOnEachSide() {
        assertEquals(SnapZones.SnapZone.LEFT_HALF, edge(5, 400))
        assertEquals(SnapZones.SnapZone.RIGHT_HALF, edge(990, 400))
        assertEquals(SnapZones.SnapZone.TOP_HALF, edge(500, 10))
        // Bottom band sits just above the dock.
        assertEquals(SnapZones.SnapZone.BOTTOM_HALF, edge(500, 730))
    }

    @Test fun notTheVeryEdgeIsNotASplit() {
        assertNull(edge(40, 400))
        assertNull(edge(500, 400))
        assertNull(edge(500, 700))
    }

    @Test fun overTheDockIsNeverASplit() {
        assertNull(edge(5, 760))
    }

    @Test fun splitPositions() {
        assertEquals(0, DragLaunch.splitPositionFor(SnapZones.SnapZone.LEFT_HALF))
        assertEquals(0, DragLaunch.splitPositionFor(SnapZones.SnapZone.TOP_HALF))
        assertEquals(1, DragLaunch.splitPositionFor(SnapZones.SnapZone.RIGHT_HALF))
        assertEquals(1, DragLaunch.splitPositionFor(SnapZones.SnapZone.BOTTOM_HALF))
    }
}
