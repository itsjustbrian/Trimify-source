package com.brianprojects.trimify

import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.slider.RangeSlider
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.roundToInt

// My imports
class MainActivity : AppCompatActivity() {

    private var spotifyAppRemote: SpotifyAppRemote? = null

    // Declare layout items
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var albumCoverView: ImageView

    private lateinit var playbackRangeDao: PlaybackRangeDao

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Get layout items
        trackName = findViewById<View>(R.id.name) as TextView
        trackArtist = findViewById<View>(R.id.artist) as TextView
        startEndSeek = findViewById<View>(R.id.startEndSeek) as RangeSlider
        albumCoverView = findViewById<View>(R.id.imageView) as ImageView

        startEndSeek.setLabelFormatter { value: Float ->
            var formattedTime = ""
            val minutes = floor(value / 60 % 60.toDouble()).toInt()
            val seconds = value.toInt() % 60
            formattedTime += "$minutes:"
            formattedTime += "%02d".format(seconds)
            formattedTime
        }

        playbackRangeDao = AppDatabase.getDatabase(application).playbackRangeDao()
        
        actionOnService(Actions.START)
    }

    override fun onStart() {
        super.onStart()

        CoroutineScope(Dispatchers.Main).launch {
            spotifyAppRemote = SpotifyAppRemoteSingleton.getConnection(application)
            connected()
        }

    }

    private fun connected() {
        var onSeekValueChanged: RangeSlider.OnChangeListener? = null
        var currentTrackURI = ""

        // Subscribe to PlayerState
        spotifyAppRemote?.run { playerApi.subscribeToPlayerState().setEventCallback { playerState: PlayerState ->
            val track = playerState.track
            val trackDurationSeconds = (track.duration / 1000.0).roundToInt()
            if (track != null && currentTrackURI != track.uri) {

                // don't want to process input while track is changing
                onSeekValueChanged?.let { startEndSeek.removeOnChangeListener(it) }
                currentTrackURI = track.uri

                // update UI
                trackName.text = track.name
                trackArtist.text = track.artist.name

                CoroutineScope(Dispatchers.Default).launch {
                    val playbackRange = playbackRangeDao.get(track.uri)
                    startEndSeek.valueTo = trackDurationSeconds.toFloat()
                    if (playbackRange != null && playbackRange.start >= 0 &&
                            playbackRange.end <= trackDurationSeconds &&
                            playbackRange.start < playbackRange.end) {
                        startEndSeek.setValues(playbackRange.start.toFloat(), playbackRange.end.toFloat())
                    } else {
                        startEndSeek.setValues(0.0F, trackDurationSeconds.toFloat())
                    }
                }

                imagesApi.getImage(track.imageUri).setResultCallback {
                    albumCoverBitmap: Bitmap? -> albumCoverView.setImageBitmap(albumCoverBitmap)
                }

                // start listening for input
                onSeekValueChanged = RangeSlider.OnChangeListener { slider: RangeSlider, _, fromUser: Boolean ->
                    if (fromUser) {
                        val start = Math.round(slider.values[0])
                        val end = Math.round(slider.values[1])
                        CoroutineScope(Dispatchers.IO).launch {
                            if (start == 0 && end == trackDurationSeconds) {
                                val playbackRange = playbackRangeDao.get(track.uri)
                                if (playbackRange != null) {
                                    playbackRangeDao.delete(playbackRange)
                                }
                            } else {
                                playbackRangeDao.insert(PlaybackRange(track.uri, start, end))
                            }
                        }
                    }
                }
                startEndSeek.addOnChangeListener(onSeekValueChanged)
            }
        }}
    }

    private fun actionOnService(action: Actions) {
        if (getServiceState(this) == ServiceState.STOPPED && action == Actions.STOP) return
        Intent(this, SpotifyControllerService::class.java).also {
            it.action = action.name
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                println("Starting the service in >=26 Mode")
                startForegroundService(it)
                return
            }
            println("Starting the service in < 26 Mode")
            startService(it)
        }
    }

}