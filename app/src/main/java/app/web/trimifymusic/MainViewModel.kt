package app.web.trimifymusic

import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import app.web.trimifymusic.billingrepo.PremiumRepository

class MainViewModel @ViewModelInject constructor(
    settingsRepository: SettingsRepository,
    private val spotifyDataRepository: SpotifyDataRepository,
    premiumRepository: PremiumRepository
) : ViewModel() {

    val controllerEnabled = settingsRepository.getSetting(Settings.CONTROLLER_ENABLED)

    fun getConnectionStatus() : LiveData<ConnectionStatus> {
        return spotifyDataRepository.getConnectionStatus()
    }

    val premiumStatus = premiumRepository.isPremium
}