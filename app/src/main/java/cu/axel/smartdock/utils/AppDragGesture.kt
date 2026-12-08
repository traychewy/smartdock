package cu.axel.smartdock.utils

import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot

/**
 * Touch side of drag-to-launch: turns an app icon's touch stream into
 * start / move / end callbacks, leaving ordinary taps and long presses to
 * the view's own click handling.
 *
 * Two ways in:
 *  - [upwardStart]: pulling the icon upward past [upwardThresholdPx] starts
 *    a drag right away. Used by the dock, whose strip only scrolls
 *    sideways, so an upward pull can only mean "take this icon out".
 *  - [arm] (called from the long-press handler): once armed, any move past
 *    the touch slop starts a drag. Used by the app menu, where a plain
 *    vertical move must keep scrolling the grid.
 *
 * The touch stream stays with the window that got ACTION_DOWN even when the
 * finger leaves it, so the raw coordinates keep coming while the icon is
 * dragged over the rest of the screen.
 */
class AppDragGesture(
    private val upwardStart: Boolean,
    private val upwardThresholdPx: Int
) {
    interface Callbacks {
        fun isEnabled(): Boolean
        fun onDragStart(view: View, rawX: Float, rawY: Float)
        fun onDragMove(rawX: Float, rawY: Float)
        fun onDragEnd(rawX: Float, rawY: Float, cancelled: Boolean)
    }

    var callbacks: Callbacks? = null

    private var downX = 0f
    private var downY = 0f
    private var armed = false
    private var dragging = false

    /** Long press happened: a following move becomes a drag. */
    fun arm(view: View) {
        if (callbacks?.isEnabled() != true) return
        armed = true
        // Keep the scrolling grid from stealing the rest of the gesture.
        view.parent?.requestDisallowInterceptTouchEvent(true)
    }

    /**
     * Feed every touch event of the icon view here. Returns true while a
     * drag owns the gesture (the view must then not see the event, so no
     * click fires on release).
     */
    fun onTouch(view: View, event: MotionEvent): Boolean {
        val cb = callbacks ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                armed = false
                dragging = false
            }

            MotionEvent.ACTION_MOVE -> {
                if (dragging) {
                    cb.onDragMove(event.rawX, event.rawY)
                    return true
                }
                if (!cb.isEnabled()) return false
                val slop = ViewConfiguration.get(view.context).scaledTouchSlop
                val start = (upwardStart &&
                        DragLaunch.shouldStartDrag(downY, event.rawY, upwardThresholdPx)) ||
                        (armed && hypot(event.rawX - downX, event.rawY - downY) > slop)
                if (start) {
                    dragging = true
                    view.cancelLongPress()
                    view.isPressed = false
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    cb.onDragStart(view, event.rawX, event.rawY)
                    cb.onDragMove(event.rawX, event.rawY)
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasDragging = dragging
                dragging = false
                armed = false
                if (wasDragging) {
                    cb.onDragEnd(
                        event.rawX, event.rawY,
                        event.actionMasked == MotionEvent.ACTION_CANCEL
                    )
                    return true
                }
            }
        }
        return false
    }
}
