package app.web.trimifymusic

import android.os.Bundle
import androidx.preference.PreferenceFragmentCompat

class TrimDelaySettingFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.delay_preference, rootKey)
    }
}