package cu.axel.smartdock.utils

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.View
import android.view.WindowManager
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.lang.reflect.Constructor
import java.lang.reflect.Method

/**
 * Shapes and background styles for the dock and the app menu.
 *
 * Shapes: "flat" (square), "round" (rounded rectangle, [cornerRadiusPx])
 * and "tab" (rounded top, concave flared bottom corners — TabShapeDrawable).
 *
 * Styles:
 *  - "solid": the classic themed background. This helper only provides the
 *    white shape; ColorUtils.applyMainColor tints it exactly as before;
 *  - "blur": a live blur of what is behind the surface under a translucent
 *    theme-colored fill;
 *  - "glass": "liquid glass" — the same blur under a clearer fill, a
 *    top-down specular sheen and a bright rim.
 *
 * Blur engines (pref "surface_blur_engine": auto / samsung / android):
 *  - Samsung: One UI reports Android's cross-window blur as OFF on Galaxy
 *    devices, yet blurs through its own View.semSetBlurInfo(SemBlurInfo),
 *    which installs a blur drawable as the view's background. We call it,
 *    take that drawable and put our own fill/sheen/rim layers over it.
 *  - Android: the framework's BackgroundBlurDrawable from the view's
 *    ViewRootImpl (what Window.setBackgroundBlurRadius uses).
 * Both are hidden APIs reached through HiddenApiBypass; every failure
 * degrades to the translucent surface without blur, and [status] records
 * what happened for the diagnostics panel.
 */
object SurfaceStyle {
    private const val TAG = "SurfaceStyle"

    const val SOLID = "solid"
    const val BLUR = "blur"
    const val GLASS = "glass"

    const val SHAPE_FLAT = "flat"
    const val SHAPE_ROUND = "round"
    const val SHAPE_TAB = "tab"

    const val DEFAULT_CORNER_DP = 20
    const val MAX_CORNER_DP = 48

    /** Last blur outcome, shown in Settings → Advanced → Diagnostics. */
    @Volatile
    var status: String = "not applied yet"
        private set

    fun style(sp: SharedPreferences): String =
        when (val s = sp.getString("surface_style", SOLID)) {
            BLUR, GLASS -> s
            else -> SOLID
        }

    /** Dock shape, migrating the old "round_dock" switch. */
    fun dockShape(sp: SharedPreferences): String =
        when (sp.getString("dock_shape", null)) {
            SHAPE_FLAT -> SHAPE_FLAT
            SHAPE_ROUND -> SHAPE_ROUND
            SHAPE_TAB -> SHAPE_TAB
            else -> if (sp.getBoolean("round_dock", false)) SHAPE_ROUND else SHAPE_FLAT
        }

    fun cornerRadiusPx(context: Context, sp: SharedPreferences): Int =
        Utils.dpToPx(
            context,
            (sp.getString("corner_radius", DEFAULT_CORNER_DP.toString())!!.toIntOrNull()
                ?: DEFAULT_CORNER_DP).coerceIn(0, MAX_CORNER_DP)
        )

    /** Flare of the tab shape for a dock [heightPx] tall (matches TabShapeDrawable). */
    fun tabFlarePx(cornerPx: Int, heightPx: Int): Int =
        if (heightPx <= 0) cornerPx else cornerPx.coerceAtMost(heightPx / 2)

    fun blurRadiusPx(context: Context, sp: SharedPreferences): Int =
        Utils.dpToPx(context, sp.getString("surface_blur_radius", "30")!!.toIntOrNull() ?: 30)

    /** Plain white shape for the solid style; the caller tints it. */
    fun solidShape(shape: String, cornerPx: Int, heightPx: Int): Drawable =
        when (shape) {
            SHAPE_TAB -> TabShapeDrawable(
                cornerPx.toFloat(), tabFlarePx(cornerPx, heightPx).toFloat()
            )
            else -> rounded(if (shape == SHAPE_FLAT) 0f else cornerPx.toFloat()).apply {
                setColor(Color.WHITE)
            }
        }

