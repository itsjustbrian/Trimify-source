package com.trimifydev.trimify

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.slider.RangeSlider
import com.google.android.material.switchmaterial.SwitchMaterial
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong


// My imports
class MainActivity : AppCompatActivity() {

    private var spotifyAppRemote: SpotifyAppRemote? = null
    private lateinit var playbackRangeDao: PlaybackRangeDao
    private val newSelectTrackActivityRequestCode = 1

    // Declare layout items
    private lateinit var albumCoverView: ImageView
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var liveUpdatesSwitch: SwitchMaterial
    private lateinit var controllerServiceSwitch: SwitchMaterial
    private lateinit var topAppBar: MaterialToolbar

    private var currentPlaybackRange: PlaybackRange? = null
    private var onSeekValueChanged: RangeSlider.OnChangeListener? = null
    private var playerStateSubscription: Subscription<PlayerState>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playbackRangeDao = AppDatabase.getDatabase(application).playbackRangeDao()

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

        liveUpdatesSwitch.isChecked = true
        liveUpdatesSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) spotifyAppRemote?.run { playerApi.playerState.setResultCallback { playerState ->
                processPlayerState(playerState)
            }}
        }

        val controllerServiceEnabled = getSetting(this, Setting.CONTROLLER_ACTIVE)
        controllerServiceSwitch.isChecked = controllerServiceEnabled
        if (controllerServiceEnabled) actionOnService(Actions.START)
        controllerServiceSwitch.setOnCheckedChangeListener { _, isChecked ->
            setSetting(this, Setting.CONTROLLER_ACTIVE, isChecked)
            actionOnService(if (isChecked) Actions.START else Actions.STOP)
        }
    }

    override fun onStart() {
        super.onStart()

        subscribeToPlayerState()
        SpotifyAppRemoteSingleton.onDisconnect(baseContext) {
            subscribeToPlayerState()
        }
    }

    override fun onStop() {
        super.onStop()
        playerStateSubscription?.cancel()
        SpotifyAppRemoteSingleton.disconnect(baseContext)
    }

    private fun subscribeToPlayerState() {
        CoroutineScope(Dispatchers.Main).launch {
            spotifyAppRemote = SpotifyAppRemoteSingleton.getConnection(baseContext)
            playerStateSubscription = spotifyAppRemote?.playerApi?.subscribeToPlayerState()
            playerStateSubscription?.setEventCallback { playerState ->
                if (liveUpdatesSwitch.isChecked) processPlayerState(playerState)
            }
        }
    }

    private fun processPlayerState(playerState: PlayerState) {
        val track = playerState.track

        if (track == null || currentPlaybackRange?.trackUID == track.uri) return

        CoroutineScope(Dispatchers.IO).launch {
            var playbackRange = playbackRangeDao.get(track.uri)
            var start: Long = 0
            var end: Long = track.duration

            if (playbackRange != null) {
                start = playbackRange.start
                end = playbackRange.end
            }

            playbackRange = PlaybackRange(track.uri,
                    start,
                    end,
                    track.name,
                    track.artist.name,
                    track.duration,
                    track.imageUri.raw)

            launch(Dispatchers.Main) {
                renderPlaybackRange(playbackRange)
            }
        }
    }

    private fun renderPlaybackRange(playbackRange: PlaybackRange) {
        if (currentPlaybackRange?.trackUID == playbackRange.trackUID) return

        currentPlaybackRange = playbackRange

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

        spotifyAppRemote?.run { imagesApi.getImage(ImageUri(playbackRange.imageUri)).setResultCallback {
            albumCoverBitmap: Bitmap? -> albumCoverView.setImageBitmap(albumCoverBitmap)
        }}

        val debouncedOnSeekValueChanged = debounce<RangeSlider>(300, Dispatchers.IO) { slider ->
            val start = slider.values[0].roundToLong()
            val end = slider.values[1].roundToLong()

            CoroutineScope(Dispatchers.IO).launch {
                if (start == 0L && end == playbackRange.duration) {
                    playbackRangeDao.delete(playbackRange)
                } else {
                    playbackRange.start = start
                    playbackRange.end = end
                    playbackRangeDao.insert(playbackRange)
                }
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
                liveUpdatesSwitch.isChecked = false
                renderPlaybackRange(it as PlaybackRange)
            }
        }
    }

    private fun actionOnService(action: Actions) {
        if (getServiceState(this) == ServiceState.STOPPED && action == Actions.STOP) return
        Intent(this, SpotifyControllerService::class.java).also {
            it.action = action.name
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Timber.v("Starting the service in >=26 Mode")
                startForegroundService(it)
                return
            }
            Timber.v("Starting the service in < 26 Mode")
            startService(it)
        }
    }

}