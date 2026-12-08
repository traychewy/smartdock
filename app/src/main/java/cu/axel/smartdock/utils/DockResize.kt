package cu.axel.smartdock.utils

/**
 * Dock width: limits and the drag-an-edge math, shared by the edge resize
 * on the dock itself and the "Dock width" slider (a Material Slider throws
 * on an out-of-range value, so both must agree on the range).
 *
 * The width is stored as a percent of the display width so it survives
 * rotation and display changes. Below 100% the dock is centered, so moving
 * one edge by d px changes the width by 2·d (both edges move together).
 *
 * Pure JVM: no android.jar, runs in plain JUnit.
 */
object DockResize {
    const val MIN_PERCENT = 40
    const val MAX_PERCENT = 100

    /** Width of the band at each side of the dock that grabs a resize. */
    const val GRIP_DP = 16

    fun clampPercent(percent: Int): Int = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)

    /** Stored preference string → usable percent (bad input = full width). */
    fun parsePercent(value: String?): Int =
        clampPercent(value?.trim()?.toIntOrNull() ?: MAX_PERCENT)

    /** Dock width in px for [percent] of [displayWidth]. */
    fun widthPx(percent: Int, displayWidth: Int): Int =
        if (displayWidth <= 0) 0
        else (displayWidth.toLong() * clampPercent(percent) / 100).toInt()

    /**
     * New width percent after the [rightEdge] (or left edge) of a centered
     * dock moved from [downRawX] to [rawX] on a display [displayWidth] px
     * wide, starting from [startPercent]. Dragging an edge outward widens.
     */
    fun percentFor(
        startPercent: Int, rightEdge: Boolean, downRawX: Float, rawX: Float, displayWidth: Int
    ): Int {
        if (displayWidth <= 0) return clampPercent(startPercent)
        val outward = if (rightEdge) rawX - downRawX else downRawX - rawX
        val startPx = widthPx(startPercent, displayWidth).toFloat()
        val newPx = startPx + 2f * outward
        return clampPercent(Math.round(newPx * 100f / displayWidth))
    }
}
