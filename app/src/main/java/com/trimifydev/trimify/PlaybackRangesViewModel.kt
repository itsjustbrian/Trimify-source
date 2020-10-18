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
    private val realtimePlaybackRange = playbackRangeRepository.realtimePlaybackRange
    private val selectedPlaybackRangeId = MutableLiveData<String>()
    private val selectedPlaybackRange = Transformations.switchMap(selectedPlaybackRangeId) { id ->
        playbackRangeRepository.getPlaybackRange(id)
    }
    val playbackRange = object : MediatorLiveData<PlaybackRange>() {
        val playbackRangeObserver = Observer<PlaybackRange?> {
            if (it != null && this.value?.trackUID != it.trackUID) this.value = it
        }
        init {
            this.addSource(isLive) {
                if (it) this.addSource(realtimePlaybackRange, playbackRangeObserver)
                else this.removeSource(realtimePlaybackRange)
            }
            this.addSource(selectedPlaybackRangeId) {
                this.removeSource(realtimePlaybackRange)
                this.addSource(selectedPlaybackRange, playbackRangeObserver)
            }
        }
    }
    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges
    val controllerEnabled: LiveData<Boolean> = settingsRepository.getControllerEnabled()

    val albumImage = Transformations.switchMap(playbackRange) {
        it?.run { spotifyDataRepository.getImage(ImageUri(imageUri)) }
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

    fun getConnectionStatus() : LiveData<ConnectionStatus> {
        return spotifyDataRepository.getConnectionStatus()
    }

    fun setIsLive(isLive: Boolean) {
        this.isLive.value = isLive
    }

    fun getIsLive(): LiveData<Boolean> = isLive

    fun onPlaybackRangeSelected(id: String) {
        setIsLive(false)
        selectedPlaybackRangeId.value = id
    }
}