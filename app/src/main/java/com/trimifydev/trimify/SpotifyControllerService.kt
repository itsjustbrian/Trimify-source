package com.trimifydev.trimify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject


class SpotifyControllerService @Inject constructor(
        private val playbackRangeRepository: PlaybackRangeRepository
) : LifecycleService() {
    val CHANNEL_ID = "PersistentNotification"

    private var isServiceStarted = false
    private val spotifyAppRemoteSingleton = SpotifyAppRemoteSingleton(this)
    private var spotifyAppRemote: SpotifyAppRemote? = null

    var lastPlayerState: PlayerState? = null
    var currentPlaybackRange: PlaybackRange? = null
    var processingTrackChange = false
    var introSkipped = false

    override fun onCreate() {
        super.onCreate()

        startForeground(1, createNotification())

        spotifyAppRemoteSingleton.getConnection().observe(this, Observer {
            spotifyAppRemote = it.connection
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        Timber.v("onStartCommand executed with startId: $startId")
        if (intent != null) {
            val action = intent.action
            Timber.v("using an intent with action $action")
            when (action) {
                Actions.START.name -> startService()
                Actions.STOP.name -> stopService()
                else -> Timber.d("No action in the received intent. This should never happen")
            }
        } else {
            Timber.d("Start command had null intent. It was probably restarted by the system.")
        }

        // If we get killed, after returning from here, restart
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        // We don't provide binding, so return null
        return null
    }

    private fun startService() {
        if (isServiceStarted) return
        Timber.v("Starting controller service")
        isServiceStarted = true
        setServiceState(this, ServiceState.STARTED)

        pollSpotifyState()
    }

    private fun pollSpotifyState() {
        lifecycleScope.launch(Dispatchers.Default) {
            while (isServiceStarted && spotifyAppRemote != null) {
                spotifyAppRemote?.run { playerApi.playerState.setResultCallback { playerState ->
                    lifecycleScope.launch(Dispatchers.Default) {
                        processPlayerState(playerState)
                        lastPlayerState = playerState
                    }
                }}
                delay(250)
            }
        }
    }

    private fun stopService() {
        Timber.v("Stopping controller service")
        try {
            stopForeground(true)
            stopSelf()
        } catch (e: Exception) {
            Timber.d("Controller service stopped without being started: ${e.message}")
        }
        isServiceStarted = false
        setServiceState(this, ServiceState.STOPPED)
    }

    @Synchronized private suspend fun processPlayerState(playerState: PlayerState) { spotifyAppRemote?.run {
        val track = playerState.track ?: return

        if (track.uri != lastPlayerState?.track?.uri) {
            processingTrackChange = false
            introSkipped = false
            currentPlaybackRange = playbackRangeRepository.getPlaybackRange(track.uri)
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
            if (playerState.playbackPosition < playbackRange.start &&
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