package cu.axel.smartdock.utils

/**
 * Scrolling tiling model (niri / Astur style): pop-up windows are columns
 * laid side by side on an endless horizontal strip, and the screen is a
 * viewport that scrolls along it.
 *
 *   strip:    [ A ][   B   ][ C ][     D     ]
 *   viewport:        |<------ screen ------>|      ← scrollX
 *
 * Each column holds one task and has its own width (stretchable per app);
 * every column is as tall as the usable area. Columns are separated by
 * [gapPx]. Coordinates: "strip x" runs from 0 at the first column's left
 * edge; "view x" is relative to the viewport's left edge (strip x - scrollX).
 *
 * Pure JVM (no android.jar): the runtime (StripTiler) turns the rectangles
 * into task bounds, and the same model drives the drop preview and the
 * scrollbar, so the three always agree. Not thread-safe: callers lock.
 */
class ScrollStrip(val gapPx: Int) {

    class Column(val taskId: Int, val packageName: String, var width: Int)

    val columns: MutableList<Column> = ArrayList()

    var scrollX: Int = 0
        private set

    val isEmpty: Boolean get() = columns.isEmpty()

    fun copy(): ScrollStrip {
        val c = ScrollStrip(gapPx)
        columns.forEach { c.columns.add(Column(it.taskId, it.packageName, it.width)) }
        c.scrollX = scrollX
        return c
    }

    /** Total strip width: every column plus the gaps between them. */
    fun contentWidth(): Int =
        if (columns.isEmpty()) 0 else columns.sumOf { it.width } + gapPx * (columns.size - 1)

    /** Strip x of column [index]'s left edge. */
    fun leftOf(index: Int): Int {
        var x = 0
        for (i in 0 until index.coerceAtMost(columns.size)) x += columns[i].width + gapPx
        return x
    }

    fun indexOf(taskId: Int): Int = columns.indexOfFirst { it.taskId == taskId }

    fun contains(taskId: Int): Boolean = indexOf(taskId) >= 0

    /**
     * Where a window dropped at view x [viewX] goes: before the column it
     * lands on when dropped on that column's left half, after it on the
     * right half. Past the last column = the end; empty strip = 0.
     */
    fun insertIndexFor(viewX: Int): Int {
        val stripX = viewX + scrollX
        for (i in columns.indices) {
            val mid = leftOf(i) + columns[i].width / 2
            if (stripX < mid) return i
        }
        return columns.size
    }

    fun insert(index: Int, column: Column) {
        columns.add(index.coerceIn(0, columns.size), column)
    }

    fun remove(taskId: Int): Column? {
        val i = indexOf(taskId)
        return if (i < 0) null else columns.removeAt(i)
    }

    fun setWidth(taskId: Int, width: Int): Boolean {
        val c = columns.firstOrNull { it.taskId == taskId } ?: return false
        if (c.width == width) return false
        c.width = width
        return true
    }

    fun maxScroll(viewWidth: Int): Int = (contentWidth() - viewWidth).coerceAtLeast(0)

    fun scrollTo(x: Int, viewWidth: Int) {
        scrollX = x.coerceIn(0, maxScroll(viewWidth))
    }

    /** Re-clamp after columns were removed or narrowed. */
    fun clampScroll(viewWidth: Int) = scrollTo(scrollX, viewWidth)

    /**
     * Scroll the least amount that brings column [index] fully into view
     * (its left edge wins when it is wider than the viewport).
     */
    fun reveal(index: Int, viewWidth: Int) {
        if (index !in columns.indices) return clampScroll(viewWidth)
        val left = leftOf(index)
        val right = left + columns[index].width
        val target = when {
            left < scrollX || right - left >= viewWidth -> left
            right > scrollX + viewWidth -> right - viewWidth
            else -> scrollX
        }
        scrollTo(target, viewWidth)
    }

    /**
     * Bounds of column [index] on screen, given the usable [area]
     * (absolute). May lie partly or fully outside the area when the column
     * is scrolled away.
     */
    fun boundsOf(index: Int, area: SnapZones.SnapRect): SnapZones.SnapRect {
        val left = area.left + leftOf(index) - scrollX
        return SnapZones.SnapRect(left, area.top, left + columns[index].width, area.bottom)
    }

    fun layout(area: SnapZones.SnapRect): List<Pair<Column, SnapZones.SnapRect>> =
        columns.indices.map { columns[it] to boundsOf(it, area) }

    /**
     * Where a new column of [width] dropped at view x [viewX] would end up
     * on screen once inserted and revealed — the drop preview.
     */
    fun previewInsert(viewX: Int, width: Int, area: SnapZones.SnapRect): SnapZones.SnapRect {
        val sim = copy()
        val index = sim.insertIndexFor(viewX)
        sim.insert(index, Column(PREVIEW_TASK, "", width))
        sim.reveal(index, area.right - area.left)
        return sim.boundsOf(index, area)
    }

    /**
     * Scrollbar thumb for a track [trackWidth] wide: (start, length), or
     * null when everything fits and no scrollbar is needed.
     */
    fun thumb(trackWidth: Int, viewWidth: Int): Pair<Int, Int>? {
        val content = contentWidth()
        if (content <= viewWidth || trackWidth <= 0) return null
        val length = (trackWidth.toLong() * viewWidth / content).toInt()
            .coerceIn(minOf(MIN_THUMB_PX, trackWidth), trackWidth)
        val travel = trackWidth - length
        val start = if (travel <= 0) 0
        else (travel.toLong() * scrollX / maxScroll(viewWidth)).toInt()
        return start to length
    }

    /** Scroll position for a thumb dragged to [thumbStart]. */
    fun scrollForThumb(thumbStart: Int, trackWidth: Int, viewWidth: Int): Int {
        val (_, length) = thumb(trackWidth, viewWidth) ?: return 0
        val travel = trackWidth - length
        if (travel <= 0) return 0
        return (maxScroll(viewWidth).toLong() * thumbStart.coerceIn(0, travel) / travel).toInt()
    }

    companion object {
        const val PREVIEW_TASK = Int.MIN_VALUE
        const val MIN_THUMB_PX = 48
    }
}
