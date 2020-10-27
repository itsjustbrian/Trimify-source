package com.trimifydev.trimify

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.material.slider.RangeSlider
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.floor

class EditPlaybackRangeFragment : Fragment() {

    private val viewModel: PlaybackRangeViewModel by activityViewModels()
    private var onSeekValueChanged: RangeSlider.OnChangeListener? = null

    private var renderedPlaybackRangeId: String? = null

    private lateinit var albumCoverView: ImageView
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var liveUpdatesSwitch: SwitchMaterial
    private lateinit var controllerServiceSwitch: SwitchMaterial
    private lateinit var startTimeDisplay: TextView
    private lateinit var endTimeDisplay: TextView
    private lateinit var incrementStartTimeButton: ImageButton
    private lateinit var decrementStartTimeButton: ImageButton
    private lateinit var incrementEndTimeButton: ImageButton
    private lateinit var decrementEndTimeButton: ImageButton
    private lateinit var skipTrackCheckBox: CheckBox

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_edit_playback_range, container, false)
        val navController = findNavController()

        albumCoverView = view.findViewById<View>(R.id.imageView) as ImageView
        trackName = view.findViewById<View>(R.id.name) as TextView
        trackArtist = view.findViewById<View>(R.id.artist) as TextView
        startEndSeek = view.findViewById<View>(R.id.startEndSeek) as RangeSlider
        liveUpdatesSwitch = view.findViewById<View>(R.id.liveUpdatesSwitch) as SwitchMaterial
        controllerServiceSwitch = view.findViewById<View>(R.id.controllerServiceSwitch) as SwitchMaterial
        startTimeDisplay = view.findViewById<View>(R.id.startTime) as TextView
        endTimeDisplay = view.findViewById<View>(R.id.endTime) as TextView
        incrementStartTimeButton = view.findViewById<View>(R.id.incrementStartTimeButton) as ImageButton
        decrementStartTimeButton = view.findViewById<View>(R.id.decrementStartTimeButton) as ImageButton
        incrementEndTimeButton = view.findViewById<View>(R.id.incrementEndTimeButton) as ImageButton
        decrementEndTimeButton = view.findViewById<View>(R.id.decrementEndTimeButton) as ImageButton
        skipTrackCheckBox = view.findViewById<View>(R.id.skipTrackCheckbox) as CheckBox

        viewModel.playbackRange.observe(viewLifecycleOwner) {
            it?.let { renderPlaybackRange(it) }
        }

        viewModel.albumImage.observe(viewLifecycleOwner) {
            it?.let { albumCoverView.setImageBitmap(it) }
        }

        (view.findViewById<View>(R.id.error_button) as Button).setOnClickListener {
            couldNotFindSpotifyApp()
        }

        viewModel.welcomePageShown.observe(viewLifecycleOwner) {
            if (!it) navController.navigate(R.id.action_editPlaybackRangeFragment_to_welcomeFragment)
        }

        startEndSeek.setLabelFormatter { value: Float ->
            formatTime(value)
        }

        trackName.isSelected = true

        viewModel.controllerEnabled.observe(viewLifecycleOwner) { enabled ->
            controllerServiceSwitch.isChecked = enabled
        }

        viewModel.getIsLive().observe(viewLifecycleOwner) { isLive ->
            liveUpdatesSwitch.isChecked = isLive
        }

        return view
    }

    override fun onDestroyView() {
        super.onDestroyView()
        this.renderedPlaybackRangeId = null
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

    private fun renderPlaybackRange(playbackRange: PlaybackRange) {
        if (renderedPlaybackRangeId == playbackRange.trackUID) return
        renderedPlaybackRangeId = playbackRange.trackUID

        onSeekValueChanged?.let { startEndSeek.removeOnChangeListener(it) }
        skipTrackCheckBox.setOnCheckedChangeListener(null)
        incrementStartTimeButton.setOnClickListener(null)
        decrementStartTimeButton.setOnClickListener(null)
        incrementEndTimeButton.setOnClickListener(null)
        decrementEndTimeButton.setOnClickListener(null)

        trackName.text = playbackRange.name
        trackArtist.text = playbackRange.artist
        startTimeDisplay.text = formatTime(playbackRange.start)
        endTimeDisplay.text = formatTime(playbackRange.end)
        skipTrackCheckBox.isChecked = playbackRange.skip

        startEndSeek.valueTo = playbackRange.duration.toFloat()
        if (playbackRange.start >= startEndSeek.valueFrom &&
                playbackRange.end <= startEndSeek.valueTo &&
                playbackRange.start < playbackRange.end) {
            startEndSeek.setValues(playbackRange.start.toFloat(), playbackRange.end.toFloat())
        } else {
            startEndSeek.setValues(startEndSeek.valueFrom, startEndSeek.valueTo)
        }

        val debouncedOnSeekValueChanged = debounce<RangeSlider>(200, Dispatchers.Default) { slider ->

            val durationToNearestSecond = floor(playbackRange.duration / 1000F) * 1000
            val start = floor(slider.values[0] / 1000F).toLong() * 1000
            var end = floor(slider.values[1] / 1000F).toLong() * 1000
            if (end >= durationToNearestSecond) end = playbackRange.duration

            if (start == 0L && end == playbackRange.duration) {
                viewModel.removePlaybackRange(playbackRange)
            } else {
                playbackRange.start = start
                playbackRange.end = end
                viewModel.onPlaybackRangeChanged(playbackRange)
            }
        }

        // start listening for input
        onSeekValueChanged = RangeSlider.OnChangeListener { slider: RangeSlider, _, _ ->
            startTimeDisplay.text = formatTime(slider.values[0])
            endTimeDisplay.text = formatTime(slider.values[1])
            debouncedOnSeekValueChanged(slider)
        }

        startEndSeek.addOnChangeListener(onSeekValueChanged)

        skipTrackCheckBox.setOnCheckedChangeListener { _, isChecked ->
            playbackRange.skip = isChecked
            viewModel.onPlaybackRangeChanged(playbackRange)
        }

        incrementStartTimeButton.setOnClickListener {
            var newStart = startEndSeek.values[0] + 1000
            if (newStart > startEndSeek.valueTo) newStart = startEndSeek.valueTo
            startEndSeek.setValues(newStart, startEndSeek.values[1])
        }

        decrementStartTimeButton.setOnClickListener {
            var newStart = startEndSeek.values[0] - 1000
            if (newStart < startEndSeek.valueFrom) newStart = startEndSeek.valueFrom
            startEndSeek.setValues(newStart, startEndSeek.values[1])
        }

        incrementEndTimeButton.setOnClickListener {
            var newEnd = startEndSeek.values[1] + 1000
            if (newEnd > startEndSeek.valueTo) newEnd = startEndSeek.valueTo
            startEndSeek.setValues(startEndSeek.values[0], newEnd)
        }

        decrementEndTimeButton.setOnClickListener {
            var newEnd = startEndSeek.values[1] - 1000
            if (newEnd < startEndSeek.valueFrom) newEnd = startEndSeek.valueFrom
            startEndSeek.setValues(startEndSeek.values[0], newEnd)
        }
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