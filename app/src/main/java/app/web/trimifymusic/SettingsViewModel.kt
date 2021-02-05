package app.web.trimifymusic

import androidx.lifecycle.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
        private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val trimmerDelay = settingsRepository.getSetting(Settings.TRIMMER_DELAY)
    val controllerEnabled = settingsRepository.getSetting(Settings.CONTROLLER_ENABLED)
    val welcomePageShown = settingsRepository.getSetting(Settings.WELCOME_PAGE_SHOWN)

    fun onTrimDelayChanged(delayMs: Int) = viewModelScope.launch(Dispatchers.IO) {
        settingsRepository.setSetting(Settings.TRIMMER_DELAY, delayMs)
    }

    fun onControllerEnabledChanged(enabled: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        settingsRepository.setSetting(Settings.CONTROLLER_ENABLED, enabled)
    }
}