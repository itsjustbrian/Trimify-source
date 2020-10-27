package com.trimifydev.trimify

import android.os.Parcelable
import androidx.hilt.Assisted
import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PlaybackRangeViewModel @ViewModelInject constructor(
        @Assisted private val savedStateHandle: SavedStateHandle,
        private val playbackRangeRepository: PlaybackRangeRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsReposity,
) : ViewModel() {

    var playbackRangesListState: Parcelable? = null
    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges

    private val savedPlaybackRange: MutableLiveData<PlaybackRange?> = savedStateHandle.getLiveData("playbackRange")
    private val isLive: MutableLiveData<Boolean> = savedStateHandle.getLiveData("isLive", true)

    val playbackRange : LiveData<PlaybackRange?> = Transformations.switchMap(isLive) {
        if (it) playbackRangeRepository.realtimePlaybackRange else savedPlaybackRange
    }

    val albumImage = Transformations.switchMap(playbackRange) {
        it?.imageUri?.let { uri -> spotifyDataRepository.getImage(ImageUri(uri)) } ?: MutableLiveData(null)
    }

    val controllerEnabled = settingsRepository.controllerEnabled
    val welcomePageShown = settingsRepository.welcomePageShown

    // Assures that realtime state is kept up to date when navigating between edit-page and list-page
    private val dummyObserver = { _: PlaybackRange? -> Unit }
    init {
        playbackRange.observeForever(dummyObserver)
    }
    override fun onCleared() {
        super.onCleared()
        playbackRange.removeObserver(dummyObserver)
    }

    fun onPlaybackRangeChanged(playbackRange: PlaybackRange) = viewModelScope.launch(Dispatchers.IO) {
        playbackRangeRepository.upsert(playbackRange)
    }

    fun removePlaybackRange(playbackRange: PlaybackRange) = viewModelScope.launch(Dispatchers.IO) {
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

    fun getIsLive(): LiveData<Boolean> = Transformations.distinctUntilChanged(isLive)

    fun setIsLive(isLive: Boolean) {
        this.isLive.value = isLive
        if (isLive) savedPlaybackRange.value = null
        else savedPlaybackRange.value = playbackRangeRepository.realtimePlaybackRange.value
    }

    fun onPlaybackRangeSelected(playbackRange: PlaybackRange) {
        isLive.value = false
        savedPlaybackRange.value = playbackRange
    }

    init {
        //settingsRepository.setWelcomePageShown(false)
    }
}