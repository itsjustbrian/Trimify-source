package app.web.trimifymusic

import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.View
import androidx.datastore.preferences.createDataStore
import androidx.fragment.app.activityViewModels
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import javax.inject.Inject
import kotlin.math.floor

class TrimmerDelaySettingFragment : PreferenceFragmentCompat() {

    private val viewModel: SettingsViewModel by activityViewModels()

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.delay_preference, rootKey)

        val delayPreference : SeekBarPreference? = findPreference("trimmer_delay")
        delayPreference?.let { it.summary = summaryFromValue(it.value) }
        delayPreference?.setOnPreferenceChangeListener { preference, newValue ->
            val delayMs = Integer.valueOf(newValue.toString())
            viewModel.onTrimDelayChanged(delayMs)
            preference.summary = summaryFromValue(delayMs)
            true
        }
    }

    private fun summaryFromValue(valueMs: Int): String {
        var summary = formatDelayValue(valueMs)
        summary += when {
            valueMs >= 2000 -> {
                "Compatible: Works on a wide range of cast devices (e.g. Android TV)"
            }

            valueMs >= 1000 -> {
                "Balanced: Works on most cast devices while keeping the delay small"
            }

            else -> {
                "WARNING: trimmer will not work correctly on most cast devices"
            }
        }
        return summary
    }

    companion object {
        fun formatDelayValue(valueMs: Int): String {
            val valueSecondsOneDecimalPlace = floor(valueMs / 100F) / 10
            return "$valueSecondsOneDecimalPlace seconds / "
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        listView.setPadding(0, 20, 0, 56)

        viewModel.trimmerDelay.observe(viewLifecycleOwner) {
            val trimmerDelayPref = findPreference<SeekBarPreference>("trimmer_delay")
            trimmerDelayPref?.summary = summaryFromValue(it)
            trimmerDelayPref?.value = it
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        menu.findItem(R.id.action_global_settingsFragment).isVisible = false
    }
}