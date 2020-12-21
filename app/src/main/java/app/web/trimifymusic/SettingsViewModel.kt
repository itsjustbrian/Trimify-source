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
}