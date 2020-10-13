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

    val controllerEnabled: LiveData<Boolean> = settingsRepository.getControllerEnabled()
    private val isLive = MutableLiveData(true)
    val playbackRange = MediatorLiveData<PlaybackRange?>()
    private val realtimePlaybackRange = realtimePlaybackRangeRepository.getRealtimePlaybackRange()
    private val selectedPlaybackRangeId = MutableLiveData<String>()
    private val selectedPlaybackRange = Transformations.switchMap(selectedPlaybackRangeId) { id ->
        playbackRangeRepository.getPlaybackRange(id)
    }

    val albumImage = Transformations.switchMap(playbackRange) {
        it?.run { spotifyDataRepository.getImage(ImageUri(imageUri)) }
    }

    private val playbackRangeObserver = Observer<PlaybackRange?> {
        if (it != null && playbackRange.value?.trackUID != it.trackUID) {
            playbackRange.value = it
        }
    }

    init {
        playbackRange.addSource(isLive) {isLive ->
            if (isLive) {
                playbackRange.addSource(realtimePlaybackRange, playbackRangeObserver)
                playbackRange.removeSource(selectedPlaybackRange)
            } else {
                playbackRange.removeSource(realtimePlaybackRange)
            }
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

    fun setIsLive(isLive: Boolean) {
        this.isLive.value = isLive
    }

    fun getIsLive(): LiveData<Boolean> = isLive

    fun onSelectedPlaybackRangeChanged(id: String) {
        setIsLive(false)
        selectedPlaybackRangeId.value = id
        playbackRange.removeSource(selectedPlaybackRange)
        playbackRange.addSource(selectedPlaybackRange, playbackRangeObserver)
    }
}