    /**
     * Give [view] the blur / glass background in [shape]. [baseColor] is the
     * theme's main color. Must run after the view's window is added (both
     * blur engines hang off the window).
     */
    fun apply(
        context: Context, sp: SharedPreferences, view: View, baseColor: Int,
        shape: String, cornerPx: Int, heightPx: Int, alphaOverride: Int? = null
    ) {
        val style = style(sp)
        if (style == SOLID) return
        val glass = style == GLASS
        val tab = shape == SHAPE_TAB
        val radius = if (shape == SHAPE_FLAT) 0f else cornerPx.toFloat()
        val flare = if (tab) tabFlarePx(cornerPx, heightPx) else 0
        // The blur covers the tab's body only; its bottom corners sit on
        // the screen edge, so only the top ones are rounded.
        val corners = if (tab) floatArrayOf(radius, radius, 0f, 0f)
        else floatArrayOf(radius, radius, radius, radius)

        val layers = ArrayList<Drawable>()
        val blur = createBlur(context, sp, view, blurRadiusPx(context, sp), corners)
        if (blur != null) layers.add(blur)

        // Fill: glass is clearer (blur and sheen carry the look); plain blur
        // keeps more theme color. Without blur, denser so text stays legible.
        val fillAlpha = alphaOverride ?: when {
            glass && blur != null -> 0x59
            glass -> 0xB3
            blur != null -> 0x99
            else -> 0xCC
        }
        val fill = withAlpha(if (glass) blend(baseColor, Color.WHITE, 0.12f) else baseColor, fillAlpha)
        val sheen = intArrayOf(
            Color.argb(0x4D, 255, 255, 255),
            Color.argb(0x14, 255, 255, 255),
            Color.argb(0x00, 255, 255, 255)
        )
        val stroke = Utils.dpToPx(context, 1).coerceAtLeast(1).toFloat()

        if (tab) {
            val f = flare.toFloat()
            layers.add(TabShapeDrawable(radius, f, fillColor = fill))
            if (glass) {
                layers.add(TabShapeDrawable(radius, f, fillColor = null, gradientColors = sheen))
                layers.add(
                    TabShapeDrawable(
                        radius, f, fillColor = null,
                        strokeWidth = stroke, strokeColor = Color.argb(0x66, 255, 255, 255)
                    )
                )
            }
        } else {
            layers.add(rounded(radius).apply { setColor(fill) })
            if (glass) {
                layers.add(rounded(radius).apply {
                    orientation = GradientDrawable.Orientation.TOP_BOTTOM
                    colors = sheen
                })
                layers.add(rounded(radius).apply {
                    setColor(Color.TRANSPARENT)
                    setStroke(stroke.toInt(), Color.argb(0x66, 255, 255, 255))
                })
                // Softer inner rim: reads as the glass's thickness.
                val inner = LayerDrawable(arrayOf<Drawable>(
                    rounded((radius - stroke).coerceAtLeast(0f)).apply {
                        setColor(Color.TRANSPARENT)
                        setStroke(stroke.toInt(), Color.argb(0x1F, 255, 255, 255))
                    }))
                val s = stroke.toInt()
                inner.setLayerInset(0, s, s, s, s)
                layers.add(inner)
            }
        }

        val result = LayerDrawable(layers.toTypedArray())
        if (blur != null && tab) result.setLayerInset(0, flare, 0, flare, 0)
        view.background = result
    }

    /** Undo a Samsung blur before the view goes back to a solid shape. */
    fun clear(view: View) {
        val probe = samsungProbe ?: return
        if (!probe.ok) return
        try {
            probe.semSetBlurInfo!!.invoke(view, *arrayOf<Any?>(null))
        } catch (_: Throwable) {
        }
    }

    // ---- blur engines ----

