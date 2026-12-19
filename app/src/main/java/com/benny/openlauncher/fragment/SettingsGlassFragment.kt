package com.benny.openlauncher.fragment

import android.os.Bundle
import androidx.preference.PreferenceCategory
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import com.benny.openlauncher.glass.GlassSettings

/** Simple liquid-glass settings: enable, blur, opacity, corner radius, rim border. */
class SettingsGlassFragment : SettingsBaseFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        super.onCreatePreferences(savedInstanceState, rootKey)
        val context = requireContext()

        val screen = preferenceManager.createPreferenceScreen(context)
        screen.title = "Liquid Glass"

        val category = PreferenceCategory(context)
        category.title = "Liquid Glass"
        screen.addPreference(category)

        val enabled = SwitchPreferenceCompat(context)
        enabled.key = GlassSettings.KEY_ENABLED
        enabled.title = "Enable liquid glass"
        enabled.summary = "Frosted translucent dock, drawer and search bar"
        enabled.setDefaultValue(true)
        category.addPreference(enabled)

        category.addPreference(seek(GlassSettings.KEY_BLUR, "Blur radius", max = 40, default = 18))
        category.addPreference(seek(GlassSettings.KEY_OPACITY, "Opacity %", max = 90, default = 28))
        category.addPreference(
            seek(GlassSettings.KEY_RADIUS, "Corner radius (dp)", max = 48, default = 28),
        )

        val border = SwitchPreferenceCompat(context)
        border.key = GlassSettings.KEY_BORDER
        border.title = "Bright rim border"
        border.setDefaultValue(true)
        category.addPreference(border)

        preferenceScreen = screen
    }

    private fun seek(key: String, title: String, max: Int, default: Int): SeekBarPreference {
        val preference = SeekBarPreference(requireContext())
        preference.key = key
        preference.title = title
        preference.max = max
        preference.setDefaultValue(default)
        preference.setShowSeekBarValue(true)
        return preference
    }

    override fun updateSummaries() = Unit
}
