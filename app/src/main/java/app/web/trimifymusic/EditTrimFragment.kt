package app.web.trimifymusic

import android.graphics.drawable.AnimatedVectorDrawable
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.Drawable
import android.media.Image
import android.os.Bundle
import android.view.*
import android.view.animation.Animation
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.addCallback
import androidx.constraintlayout.motion.widget.MotionLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.vectordrawable.graphics.drawable.Animatable2Compat
import androidx.vectordrawable.graphics.drawable.AnimatedVectorDrawableCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.RangeSlider
import com.google.android.material.slider.Slider
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class EditTrimFragment : Fragment() {

    private val viewModel: TrimViewModel by activityViewModels()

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

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.edit_trim_fragment, container, false)
        val navController = findNavController()

        if (!viewModel.welcomePageShown) {
            navController.navigate(R.id.action_editTrimFragment_to_welcomeFragment)
            return view
        } else viewModel.registerSpotifyConnection()

        val callback = requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            viewModel.setIsLive(true)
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

        trackName.isSelected = true

        fun renderTrim(trim: TrimView) {
            startTimeDisplay.text = trim.startFormatted
            endTimeDisplay.text = trim.endFormatted
            skipTrackCheckBox.isChecked = trim.skip
            trimRangeSlider.setMinSeparationValue(trim.minRangeSeparation)
            trimRangeSlider.valueTo = trim.duration
            trimRangeSlider.setValues(trim.start, trim.end)
            editOnSpotifyButton.visibility = if (trim.editingEnabled) View.VISIBLE else View.INVISIBLE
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

        viewModel.albumImage.observe(viewLifecycleOwner, {
            if (it == null) context?.let { context ->
                albumCoverView.setImageDrawable(ContextCompat.getDrawable(context, R.drawable.album_placeholder))
            }
            else albumCoverView.setImageBitmap(it)
        })

        trimRangeSlider.setLabelFormatter { value: Float ->
            formatTime(value)
        }

        viewModel.isLive.observe(viewLifecycleOwner, { isLive ->
            callback.isEnabled = !isLive
            liveBlinkerSwitch.isChecked = isLive
//            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
//                liveBlinkerSwitch.renderCheckedState()
        })

        controlsMotionLayout.progress = if (viewModel.isEditing.value == true) 1F else 0F
        viewModel.isEditing.observe(viewLifecycleOwner) {
            if (it) controlsMotionLayout.transitionToEnd()
            else controlsMotionLayout.transitionToStart()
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

        viewModel.showEditConfirmationDialog.observe(viewLifecycleOwner) { event ->
            val showDialog = event.getContentIfNotHandled()
            if (showDialog == true) showTrimEditConfirmationDialog()
            else if (showDialog == false) viewModel.trim.value?.let { renderTrim(it) }
        }

        return view
    }

    private fun showTrimEditConfirmationDialog() {
        context?.let {
            MaterialAlertDialogBuilder(it)
                    .setTitle(resources.getString(R.string.trim_edit_confirmation_dialog_title))
                    .setMessage(resources.getString(R.string.trim_edit_confirmation_dialog_message))
                    .setNeutralButton(resources.getString(R.string.cancel)) { _, _ -> }
                    .setPositiveButton(resources.getString(R.string.accept)) { _, _ ->
                        viewModel.onTrimEditConfirmed()
                    }
                    .setOnDismissListener { viewModel.onTrimEditDismissed() }
                    .show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        menu.findItem(R.id.action_editTrimFragment_to_trimsListFragment).isVisible = true
    }
}