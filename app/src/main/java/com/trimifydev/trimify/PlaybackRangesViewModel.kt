package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.lifecycle.*
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

class PlaybackRangesViewModel @Inject constructor(
        private val playbackRangeRepository: PlaybackRangeRepository,
        private val settingsRepository: SettingsReposity
) : ViewModel() {

    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges
    val playbackRange = MediatorLiveData<PlaybackRange>()
    val albumImage = MediatorLiveData<Bitmap?>()
    val isLive = MutableLiveData<Boolean>()
    val controllerEnabled: LiveData<Boolean> = settingsRepository.getControllerEnabled()

    init {
        setLive(true)
    }

    private fun setPlaybackRange(playbackRange: PlaybackRange) {
        val image: LiveData<Bitmap?> = playbackRangeRepository.getImage(ImageUri(playbackRange.imageUri))
        albumImage.addSource(image) {
            albumImage.value = it
            albumImage.removeSource(image)
        }
        this.playbackRange.value = playbackRange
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
        val realtimePlaybackRange = playbackRangeRepository.getRealtimePlaybackRange()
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