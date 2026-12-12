package cu.axel.smartdock.fragments

import android.content.Context
import android.os.Bundle
import androidx.core.content.edit
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.slider.LabelFormatter
import cu.axel.smartdock.R
import cu.axel.smartdock.preferences.SliderPreference
import cu.axel.smartdock.dialogs.ColorPickerDialog
import cu.axel.smartdock.services.DockService
import cu.axel.smartdock.utils.DockLooks
import cu.axel.smartdock.utils.DockResize

class DockPreferences : PreferenceFragmentCompat() {
    override fun onCreatePreferences(arg0: Bundle?, arg1: String?) {
        setPreferencesFromResource(R.xml.preferences_dock, arg1)
        findPreference<Preference>("auto_pin")!!.setOnPreferenceClickListener {
            showAutopinDialog(requireContext())
            false
        }
        val activationArea = findPreference<SliderPreference>("dock_activation_area")
        activationArea!!.isVisible =
            activationArea.sharedPreferences!!.getString("activation_method", "swipe") == "swipe"
        activationArea.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = activationArea.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.value =
                    activationArea.sharedPreferences!!.getString(activationArea.key, "10")!!
                        .toFloat()
                slider.valueFrom = 1f
                slider.valueTo = 50f
                slider.addOnChangeListener { _, value, _ ->
                    activationArea.sharedPreferences!!.edit {
                        putString(activationArea.key, value.toInt().toString())
                    }
                }
            }
        })
        val dockOffset = findPreference<SliderPreference>("dock_bottom_offset")!!
        dockOffset.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = dockOffset.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.valueFrom = 0f
                slider.valueTo = DockService.MAX_DOCK_OFFSET_DP.toFloat()
                // Clamp first: a stored value outside the range crashes the slider.
                slider.value = (DockLooks.getString(dockOffset.sharedPreferences!!, dockOffset.key, DockLooks.editing(dockOffset.sharedPreferences!!), "0")
                    .toIntOrNull() ?: 0).coerceIn(0, DockService.MAX_DOCK_OFFSET_DP).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    dockOffset.sharedPreferences!!.edit {
                        putString(DockLooks.key(dockOffset.key, DockLooks.editing(dockOffset.sharedPreferences!!)), value.toInt().toString())
                    }
                }
            }
        })
        val pillWidth = findPreference<SliderPreference>("pill_width")!!
        pillWidth.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = pillWidth.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.valueFrom = DockService.PILL_MIN_WIDTH_DP.toFloat()
                slider.valueTo = DockService.PILL_MAX_WIDTH_DP.toFloat()
                // Clamp first: a stored value outside the range crashes the slider.
                slider.value = (DockLooks.getString(pillWidth.sharedPreferences!!, pillWidth.key, DockLooks.editing(pillWidth.sharedPreferences!!), "120")
                    .toIntOrNull() ?: 120).coerceIn(DockService.PILL_MIN_WIDTH_DP, DockService.PILL_MAX_WIDTH_DP).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    pillWidth.sharedPreferences!!.edit {
                        putString(DockLooks.key(pillWidth.key, DockLooks.editing(pillWidth.sharedPreferences!!)), value.toInt().toString())
                    }
                }
            }
        })
        val pillThickness = findPreference<SliderPreference>("pill_thickness")!!
        pillThickness.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = pillThickness.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.valueFrom = DockService.PILL_MIN_THICKNESS_DP.toFloat()
                slider.valueTo = DockService.PILL_MAX_THICKNESS_DP.toFloat()
                // Clamp first: a stored value outside the range crashes the slider.
                slider.value = (DockLooks.getString(pillThickness.sharedPreferences!!, pillThickness.key, DockLooks.editing(pillThickness.sharedPreferences!!), "4")
                    .toIntOrNull() ?: 4).coerceIn(DockService.PILL_MIN_THICKNESS_DP, DockService.PILL_MAX_THICKNESS_DP).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    pillThickness.sharedPreferences!!.edit {
                        putString(DockLooks.key(pillThickness.key, DockLooks.editing(pillThickness.sharedPreferences!!)), value.toInt().toString())
                    }
                }
            }
        })
        val pillOffset = findPreference<SliderPreference>("pill_offset")!!
        pillOffset.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = pillOffset.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                slider.valueFrom = 0.toFloat()
                slider.valueTo = DockService.PILL_MAX_OFFSET_DP.toFloat()
                // Clamp first: a stored value outside the range crashes the slider.
                slider.value = (DockLooks.getString(pillOffset.sharedPreferences!!, pillOffset.key, DockLooks.editing(pillOffset.sharedPreferences!!), "4")
                    .toIntOrNull() ?: 4).coerceIn(0, DockService.PILL_MAX_OFFSET_DP).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    pillOffset.sharedPreferences!!.edit {
                        putString(DockLooks.key(pillOffset.key, DockLooks.editing(pillOffset.sharedPreferences!!)), value.toInt().toString())
                    }
                }
            }
        })
        val pillSensitivity = findPreference<SliderPreference>("pill_swipe_sensitivity")!!
        pillSensitivity.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = pillSensitivity.slider
                slider.isTickVisible = true
                slider.labelBehavior = LabelFormatter.LABEL_FLOATING
                slider.stepSize = 1f
                slider.valueFrom = 1f
                slider.valueTo = DockService.PILL_MAX_SENSITIVITY.toFloat()
                slider.value = (pillSensitivity.sharedPreferences!!.getString(pillSensitivity.key, "7")!!
                    .toIntOrNull() ?: 7).coerceIn(1, DockService.PILL_MAX_SENSITIVITY).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    pillSensitivity.sharedPreferences!!.edit {
                        putString(pillSensitivity.key, value.toInt().toString())
                    }
                }
            }
        })
        findPreference<Preference>("pill_color")!!.setOnPreferenceClickListener { pref ->
            val prefs = pref.sharedPreferences!!
            val look = DockLooks.editing(prefs)
            ColorPickerDialog.show(
                requireContext(), prefs, DockLooks.key("pill_color", look),
                DockLooks.key("pill_alpha", look),
                DockLooks.getString(prefs, "pill_color", look, "#FFFFFF"),
                DockLooks.getInt(prefs, "pill_alpha", look, 230)
            )
            true
        }
        val dockWidth = findPreference<SliderPreference>("dock_width")!!
        dockWidth.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = dockWidth.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 1f
                // Same range as the edge drag on the dock (DockResize); a
                // value outside the slider's range would crash it.
                slider.valueFrom = DockResize.MIN_PERCENT.toFloat()
                slider.valueTo = DockResize.MAX_PERCENT.toFloat()
                slider.value = DockResize.parsePercent(
                    DockLooks.getString(dockWidth.sharedPreferences!!, dockWidth.key, DockLooks.editing(dockWidth.sharedPreferences!!), "100")
                ).toFloat()
                slider.addOnChangeListener { _, value, _ ->
                    dockWidth.sharedPreferences!!.edit {
                        putString(DockLooks.key(dockWidth.key, DockLooks.editing(dockWidth.sharedPreferences!!)), value.toInt().toString())
                    }
                }
            }
        })
        val handleOpacity = findPreference<SliderPreference>("handle_opacity")
        handleOpacity!!.isVisible =
            handleOpacity.sharedPreferences!!.getString("activation_method", "swipe") == "handle"
        handleOpacity.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = handleOpacity.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                slider.stepSize = 0.1f
                slider.value =
                    handleOpacity.sharedPreferences!!.getString(handleOpacity.key, "0.5f")!!
                        .toFloat()
                slider.valueFrom = 0.2f
                slider.valueTo = 1f
                slider.addOnChangeListener { _, value, _ ->
                    handleOpacity.sharedPreferences!!.edit {
                        putString(handleOpacity.key, value.toString())
                    }
                }
            }
        })
        val handlePosition = findPreference<Preference>("handle_position")
        handlePosition!!.isVisible = handleOpacity.isVisible
        val handleOffset = findPreference<SliderPreference>("handle_edge_offset")
        handleOffset!!.isVisible = handleOpacity.isVisible
        handleOffset.setOnDialogShownListener(object : SliderPreference.OnDialogShownListener {
            override fun onDialogShown() {
                val slider = handleOffset.slider
                slider.isTickVisible = false
                slider.labelBehavior = LabelFormatter.LABEL_GONE
                // Range first, value second: the layout ships the default
                // 0..1 range, and a stored value above it would be clamped
                // (or warned about) before the real range is applied.
                slider.valueFrom = 0f
                slider.valueTo = 64f
                slider.stepSize = 1f
                slider.value =
                    handleOffset.sharedPreferences!!.getString(handleOffset.key, "8")!!
                        .toFloat().coerceIn(0f, 64f)
                slider.addOnChangeListener { _, value, _ ->
                    handleOffset.sharedPreferences!!.edit {
                        putString(handleOffset.key, value.toInt().toString())
                    }
                }
            }
        })
        // The swipe strip and the floating handle were replaced by the pill:
        // their settings stay defined (older settings files) but are hidden.
        findPreference<Preference>("activation_method")!!.isVisible = false
        activationArea.isVisible = false
        handleOpacity.isVisible = false
        handlePosition.isVisible = false
        handleOffset.isVisible = false
    }

    private fun showAutopinDialog(context: Context) {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        val editor = sharedPreferences.edit()
        val dialogBuilder = MaterialAlertDialogBuilder(context)
        dialogBuilder.setTitle(R.string.auto_pin_summary)
        val view = layoutInflater.inflate(R.layout.dialog_auto_pin, null)
        val startupSwitch = view.findViewById<MaterialSwitch>(R.id.pin_startup_switch)
        val windowedSwitch = view.findViewById<MaterialSwitch>(R.id.pin_window_switch)
        val fullscreenSwitch = view.findViewById<MaterialSwitch>(R.id.unpin_fullscreen_switch)
        startupSwitch.isChecked = sharedPreferences.getBoolean("pin_dock", true)
        windowedSwitch.isChecked = sharedPreferences.getBoolean("auto_pin", true)
        fullscreenSwitch.isChecked = sharedPreferences.getBoolean("auto_unpin", true)
        startupSwitch.setOnCheckedChangeListener { _, checked ->
            editor.putBoolean(
                "pin_dock",
                checked
            ).apply()
        }
        windowedSwitch.setOnCheckedChangeListener { _, checked ->
            editor.putBoolean(
                "auto_pin",
                checked
            ).commit()
        }
        fullscreenSwitch.setOnCheckedChangeListener { _, checked ->
            editor.putBoolean(
                "auto_unpin",
                checked
            ).commit()
        }
        dialogBuilder.setView(view)
        dialogBuilder.setPositiveButton(R.string.ok, null)
        dialogBuilder.show()
    }
}
