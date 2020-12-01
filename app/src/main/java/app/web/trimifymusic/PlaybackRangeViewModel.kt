package app.web.trimifymusic

import android.os.Parcelable
import androidx.hilt.Assisted
import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SAVED_PLAYBACK_RANGE_KEY = "playbackRange"
private const val SAVED_IS_LIVE_KEY = "isLive"

class PlaybackRangeViewModel @ViewModelInject constructor(
        @Assisted private val savedStateHandle: SavedStateHandle,
        private val playbackRangeRepository: PlaybackRangeRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsRepository,
        premiumRepository: PremiumRepository,
        private val spotifyConnection: SpotifyConnection
) : ViewModel() {

    var playbackRangesListState: Parcelable? = null
    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges
    val isPremium = premiumRepository.isPremium
    val playerState = spotifyDataRepository.realtimePlayerState.map {
        it?.let { PlayerStateView(it) }
    }

    private val savedStatePlaybackRange: MutableLiveData<PlaybackRange?> = savedStateHandle.getLiveData(SAVED_PLAYBACK_RANGE_KEY)
    private val repositoryPlaybackRange: LiveData<PlaybackRange?> = savedStatePlaybackRange.map { it?.trackId }.switchMap {
        it?.let { id -> playbackRangeRepository.get(id) } ?: MutableLiveData(null)
    }

    private val storedPlaybackRange = MediatorLiveData<PlaybackRange?>().apply {
        addSource(repositoryPlaybackRange) {
            val saved = savedStatePlaybackRange.value
            value = it ?: saved?.copy(start = 0, end = saved.duration)
        }
        addSource(savedStatePlaybackRange) { value = it }
    }
    private val isLive: MutableLiveData<Boolean> = savedStateHandle.getLiveData(SAVED_IS_LIVE_KEY, true)

    val playbackRange : LiveData<PlaybackRange?> = Transformations.switchMap(isLive) {
        if (it) playbackRangeRepository.realtimePlaybackRange else storedPlaybackRange
    }

    val albumImage = Transformations.switchMap(playbackRange) {
        it?.imageUri?.let { uri -> spotifyDataRepository.getImage(ImageUri(uri)) } ?: MutableLiveData(null)
    }

    val trackInfo = playbackRange.distinctUntilChanged { old, new -> old?.trackId == new?.trackId }.map {
        TrackInfo(it?.name, it?.artist)
    }

    val controllerEnabled = settingsRepository.getSetting(Settings.CONTROLLER_ENABLED)
    val activeTrimId = settingsRepository.getSetting(Settings.FREE_ACTIVE_PLAYBACK_RANGE)
    fun checkWelcomePageShown(): Boolean = settingsRepository.getSettingSync(Settings.WELCOME_PAGE_SHOWN)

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

        if (playbackRange.start == 0L && playbackRange.end == playbackRange.duration && !playbackRange.skip)
            playbackRangeRepository.delete(playbackRange)
        else {
            playbackRangeRepository.upsert(playbackRange)
            if (isPremium.value == false && playbackRangeRepository.count() == 1)
                settingsRepository.setSetting(Settings.FREE_ACTIVE_PLAYBACK_RANGE, playbackRange.trackId)
        }
    }

    fun setControllerEnabled(enabled: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        settingsRepository.setSetting(Settings.CONTROLLER_ENABLED, enabled)
    }

    fun setActiveTrim(id: String) = viewModelScope.launch(Dispatchers.IO) {
        settingsRepository.setSetting(Settings.FREE_ACTIVE_PLAYBACK_RANGE, id)
    }

    fun startConnection() {
        spotifyConnection.register(ProcessLifecycleOwner.get())
    }

    fun forceConnect() {
        SpotifyConnection.connect(true)
    }

    fun getConnectionStatus() : LiveData<ConnectionStatus> {
        return spotifyDataRepository.getConnectionStatus()
    }

    fun onWelcomePageFinished() = viewModelScope.launch(Dispatchers.IO) {
        settingsRepository.setSetting(Settings.WELCOME_PAGE_SHOWN, true)
        settingsRepository.setSetting(Settings.CONTROLLER_ENABLED, true)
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

    fun resumeSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.resume() }
    fun pauseSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.pause() }
    fun skipPreviousSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.skipPrevious() }
    fun skipNextSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.skipNext() }
    fun seekSpotifyTo(position: Float) = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.seekTo(position.toLong()) }
    fun onPlayOnSpotifyClicked(trackId: String) = viewModelScope.launch(Dispatchers.IO) {
        spotifyDataRepository.play(trackId)
        // Little hacky. Giving Spotify some extra time to let us know the track is playing
        delay(1000)
        withContext(Dispatchers.Main) { setIsLive(true) }
    }

    init {
        //settingsRepository.setWelcomePageShown(false)
    }
}