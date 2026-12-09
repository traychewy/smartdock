package cu.axel.smartdock.utils

/**
 * Drag-to-launch geometry: drag an app icon out of the dock or the app menu
 * and drop it on the screen, the way the One UI taskbar works.
 *
 * Where the window lands:
 *  - dropped back on the dock (below the usable area) → cancelled;
 *  - dropped in the band along the left, right, top or bottom edge →
 *    split: the matching half of the screen;
 *  - anywhere else (around the centre) → a floating window of the
 *    requested size centred on the drop point, kept fully on screen.
 *
 * The edge bands are a fraction of the screen ([EDGE_FRACTION]) with a
 * minimum size, so they are easy to hit on a large screen. Near a corner the
 * nearest edge wins (relative to each band's size), so corners split too
 * instead of making quarter windows.
 *
 * Pure JVM, like [SnapZones]: no android.jar types, so it runs in plain
 * JUnit. The caller turns the [SnapZones.SnapRect] into a real Rect.
 */
object DragLaunch {

    /** Share of the screen's width/height that counts as an edge band. */
    const val EDGE_FRACTION = 0.12f

    /** Where a drop resolves to: the window bounds and the half, if any. */
    data class Target(val bounds: SnapZones.SnapRect, val zone: SnapZones.SnapZone?)

    /**
     * True once the pointer has travelled [threshold] px upward from where
     * it went down. Upward-only: horizontal moves belong to the dock's
     * scrolling strip and downward moves to its swipe-to-hide gesture.
     */
    fun shouldStartDrag(downY: Float, currentY: Float, threshold: Int): Boolean =
        threshold > 0 && downY - currentY >= threshold

    /**
     * The half for a point at ([relX], [relY]) inside a [width] x [height]
     * area, or null around the centre. A band is [EDGE_FRACTION] of the
     * matching dimension, never smaller than [minBandPx].
     */
    fun edgeZoneFor(width: Int, height: Int, relX: Int, relY: Int, minBandPx: Int): SnapZones.SnapZone? {
        if (width <= 0 || height <= 0) return null
        val bandX = maxOf(minBandPx.toFloat(), width * EDGE_FRACTION)
        val bandY = maxOf(minBandPx.toFloat(), height * EDGE_FRACTION)
        if (bandX <= 0f || bandY <= 0f) return null
        // Distance to each edge in "bands": <= 1 means inside that band.
        val left = relX / bandX
        val right = (width - relX) / bandX
        val top = relY / bandY
        val bottom = (height - relY) / bandY
        val nearest = minOf(minOf(left, right), minOf(top, bottom))
        if (nearest > 1f) return null
        return when (nearest) {
            left -> SnapZones.SnapZone.LEFT_HALF
            right -> SnapZones.SnapZone.RIGHT_HALF
            top -> SnapZones.SnapZone.TOP_HALF
            else -> SnapZones.SnapZone.BOTTOM_HALF
        }
    }

    /**
     * Split-screen drop: the half a drop at absolute ([x], [y]) asks for
     * when it lands within [bandPx] of an edge of the display ([displayWidth]
     * x [displayHeight], origin 0,0) — the "very edge", a thin band right
     * against the screen's border — or null anywhere else. Near a corner
     * the closer edge wins. The bottom band stops at the dock: drops there
     * cancel, so only [bottomLimit] (the dock's top) and below are excluded.
     */
    fun veryEdgeFor(
        displayWidth: Int, displayHeight: Int, x: Int, y: Int, bandPx: Int, bottomLimit: Int
    ): SnapZones.SnapZone? {
        if (displayWidth <= 0 || displayHeight <= 0 || bandPx <= 0) return null
        if (y >= bottomLimit) return null
        val left = x
        val right = displayWidth - x
        val top = y
        val bottom = bottomLimit - y
        val nearest = minOf(minOf(left, right), minOf(top, bottom))
        if (nearest > bandPx) return null
        return when (nearest) {
            left -> SnapZones.SnapZone.LEFT_HALF
            right -> SnapZones.SnapZone.RIGHT_HALF
            top -> SnapZones.SnapZone.TOP_HALF
            else -> SnapZones.SnapZone.BOTTOM_HALF
        }
    }

    /** One UI split side for an edge: 0 = left / top, 1 = right / bottom. */
    fun splitPositionFor(zone: SnapZones.SnapZone): Int = when (zone) {
        SnapZones.SnapZone.LEFT_HALF, SnapZones.SnapZone.TOP_HALF -> 0
        else -> 1
    }

    /**
     * Resolve a drop at absolute ([x], [y]) against the usable area
     * ([left], [top], [width] x [height], absolute coordinates). A floating
     * drop uses [windowWidth] x [windowHeight], shrunk to fit the area.
     * Returns null when the drop should launch nothing.
     */
    fun targetFor(
        left: Int, top: Int, width: Int, height: Int,
        x: Int, y: Int,
        windowWidth: Int, windowHeight: Int,
        minBandPx: Int
    ): Target? {
        if (width <= 0 || height <= 0) return null
        // Released over the dock (or off the bottom of the usable area):
        // the user changed their mind.
        if (y >= top + height) return null

        val relX = (x - left).coerceIn(0, width)
        val relY = (y - top).coerceIn(0, height)
        val zone = edgeZoneFor(width, height, relX, relY, minBandPx)
        if (zone != null)
            return Target(SnapZones.boundsFor(zone, left, top, width, height), zone)

        val w = windowWidth.coerceIn(1, width)
        val h = windowHeight.coerceIn(1, height)
        val winLeft = (x - w / 2).coerceIn(left, left + width - w)
        val winTop = (y - h / 2).coerceIn(top, top + height - h)
        return Target(SnapZones.SnapRect(winLeft, winTop, winLeft + w, winTop + h), null)
    }
}
