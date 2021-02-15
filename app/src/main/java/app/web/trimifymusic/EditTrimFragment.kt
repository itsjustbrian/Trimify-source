package app.web.trimifymusic

import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.addCallback
import androidx.constraintlayout.motion.widget.MotionLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider


class EditTrimFragment : Fragment() {

    private val viewModel: TrimViewModel by activityViewModels()
    private lateinit var navController: NavController

    private lateinit var pausePlayButton: MaterialButton
    private lateinit var incrementStartTimeButton: Button
    private lateinit var decrementStartTimeButton: Button
    private lateinit var incrementEndTimeButton: Button
    private lateinit var decrementEndTimeButton: Button
    private lateinit var trimRangeSlider : RangeSlider
    private lateinit var startTimeDisplay : TextView
    private lateinit var endTimeDisplay : TextView
    private lateinit var playbackSeekSlider : Slider
    private lateinit var playbackPositionDisplay : TextView
    private lateinit var liveBlinkerSwitch: LiveUpdatesCheckbox
    private lateinit var newTrimBadge: View

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.edit_trim_fragment, container, false)
        navController = findNavController()

        if (!viewModel.welcomePageShown) {
            navController.navigate(R.id.action_editTrimFragment_to_welcomeFragment)
            return view
        } else viewModel.registerSpotifyConnection()

        val backPressedCallback = requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            viewModel.handleBackPressed()
        }

        pausePlayButton = view.findViewById(R.id.pausePlayButton)
        liveBlinkerSwitch = view.findViewById(R.id.liveUpdatesSwitch)
        incrementStartTimeButton = view.findViewById(R.id.incrementStartTimeButton)
        decrementStartTimeButton = view.findViewById(R.id.decrementStartTimeButton)
        incrementEndTimeButton = view.findViewById(R.id.incrementEndTimeButton)
        decrementEndTimeButton = view.findViewById(R.id.decrementEndTimeButton)
        trimRangeSlider = view.findViewById(R.id.trimRangeSlider)
        startTimeDisplay = view.findViewById(R.id.startTime)
        endTimeDisplay = view.findViewById(R.id.endTime)
        playbackSeekSlider = view.findViewById(R.id.playbackSeekSlider)
        playbackPositionDisplay = view.findViewById(R.id.playbackPositionDisplay)
        val albumCoverView : ImageView = view.findViewById(R.id.imageView)
        val trackName : TextView = view.findViewById(R.id.name)
        val trackArtist : TextView = view.findViewById(R.id.artist)
        val skipTrackCheckBox : CheckBox = view.findViewById(R.id.skipTrackCheckbox)
        val controlsMotionLayout : MotionLayout = view.findViewById(R.id.playbackControlsContainer)
        val editOnSpotifyButton : Button = view.findViewById(R.id.editOnSpotifyButton)
        val skipPreviousButton : Button = view.findViewById(R.id.skipPreviousButton)
        val rewindButton : Button = view.findViewById(R.id.rewindButton)
        val playbackDurationDisplay : TextView = view.findViewById(R.id.playbackDurationDisplay)
        val selectSongMessage : TextView = view.findViewById(R.id.selectSongMessage)
        val freeTrimsMessage : TextView = view.findViewById(R.id.freeTrimsMessage)
        val doneButton: Button = view.findViewById(R.id.doneButton)

        trackName.isSelected = true

        fun renderTrim(trim: TrimView) {
            startTimeDisplay.text = trim.startFormatted
            endTimeDisplay.text = trim.endFormatted
            skipTrackCheckBox.isChecked = trim.skip
            trimRangeSlider.setMinSeparationValue(trim.minRangeSeparation)
            trimRangeSlider.valueTo = trim.duration
            trimRangeSlider.setValues(trim.start, trim.end)
            controlsMotionLayout.visibility = if (trim.editingEnabled) View.VISIBLE else View.INVISIBLE
            selectSongMessage.visibility = if (trim.editingEnabled) View.GONE else View.VISIBLE
        }

        viewModel.trim.observe(viewLifecycleOwner) {
            renderTrim(it)
        }

        incrementStartTimeButton.setOnClickListener { viewModel.onIncrementStartTime() }
        decrementStartTimeButton.setOnClickListener { viewModel.onDecrementStartTime() }
        incrementEndTimeButton.setOnClickListener { viewModel.onIncrementEndTime() }
        decrementEndTimeButton.setOnClickListener { viewModel.onDecrementEndTime() }

        liveBlinkerSwitch.setOnClickListener {
            viewModel.setIsLive((it as CheckBox).isChecked)
        }

        trimRangeSlider.addOnSliderTouchListener(object : RangeSlider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: RangeSlider) {}
            override fun onStopTrackingTouch(slider: RangeSlider) {
                viewModel.onTrimSliderRangeChanged(slider.values[0], slider.values[1])
            }
        })

        skipTrackCheckBox.setOnClickListener {
            viewModel.onTrimSkipChanged((it as CheckBox).isChecked)
        }

        viewModel.trackInfo.observe(viewLifecycleOwner, {
            trackName.text = it.name
            trackArtist.text = it.artist
        })

        viewModel.albumImage.observe(viewLifecycleOwner, { image ->
            if (image == null) context?.let { context ->
                val placeholder = ContextCompat.getDrawable(context, R.drawable.album_placeholder)
                albumCoverView.setImageDrawable(placeholder)
            }
            else albumCoverView.setImageBitmap(image)
        })

        trimRangeSlider.setLabelFormatter { value: Float ->
            formatTime(value)
        }

        viewModel.isLive.observe(viewLifecycleOwner, { isLive ->
            liveBlinkerSwitch.isChecked = isLive
        })

        controlsMotionLayout.progress = if (viewModel.isEditing.value == true) 1F else 0F
        viewModel.isEditing.observe(viewLifecycleOwner) {
            if (it) controlsMotionLayout.transitionToEnd()
            else controlsMotionLayout.transitionToStart()
        }

        viewModel.backPressedEnabled.observe(viewLifecycleOwner) {
            backPressedCallback.isEnabled = it
        }

        editOnSpotifyButton.setOnClickListener {
            viewModel.onEditOnSpotifyClicked()
        }

        pausePlayButton.setOnClickListener {
            viewModel.onPlayPauseChanged((it as MaterialButton).isChecked)
        }

        skipPreviousButton.setOnClickListener {
            viewModel.onSkipPreviousClicked()
        }

        rewindButton.setOnClickListener {
            viewModel.onRewindButtonClicked()
        }

        doneButton.setOnClickListener {
            viewModel.onDoneButtonClicked()
        }

        playbackSeekSlider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) {
                viewModel.onPlaybackSliderStartTrackingTouch()
            }

            override fun onStopTrackingTouch(slider: Slider) {
                viewModel.onPlaybackSliderChanged(slider.value)
            }
        })

        viewModel.playerState.observe(viewLifecycleOwner, {
            pausePlayButton.isChecked = it.isPaused
            playbackDurationDisplay.text = it.trackDurationFormatted
            playbackPositionDisplay.text = it.playbackPositionFormatted
            playbackSeekSlider.valueTo = it.trackDuration
            playbackSeekSlider.value = it.playbackPosition
        })

        viewModel.trimView.observe(viewLifecycleOwner) {
            startTimeDisplay.text = it.startFormatted
            endTimeDisplay.text = it.endFormatted
            skipTrackCheckBox.isEnabled = it.trimmingEnabled
            trimRangeSlider.isEnabled = it.trimmingEnabled
            it.timeControlButtonsEnabled.run {
                incrementStartTimeButton.isEnabled = incrementStartTimeButtonEnabled
                decrementStartTimeButton.isEnabled = decrementStartTimeButtonEnabled
                incrementEndTimeButton.isEnabled = incrementEndTimeButtonEnabled
                decrementEndTimeButton.isEnabled = decrementEndTimeButtonEnabled
            }
        }

        viewModel.playerView.observe(viewLifecycleOwner) {
            playbackPositionDisplay.text = it.playbackPositionFormatted
        }

        trimRangeSlider.addOnChangeListener { slider: RangeSlider, _, _ ->
            viewModel.onCurrentTrimSliderValueChanged(slider.values[0], slider.values[1])
        }

        playbackSeekSlider.addOnChangeListener { _, value, _ ->
            viewModel.onCurrentPlaybackSliderValueChanged(value)
        }

        viewModel.showEditBlockedDialog.observe(viewLifecycleOwner) { event ->
            val showDialog = event.getContentIfNotHandled()
            if (showDialog == true) showTrimEditBlockedDialog()
        }

        viewModel.trimBadgeVisible.observe(viewLifecycleOwner) {
            newTrimBadge.visibility = if (it) View.VISIBLE else View.GONE
        }

        viewModel.isPremium.observe(viewLifecycleOwner) { premium ->
            if (!premium) viewModel.trimCount.observe(viewLifecycleOwner) {
                freeTrimsMessage.text = getString(R.string.free_trims_saved, it, MAX_FREE_TRIMS)
            }
        }

        return view
    }

    private fun showTrimEditBlockedDialog() {
        context?.let {
            MaterialAlertDialogBuilder(it)
                    .setTitle(resources.getString(R.string.trim_edit_blocked_dialog_title))
                    .setMessage(resources.getString(R.string.trim_edit_blocked_dialog_message))
                    .setPositiveButton(resources.getString(R.string.ok)) { _, _ -> }
                    .show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        val trimsListItem = menu.findItem(R.id.action_editTrimFragment_to_trimsListFragment)
        newTrimBadge = trimsListItem.actionView.findViewById(R.id.list_badge) as View
        trimsListItem.isVisible = true
        trimsListItem.actionView.setOnClickListener {
            onOptionsItemSelected(trimsListItem)
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_editTrimFragment_to_trimsListFragment -> {
                viewModel.onTrimListNavigation()
                navController.navigate(R.id.action_editTrimFragment_to_trimsListFragment)
            }
            else -> super.onOptionsItemSelected(item)
        }
        return true
    }
}