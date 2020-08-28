package com.brianprojects.outrobegone

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.slider.RangeSlider
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector.ConnectionListener
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.util.*
import kotlin.math.floor
import kotlin.math.roundToInt

// My imports
class MainActivity : AppCompatActivity() {

    private var mSpotifyAppRemote: SpotifyAppRemote? = null

    // Declare layout items
    private lateinit var trackName: TextView
    private lateinit var trackArtist: TextView
    private lateinit var startEndSeek: RangeSlider
    private lateinit var albumCoverView: ImageView

    private lateinit var playbackRangeDao: PlaybackRangeDao

    // More stuff
    //    Timer playbackStatePoll = null;
    var playbackRangesMap = HashMap<String, PlaybackRange>()
    //var playbackRange: PlaybackRange? = null


    //    PlayerState lastPlayerState = null;
    //    boolean processingTrackChange = false;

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

        val intent = Intent(this, SpotifyControllerService::class.java)
        startService(intent)
    }

    override fun onStart() {
        super.onStart()

        // Set the connection parameters
        val connectionParams = ConnectionParams.Builder(CLIENT_ID)
                .setRedirectUri(REDIRECT_URI)
                .showAuthView(true)
                .build()
        SpotifyAppRemote.disconnect(mSpotifyAppRemote)
        SpotifyAppRemote.connect(this, connectionParams,
                object : ConnectionListener {
                    override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                        mSpotifyAppRemote = spotifyAppRemote

                        // Now you can start interacting with App Remote
                        connected()
                    }

                    override fun onFailure(throwable: Throwable) {
                        Log.e("MainActivity", throwable.message, throwable)

                        // Something went wrong when attempting to connect! Handle errors here
                    }
                })
    }

    private fun connected() {
        var onSeekValueChanged: RangeSlider.OnChangeListener? = null
        var currentTrackURI = ""

        // Subscribe to PlayerState
        mSpotifyAppRemote?.run { playerApi.subscribeToPlayerState().setEventCallback { playerState: PlayerState ->
            val track = playerState.track
            if (track != null && currentTrackURI != track.uri) {

                // don't want to process input while track is changing
                onSeekValueChanged?.let { startEndSeek.removeOnChangeListener(it) }
                currentTrackURI = track.uri
                val trackDurationSeconds = (track.duration / 1000.0).roundToInt()
                //val playbackRange = playbackRangeDao.get(track.uri)
                //println("playbackrange $playbackRange")
                //Log.d("main", "hi there $playbackRange")
                // check map
                //val playbackRange = playbackRangesMap[track.uri];

                // update UI
                trackName.text = track.name
                trackArtist.text = track.artist.name

                CoroutineScope(Dispatchers.Default).launch {
                    val playbackRange = playbackRangeDao.get(track.uri)
                    //println("Playbackrange: ${playbackRange?.trackUID} ${playbackRange?.start} ${playbackRange?.end}")
                    startEndSeek.valueTo = trackDurationSeconds.toFloat()
                    if (playbackRange != null && playbackRange.start >= 0 &&
                            playbackRange.end <= trackDurationSeconds &&
                            playbackRange.start < playbackRange.end) {
                        startEndSeek.setValues(playbackRange.start.toFloat(), playbackRange.end.toFloat())
                    } else {
                        startEndSeek.setValues(0.0F, trackDurationSeconds.toFloat())
                    }
                }

                // app crashed at one point from out of bounds values
//                if (playbackRange != null && playbackRange.start >= 0 &&
//                        playbackRange.end <= trackDurationSeconds &&
//                        playbackRange.start < playbackRange.end) {
//                    startEndSeek.setValues(playbackRange.start.toFloat(), playbackRange.end.toFloat())
//                } else {
//                    startEndSeek.setValues(0.0F, trackDurationSeconds.toFloat())
//                }

                imagesApi.getImage(track.imageUri).setResultCallback {
                    albumCoverBitmap: Bitmap? -> albumCoverView.setImageBitmap(albumCoverBitmap)
                }

                // start listening for input
                onSeekValueChanged = RangeSlider.OnChangeListener { slider: RangeSlider, _, fromUser: Boolean ->
                    if (fromUser) {
                        GlobalScope.launch(Dispatchers.IO) {
                            playbackRangeDao.insert(PlaybackRange(track.uri,
                                    Math.round(slider.values[0]),
                                    Math.round(slider.values[1])))
                        }

                        //                                playbackRangesMap.put(currentTrackURI, new PlaybackRange(track.uri,
//                                        Math.round(slider.getValues().get(0)),
//                                        Math.round(slider.getValues().get(1))));
                    }
                }
                startEndSeek.addOnChangeListener(onSeekValueChanged)
            }
        }}
    }

    override fun onStop() {
        super.onStop()
        SpotifyAppRemote.disconnect(mSpotifyAppRemote)
    }
}