    private fun createBlur(
        context: Context, sp: SharedPreferences, view: View, radius: Int, corners: FloatArray
    ): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || radius <= 0) {
            status = "no blur: needs Android 12+"
            return null
        }
        suppressionReason(context)?.let {
            status = "no blur: $it"
            return null
        }
        val engine = sp.getString("surface_blur_engine", "auto")
        val samsung = isSamsung()
        val crossWindow = crossWindowBlurEnabled(context)
        if (engine == "samsung" || (engine == "auto" && samsung)) {
            samsungBlur(view, radius, corners)?.let {
                status = "Samsung blur (semSetBlurInfo), radius ${radius}px"
                return it
            }
            if (engine == "samsung") return null
        }
        // On Samsung the cross-window flag is reported off even though the
        // compositor blurs; try the Android drawable there anyway.
        if (engine == "android" || crossWindow || samsung) {
            androidBlur(view, radius, corners)?.let {
                status = "Android blur (BackgroundBlurDrawable), radius ${radius}px" +
                        if (!crossWindow) " — cross-window blur reported off" else ""
                return it
            }
        }
        if (!crossWindow && !samsung) status = "no blur: this device has cross-window blur off"
        return null
    }

    private fun suppressionReason(context: Context): String? {
        try {
            val pm = context.getSystemService(PowerManager::class.java)
            if (pm != null && pm.isPowerSaveMode) return "power saving is on"
        } catch (_: Throwable) {
        }
        try {
            val cr = context.contentResolver
            if (Settings.Global.getInt(cr, "accessibility_reduce_transparency", 0) == 1 ||
                Settings.System.getInt(cr, "accessibility_reduce_transparency", 0) == 1
            ) return "\"Reduce transparency and blur\" is on"
        } catch (_: Throwable) {
        }
        return null
    }

    private fun crossWindowBlurEnabled(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return try {
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager)
                .isCrossWindowBlurEnabled
        } catch (_: Throwable) {
            false
        }
    }

    private fun isSamsung() = "samsung".equals(Build.MANUFACTURER, true) ||
            "samsung".equals(Build.BRAND, true)

    private var bypassDone = false

    private fun exemptHiddenApis() {
        if (bypassDone) return
        try {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/view/", "Lcom/android/internal/graphics/drawable/"
            )
        } catch (t: Throwable) {
            Log.w(TAG, "hidden API exemption failed: $t")
        }
        bypassDone = true
    }

    /** Reflection handles for android.view.SemBlurInfo, resolved once. */
    private class SamsungProbe(
        val ok: Boolean,
        val reason: String,
        val ctorWithMode: Constructor<*>? = null,
        val ctorNoArg: Constructor<*>? = null,
        val setBlurMode: Method? = null,
        val mode: Int = 0,
        val setRadius: Method? = null,
        val setBackgroundColor: Method? = null,
        val setCorners4: Method? = null,
        val setCorner1: Method? = null,
        val build: Method? = null,
        val semSetBlurInfo: Method? = null
    )

    private var samsungProbe: SamsungProbe? = null

    private fun probeSamsung(): SamsungProbe {
        samsungProbe?.let { return it }
        exemptHiddenApis()
        val probe = try {
            val info = Class.forName("android.view.SemBlurInfo")
            val builder = Class.forName("android.view.SemBlurInfo\$Builder")
            val mode = try {
                info.getField("BLUR_MODE_WINDOW").getInt(null)
            } catch (_: Throwable) {
                0
            }
            val ctorWithMode = try {
                builder.getConstructor(Int::class.javaPrimitiveType)
            } catch (_: Throwable) {
                null
            }
            val ctorNoArg = if (ctorWithMode == null) builder.getConstructor() else null
            val setBlurMode = if (ctorWithMode == null)
                method(builder, "setBlurMode", Int::class.javaPrimitiveType!!) else null
            val setRadius = method(builder, "setRadius", Int::class.javaPrimitiveType!!)
                ?: method(builder, "setBlurRadius", Int::class.javaPrimitiveType!!)
            val build = method(builder, "build")
            val set = method(View::class.java, "semSetBlurInfo", info)
            if (setRadius == null || build == null || set == null)
                SamsungProbe(false, "SemBlurInfo methods missing")
            else SamsungProbe(
                true, "ok", ctorWithMode, ctorNoArg, setBlurMode, mode, setRadius,
                method(builder, "setBackgroundColor", Int::class.javaPrimitiveType!!),
                method(
                    builder, "setBackgroundCornerRadius", Float::class.javaPrimitiveType!!,
                    Float::class.javaPrimitiveType!!, Float::class.javaPrimitiveType!!,
                    Float::class.javaPrimitiveType!!
                ),
                method(builder, "setBackgroundCornerRadius", Float::class.javaPrimitiveType!!),
                build, set
            )
        } catch (t: Throwable) {
            SamsungProbe(false, "SemBlurInfo not available: $t")
        }
        samsungProbe = probe
        return probe
    }

    /** Public, declared, or Android 15+ "hidden_"-prefixed variant. */
    private fun method(type: Class<*>, name: String, vararg params: Class<*>): Method? {
        for (n in listOf(name, "hidden_$name")) {
            try {
                return type.getMethod(n, *params).apply { isAccessible = true }
            } catch (_: Throwable) {
            }
            try {
                return type.getDeclaredMethod(n, *params).apply { isAccessible = true }
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun samsungBlur(view: View, radius: Int, corners: FloatArray): Drawable? {
        val p = probeSamsung()
        if (!p.ok) {
            status = "no Samsung blur: ${p.reason}"
            return null
        }
        return try {
            val builder = p.ctorWithMode?.newInstance(p.mode)
                ?: p.ctorNoArg!!.newInstance().also { p.setBlurMode?.invoke(it, p.mode) }
            p.setRadius!!.invoke(builder, radius)
            // Transparent: our own fill layer provides the tint.
            p.setBackgroundColor?.invoke(builder, Color.TRANSPARENT)
            if (p.setCorners4 != null)
                p.setCorners4.invoke(builder, corners[0], corners[1], corners[2], corners[3])
            else p.setCorner1?.invoke(builder, corners.max())
            val info = p.build!!.invoke(builder)
            p.semSetBlurInfo!!.invoke(view, info)
            // semSetBlurInfo installs its blur drawable as the background;
            // we take it so our layers can sit on top of it.
            view.background ?: run {
                status = "no Samsung blur: no blur drawable was installed"
                null
            }
        } catch (t: Throwable) {
            status = "no Samsung blur: ${t.cause ?: t}"
            Log.w(TAG, "Samsung blur failed: $t")
            null
        }
    }

    private fun androidBlur(view: View, radius: Int, corners: FloatArray): Drawable? {
        exemptHiddenApis()
        return try {
            val viewRoot = View::class.java.getDeclaredMethod("getViewRootImpl")
                .invoke(view) ?: return null
            val drawable = viewRoot.javaClass.getDeclaredMethod("createBackgroundBlurDrawable")
                .invoke(viewRoot) as? Drawable ?: return null
            drawable.javaClass.getMethod("setBlurRadius", Int::class.javaPrimitiveType)
                .invoke(drawable, radius)
            drawable.javaClass.getMethod(
                "setCornerRadius", Float::class.javaPrimitiveType, Float::class.javaPrimitiveType,
                Float::class.javaPrimitiveType, Float::class.javaPrimitiveType
            ).invoke(drawable, corners[0], corners[1], corners[2], corners[3])
            drawable
        } catch (t: Throwable) {
            status = "no Android blur: ${t.cause ?: t}"
            Log.w(TAG, "Android blur failed: $t")
            null
        }
    }

    // ---- small helpers ----

    private fun rounded(radius: Float) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radius
    }

    private fun withAlpha(color: Int, alpha: Int) =
        (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    private fun blend(from: Int, to: Int, ratio: Float): Int {
        val inv = 1f - ratio
        return Color.argb(
            Color.alpha(from),
            (Color.red(from) * inv + Color.red(to) * ratio).toInt(),
            (Color.green(from) * inv + Color.green(to) * ratio).toInt(),
            (Color.blue(from) * inv + Color.blue(to) * ratio).toInt()
        )
    }
}
