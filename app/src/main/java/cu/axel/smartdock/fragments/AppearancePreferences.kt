package cu.axel.smartdock.fragments

import android.content.Context
import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView.OnItemClickListener
import android.widget.ArrayAdapter
import android.widget.GridView
import android.widget.ViewSwitcher
import androidx.core.widget.addTextChangedListener
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.google.android.material.textfield.TextInputEditText
import cu.axel.smartdock.R
import cu.axel.smartdock.dialogs.ColorPickerDialog
import cu.axel.smartdock.dialogs.DockLayoutDialog
import cu.axel.smartdock.utils.AppUtils
import cu.axel.smartdock.utils.ColorUtils
import androidx.core.content.edit
import androidx.core.graphics.toColorInt
import com.google.android.material.slider.LabelFormatter
import cu.axel.smartdock.preferences.SliderPreference
import cu.axel.smartdock.utils.DeviceUtils
import cu.axel.smartdock.utils.SurfaceStyle

class AppearancePreferences : PreferenceFragmentCompat() {
    private lateinit var mainColorPref: Preference
    override fun onCreatePreferences(arg0: Bundle?, arg1: String?) {
        // The old "Round dock" switch became the "Dock shape" list: carry the
        // choice over before the list would persist its own default.
        val prefs = preferenceManager.sharedPreferences!!
        if (!prefs.contains("dock_shape"))
            prefs.edit { putString("dock_shape", SurfaceStyle.dockShape(prefs)) }
        setPreferencesFromResource(R.xml.preferences_appearance, arg1)
        mainColorPref = findPreference("theme_main_color")!!
        mainColorPref.setOnPreferenceClickListener {
            showColorPickerDialog(requireContext())
            false
        }
        findPreference<Preference>("theme")!!.setOnPreferenceChangeListener { _, newValue ->
            mainColorPref.isVisible = newValue.toString() == "custom"
            true
        }
        val cornerRadius = findPreference<SliderPreference>("corner_radius")!!
        cornerRadius.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = cornerRadius.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.valueFrom = 0f
                slider.valueTo = SurfaceStyle.MAX_CORNER_DP.toFloat()
                // Clamp first: a stored value outside the range crashes the slider.
                slider.value = (cornerRadius.sharedPreferences!!.getString(cornerRadius.key, "20")!!
                    .toIntOrNull() ?: 20).coerceIn(0, SurfaceStyle.MAX_CORNER_DP).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    cornerRadius.sharedPreferences!!.edit {
                        putString(cornerRadius.key, value.toInt().toString())
                    }
                }
            }
        })
        val dockAlpha = findPreference<SliderPreference>("dock_background_alpha")!!
        dockAlpha.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = dockAlpha.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.value =
                    dockAlpha.sharedPreferences!!.getInt(dockAlpha.key, 255).toFloat()
                slider.valueFrom = 10f
                slider.valueTo = 255f
                slider.addOnChangeListener { _, value, _
                    ->
                    dockAlpha.sharedPreferences!!.edit {
                        putInt(dockAlpha.key, value.toInt())
                    }
                }
            }
        })
        mainColorPref.isVisible =
            mainColorPref.sharedPreferences!!.getString("theme", "dark") == "custom"
        findPreference<Preference>("tint_indicators")!!.isVisible =
            AppUtils.isSystemApp(requireContext(), requireContext().packageName) || DeviceUtils.hasShizukuPermission()

        findPreference<Preference>("dock_layout")!!.setOnPreferenceClickListener {
            DockLayoutDialog(requireContext())
            false
        }
    }

    private fun showColorPickerDialog(context: Context) {
        ColorPickerDialog.show(
            context, mainColorPref.sharedPreferences!!, mainColorPref.key, "theme_main_alpha",
            "#212121"
        )
    }
}
