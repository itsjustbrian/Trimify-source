package com.brianprojects.trimify

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class SpotifyControllerService : Service() {
    val CHANNEL_ID = "PersistentNotification"

    private var isServiceStarted = false
    private var spotifyAppRemote: SpotifyAppRemote? = null
    private lateinit var playbackRangeDao: PlaybackRangeDao

    var lastPlayerState: PlayerState? = null
    var currentPlaybackRange: PlaybackRange? = null
    var processingTrackChange = false
    var introSkipped = false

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
        SpotifyAppRemoteSingleton.disconnect(baseContext)
    }

    private fun startService() {
        if (isServiceStarted) return
        println("Starting the foreground service task")
        isServiceStarted = true
        setServiceState(this, ServiceState.STARTED)

        pollSpotifyState()
        SpotifyAppRemoteSingleton.onDisconnect(baseContext) {
            pollSpotifyState()
        }
    }

    private fun pollSpotifyState() {
        CoroutineScope(Dispatchers.Main).launch {
            spotifyAppRemote = SpotifyAppRemoteSingleton.getConnection(baseContext)

            launch(Dispatchers.Default) {
                while (isServiceStarted && SpotifyAppRemoteSingleton.isConnected()) {
                    spotifyAppRemote?.run { playerApi.playerState.setResultCallback { playerState ->
                        //println("Got player state: ${playerState}")
                        CoroutineScope(Dispatchers.Default).launch {
                            processPlayerState(playerState)
                            lastPlayerState = playerState
                        }
                    }}
                    delay(250)
                }
            }
        }
    }

    private fun stopService() {
        println("Stopping service")
        SpotifyAppRemoteSingleton.disconnect(baseContext)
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

        if (track.uri != lastPlayerState?.track?.uri) {
            processingTrackChange = false
            introSkipped = false
            currentPlaybackRange = playbackRangeDao.get(track.uri)
        }

        val playbackRange: PlaybackRange? = currentPlaybackRange

        if (processingTrackChange || playbackRange == null) return

        if (playbackRange.start > 0) {
            if (!introSkipped) {
                introSkipped = true
                playerApi.seekTo(playbackRange.start)
                return
            }

            val lastPosition = lastPlayerState?.playbackPosition ?: 0
            if (playerState.playbackPosition < 1000 &&
                    track.uri == lastPlayerState?.track?.uri &&
                    lastPosition >= playbackRange.start) {
                // Go to previous track if last position is within 3 seconds of start of playback range
                // otherwise, go back to start of playback range
                if (lastPosition < playbackRange.start + 3000) {
                    processingTrackChange = true
                    playerApi.skipPrevious()
                } else {
                    introSkipped = false
                }
                return
            }
        }

        if (playbackRange.end < track.duration && playerState.playbackPosition >= playbackRange.end) {
            processingTrackChange = true
            playerApi.skipNext()
        }
    }}

    private fun createNotification(): Notification {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.channel_name),
                    NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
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
                .setContentTitle(getString(R.string.service_notification_title))
                .setContentText(getString(R.string.service_notification_text))
                .setContentIntent(pendingIntent)
                .setSmallIcon(R.drawable.ic_service_notification)
                .setOngoing(true)
                .setPriority(Notification.PRIORITY_LOW) // for under android 26 compatibility
                .build()
    }
}