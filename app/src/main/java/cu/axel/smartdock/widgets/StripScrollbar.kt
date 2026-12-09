package cu.axel.smartdock.widgets

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

/**
 * Horizontal scrollbar for the tiling strip: a thin track with a thumb
 * whose size is the share of the strip on screen. Drag the thumb, or tap
 * the track to jump there; [onThumbDragged] reports the thumb's new start.
 */
class StripScrollbar(context: Context) : View(context) {

    var onThumbDragged: ((thumbStart: Int, trackWidth: Int) -> Unit)? = null
    var onTouchStarted: (() -> Unit)? = null

    private val density = resources.displayMetrics.density
    private val barHeight = 5 * density
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x40FFFFFF }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9FFFFFF.toInt() }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
        color = 0x33000000
    }
    private val rect = RectF()

    private var thumbStart = 0
    private var thumbLength = 0
    private var dragging = false
    private var grabOffset = 0f

    /** Update from the strip (ignored mid-drag so the thumb follows the finger). */
    fun setThumb(start: Int, length: Int) {
        if (dragging) return
        thumbStart = start
        thumbLength = length
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val top = (height - barHeight) / 2f
        val r = barHeight / 2f
        rect.set(0f, top, width.toFloat(), top + barHeight)
        canvas.drawRoundRect(rect, r, r, trackPaint)
        rect.set(thumbStart.toFloat(), top, (thumbStart + thumbLength).toFloat(), top + barHeight)
        canvas.drawRoundRect(rect, r, r, thumbPaint)
        canvas.drawRoundRect(rect, r, r, edgePaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                onTouchStarted?.invoke()
                dragging = true
                grabOffset = if (event.x >= thumbStart && event.x <= thumbStart + thumbLength)
                    event.x - thumbStart else thumbLength / 2f
                moveThumb(event.x)
            }

            MotionEvent.ACTION_MOVE -> if (dragging) moveThumb(event.x)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }

    private fun moveThumb(x: Float) {
        thumbStart = (x - grabOffset).toInt().coerceIn(0, (width - thumbLength).coerceAtLeast(0))
        invalidate()
        onThumbDragged?.invoke(thumbStart, width)
    }
}
