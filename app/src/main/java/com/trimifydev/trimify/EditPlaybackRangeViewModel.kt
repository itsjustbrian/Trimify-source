package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

class EditPlaybackRangeViewModel @ViewModelInject constructor(
        realtimePlaybackRangeRepository: RealtimePlaybackRangeRepository,
        private val playbackRangeRepository: PlaybackRangeRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsReposity
) : ViewModel() {

    val playbackRange = MediatorLiveData<PlaybackRange>()
    val albumImage = MediatorLiveData<Bitmap?>()
    val isLive = MutableLiveData<Boolean>(true)
    val controllerEnabled: LiveData<Boolean> = settingsRepository.getControllerEnabled()
    private val realtimePlaybackRange = realtimePlaybackRangeRepository.getRealtimePlaybackRange()

    private fun setPlaybackRange(playbackRange: PlaybackRange) {
        this.playbackRange.postValue(playbackRange)
        viewModelScope.launch(Dispatchers.Default) {
            albumImage.postValue(spotifyDataRepository.getImage(ImageUri(playbackRange.imageUri)))
        }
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

    fun setLive(isLive: Boolean) {
        this.isLive.value = isLive
        if (isLive) playbackRange.addSource(realtimePlaybackRange) {
            setPlaybackRange(it)
        } else playbackRange.removeSource(realtimePlaybackRange)
    }

    fun selectPlaybackRangeFromId(id: String) {
        setLive(false)
        viewModelScope.launch(Dispatchers.IO) {
            playbackRangeRepository.getPlaybackRange(id)?.let { setPlaybackRange(it) }
        }
    }
}