package app.web.trimifymusic

import android.animation.Animator
import android.animation.TimeAnimator
import android.content.Context
import android.os.Parcelable
import androidx.lifecycle.*
import androidx.recyclerview.selection.Selection
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.spotify.protocol.types.ImageUri
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import javax.inject.Inject
import kotlin.math.floor

private const val SAVED_TRIM_KEY = "trim"
private const val SAVED_IS_LIVE_KEY = "isLive"
const val TRIM_SLIDER_STEP_MS = 1000L
const val MAX_FREE_TRIMS = 3

@HiltViewModel
class TrimViewModel @Inject constructor(
        savedStateHandle: SavedStateHandle,
        private val trimRepository: TrimRepository,
        private val spotifyDataRepository: SpotifyDataRepository,
        private val settingsRepository: SettingsRepository,
        premiumRepository: PremiumRepository,
        private val spotifyConnection: SpotifyConnection,
        private val editingStateRepository: EditingStateRepository
) : ViewModel() {

    var trimListState: Parcelable? = null
    val allTrims = trimRepository.allTrims
    val trimCount = trimRepository.liveCount()
    val isPremium = premiumRepository.isPremium

    val playerView = MutableLiveData<PlayerStateView>()

    fun onCurrentPlaybackSliderValueChanged(value: Float) = playerState.value?.let {
        playerView.value = it.copy(playbackPositionFormatted = it.playbackPositionFormatted?.let { formatTime(value) })
    }

    private val savedStateTrim: MutableLiveData<Trim?> = savedStateHandle.getLiveData(SAVED_TRIM_KEY)
    private val repositoryTrim: LiveData<Trim?> = savedStateTrim.map { it?.trackId }.switchMap {
        it?.let { id -> trimRepository.get(id) } ?: MutableLiveData(null)
    }

    private val storedTrim = MediatorLiveData<Trim?>().apply {
        addSource(repositoryTrim) {
            val saved = savedStateTrim.value
            value = it ?: saved?.copy(start = 0, end = saved.duration)
        }
        addSource(savedStateTrim) { value = it }
    }

    val isLive: MutableLiveData<Boolean> = savedStateHandle.getLiveData(SAVED_IS_LIVE_KEY, true)
    fun setIsLive(isLive: Boolean, trimToSave: Trim? = null) {
        this.isLive.value = isLive
        if (isLive) savedStateTrim.value = null
        else {
            savedStateTrim.value = trimToSave ?: trimRepository.realtimeTrim.value
            setIsEditing(false)
        }
    }

    private val currentTrim : LiveData<Trim?> = Transformations.switchMap(isLive) {
        if (it) trimRepository.realtimeTrim else storedTrim
    }

    val albumImage = Transformations.switchMap(currentTrim) {
        it?.imageUri?.let { uri -> spotifyDataRepository.getImage(ImageUri(uri)) } ?: MutableLiveData(null)
    }

    val trackInfo = currentTrim.map {
        TrackInfo(it?.name, it?.artist)
    }.distinctUntilChanged()

    val isEditing = object: MediatorLiveData<Boolean>() {
        init {
            addSource(currentTrim.distinctUntilChanged { old, new -> old?.trackId == new?.trackId }) { setIsEditing(false) }
        }
    }

    private fun setIsEditing(isEditing: Boolean) {
        this.isEditing.value = isEditing
        if (isEditing) setIsLive(true)
        else editingStateRepository.setEditingState(false)
    }

    val trimView = MediatorLiveData<TrimView>().apply {
        addSource(isEditing) { isEditing -> value?.let { value = it.copy(trimmingEnabled = isEditing) } }
    }

    val trim = currentTrim.map { trim ->
        val view = TrimView(trim)
        trimView.value = (trimView.value ?: view).copy(trim = trim,
                duration = view.duration,
                start = view.start,
                end = view.end,
                skip = view.skip)
        view
    }

    fun onCurrentTrimSliderValueChanged(startValue: Float, endValue: Float) = trimView.value?.let {
        trimView.value = it.copy(start = startValue, end = endValue)
    }

    private val playbackPositionAnimator = TimeAnimator()

    val playerState: LiveData<PlayerStateView> = object: MediatorLiveData<PlayerStateView>() {
        var trim: Trim? = null
        var animationState: PlayerStateView? = null
        var pauseJob: Job? = null

        fun startPauseTimerIfShould() {
            val playerStateView = value
            val trim = trim
            if (playerStateView == null || trim == null || isEditing.value != true) return
            val currentPosition = playerStateView.playbackPosition.toLong()
            pauseJob?.cancel()
            if (!playerStateView.isPaused && currentPosition <= trim.end) {
                pauseJob = viewModelScope.launch {
                    var timeToTrimEnd = trim.end - currentPosition
                    val trackEndBuffer = (1500 - trim.duration + trim.end).coerceAtLeast(0)
                    timeToTrimEnd -= trackEndBuffer
                    delay(timeToTrimEnd)
                    pauseSpotify()
                    seekSpotifyTo(trim.end)
                }
            }
        }

        fun positionAnimationTick(currentState: PlayerStateView, animator: Animator, deltaTime: Long) : PlayerStateView {
            val currentPosition: Float = currentState.playbackPosition
            val limit: Float = currentState.trackDuration
            var newPosition = currentPosition + deltaTime
            if (newPosition >= limit) {
                newPosition = limit
                animator.cancel()
            }
            return currentState.copy(playbackPosition = newPosition, trackDuration = limit)
        }

        fun startPositionAnimationFromState(playerState: PlayerState) {
            if (playbackPositionAnimator.isRunning) playbackPositionAnimator.cancel()
            animationState = PlayerStateView(playerState)
            playbackPositionAnimator.start()
        }

        fun startPositionAnimatorIfShould(playerState: PlayerState?) {
            if (playerState == null) return
            if (playerState.isPaused) playbackPositionAnimator.cancel()
            else startPositionAnimationFromState(playerState)
        }

        init {
            playbackPositionAnimator.setTimeListener { animator, _, deltaTime ->
                animationState?.let {
                    val newState = positionAnimationTick(it, animator, deltaTime)
                    animationState = newState
                    value = newState
                }
            }

            addSource(spotifyDataRepository.realtimePlayerState) {
                value = PlayerStateView(it)
                startPauseTimerIfShould()
                startPositionAnimatorIfShould(it)
            }

            addSource(currentTrim) {
                trim = it
                startPauseTimerIfShould()
            }

            addSource(isEditing) {
                if (it) startPauseTimerIfShould()
                else pauseJob?.cancel()
            }
        }
    }

    fun onPlaybackSliderStartTrackingTouch() {
        playbackPositionAnimator.cancel()
    }

    val controllerEnabled = settingsRepository.getSetting(Settings.CONTROLLER_ENABLED)

    var welcomePageShown = settingsRepository.getSettingSync(Settings.WELCOME_PAGE_SHOWN)

    // Assures that state is kept up to date when navigating between pages
    private val dummyObserver = { _: Any? -> }
    init {
        trimRepository.realtimeTrim.observeForever(dummyObserver)
        isLive.observeForever(dummyObserver)
    }
    override fun onCleared() {
        super.onCleared()
        trimRepository.realtimeTrim.removeObserver(dummyObserver)
        isLive.removeObserver(dummyObserver)
    }

    val trimBadgeVisible = MutableLiveData<Boolean>()

    private fun onTrimChanged(trim: Trim) = viewModelScope.launch(Dispatchers.IO) {
        var start = trim.start
        var end = trim.end
        val durationToNearestSecond = floor(trim.duration / 1000F) * 1000
        if (start > end - MIN_TRIM_RANGE_SEPARATION_MS) start = end - MIN_TRIM_RANGE_SEPARATION_MS
        if (end < start + MIN_TRIM_RANGE_SEPARATION_MS) end = start + MIN_TRIM_RANGE_SEPARATION_MS
        if (start < 0) start = 0
        if (end >= durationToNearestSecond) end = trim.duration

        if (start == 0L && end == trim.duration && !trim.skip) {
            trimRepository.delete(trim)
            withContext(Dispatchers.Main) { trimBadgeVisible.value = false }
        }
        else {
            trimRepository.upsert(trim)
            withContext(Dispatchers.Main) { trimBadgeVisible.value = true }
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

    fun registerSpotifyConnection() {
        spotifyConnection.register(ProcessLifecycleOwner.get())
    }

    fun forceConnect(context: Context) {
        SpotifyConnection.connect(context, true)
    }

    fun getConnectionStatus() : LiveData<ConnectionStatus> {
        return spotifyDataRepository.getConnectionStatus()
    }

    fun onWelcomePageFinished() = viewModelScope.launch(Dispatchers.IO) {
        welcomePageShown = true
        settingsRepository.setSetting(Settings.WELCOME_PAGE_SHOWN, true)
        settingsRepository.setSetting(Settings.CONTROLLER_ENABLED, true)
    }

    fun onTrimSelected(trim: Trim) {
        setIsLive(false, trim)
    }

    val trimListSelection = MutableLiveData<Selection<String>?>()
    fun onTrimListSelectionChanged(selection: Selection<String>?) {
        trimListSelection.value = selection
    }

    fun onTrimListSelectionDeleted() {
        trimListSelection.value?.let {
            if (!it.isEmpty) viewModelScope.launch(Dispatchers.IO) {
                trimRepository.delete(it.toList())
            }
        }
    }

    fun onTrimListNavigation() {
        trimBadgeVisible.value = false
    }

    fun onPlayPauseChanged(isPaused: Boolean) {
        if (isPaused) pauseSpotify()
        else resumeSpotify()
    }

    val showEditBlockedDialog = MutableLiveData<Event<Boolean>>()
    fun onEditOnSpotifyClicked() = viewModelScope.launch(Dispatchers.IO) {
        val trimToEdit = currentTrim.value ?: return@launch
        val liveTrackId = trimRepository.realtimeTrim.value?.trackId
        if (isPremium.value == false &&
                trimRepository.getOnce(trimToEdit.trackId) == null &&
                trimRepository.count() >= MAX_FREE_TRIMS) {
            withContext(Dispatchers.Main) { showEditBlockedDialog.value = Event(true) }
        } else {
            withContext(Dispatchers.Main) { editingStateRepository.setEditingState(true) }
            spotifyDataRepository.switchToLocalDevice()
            if (liveTrackId != trimToEdit.trackId) {
                spotifyDataRepository.play(trimToEdit.trackId)
                // Little hacky. Giving Spotify some extra time to let us know the track is playing
                delay(1000)
                if (trimToEdit.start > 0) seekSpotifyTo(trimToEdit.start)
            }
            withContext(Dispatchers.Main) { setIsEditing(true) }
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

    fun onDoneButtonClicked() {
        setIsEditing(false)
    }

    fun handleBackPressed() {
        if (isEditing.value == true) setIsEditing(false)
        if (isLive.value == false) setIsLive(true)
    }

    val backPressedEnabled = CombinedLiveData(isLive, isEditing) { isLive, isEditing ->
        isEditing == true || isLive == false
    }

    private fun resumeSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.resume() }
    private fun pauseSpotify() = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.pause() }
    private fun seekSpotifyTo(position: Long) = viewModelScope.launch(Dispatchers.IO) { spotifyDataRepository.seekTo(position) }
}