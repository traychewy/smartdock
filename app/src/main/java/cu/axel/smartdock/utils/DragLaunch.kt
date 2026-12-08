package cu.axel.smartdock.utils

/**
 * Drag-to-launch geometry: drag an app icon out of the dock and drop it on
 * the screen to open it in a window at that spot, the way the One UI / 12L
 * taskbar does.
 *
 * Where the window lands:
 *  - dropped back on the dock (below the usable area) → cancelled;
 *  - dropped near a side/top edge or a corner → the matching snap zone
 *    (half / quarter), reusing [SnapZones] so drag-launch and window
 *    snapping tile identically;
 *  - anywhere else → a window of the requested size centered on the drop
 *    point, clamped so it stays fully inside the usable area.
 *
 * The bottom edge is not a drop zone on its own: the drag starts on the
 * dock, so "just above the dock" is where most drops naturally end and must
 * give a normal window, not a bottom half. The bottom corners still tile.
 *
 * Pure JVM, like [SnapZones]: no android.jar types, so it runs in plain
 * JUnit. The caller turns the [SnapZones.SnapRect] into a real Rect.
 */
object DragLaunch {

    /** Where a drop resolves to: the window bounds and the zone, if any. */
    data class Target(val bounds: SnapZones.SnapRect, val zone: SnapZones.SnapZone?)

    /**
     * True once the pointer has travelled [threshold] px upward from where
     * it went down. Upward-only: horizontal moves belong to the dock's
     * scrolling strip and downward moves to its swipe-to-hide gesture.
     */
    fun shouldStartDrag(downY: Float, currentY: Float, threshold: Int): Boolean =
        threshold > 0 && downY - currentY >= threshold

    /**
     * Resolve a drop at absolute ([x], [y]) against the usable area
     * ([left], [top], [width] x [height], absolute coordinates). A window
     * drop uses [windowWidth] x [windowHeight], shrunk to fit the area.
     * Returns null when the drop should launch nothing.
     */
    fun targetFor(
        left: Int, top: Int, width: Int, height: Int,
        x: Int, y: Int,
        windowWidth: Int, windowHeight: Int,
        edgeThreshold: Int
    ): Target? {
        if (width <= 0 || height <= 0) return null
        // Released over the dock (or off the bottom of the usable area):
        // the user changed their mind.
        if (y >= top + height) return null

        val relX = (x - left).coerceIn(0, width)
        val relY = (y - top).coerceIn(0, height)
        val zone = when (val raw = SnapZones.zoneFor(width, height, relX, relY, edgeThreshold)) {
            SnapZones.SnapZone.BOTTOM_HALF -> null
            else -> raw
        }
        if (zone != null)
            return Target(SnapZones.boundsFor(zone, left, top, width, height), zone)

        val w = windowWidth.coerceIn(1, width)
        val h = windowHeight.coerceIn(1, height)
        val winLeft = (x - w / 2).coerceIn(left, left + width - w)
        val winTop = (y - h / 2).coerceIn(top, top + height - h)
        return Target(SnapZones.SnapRect(winLeft, winTop, winLeft + w, winTop + h), null)
    }
}
