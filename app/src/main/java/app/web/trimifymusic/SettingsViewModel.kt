package app.web.trimifymusic

import android.animation.Animator
import android.animation.TimeAnimator
import android.os.Parcelable
import androidx.hilt.Assisted
import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.*
import kotlin.math.floor

class SettingsViewModel @ViewModelInject constructor(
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