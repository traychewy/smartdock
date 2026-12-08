package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit tests for the dock width math: percent ↔ px, the centered
 * edge-drag (both edges move, so the width changes by twice the drag) and
 * the clamps shared with the settings slider.
 */
class DockResizeTest {
    @Test fun widthIsPercentOfDisplay() {
        assertEquals(1000, DockResize.widthPx(100, 1000))
        assertEquals(500, DockResize.widthPx(50, 1000))
        // Clamped to the minimum.
        assertEquals(400, DockResize.widthPx(10, 1000))
        assertEquals(0, DockResize.widthPx(50, 0))
    }

    @Test fun parseHandlesBadInput() {
        assertEquals(100, DockResize.parsePercent(null))
        assertEquals(100, DockResize.parsePercent("abc"))
        assertEquals(70, DockResize.parsePercent(" 70 "))
        assertEquals(DockResize.MIN_PERCENT, DockResize.parsePercent("5"))
        assertEquals(DockResize.MAX_PERCENT, DockResize.parsePercent("150"))
    }

    @Test fun draggingRightEdgeInwardShrinksTwice() {
        // 100 px inward on a 1000 px display: 1000 → 800 px = 80 %.
        assertEquals(80, DockResize.percentFor(100, true, 900f, 800f, 1000))
    }

    @Test fun draggingLeftEdgeOutwardGrows() {
        // Dock at 60 % (600 px); left edge pulled 100 px further left.
        assertEquals(80, DockResize.percentFor(60, false, 200f, 100f, 1000))
    }

    @Test fun resultIsClamped() {
        assertEquals(DockResize.MIN_PERCENT, DockResize.percentFor(60, true, 800f, 0f, 1000))
        assertEquals(DockResize.MAX_PERCENT, DockResize.percentFor(60, true, 800f, 2000f, 1000))
    }

    @Test fun badDisplayKeepsStart() {
        assertEquals(70, DockResize.percentFor(70, true, 0f, 500f, 0))
    }
}
