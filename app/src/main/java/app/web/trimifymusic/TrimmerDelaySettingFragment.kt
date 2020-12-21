package app.web.trimifymusic

import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import kotlinx.coroutines.delay

class TrimmerDelaySettingFragment : PreferenceFragmentCompat(), Preference.OnPreferenceClickListener {

    //private val sharedPreference = AppPreferences()
    private val radioPreferencesKeys = listOf("delay_off", "delay_balanced", "delay_compatible", "delay_custom")
    private var delaySeekPreference: SeekBarPreference? = null
    private var delayCustomPreference: RadioButtonPreference? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.delay_preference, rootKey)

        delayCustomPreference = findPreference("delay_custom")
        delaySeekPreference = findPreference("delay_custom_value")
        delayCustomPreference?.summary = " "
        delaySeekPreference?.setOnPreferenceChangeListener { _, newValue ->
            val progressMs = Integer.valueOf(newValue.toString())
            delayCustomPreference?.summary = formatSeekBarValue(progressMs)
            true
        }

        for (key in radioPreferencesKeys) {
            findPreference<RadioButtonPreference>(key)?.onPreferenceClickListener = this
        }

        updateCustomDelayPreference()
    }

    private fun updateCheckedRadioButton(radioButtonPreference: RadioButtonPreference) {
        radioButtonPreference.isChecked = true
        for (key in radioPreferencesKeys) {
            if (key != radioButtonPreference.key) {
                findPreference<RadioButtonPreference>(key)?.isChecked = false
            }
        }
        updateCustomDelayPreference()
    }

    private fun updateCustomDelayPreference() {
        delaySeekPreference?.isVisible = delayCustomPreference?.isChecked ?: false
        delaySeekPreference?.value?.let {
            delayCustomPreference?.summary = formatSeekBarValue(it)
        }
    }

    private fun updateTrimmerDelayPreference(selectedRadioButtonPreference: RadioButtonPreference) {

    }

    private fun formatSeekBarValue(value: Int): String = "%.1f seconds".format(value / 1000F)

    override fun onPreferenceClick(preference: Preference): Boolean {
        if (preference is RadioButtonPreference)
            updateCheckedRadioButton(preference)

        return true
    }
}