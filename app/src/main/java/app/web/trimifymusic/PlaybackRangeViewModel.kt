package app.web.trimifymusic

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
        private val spotifyConnection: SpotifyConnection
) : ViewModel() {

    var playbackRangesListState: Parcelable? = null
    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges

    private val savedStatePlaybackRange: MutableLiveData<PlaybackRange?> = savedStateHandle.getLiveData("playbackRange")
    private val repositoryPlaybackRange: LiveData<PlaybackRange?> = savedStatePlaybackRange.map { it?.trackUID }.switchMap {
        it?.let { id -> playbackRangeRepository.get(id) } ?: MutableLiveData(null)
    }

    private val storedPlaybackRange = MediatorLiveData<PlaybackRange?>().apply {
        addSource(repositoryPlaybackRange) {
            val saved = savedStatePlaybackRange.value
            value = it ?: saved?.copy(start = 0, end = saved.duration)
        }
        addSource(savedStatePlaybackRange) { value = it }
    }
    private val isLive: MutableLiveData<Boolean> = savedStateHandle.getLiveData("isLive", true)

    val playbackRange : LiveData<PlaybackRange?> = Transformations.switchMap(isLive) {
        if (it) playbackRangeRepository.realtimePlaybackRange else storedPlaybackRange
    }

    val albumImage = Transformations.switchMap(playbackRange) {
        it?.imageUri?.let { uri -> spotifyDataRepository.getImage(ImageUri(uri)) } ?: MutableLiveData(null)
    }

    val controllerEnabled = settingsRepository.controllerEnabled
    val welcomePageShown = settingsRepository.welcomePageShown

    // Assures that realtime state is kept up to date when navigating between pages
    private val dummyObserver = { _: PlaybackRange? -> Unit }
    init {
        playbackRangeRepository.realtimePlaybackRange.observeForever(dummyObserver)
    }
    override fun onCleared() {
        super.onCleared()
        playbackRangeRepository.realtimePlaybackRange.removeObserver(dummyObserver)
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

    fun onAppFirstOpened() {
        spotifyConnection.autoRegister = false
    }

    fun onWelcomePageFinished() {
        spotifyConnection.autoRegister = true
        settingsRepository.setWelcomePageShown(true)
        settingsRepository.setControllerEnabled(true)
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
        if (isLive) savedStatePlaybackRange.value = null
        else savedStatePlaybackRange.value = playbackRangeRepository.realtimePlaybackRange.value
    }

    fun onPlaybackRangeSelected(playbackRange: PlaybackRange) {
        isLive.value = false
        savedStatePlaybackRange.value = playbackRange
    }

    init {
        //settingsRepository.setWelcomePageShown(false)
    }
}