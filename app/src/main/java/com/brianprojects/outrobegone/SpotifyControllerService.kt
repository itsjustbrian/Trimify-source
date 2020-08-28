package com.brianprojects.outrobegone

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector.ConnectionListener
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.*
import java.util.*
import kotlin.coroutines.CoroutineContext
import kotlin.math.roundToInt


class SpotifyControllerService : Service() {
    private var mSpotifyAppRemote: SpotifyAppRemote? = null
    var playbackRangesMap = HashMap<String, PlaybackRange>()
    private lateinit var playbackRangeDao: PlaybackRangeDao

    var currentTrackURI = ""
    var processingTrackChange = false
    var playbackStatePollActive = false
    var playbackStatePoll = Timer()
    var lastPlayerState: PlayerState? = null


    //AppDatabase db;
    // Handler that receives messages from the thread
    //    private final class ServiceHandler extends Handler {
    //        public ServiceHandler(Looper looper) {
    //            super(looper);
    //        }
    //        @Override
    //        public void handleMessage(Message msg) {
    //            // Normally we would do some work here, like download a file.
    //            // For our sample, we just sleep for 5 seconds.
    //            try {
    //                Thread.sleep(10000);
    //            } catch (InterruptedException e) {
    //                // Restore interrupt status.
    //                Thread.currentThread().interrupt();
    //            }
    //            // Stop the service using the startId, so that we don't stop
    //            // the service in the middle of handling another job
    //            stopSelf(msg.arg1);
    //        }
    //    }
    override fun onCreate() {
        // Start up the thread running the service. Note that we create a
        // separate thread because the service normally runs in the process's
        // main thread, which we don't want to block. We also make it
        // background priority so CPU-intensive work doesn't disrupt our UI.
//        HandlerThread thread = new HandlerThread("ServiceStartArguments",
//                Process.THREAD_PRIORITY_BACKGROUND);
//        thread.start();
//
//        // Get the HandlerThread's Looper and use it for our Handler
//        serviceLooper = thread.getLooper();
//        serviceHandler = new ServiceHandler(serviceLooper);

        playbackRangeDao = AppDatabase.getDatabase(application).playbackRangeDao()
    }

    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        Toast.makeText(this, "service starting", Toast.LENGTH_SHORT).show()

        // For each start request, send a message to start a job and deliver the
        // start ID so we know which request we're stopping when we finish the job
//        Message msg = serviceHandler.obtainMessage();
//        msg.arg1 = startId;
//        serviceHandler.sendMessage(msg);

        // load data
        runBlocking {
            val playbackRanges = playbackRangeDao.getAll()
            for (playbackRange in playbackRanges) {
                playbackRangesMap[playbackRange.trackUID] = playbackRange
            }
        }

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
                        Log.d("Service", "Connected! Yay!")

                        // Now you can start interacting with App Remote
                        connected()
                    }

                    override fun onFailure(throwable: Throwable) {
                        Log.e("Service", throwable.message, throwable)

                        // Something went wrong when attempting to connect! Handle errors here
                    }
                })

        // If we get killed, after returning from here, restart
        return START_STICKY
    }

    private fun connected() {

        val debouncedCallback = debounce<PlayerState>(100, Dispatchers.Default) { processPlayerState(it) }

        // Subscribe to PlayerState
        mSpotifyAppRemote?.run { playerApi.subscribeToPlayerState().setEventCallback(debouncedCallback) }
    }

    fun <T> debounce(delayMs: Long = 500L,
                     coroutineContext: CoroutineContext,
                     f: (T) -> Unit): (T) -> Unit {
        var debounceJob: Job? = null
        return { param: T ->
            if (debounceJob?.isCompleted != false) {
//                debounceJob.invokeOnCompletion {
//
//                }
                debounceJob = CoroutineScope(coroutineContext).launch {
                    delay(delayMs)
                    f(param)
                }
            }
        }
    }

    private fun processPlayerState(playerState: PlayerState) { mSpotifyAppRemote?.run {
        println("${playerState.playbackPosition} ${playerState.track.name}")

        val track = playerState.track
        if (track != null && (currentTrackURI != track.uri || playerState.playbackPosition <= 1000 && !processingTrackChange)) {
            processingTrackChange = false
            currentTrackURI = track.uri

            // check map
            //val playbackRange = playbackRangeDao.get(track.uri)
            val playbackRange = playbackRangesMap[track.uri]

            // seek player
            if (playbackRange != null) {
                if (playerState.playbackPosition <= 100) {
                    val immutableLastPlayerState = lastPlayerState
                    val lastPositionSeconds = ((immutableLastPlayerState?.playbackPosition ?: 0) / 1000.0).roundToInt()

                    // Go to previous track if last position is within 3 seconds of start of playback range
                    if (immutableLastPlayerState != null &&
                            playerState.track.uri == immutableLastPlayerState.track.uri &&
                            playbackRange.start > 0 && lastPositionSeconds >= playbackRange.start &&
                            lastPositionSeconds < playbackRange.start + 4) {
                        playerApi.skipPrevious()
                        processingTrackChange = true
                    } else {
                        playerApi.seekTo(playbackRange.start * 1000.toLong())
                    }
                }

                // start poll
                if (!playbackStatePollActive) {
                    playbackStatePoll.scheduleAtFixedRate(object : TimerTask() {
                        override fun run() {
                            playerApi.playerState.setResultCallback { playerState: PlayerState ->
                                if (playerState.playbackPosition >= playbackRange.end * 1000) {
                                    println("skipping outro ${playbackRange.end}")
                                    playerApi.skipNext()
                                }
                                lastPlayerState = playerState
                            }
                        }
                    }, 0, 1000)
                    playbackStatePollActive = true
                }
            } else {
                playbackStatePoll.cancel()
                playbackStatePoll = Timer()
                playbackStatePollActive = false
            }
        }
        lastPlayerState = playerState
    }}

    override fun onBind(intent: Intent): IBinder? {
        // We don't provide binding, so return null
        return null
    }

    override fun onDestroy() {
        Toast.makeText(this, "service done", Toast.LENGTH_SHORT).show()
    }
}