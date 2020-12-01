package app.web.trimifymusic

import android.animation.TimeAnimator
import android.animation.ValueAnimator
import android.content.res.Resources
import android.graphics.Bitmap
import android.media.session.PlaybackState
import android.os.Bundle
import android.view.*
import android.view.animation.LinearInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.motion.widget.MotionLayout
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.concurrent.TimeUnit
import kotlin.math.floor

class EditPlaybackRangeFragment : Fragment() {

    private val viewModel: PlaybackRangeViewModel by activityViewModels()
    private var onSeekValueChanged: RangeSlider.OnChangeListener? = null

    private var renderedPlaybackRange: PlaybackRange? = null
    private var renderedPlayerState: PlayerStateView? = null
    private val minRangeSeparation = 10000F // 10 seconds

    private lateinit var albumCoverView: ImageView
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var liveUpdatesSwitch: SwitchMaterial
    private lateinit var controllerServiceSwitch: SwitchMaterial
    private lateinit var startTimeDisplay: TextView
    private lateinit var endTimeDisplay: TextView
    private lateinit var incrementStartTimeButton: Button
    private lateinit var decrementStartTimeButton: Button
    private lateinit var incrementEndTimeButton: Button
    private lateinit var decrementEndTimeButton: Button
    private lateinit var skipTrackCheckBox: CheckBox
    private lateinit var pausePlayButton: MaterialButton


    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_edit_playback_range, container, false)
        val navController = findNavController()

        albumCoverView = view.findViewById(R.id.imageView)
        trackName = view.findViewById(R.id.name)
        trackArtist = view.findViewById(R.id.artist)
        startEndSeek = view.findViewById(R.id.startEndSeek)
        liveUpdatesSwitch = view.findViewById(R.id.liveUpdatesSwitch)
        controllerServiceSwitch = view.findViewById<View>(R.id.controllerServiceSwitch) as SwitchMaterial
        startTimeDisplay = view.findViewById(R.id.startTime)
        endTimeDisplay = view.findViewById(R.id.endTime)
        incrementStartTimeButton = view.findViewById(R.id.incrementStartTimeButton)
        decrementStartTimeButton = view.findViewById(R.id.decrementStartTimeButton)
        incrementEndTimeButton = view.findViewById(R.id.incrementEndTimeButton)
        decrementEndTimeButton = view.findViewById(R.id.decrementEndTimeButton)
        skipTrackCheckBox = view.findViewById(R.id.skipTrackCheckbox)
        pausePlayButton = view.findViewById(R.id.pausePlayButton)
        val controlsMotionLayout = view.findViewById<MotionLayout>(R.id.playbackControlsContainer)
        val playOnSpotifyButton = view.findViewById<Button>(R.id.playOnSpotifyButton)
        val skipPreviousButton = view.findViewById<Button>(R.id.skipPreviousButton)
        val skipNextButton = view.findViewById<Button>(R.id.skipNextButton)
        val seekBar = view.findViewById<Slider>(R.id.seekBar)
        val playbackPositionDisplay = view.findViewById<TextView>(R.id.playbackPositionDisplay)
        val playbackDurationDisplay = view.findViewById<TextView>(R.id.playbackDurationDisplay)

        trackName.isSelected = true

        var pauseJob: Job? = null
        fun setPauseTimer(timeMillis: Long) {
            pauseJob?.cancel()
            pauseJob = lifecycleScope.launch(Dispatchers.Main) {
                delay(timeMillis)
                viewModel.pauseSpotify()
            }
        }

        viewModel.playbackRange.observe(viewLifecycleOwner, {
            val playerState = renderedPlayerState
            if (playerState?.isPaused == false && it != null) setPauseTimer(it.end - playerState.playbackPosition)
            renderPlaybackRange(it)
        })

        viewModel.trackInfo.observe(viewLifecycleOwner, {
            trackName.text = it.name
            trackArtist.text = it.artist
        })

        viewModel.albumImage.observe(viewLifecycleOwner, {
            it?.let { albumCoverView.setImageBitmap(it) }
        })

        startEndSeek.setLabelFormatter { value: Float ->
            formatTime(value)
        }

        viewModel.controllerEnabled.observe(viewLifecycleOwner, { enabled ->
            controllerServiceSwitch.isChecked = enabled
        })

        viewModel.getIsLive().observe(viewLifecycleOwner, { isLive ->
            liveUpdatesSwitch.isChecked = isLive
            if (isLive) controlsMotionLayout.transitionToEnd()
            else controlsMotionLayout.transitionToStart()
        })

        playOnSpotifyButton.setOnClickListener {
            renderedPlaybackRange?.trackId?.let { viewModel.onPlayOnSpotifyClicked(it) }
        }

        pausePlayButton.addOnCheckedChangeListener { _, isChecked ->
            if (isChecked) viewModel.resumeSpotify()
            else viewModel.pauseSpotify()
        }

        skipPreviousButton.setOnClickListener {
            val playbackPosition = seekBar.value
            renderedPlaybackRange?.let { playbackRange ->
                when {
                    playbackPosition > playbackRange.end ->
                        viewModel.seekSpotifyTo(playbackRange.end.toFloat())
                    playbackPosition > playbackRange.start && playbackRange.start >= 1000 ->
                        viewModel.seekSpotifyTo(playbackRange.start.toFloat())
                    else -> viewModel.skipPreviousSpotify()
                }
            }
        }

        skipNextButton.setOnClickListener {
            val playbackPosition = seekBar.value
            renderedPlaybackRange?.let { playbackRange ->
                when {
                    playbackPosition < playbackRange.start ->
                        viewModel.seekSpotifyTo(playbackRange.start.toFloat())
                    playbackPosition < playbackRange.end && playbackRange.end <= playbackRange.duration - 1000 ->
                        viewModel.seekSpotifyTo(playbackRange.end.toFloat())
                    else -> viewModel.skipNextSpotify()
                }
            }
        }

        var lastKnownPositionMillis = 0L
        var timeOfLastKnownPositionNanos = 0L
        fun getEstimatedSeekPosition(): Long {
            val delta = System.nanoTime() - timeOfLastKnownPositionNanos
            return lastKnownPositionMillis + TimeUnit.NANOSECONDS.toMillis(delta)
        }
        fun setSeekBarValue(value: Float) {
            when {
                value > seekBar.valueTo -> seekBar.value = seekBar.valueTo
                value < seekBar.valueFrom -> seekBar.value = seekBar.valueFrom
                else -> seekBar.value = value
            }
        }
        fun updatePosition() {
            setSeekBarValue(getEstimatedSeekPosition().toFloat())
        }
        fun setPosition(positionMillis: Long) {
            lastKnownPositionMillis = positionMillis
            timeOfLastKnownPositionNanos = System.nanoTime()
            setSeekBarValue(positionMillis.toFloat())
        }

        val debouncedSeekBarListener = debounce<Slider> {
            viewModel.seekSpotifyTo(it.value)
        }
        seekBar.addOnChangeListener { slider, value, fromUser ->
            if (renderedPlayerState != null) playbackPositionDisplay.text = formatTime(value)
            if (fromUser) debouncedSeekBarListener(slider)
        }

        val seekBarAnimator = TimeAnimator()
        seekBarAnimator.setTimeListener { animator, _, _ ->
            updatePosition()
            if (seekBar.value == seekBar.valueTo) animator.cancel()
        }

        var trackingTouch = false
        seekBar.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                if (seekBarAnimator.isRunning) seekBarAnimator.cancel()
                trackingTouch = true
            }
            override fun onStopTrackingTouch(slider: Slider) {
                trackingTouch = false
            }
        })

        viewModel.playerState.observe(viewLifecycleOwner, Observer {
            val interfaceEnabled = it != null
            seekBar.isEnabled = interfaceEnabled
            skipPreviousButton.isEnabled = interfaceEnabled
            skipNextButton.isEnabled = interfaceEnabled
            pausePlayButton.isEnabled = interfaceEnabled
            renderedPlayerState = it
            if (it?.track == null) return@Observer

            pausePlayButton.isChecked = !it.isPaused
            val duration = it.track.duration
            playbackDurationDisplay.text = formatTime(duration)
            seekBar.valueTo = duration.toFloat()
            setPosition(it.playbackPosition)
            playbackPositionDisplay.text = formatTime(it.playbackPosition)

            if (!it.isPaused) {
                if (!seekBarAnimator.isStarted && !trackingTouch) seekBarAnimator.start()
                val rangeEnd = renderedPlaybackRange?.end
                if (rangeEnd != null && it.playbackPosition < rangeEnd) setPauseTimer(rangeEnd - it.playbackPosition)
            }
            else if (it.isPaused) {
                seekBarAnimator.cancel()
                pauseJob?.cancel()
            }
        })

        // Sync call
        if (viewModel.checkWelcomePageShown()) viewModel.startConnection()
        else navController.navigate(R.id.action_editPlaybackRangeFragment_to_welcomeFragment)

        return view
    }

    override fun onDestroyView() {
        super.onDestroyView()
        this.renderedPlaybackRange = null
        pausePlayButton.clearOnCheckedChangeListeners()
    }

    override fun onResume() {
        super.onResume()

        liveUpdatesSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setIsLive(isChecked)
        }

        controllerServiceSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setControllerEnabled(isChecked)
        }
    }

    private fun renderPlaybackRange(playbackRange: PlaybackRange?) {
        if (playbackRange == null) {
            skipTrackCheckBox.isEnabled = false
            startEndSeek.isEnabled = false
            decrementStartTimeButton.isEnabled = false
            incrementStartTimeButton.isEnabled = false
            decrementEndTimeButton.isEnabled = false
            incrementEndTimeButton.isEnabled = false
        }

        if (renderedPlaybackRange?.trackId == playbackRange?.trackId) return
        renderedPlaybackRange = playbackRange
        if (playbackRange == null) {
            startTimeDisplay.text = null
            endTimeDisplay.text = null
            skipTrackCheckBox.isChecked = false
            albumCoverView.setImageDrawable(ContextCompat.getDrawable(requireContext(), R.drawable.album_placeholder));
            return
        }

        onSeekValueChanged?.let { startEndSeek.removeOnChangeListener(it) }
        skipTrackCheckBox.setOnCheckedChangeListener(null)
        incrementStartTimeButton.setOnClickListener(null)
        decrementStartTimeButton.setOnClickListener(null)
        incrementEndTimeButton.setOnClickListener(null)
        decrementEndTimeButton.setOnClickListener(null)

        startTimeDisplay.text = formatTime(playbackRange.start)
        endTimeDisplay.text = formatTime(playbackRange.end)
        skipTrackCheckBox.isChecked = playbackRange.skip

        if (playbackRange.duration > minRangeSeparation) startEndSeek.setMinSeparationValue(minRangeSeparation)
        else startEndSeek.setMinSeparationValue(0F)
        if (playbackRange.duration > 0) startEndSeek.valueTo = playbackRange.duration.toFloat()
        if (playbackRange.start >= startEndSeek.valueFrom &&
                playbackRange.end <= startEndSeek.valueTo &&
                playbackRange.start < playbackRange.end) {
            startEndSeek.setValues(playbackRange.start.toFloat(), playbackRange.end.toFloat())
        } else {
            startEndSeek.setValues(startEndSeek.valueFrom, startEndSeek.valueTo)
        }

        val debouncedOnSeekValueChanged = debounce<RangeSlider>(200) { slider ->
            val durationToNearestSecond = floor(playbackRange.duration / 1000F) * 1000
            val start = floor(slider.values[0] / 1000F).toLong() * 1000
            var end = floor(slider.values[1] / 1000F).toLong() * 1000
            if (end >= durationToNearestSecond) end = playbackRange.duration

            playbackRange.start = start
            playbackRange.end = end

            viewModel.onPlaybackRangeChanged(playbackRange)
        }

        // start listening for input
        onSeekValueChanged = RangeSlider.OnChangeListener { slider: RangeSlider, _, _ ->
            val start = slider.values[0]
            val end = slider.values[1]
            startTimeDisplay.text = formatTime(start)
            endTimeDisplay.text = formatTime(end)
            validateTimeControlButtons(start.toLong(), end.toLong(), slider.valueTo.toLong())

            debouncedOnSeekValueChanged(slider)
        }

        startEndSeek.addOnChangeListener(onSeekValueChanged)

        skipTrackCheckBox.setOnCheckedChangeListener { _, isChecked ->
            playbackRange.skip = isChecked
            viewModel.onPlaybackRangeChanged(playbackRange)
        }

        incrementStartTimeButton.setOnClickListener {
            var newStart = startEndSeek.values[0] + 1000
            val limit = startEndSeek.values[1] - minRangeSeparation
            if (newStart > limit) newStart = limit
            startEndSeek.setValues(newStart, startEndSeek.values[1])
        }

        decrementStartTimeButton.setOnClickListener {
            var newStart = startEndSeek.values[0] - 1000
            val limit = startEndSeek.valueFrom
            if (newStart < limit) newStart = limit
            startEndSeek.setValues(newStart, startEndSeek.values[1])
        }

        incrementEndTimeButton.setOnClickListener {
            var newEnd = startEndSeek.values[1] + 1000
            val limit = startEndSeek.valueTo
            if (newEnd > limit) newEnd = limit
            startEndSeek.setValues(startEndSeek.values[0], newEnd)
        }

        decrementEndTimeButton.setOnClickListener {
            var newEnd = startEndSeek.values[1] - 1000
            val limit = startEndSeek.values[0] + minRangeSeparation
            if (newEnd < limit) newEnd = limit
            startEndSeek.setValues(startEndSeek.values[0], newEnd)
        }

        validateTimeControlButtons(playbackRange.start, playbackRange.end, playbackRange.duration)
        skipTrackCheckBox.isEnabled = true
        startEndSeek.isEnabled = true
    }

    private fun validateTimeControlButtons(start: Long, end: Long, max: Long) {
        decrementStartTimeButton.isEnabled = start >= 1000
        incrementStartTimeButton.isEnabled = start <= end - minRangeSeparation - 1000
        decrementEndTimeButton.isEnabled = end >= start + minRangeSeparation + 1000
        incrementEndTimeButton.isEnabled = end <= max - 1000
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        menu.findItem(R.id.action_editPlaybackRangeFragment_to_selectTrackFragment).isVisible = true
    }
}