package cu.axel.smartdock.widgets

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import kotlin.math.abs

/**
 * Root of the dock window. Besides swallowing hover events (the dock reacts
 * to hover as a whole), it:
 *  - reports every touch/hover as user interaction, so the dock's
 *    auto-collapse timer restarts while the dock is being used;
 *  - turns a sideways drag that starts on the left or right edge band into
 *    a width resize (the dock is centered, so both edges move together).
 *    The drag only takes over once it is clearly sideways, so a tap on a
 *    button that sits under the band still works.
 */
class HoverInterceptorLayout(context: Context, attrs: AttributeSet?) : LinearLayout(context, attrs) {

    interface EdgeResizeListener {
        fun canResize(): Boolean
        fun onResizeStart(rightEdge: Boolean, downRawX: Float)
        fun onResizeMove(rawX: Float)
        fun onResizeEnd(rawX: Float)
    }

    var edgeResizeListener: EdgeResizeListener? = null
    var edgeGripPx = 0
    var onUserInteraction: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var grip = 0 // -1 left edge, 1 right edge, 0 none
    private var downRawX = 0f
    private var downRawY = 0f
    private var resizing = false

    override fun onInterceptHoverEvent(event: MotionEvent): Boolean {
        onUserInteraction?.invoke()
        return true
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // A touch somewhere else on screen is not use of the dock.
        if (ev.actionMasked != MotionEvent.ACTION_OUTSIDE) onUserInteraction?.invoke()
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        return track(ev) || super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = track(event)
        if (resizing || handled) return true
        // A press on the empty edge band must stay ours, or the follow-up
        // moves never arrive and the resize can't start.
        if (event.actionMasked == MotionEvent.ACTION_DOWN && grip != 0) return true
        return super.onTouchEvent(event)
    }

    /** Shared state machine; true while a resize owns the gesture. */
    private fun track(ev: MotionEvent): Boolean {
        val listener = edgeResizeListener ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resizing = false
                downRawX = ev.rawX
                downRawY = ev.rawY
                grip = when {
                    edgeGripPx <= 0 || !listener.canResize() -> 0
                    ev.x <= edgeGripPx -> -1
                    ev.x >= width - edgeGripPx -> 1
                    else -> 0
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (resizing) {
                    listener.onResizeMove(ev.rawX)
                    return true
                }
                if (grip != 0) {
                    val dx = abs(ev.rawX - downRawX)
                    val dy = abs(ev.rawY - downRawY)
                    if (dx > touchSlop && dx > dy) {
                        resizing = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        listener.onResizeStart(grip == 1, downRawX)
                        listener.onResizeMove(ev.rawX)
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val was = resizing
                resizing = false
                grip = 0
                if (was) {
                    listener.onResizeEnd(ev.rawX)
                    return true
                }
            }
        }
        return false
    }
}
