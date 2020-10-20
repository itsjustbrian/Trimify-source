package com.trimifydev.trimify

import android.os.Bundle
import android.view.*
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.NavOptions
import androidx.navigation.NavOptionsBuilder
import androidx.navigation.fragment.findNavController
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.slider.RangeSlider
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.Dispatchers
import timber.log.Timber
import kotlin.math.roundToLong

class EditPlaybackRangeFragment : Fragment() {

    private val viewModel: PlaybackRangesViewModel by activityViewModels()
    private var onSeekValueChanged: RangeSlider.OnChangeListener? = null

    private lateinit var albumCoverView: ImageView
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var liveUpdatesSwitch: SwitchMaterial
    private lateinit var controllerServiceSwitch: SwitchMaterial

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_edit_playback_range, container, false)
        val navController = findNavController()

        albumCoverView = view.findViewById<View>(R.id.imageView) as ImageView
        trackName = view.findViewById<View>(R.id.name) as TextView
        trackArtist = view.findViewById<View>(R.id.artist) as TextView
        startEndSeek = view.findViewById<View>(R.id.startEndSeek) as RangeSlider
        liveUpdatesSwitch = view.findViewById<View>(R.id.liveUpdatesSwitch) as SwitchMaterial
        controllerServiceSwitch = view.findViewById<View>(R.id.controllerServiceSwitch) as SwitchMaterial
        val startTimeDisplay = view.findViewById<View>(R.id.startTime) as TextView

        (view.findViewById<View>(R.id.error_button) as Button).setOnClickListener {
            couldNotFindSpotifyApp()
        }

        viewModel.welcomePageShown.observe(viewLifecycleOwner) {
            if (!it) navController.navigate(R.id.action_editPlaybackRangeFragment_to_welcomeFragment)
        }

        startEndSeek.setLabelFormatter { value: Float ->
            formatTime(value)
        }

        val trackName = view.findViewById<View>(R.id.name)
        trackName.isSelected = true

        viewModel.getIsLive().observe(viewLifecycleOwner) {
            liveUpdatesSwitch.isChecked = it
        }

        viewModel.controllerEnabled.observe(viewLifecycleOwner) { enabled ->
            controllerServiceSwitch.isChecked = enabled
        }

        viewModel.playbackRange.observe(viewLifecycleOwner) {
            renderPlaybackRange(it)
        }

        viewModel.albumImage.observe(viewLifecycleOwner) {
            albumCoverView.setImageBitmap(it)
        }

        viewModel.startTime.observe(viewLifecycleOwner) {
            startTimeDisplay.text = formatTime(it)
        }

        return view
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        albumCoverView.setImageBitmap(null)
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

        // don't want to process input while track is changing
        onSeekValueChanged?.let { startEndSeek.removeOnChangeListener(it) }

        trackName.text = playbackRange.name
        trackArtist.text = playbackRange.artist
        startEndSeek.valueTo = playbackRange.duration.toFloat()
        if (playbackRange.start >= startEndSeek.valueFrom &&
                playbackRange.end <= startEndSeek.valueTo &&
                playbackRange.start < playbackRange.end) {
            startEndSeek.setValues(playbackRange.start.toFloat(), playbackRange.end.toFloat())
        } else {
            startEndSeek.setValues(0F, startEndSeek.valueTo)
        }

        val debouncedOnSeekValueChanged = debounce<RangeSlider>(200, Dispatchers.Default) { slider ->

            val start = slider.values[0].roundToLong()
            val end = slider.values[1].roundToLong()

            if (start == 0L && end == playbackRange.duration) {
                viewModel.delete(playbackRange)
            } else {
                playbackRange.start = start
                playbackRange.end = end
                viewModel.insert(playbackRange)
            }
        }

        // start listening for input
        onSeekValueChanged = RangeSlider.OnChangeListener { slider: RangeSlider, _, fromUser: Boolean ->
            if (fromUser) debouncedOnSeekValueChanged(slider)
        }

        startEndSeek.addOnChangeListener(onSeekValueChanged)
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