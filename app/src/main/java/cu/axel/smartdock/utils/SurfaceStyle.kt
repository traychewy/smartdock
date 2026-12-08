package cu.axel.smartdock.utils

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.util.Log
import android.view.View
import android.view.WindowManager
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Background styles for the dock and the app menu:
 *
 *  - "solid": the classic themed background (unchanged behavior, handled by
 *    the existing ColorUtils path — this helper is not involved);
 *  - "blur": a real background blur of whatever is behind the surface,
 *    under a translucent theme-colored fill;
 *  - "glass": "liquid glass" — the same blur under a lighter, clearer fill,
 *    a top-down specular sheen and a bright rim, for the frosted
 *    iOS 26 / macOS Tahoe look.
 *
 * Real blur needs a window *background* blur clipped to the surface's own
 * rounded shape. The public LayoutParams.blurBehindRadius blurs the whole
 * screen behind a window (dialog style), which is wrong for a dock, so the
 * blur comes from the framework's own BackgroundBlurDrawable (what
 * Window.setBackgroundBlurRadius uses), created from the view's
 * ViewRootImpl. Those are hidden APIs: they are reached through
 * HiddenApiBypass and every step degrades to "no blur" — the surface stays
 * translucent — if the device, the framework or the user's settings
 * (Samsung "Reduce transparency and blur", battery saver, cross-window
 * blur disabled) don't allow it.
 */
object SurfaceStyle {
    private const val TAG = "SurfaceStyle"

    const val SOLID = "solid"
    const val BLUR = "blur"
    const val GLASS = "glass"

    /** Corner radius of R.drawable.round_rect, in dp. */
    const val ROUND_CORNER_DP = 20

    private var bypassDone = false

    fun style(sp: SharedPreferences): String =
        when (val s = sp.getString("surface_style", SOLID)) {
            BLUR, GLASS -> s
            else -> SOLID
        }

    fun blurRadiusPx(context: Context, sp: SharedPreferences): Int =
        Utils.dpToPx(context, sp.getString("surface_blur_radius", "30")!!.toIntOrNull() ?: 30)

    /** False when the system has cross-window blur off right now. */
    fun isBlurAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.isCrossWindowBlurEnabled
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Give [view] the blur / glass background. [baseColor] is the theme's
     * main color; [round] picks the round_rect corner radius. Must run
     * after the view's window is added (the blur hangs off its
     * ViewRootImpl); before that the surface is styled without blur.
     */
    fun apply(
        context: Context, sp: SharedPreferences, view: View, baseColor: Int, round: Boolean,
        alphaOverride: Int? = null
    ) {
        val style = style(sp)
        if (style == SOLID) return
        val radius = if (round) Utils.dpToPx(context, ROUND_CORNER_DP).toFloat() else 0f
        val glass = style == GLASS
        val layers = ArrayList<Drawable>()

        val blur = if (isBlurAvailable(context))
            createBlurDrawable(view, blurRadiusPx(context, sp), radius) else null
        if (blur != null) layers.add(blur)

        // Fill: glass is clearer (the blur and sheen carry the look);
        // plain blur keeps more of the theme color. Without a blur the
        // fill is made denser so text stays readable over busy wallpapers.
        val fillAlpha = alphaOverride ?: when {
            glass && blur != null -> 0x59
            glass -> 0xB3
            blur != null -> 0x99
            else -> 0xCC
        }
        val fillColor = if (glass)
            blend(baseColor, Color.WHITE, 0.12f) else baseColor
        layers.add(shape(radius).apply {
            setColor((fillColor and 0x00FFFFFF) or (fillAlpha.coerceIn(0, 255) shl 24))
        })

        if (glass) {
            // Specular sheen: bright at the top edge, fading out by the
            // middle — the light catching the top of a glass slab.
            layers.add(shape(radius).apply {
                orientation = GradientDrawable.Orientation.TOP_BOTTOM
                colors = intArrayOf(
                    Color.argb(0x4D, 255, 255, 255),
                    Color.argb(0x14, 255, 255, 255),
                    Color.argb(0x00, 255, 255, 255)
                )
            })
            // Rim light: a crisp outer edge plus a softer inner one, which
            // reads as the thickness of the glass.
            val stroke = Utils.dpToPx(context, 1).coerceAtLeast(1)
            layers.add(shape(radius).apply {
                setColor(Color.TRANSPARENT)
                setStroke(stroke, Color.argb(0x66, 255, 255, 255))
            })
            val inner = LayerDrawable(arrayOf<Drawable>(shape((radius - stroke).coerceAtLeast(0f)).apply {
                setColor(Color.TRANSPARENT)
                setStroke(stroke, Color.argb(0x1F, 255, 255, 255))
            }))
            inner.setLayerInset(0, stroke, stroke, stroke, stroke)
            layers.add(inner)
        }

        view.background = LayerDrawable(layers.toTypedArray())
    }

    /** Linear blend of two opaque-ish colors, [ratio] of the way to [to]. */
    private fun blend(from: Int, to: Int, ratio: Float): Int {
        val inv = 1f - ratio
        return Color.argb(
            Color.alpha(from),
            (Color.red(from) * inv + Color.red(to) * ratio).toInt(),
            (Color.green(from) * inv + Color.green(to) * ratio).toInt(),
            (Color.blue(from) * inv + Color.blue(to) * ratio).toInt()
        )
    }

    private fun shape(radius: Float) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radius
    }

    /**
     * The framework's BackgroundBlurDrawable for [view]'s window, or null.
     * Hidden API chain: View.getViewRootImpl() →
     * ViewRootImpl.createBackgroundBlurDrawable() → setBlurRadius /
     * setCornerRadius on the result.
     */
    private fun createBlurDrawable(view: View, blurRadius: Int, cornerRadius: Float): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurRadius <= 0) return null
        return try {
            if (!bypassDone) {
                HiddenApiBypass.addHiddenApiExemptions(
                    "Landroid/view/View;", "Landroid/view/ViewRootImpl;",
                    "Lcom/android/internal/graphics/drawable/BackgroundBlurDrawable;"
                )
                bypassDone = true
            }
            val viewRoot = View::class.java.getDeclaredMethod("getViewRootImpl")
                .invoke(view) ?: return null
            val drawable = viewRoot.javaClass.getDeclaredMethod("createBackgroundBlurDrawable")
                .invoke(viewRoot) as? Drawable ?: return null
            drawable.javaClass.getMethod("setBlurRadius", Int::class.javaPrimitiveType)
                .invoke(drawable, blurRadius)
            drawable.javaClass.getMethod("setCornerRadius", Float::class.javaPrimitiveType)
                .invoke(drawable, cornerRadius)
            drawable
        } catch (t: Throwable) {
            Log.w(TAG, "background blur unavailable: $t")
            null
        }
    }
}
