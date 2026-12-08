package cu.axel.smartdock.utils

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * The "tab" dock shape: a bar attached to the bottom edge whose top corners
 * are rounded and whose bottom corners flare outward into the screen edge
 * with a concave curve, like a tab growing out of the bottom of the screen.
 *
 *         ╭──────────────────╮
 *         │                  │
 *      ╭──╯                  ╰──╮
 *   ───┴────────────────────────┴───   (screen bottom)
 *
 * The flares take [flarePx] on each side, so the content inside must be
 * inset by [SurfaceStyle.tabFlarePx] horizontally (DockService pads the
 * dock layout by that much).
 *
 * It paints either a solid [fillColor] (tintable through setColorFilter /
 * setAlpha, like the round_rect resource the solid style used), a vertical
 * [gradientColors] sheen, and/or a [strokeWidth] rim along the outline.
 */
class TabShapeDrawable(
    private val cornerPx: Float,
    private val flarePx: Float,
    private val fillColor: Int? = 0xFFFFFFFF.toInt(),
    private val gradientColors: IntArray? = null,
    private val strokeWidth: Float = 0f,
    private val strokeColor: Int = 0
) : Drawable() {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private var alphaValue = 255

    init {
        fillColor?.let { fillPaint.color = it }
        strokePaint.strokeWidth = strokeWidth
        strokePaint.color = strokeColor
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuild(bounds)
    }

    private fun rebuild(b: Rect) {
        path.reset()
        if (b.isEmpty) return
        val l = b.left.toFloat()
        val t = b.top.toFloat()
        val r = b.right.toFloat()
        val bottom = b.bottom.toFloat()
        val h = b.height().toFloat()
        val w = b.width().toFloat()
        // Flare and top radius must fit the height together, and the two
        // flares plus two top corners must fit the width.
        val flare = flarePx.coerceIn(0f, minOf(h / 2f, w / 4f))
        val top = cornerPx.coerceIn(0f, minOf(h - flare, (w - 2 * flare) / 2f))
        // Inset by half the stroke so a rim is not clipped at the bounds.
        val s = strokeWidth / 2f
        val bodyL = l + flare
        val bodyR = r - flare

        path.moveTo(l, bottom)
        // Concave flare, bottom-left: quarter circle centred outside the
        // shape at (l, bottom - flare).
        if (flare > 0f) path.arcTo(l - flare, bottom - 2 * flare, l + flare, bottom, 90f, -90f, false)
        else path.lineTo(bodyL, bottom)
        path.lineTo(bodyL + s, t + top)
        // Convex top-left corner.
        if (top > 0f) path.arcTo(bodyL + s, t + s, bodyL + s + 2 * top, t + s + 2 * top, 180f, 90f, false)
        else path.lineTo(bodyL + s, t + s)
        path.lineTo(bodyR - s - top, t + s)
        // Convex top-right corner.
        if (top > 0f) path.arcTo(bodyR - s - 2 * top, t + s, bodyR - s, t + s + 2 * top, 270f, 90f, false)
        else path.lineTo(bodyR - s, t + s)
        path.lineTo(bodyR - s, bottom - flare)
        // Concave flare, bottom-right: centred at (r, bottom - flare).
        if (flare > 0f) path.arcTo(r - flare, bottom - 2 * flare, r + flare, bottom, 180f, -90f, false)
        else path.lineTo(r, bottom)
        path.close()

        gradientColors?.let {
            fillPaint.shader = LinearGradient(0f, t, 0f, bottom, it, null, Shader.TileMode.CLAMP)
        }
    }

    override fun draw(canvas: Canvas) {
        if (path.isEmpty) rebuild(bounds)
        if (fillColor != null || gradientColors != null) canvas.drawPath(path, fillPaint)
        if (strokeWidth > 0f) canvas.drawPath(path, strokePaint)
    }

    override fun setAlpha(alpha: Int) {
        alphaValue = alpha
        fillPaint.alpha = if (fillColor != null && gradientColors == null)
            ((fillColor ushr 24) * alpha / 255) else alpha
        strokePaint.alpha = (strokeColor ushr 24) * alpha / 255
        invalidateSelf()
    }

    override fun getAlpha(): Int = alphaValue

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun mutate(): Drawable = this
}
