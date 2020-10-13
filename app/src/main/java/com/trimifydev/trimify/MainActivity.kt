package com.trimifydev.trimify

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LiveData
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.slider.RangeSlider
import com.google.android.material.switchmaterial.SwitchMaterial
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import timber.log.Timber
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.roundToLong


@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: EditPlaybackRangeViewModel by viewModels()
    private val newSelectTrackActivityRequestCode = 1
    private var onSeekValueChanged: RangeSlider.OnChangeListener? = null

    // Declare layout items
    private lateinit var albumCoverView: ImageView
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var liveUpdatesSwitch: SwitchMaterial
    private lateinit var controllerServiceSwitch: SwitchMaterial
    private lateinit var topAppBar: MaterialToolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Get layout items
        albumCoverView = findViewById<View>(R.id.imageView) as ImageView
        trackName = findViewById<View>(R.id.name) as TextView
        trackArtist = findViewById<View>(R.id.artist) as TextView
        startEndSeek = findViewById<View>(R.id.startEndSeek) as RangeSlider
        liveUpdatesSwitch = findViewById<View>(R.id.liveUpdatesSwitch) as SwitchMaterial
        controllerServiceSwitch = findViewById<View>(R.id.controllerServiceSwitch) as SwitchMaterial
        topAppBar = findViewById<View>(R.id.topAppBar) as MaterialToolbar

        startEndSeek.setLabelFormatter { value: Float ->
            val totalSeconds = (value / 1000).roundToInt()
            var formattedTime = ""
            val minutes = floor(totalSeconds / 60 % 60.toDouble()).toInt()
            val seconds = totalSeconds % 60
            formattedTime += "$minutes:"
            formattedTime += "%02d".format(seconds)
            formattedTime
        }

        topAppBar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.list -> {
                    val intent = Intent(this@MainActivity, SelectTrackActivity::class.java)
                    startActivityForResult(intent, newSelectTrackActivityRequestCode)
                    true
                }
                else -> false
            }
        }

        val trackName = findViewById<View>(R.id.name)
        trackName.isSelected = true

        liveUpdatesSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setIsLive(isChecked)
        }

        viewModel.getIsLive().observe(this) {
            liveUpdatesSwitch.isChecked = it
        }

        controllerServiceSwitch.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setControllerEnabled(isChecked)
        }

        viewModel.controllerEnabled.observe(this) { enabled ->
            actionOnService(this, if (enabled) Actions.START else Actions.STOP)
            controllerServiceSwitch.isChecked = enabled
        }

        viewModel.playbackRange.observe(this) {
            if (it != null) renderPlaybackRange(it)
        }

        viewModel.albumImage.observe(this) {
            albumCoverView.setImageBitmap(it)
        }
    }

    private fun renderPlaybackRange(playbackRange: PlaybackRange) {

        Timber.d("REDNERING")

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

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == newSelectTrackActivityRequestCode && resultCode == Activity.RESULT_OK) {
            data?.getSerializableExtra(SelectTrackActivity.EXTRA_REPLY)?.let {
                viewModel.onSelectedPlaybackRangeChanged(it as String)
            }
        }
    }
}