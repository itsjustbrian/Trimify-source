package app.web.trimifymusic

import android.animation.Animator
import android.animation.TimeAnimator
import android.os.Parcelable
import androidx.hilt.Assisted
import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.*
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit
import kotlin.math.floor

private const val SAVED_TRIM_KEY = "trim"
private const val SAVED_IS_LIVE_KEY = "isLive"
private const val TRIM_SLIDER_STEP_MS = 1000L

class TrimViewModel @ViewModelInject constructor(
        @Assisted private val savedStateHandle: SavedStateHandle,
        private val playbackRangeRepository: TrimRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsRepository,
        premiumRepository: PremiumRepository,
        private val spotifyConnection: SpotifyConnection
) : ViewModel() {

    var trimListState: Parcelable? = null
    val allTrims = playbackRangeRepository.allTrims
    val isPremium = premiumRepository.isPremium

    val trimView = MutableLiveData<TrimView>()
    val playerView = MutableLiveData<PlayerStateView>()

    fun onCurrentTrimSliderValueChanged(startValue: Float, endValue: Float) = trim.value?.let {
        trimView.value =
                it.copy(startFormatted = it.startFormatted?.let { formatTime(startValue) },
                        endFormatted = it.endFormatted?.let { formatTime(endValue) },
                        timeControlButtonsEnabled = TimeControlButtonsEnabled.validateTimeControlButtons(startValue, endValue, it.duration))
    }
    fun onCurrentPlaybackSliderValueChanged(value: Float) = playerState.value?.let {
        playerView.value = it.copy(playbackPositionFormatted = it.playbackPositionFormatted?.let { formatTime(value) })
    }

//    private var pauseJob: Job? = null
//    private var pauseObserver: Observer<Trim?>? = null
//    private fun setPauseTimerIfShould(playbackPosition: Long) {
//        pauseJob?.cancel()
//        pauseObserver?.let { currentTrim.removeObserver(it) }
//        if (playbackPosition <= currentTrim.value?.end ?: -1) {
//            var trimEnd: Long? = null
//            pauseObserver = Observer<Trim?> { trim ->
//                if (trimEnd != trim.end && playbackPosition <= trim.end) {
//                    trimEnd = trim.end
//                    pauseJob?.cancel()
//                    trimEnd?.let {
//                        pauseJob = viewModelScope.launch {
//                            val pauseJobStartTime = System.nanoTime()
//                            delay(it - playbackPosition)
//                            pauseSpotify()
//                        }
//                    }
//                }
//            }
//            pauseObserver?.let { currentTrim.observeForever(it) }
//        }
//    }

    private val savedStateTrim: MutableLiveData<Trim?> = savedStateHandle.getLiveData(SAVED_TRIM_KEY)
    private val repositoryTrim: LiveData<Trim?> = savedStateTrim.map { it?.trackId }.switchMap {
        it?.let { id -> playbackRangeRepository.get(id) } ?: MutableLiveData(null)
    }

    private val storedTrim = MediatorLiveData<Trim?>().apply {
        addSource(repositoryTrim) {
            val saved = savedStateTrim.value
            value = it ?: saved?.copy(start = 0, end = saved.duration)
        }
        addSource(savedStateTrim) { value = it }
    }
    private val isLive: MutableLiveData<Boolean> = savedStateHandle.getLiveData(SAVED_IS_LIVE_KEY, true)
    fun getIsLive(): LiveData<Boolean> = isLive
    fun setIsLive(isLive: Boolean) {
        this.isLive.value = isLive
        if (isLive) savedStateTrim.value = null
        else savedStateTrim.value = playbackRangeRepository.realtimeTrim.value
    }

    private val currentTrim : LiveData<Trim?> = Transformations.switchMap(isLive) {
        if (it) playbackRangeRepository.realtimeTrim else storedTrim
    }

    val albumImage = Transformations.switchMap(currentTrim) {
        it?.imageUri?.let { uri -> spotifyDataRepository.getImage(ImageUri(uri)) } ?: MutableLiveData(null)
    }

    val trackInfo = currentTrim.map {
        TrackInfo(it?.name, it?.artist)
    }.distinctUntilChanged()

    val trim = currentTrim.map {
        TrimView(it)
    }

    private val playbackPositionAnimator = TimeAnimator()

    val playerState: LiveData<PlayerStateView> = object: MediatorLiveData<PlayerStateView>() {
        var playerState: PlayerState? = null
        var trim: Trim? = null
        var animationState: PlayerStateView? = null
        var pauseJob: Job? = null
        var pauseJobStartTime: Long? = null

        fun startPauseTimerIfShould(playerState: PlayerState?, trim: Trim?) {
            if (playerState == null || trim == null) return
            val timeSinceLastPauseJob = pauseJobStartTime?.let {
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - it)
            } ?: 0
            val estimatedPosition = playerState.playbackPosition + timeSinceLastPauseJob
            pauseJob?.cancel()
            if (!playerState.isPaused && estimatedPosition <= trim.end) {
                pauseJob = viewModelScope.launch {
                    pauseJobStartTime = System.nanoTime()
                    delay(trim.end - estimatedPosition)
                    pauseSpotify()
                }.apply { invokeOnCompletion { pauseJobStartTime = null } }
            }
        }

        fun animationTick(currentState: PlayerStateView, animator: Animator, deltaTime: Long) : PlayerStateView {
            val currentPosition: Float = currentState.playbackPosition
            val limit: Float = currentState.trackDuration
            var newPosition = currentPosition + deltaTime
            if (newPosition >= limit) {
                newPosition = limit
                animator.cancel()
            }
            return currentState.copy(playbackPosition = newPosition, trackDuration = limit)
        }

        fun startAnimationFromState(playerState: PlayerState?) {
            if (playbackPositionAnimator.isRunning) playbackPositionAnimator.cancel()
            animationState = PlayerStateView(playerState)
            playbackPositionAnimator.start()
        }

        init {
            playbackPositionAnimator.setTimeListener { animator, _, deltaTime ->
                animationState?.let {
                    val newState = animationTick(it, animator, deltaTime)
                    animationState = newState
                    value = newState
                }
            }

            addSource(spotifyDataRepository.realtimePlayerState) {
                playerState = it
                //startPauseTimerIfShould(playerState, trim)
                if (it?.track != null) {
                    if (it.isPaused) {
                        playbackPositionAnimator.cancel()
                        value = PlayerStateView(it)
                    } else startAnimationFromState(it)
                }
            }

            addSource(currentTrim) {
                trim = it
                //startPauseTimerIfShould(playerState, trim)
            }
        }

        override fun onInactive() {
            super.onInactive()
            playbackPositionAnimator.cancel()
        }
    }

    fun onPlaybackSliderStartTrackingTouch() {
        playbackPositionAnimator.cancel()
    }

    val controllerEnabled = settingsRepository.getSetting(Settings.CONTROLLER_ENABLED)
    val welcomePageShown = MediatorLiveData<Boolean>().apply {
        addSource(settingsRepository.getSetting(Settings.WELCOME_PAGE_SHOWN)) { value = it }
    }

    // Assures that state is kept up to date when navigating between pages
    private val dummyObserver = { _: Any? -> }
    init {
        welcomePageShown.value = settingsRepository.getSettingSync(Settings.WELCOME_PAGE_SHOWN) // Read sync once on startup
        playbackRangeRepository.realtimeTrim.observeForever(dummyObserver)
        isLive.observeForever(dummyObserver)
    }
    override fun onCleared() {
        super.onCleared()
        playbackRangeRepository.realtimeTrim.removeObserver(dummyObserver)
        isLive.removeObserver(dummyObserver)
    }

    private fun onTrimChanged(trim: Trim) = viewModelScope.launch(Dispatchers.IO) {
        var start = trim.start
        var end = trim.end
        val durationToNearestSecond = floor(trim.duration / 1000F) * 1000
        if (start > end - MIN_TRIM_RANGE_SEPARATION_MS) start = end - MIN_TRIM_RANGE_SEPARATION_MS
        if (end < start + MIN_TRIM_RANGE_SEPARATION_MS) end = start + MIN_TRIM_RANGE_SEPARATION_MS
        if (start < 0) start = 0
        if (end >= durationToNearestSecond) end = trim.duration

        if (start == 0L && end == trim.duration && !trim.skip)
            playbackRangeRepository.delete(trim)
        else {
            val newTrim = trim.copy(start = start, end = end)
            playbackRangeRepository.upsert(newTrim)
        }
    }

    fun onTrimSliderRangeChanged(start: Float, end: Float) {
        val startToNearestSecond = floor(start / 1000F).toLong() * 1000
        val endToNearestSecond = floor(end / 1000F).toLong() * 1000
        currentTrim.value?.let {
            onTrimChanged(it.copy(start = startToNearestSecond, end = endToNearestSecond))
        }
    }

    fun onIncrementStartTime() = currentTrim.value?.let { onTrimChanged(it.copy(start = it.start + TRIM_SLIDER_STEP_MS, end = it.end)) }
    fun onDecrementStartTime() = currentTrim.value?.let { onTrimChanged(it.copy(start = it.start - TRIM_SLIDER_STEP_MS, end = it.end)) }
    fun onIncrementEndTime() = currentTrim.value?.let { onTrimChanged(it.copy(start = it.start, end = it.end + TRIM_SLIDER_STEP_MS)) }
    fun onDecrementEndTime() = currentTrim.value?.let { onTrimChanged(it.copy(start = it.start, end = it.end - TRIM_SLIDER_STEP_MS)) }

    fun onTrimSkipChanged(skipEnabled: Boolean) = currentTrim.value?.let {
        onTrimChanged(it.copy(skip = skipEnabled))
    }

    fun setControllerEnabled(enabled: Boolean) = viewModelScope.launch(Dispatchers.IO) {
        settingsRepository.setSetting(Settings.CONTROLLER_ENABLED, enabled)
    }

    fun registerSpotifyConnection() {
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

    fun onTrimSelected(trim: Trim) {
        isLive.value = false
        savedStateTrim.value = trim
    }

    fun onPlayPauseChanged(isPaused: Boolean) {
        if (isPaused) pauseSpotify()
        else resumeSpotify()
    }

    fun onPlayOnSpotifyClicked() = currentTrim.value?.let {
        viewModelScope.launch(Dispatchers.IO) {
            spotifyDataRepository.play(it.trackId)
            // Little hacky. Giving Spotify some extra time to let us know the track is playing
            delay(1000)
            withContext(Dispatchers.Main) { setIsLive(true) }
        }
    }

    fun onSkipPreviousClicked() = currentTrim.value?.let {
        seekSpotifyTo(it.start)
    }

    fun onRewindButtonClicked() = viewModelScope.launch(Dispatchers.IO) {
        spotifyDataRepository.seekRelative(-5000)
    }

    fun onPlaybackSliderChanged(value: Float) {
        seekSpotifyTo(value.toLong())
    }

    private fun resumeSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.resume() }
    private fun pauseSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.pause() }
    private fun seekSpotifyTo(position: Long) = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.seekTo(position) }
}