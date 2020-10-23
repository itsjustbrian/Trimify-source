package com.trimifydev.trimify

import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import com.spotify.protocol.error.SpotifyAppRemoteException
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

class PlaybackRangesViewModel @ViewModelInject constructor(
        private val playbackRangeRepository: PlaybackRangeRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsReposity,
) : ViewModel() {

    private val isLive = MutableLiveData(true)
    private val realtimePlaybackRange = Transformations.switchMap(isLive) {
        if (it) playbackRangeRepository.realtimePlaybackRange else null
    }
    private val selectedPlaybackRangeId = MutableLiveData<String>()
    val selectedPlaybackRange = Transformations.switchMap(selectedPlaybackRangeId) { id ->
        Transformations.map(playbackRangeRepository.getPlaybackRange(id)) { Event(it) }
    }
    private val playbackRangeIsSelected = object: MediatorLiveData<Boolean>() {
        init {
            this.addSource(isLive) { if (it) this.value = false }
            this.addSource(selectedPlaybackRangeId) { this.value = true }
        }
    }

    val playbackRange = object : MediatorLiveData<PlaybackRange>() {
        val currentStream = Transformations.switchMap(playbackRangeIsSelected) {
            if (it) selectedPlaybackRange else realtimePlaybackRange
        }
        var currentPlaybackRange: PlaybackRange? = null
        init {
            this.addSource(currentStream) {
                val playbackRange = it.getContentIfNotHandled()
                if (playbackRange != null) {
                    if (currentPlaybackRange?.trackUID != playbackRange.trackUID)
                        this.value = playbackRange
                    currentPlaybackRange = playbackRange
                }
            }
        }
    }

    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges
    val controllerEnabled = settingsRepository.controllerEnabled
    val welcomePageShown = settingsRepository.welcomePageShown

    val albumImage = playbackRange.switchMap {
        spotifyDataRepository.getImage(ImageUri(it.imageUri))
    }

    fun insert(playbackRange: PlaybackRange) = viewModelScope.launch(Dispatchers.IO) {
        playbackRangeRepository.insert(playbackRange)
    }

    fun delete(playbackRange: PlaybackRange) = viewModelScope.launch(Dispatchers.IO) {
        playbackRangeRepository.delete(playbackRange)
    }

    fun setControllerEnabled(enabled: Boolean) {
        settingsRepository.setControllerEnabled(enabled)
    }

    fun onWelcomePageFinished() {
        settingsRepository.setWelcomePageShown(true)
    }

    fun connectToSpotify() {
        SpotifyConnection.connect(true)
    }

    fun getConnectionStatus() : LiveData<ConnectionStatus> {
        return spotifyDataRepository.getConnectionStatus()
    }

    fun setIsLive(isLive: Boolean) {
        this.isLive.value = isLive
    }

    fun getIsLive(): LiveData<Boolean> = isLive

    fun onPlaybackRangeSelected(id: String) {
        setIsLive(false)
        //selectedPlaybackRangeId.value = id
    }

    init {
        //settingsRepository.setWelcomePageShown(false)
    }
}