package cu.axel.smartdock.utils

import android.content.SharedPreferences
import android.content.res.Configuration

/**
 * Per-posture looks for the dock and its pill: folded (the Fold's cover
 * screen), unfolded (the main screen in portrait) and landscape (either
 * screen turned sideways). Each look stores its own copy of the geometry
 * settings in [KEYS] under "<key>_folded" / "<key>_landscape"; the unfolded
 * look uses the plain key, and a look that was never customised falls back
 * to the unfolded value.
 */
object DockLooks {
    const val UNFOLDED = "unfolded"
    const val FOLDED = "folded"
    const val LANDSCAPE = "landscape"
    val ALL = listOf(UNFOLDED, FOLDED, LANDSCAPE)

    /** Cover screen: smallest width well under a tablet's. */
    private const val COVER_MAX_SW_DP = 600

    /** Settings that differ per look. */
    val KEYS = setOf(
        "pill_width", "pill_thickness", "pill_offset", "pill_color", "pill_alpha",
        "dock_width", "dock_bottom_offset"
    )

    /** Which look applies to [config]: landscape first, then folded, else unfolded. */
    fun of(config: Configuration): String = when {
        config.orientation == Configuration.ORIENTATION_LANDSCAPE -> LANDSCAPE
        config.smallestScreenWidthDp in 1 until COVER_MAX_SW_DP -> FOLDED
        else -> UNFOLDED
    }

    fun key(base: String, look: String): String =
        if (look == UNFOLDED || base !in KEYS) base else "${base}_$look"

    /** The base key a (possibly suffixed) key belongs to, or null if it is not a look key. */
    fun baseOf(key: String): String? = KEYS.firstOrNull { base ->
        key == base || ALL.any { look -> look != UNFOLDED && key == "${base}_$look" }
    }

    fun getString(prefs: SharedPreferences, base: String, look: String, default: String): String =
        prefs.getString(key(base, look), null) ?: prefs.getString(base, default) ?: default

    fun getInt(prefs: SharedPreferences, base: String, look: String, default: Int): Int {
        val k = key(base, look)
        return try {
            if (prefs.contains(k)) prefs.getInt(k, default) else prefs.getInt(base, default)
        } catch (_: ClassCastException) {
            default
        }
    }

    /** The look being edited in Dock settings. */
    fun editing(prefs: SharedPreferences): String =
        prefs.getString("look_edit", UNFOLDED)?.takeIf { it in ALL } ?: UNFOLDED
}
