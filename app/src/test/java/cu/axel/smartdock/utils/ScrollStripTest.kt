package cu.axel.smartdock.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the scrolling tiling strip: insertion by drop direction,
 * removal, per-column widths, reveal scrolling, layout, drop preview and
 * scrollbar geometry. Viewport 1000 px wide, gap 10 px.
 */
class ScrollStripTest {
    private val area = SnapZones.SnapRect(0, 50, 1000, 750)

    private fun strip(vararg widths: Int) = ScrollStrip(10).apply {
        widths.forEachIndexed { i, w -> insert(i, ScrollStrip.Column(i + 1, "p$i", w)) }
    }

    @Test fun contentWidthCountsGaps() {
        assertEquals(0, ScrollStrip(10).contentWidth())
        assertEquals(500, strip(500).contentWidth())
        assertEquals(1010, strip(500, 500).contentWidth())
    }

    @Test fun insertFollowsDropSide() {
        val s = strip(500, 500) // A 0..500, B 510..1010
        assertEquals(0, s.insertIndexFor(100))   // left half of A
        assertEquals(1, s.insertIndexFor(400))   // right half of A
        assertEquals(1, s.insertIndexFor(600))   // left half of B
        assertEquals(2, s.insertIndexFor(900))   // right half of B
        assertEquals(0, ScrollStrip(10).insertIndexFor(500))
    }

    @Test fun insertAccountsForScroll() {
        val s = strip(500, 500, 500)
        s.scrollTo(510, 1000) // B at the viewport's left edge
        assertEquals(1, s.insertIndexFor(100))
        assertEquals(2, s.insertIndexFor(300))
    }

    @Test fun removeClosesTheGap() {
        val s = strip(300, 400, 500)
        s.remove(2)
        assertEquals(listOf(1, 3), s.columns.map { it.taskId })
        assertEquals(310, s.leftOf(1))
        assertNull(s.remove(42))
    }

    @Test fun revealScrollsMinimally() {
        val s = strip(500, 500, 500) // C at 1020..1520
        s.reveal(2, 1000)
        assertEquals(520, s.scrollX)  // right edge lands on the viewport's right
        s.reveal(0, 1000)
        assertEquals(0, s.scrollX)
        s.reveal(1, 1000)             // B 510..1010 needs only 10 px more
        assertEquals(10, s.scrollX)
        s.scrollTo(200, 1000)
        s.reveal(1, 1000)             // already fully visible: no move
        assertEquals(200, s.scrollX)
    }

    @Test fun revealWideColumnShowsItsLeftEdge() {
        val s = strip(300, 1500)
        s.reveal(1, 1000)
        assertEquals(310, s.scrollX)
    }

    @Test fun scrollIsClamped() {
        val s = strip(500, 500)
        s.scrollTo(5000, 1000)
        assertEquals(10, s.scrollX)
        s.scrollTo(-50, 1000)
        assertEquals(0, s.scrollX)
        s.remove(2)
        s.scrollTo(300, 1000)
        assertEquals(0, s.scrollX)    // fits: nothing to scroll
    }

    @Test fun layoutIsOffsetByScroll() {
        val s = strip(500, 500, 500)
        s.scrollTo(520, 1000)
        val l = s.layout(area)
        assertEquals(SnapZones.SnapRect(-520, 50, -20, 750), l[0].second)
        assertEquals(SnapZones.SnapRect(-10, 50, 490, 750), l[1].second)
        assertEquals(SnapZones.SnapRect(500, 50, 1000, 750), l[2].second)
    }

    @Test fun setWidthStretchesAndShiftsNeighbours() {
        val s = strip(500, 500)
        assertTrue(s.setWidth(1, 700))
        assertEquals(710, s.leftOf(1))
        assertEquals(false, s.setWidth(1, 700))
    }

    @Test fun previewMatchesTheRealInsert() {
        val s = strip(500, 500)
        val preview = s.previewInsert(900, 400, area)
        // After B, revealed: strip 1020..1420, scroll 420.
        assertEquals(SnapZones.SnapRect(600, 50, 1000, 750), preview)
        // The real strip is untouched.
        assertEquals(2, s.columns.size)
        assertEquals(0, s.scrollX)
    }

    @Test fun noThumbWhenEverythingFits() {
        assertNull(strip(400, 400).thumb(800, 1000))
    }

    @Test fun thumbTracksScroll() {
        val s = strip(1000, 1000) // content 2010, max scroll 1010
        val (start0, len) = s.thumb(1000, 1000)!!
        assertEquals(0, start0)
        assertEquals(497, len)       // 1000 * 1000 / 2010
        s.scrollTo(1010, 1000)
        assertEquals(1000 - len, s.thumb(1000, 1000)!!.first)
        // Dragging the thumb to the middle of its travel scrolls halfway.
        val mid = (1000 - len) / 2
        assertEquals(1010 * mid / (1000 - len), s.scrollForThumb(mid, 1000, 1000))
    }
}
