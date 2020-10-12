package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import com.spotify.protocol.types.ImageUri
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ActivityScoped
import dagger.hilt.android.scopes.FragmentScoped
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

class EditPlaybackRangeViewModel @ViewModelInject constructor(
        realtimePlaybackRangeRepository: RealtimePlaybackRangeRepository,
        private val playbackRangeRepository: PlaybackRangeRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsReposity,
) : ViewModel() {

    val playbackRange = MediatorLiveData<PlaybackRange>()
    val albumImage = MutableLiveData<Bitmap?>()
    val isLive = MutableLiveData(true)
    val controllerEnabled: LiveData<Boolean> = settingsRepository.getControllerEnabled()
    private val playbackRangeModel = MediatorLiveData<PlaybackRange?>()
    private val realtimePlaybackRange = realtimePlaybackRangeRepository.getRealtimePlaybackRange()
    private var selectedPlaybackRange : LiveData<PlaybackRange?>? = null
    private val playbackRangeObserver = Observer<PlaybackRange?> {
        playbackRangeModel.value = it
    }
    private val observeLive = Observer<Boolean> { isLive ->
        if (isLive) {
            selectedPlaybackRange?.let { playbackRangeModel.removeSource(it) }
            playbackRangeModel.addSource(realtimePlaybackRange, playbackRangeObserver)
        } else {
            playbackRangeModel.removeSource(realtimePlaybackRange)
            selectedPlaybackRange?.let { playbackRangeModel.addSource(it, playbackRangeObserver) }
        }
    }


    init {
        playbackRange.addSource(playbackRangeModel) {
            if (it != null && playbackRange.value?.trackUID != it.trackUID) {
                viewModelScope.launch(Dispatchers.Default) {
                    albumImage.postValue(spotifyDataRepository.getImage(ImageUri(it.imageUri)))
                }
                playbackRange.value = it
            }
        }

        isLive.observeForever(observeLive)
    }

    override fun onCleared() {
        isLive.removeObserver(observeLive)
        super.onCleared()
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
    }

    fun setPlaybackRange(id: String) {
        selectedPlaybackRange = playbackRangeRepository.getPlaybackRange(id)
        setLive(false)
    }
}