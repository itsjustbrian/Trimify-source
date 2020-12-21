package app.web.trimifymusic

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.Button
import android.widget.ProgressBar
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import com.google.android.material.navigation.NavigationView
import com.google.firebase.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SettingsFragment : PreferenceFragmentCompat() {

    private val viewModel: SettingsViewModel by activityViewModels()

    lateinit var navController: NavController

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.preferences, rootKey)
        val controllerEnabledPreference: SwitchPreferenceCompat? = findPreference("controller_enabled")
        val emailPreference: Preference? = findPreference("email")
        val ratePreference: Preference? = findPreference("rate")
        val delayPreference: Preference? = findPreference("trimmer_delay")
        emailPreference?.intent = buildSupportEmailIntent()
        ratePreference?.setOnPreferenceClickListener {
            openStorePage()
            true
        }
        delayPreference?.setOnPreferenceClickListener {
            navigateTo(R.id.action_settingsFragment_to_trimmerDelaySettingFragment)
            true
        }
        controllerEnabledPreference?.setOnPreferenceClickListener {
            if (it is SwitchPreferenceCompat) {
                viewModel.onControllerEnabledChanged(it.isChecked)
            }
            true
        }
    }

    private fun navigateTo(navId: Int) = lifecycleScope.launch(Dispatchers.Main) {
        delay(150) // Let button ripple play
        navController.navigate(navId)
    }

    private fun buildSupportEmailIntent() = Intent().apply {
        type = "text/plain"
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, "App feedback")
    }

    private fun openStorePage() {
        val uri: Uri = Uri.parse("market://details?id=${BuildConfig.APPLICATION_ID}")
        val goToMarket = Intent(Intent.ACTION_VIEW, uri)
        goToMarket.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY or
                Intent.FLAG_ACTIVITY_NEW_DOCUMENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        try {
            startActivity(goToMarket)
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW,
                    Uri.parse("http://play.google.com/store/apps/details?id=${BuildConfig.APPLICATION_ID}")))
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = super.onCreateView(inflater, container, savedInstanceState)
        navController = findNavController()
        viewModel.trimmerDelay.observe(viewLifecycleOwner) {
            var summary = TrimmerDelaySettingFragment.formatDelayValue(it)
            summary += "Try this setting if you are having problems with cast devices"
            findPreference<Preference>("trimmer_delay")?.summary = summary
        }

        viewModel.controllerEnabled.observe(viewLifecycleOwner) {
            findPreference<SwitchPreferenceCompat>("controller_enabled")?.isChecked = it
        }

        viewModel.welcomePageShown.observe(viewLifecycleOwner) {
            findPreference<SwitchPreferenceCompat>("controller_enabled")?.isEnabled = it
            findPreference<Preference>("trimmer_delay")?.isEnabled = it
        }

        return view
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