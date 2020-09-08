package com.brianprojects.trimify

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.widget.Toast
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.*
import java.util.*
import kotlin.coroutines.CoroutineContext
import kotlin.math.roundToInt


class SpotifyControllerService : Service() {
    val CHANNEL_ID = "SpotifyControllerServiceChannel"

    private var isServiceStarted = false
    private var spotifyAppRemote: SpotifyAppRemote? = null
    private lateinit var playbackRangeDao: PlaybackRangeDao

    var processingTrackChange = false
    var playbackStatePoll = Timer()
    var lastPlayerState: PlayerState? = null
    var currentPlayerState: PlayerState? = null

    val debouncedPlayerStateCallback = debounce<PlayerState>(100, Dispatchers.Default) { playerState ->
        CoroutineScope(Dispatchers.Default).launch {
            processPlayerState(playerState)
        }
    }

    override fun onCreate() {
        startForeground(1, createNotification())
        playbackRangeDao = AppDatabase.getDatabase(application).playbackRangeDao()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        println("onStartCommand executed with startId: $startId")
        if (intent != null) {
            val action = intent.action
            println("using an intent with action $action")
            when (action) {
                Actions.START.name -> startService()
                Actions.STOP.name -> stopService()
                else -> println("This should never happen. No action in the received intent")
            }
        } else {
            println("with a null intent. It has been probably restarted by the system.")
        }

        // If we get killed, after returning from here, restart
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        // We don't provide binding, so return null
        return null
    }

    override fun onDestroy() {
        SpotifyAppRemoteSingleton.disconnect()
        Toast.makeText(this, "service done", Toast.LENGTH_SHORT).show()
    }

    private fun startService() {
        if (isServiceStarted) return
        println("Starting the foreground service task")
        Toast.makeText(this, "Service starting its task", Toast.LENGTH_SHORT).show()
        isServiceStarted = true
        setServiceState(this, ServiceState.STARTED)

        CoroutineScope(Dispatchers.Default).launch {
            while (isServiceStarted) {
                launch(Dispatchers.Main) {
                    if (!SpotifyAppRemoteSingleton.isConnected()) {
                        spotifyAppRemote = SpotifyAppRemoteSingleton.getConnection(application)
                        spotifyAppRemote?.run { playerApi.subscribeToPlayerState().setEventCallback(debouncedPlayerStateCallback) }
                    }
                }
                delay(1000)
            }
        }
    }

    private fun stopService() {
        println("Stopping the foreground service")
        Toast.makeText(this, "Service stopping", Toast.LENGTH_SHORT).show()
        SpotifyAppRemoteSingleton.disconnect()
        try {
            stopForeground(true)
            stopSelf()
        } catch (e: Exception) {
            println("Service stopped without being started: ${e.message}")
        }
        isServiceStarted = false
        setServiceState(this, ServiceState.STOPPED)
    }

    @Synchronized private suspend fun processPlayerState(playerState: PlayerState) { spotifyAppRemote?.run {
        val track = playerState.track ?: return
        val trackDurationSeconds = (track.duration / 1000.0).roundToInt()

        //println("${playerState.playbackPosition} ${playerState.track.name}")
        val playbackRange = playbackRangeDao.get(track.uri)

        //println("current last track ${lastPlayerState?.track?.name}")
        if (currentPlayerState?.track?.uri != track.uri) {
            currentPlayerState = playerState
            processingTrackChange = false
            playbackStatePoll.cancel()

            if (playbackRange != null) {
                if (playbackRange.end < trackDurationSeconds) {
                    playbackStatePoll = Timer()
                    playbackStatePoll.scheduleAtFixedRate(object : TimerTask() {
                        override fun run() {
                            playerApi.playerState.setResultCallback { playerState: PlayerState ->
                                if (playerState.playbackPosition >= playbackRange.end * 1000) {
                                    //println("skipping outro ${playbackRange.end}")
                                    processingTrackChange = true
                                    playerApi.skipNext()
                                }
                                lastPlayerState = playerState
                            }
                        }
                    }, 0, 1000)
                }

                //println("skipping intro ${playbackRange.start}")
                if (playbackRange.start > 0) {
                    playerApi.seekTo(playbackRange.start * 1000.toLong())
                }
            }

        } else if (playbackRange != null && !processingTrackChange && playerState.playbackPosition <= 100) {
            val immutableLastPlayerState = lastPlayerState
            val lastPositionSeconds = ((immutableLastPlayerState?.playbackPosition ?: 0) / 1000.0).roundToInt()

            // Go to previous track if last position is within 3 seconds of start of playback range
            if (track.uri == immutableLastPlayerState?.track?.uri &&
                    playbackRange.start > 0 && lastPositionSeconds >= playbackRange.start &&
                    lastPositionSeconds < playbackRange.start + 3) {
                processingTrackChange = true
                playerApi.skipPrevious()
            } else {
                //println("skipping intro ${playbackRange.start}")
                playerApi.seekTo(playbackRange.start * 1000.toLong())
            }
        }
        //println("saving last state ${lastPlayerState?.track?.name}")
        lastPlayerState = playerState
    }}

    private fun createNotification(): Notification {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Spotify Controller Service notifications channel",
                    NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)
        }

        val pendingIntent: PendingIntent = Intent(this, MainActivity::class.java).let { notificationIntent ->
            PendingIntent.getActivity(this, 0, notificationIntent, 0)
        }

        val builder: Notification.Builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(
                this,
                CHANNEL_ID
        ) else Notification.Builder(this)

        return builder
                .setContentTitle("Trimify controller")
                .setContentText("Tap to open")
                .setContentIntent(pendingIntent)
                .setSmallIcon(R.drawable.ic_service_notification)
                .setPriority(Notification.PRIORITY_LOW) // for under android 26 compatibility
                .build()
    }

    fun <T> debounce(delayMs: Long = 500L,
                     coroutineContext: CoroutineContext,
                     f: (T) -> Unit): (T) -> Unit {
        var debounceJob: Job? = null
        return { param: T ->
            if (debounceJob?.isCompleted != false) {
                debounceJob = CoroutineScope(coroutineContext).launch {
                    delay(delayMs)
                    f(param)
                }
            }
        }
    }
}