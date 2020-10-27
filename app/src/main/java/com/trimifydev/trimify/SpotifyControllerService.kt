package com.trimifydev.trimify

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.Transformations
import androidx.lifecycle.lifecycleScope
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject


private const val CONTROLLER_NOTIFICATION_ID = 1
private const val CONTROLLER_CHANNEL_ID = "ControllerNotification"
private const val CONNECTION_ERRORS_CHANNEL_ID = "ConnectionErrors"
private const val SPOTIFY_ACTIVE_INTENT = "com.spotify.music.active"

@AndroidEntryPoint
class SpotifyControllerService : LifecycleService() {
    @Inject lateinit var playbackRangeDao: PlaybackRangeDao
    @Inject lateinit var spotifyDataRepository: SpotifyDataRepository
    @Inject lateinit var spotifyConnection: SpotifyConnection

    private var wakeLock: PowerManager.WakeLock? = null

    private val spotifyActiveReceiver: BroadcastReceiver = SpotifyActiveBroadcastReceiver()
    private val spotifyActiveFilter = IntentFilter().apply { addAction(SPOTIFY_ACTIVE_INTENT) }
    private val deregisterTask = TimedTask(1000 * 60 * 15, lifecycleScope) {
        spotifyConnection.deregister()
        updateNotification(createControllerNotification(getString(R.string.status_standby)))
    }
    inner class SpotifyActiveBroadcastReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (deregisterTask.isCompleted) {
                spotifyConnection.register()
            }
            deregisterTask.start()
        }
    }

    private var isServiceStarted = false

    private var currentPlaybackRange: PlaybackRange? = null
    private var lastPlayerState: PlayerState? = null
    private var processingTrackChange = false
    private var skippedIntro = false
    private var seekJob: Job? = null
    private var skipJob: Job? = null

    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) createControllerNotificationChannels()

        startForeground(CONTROLLER_NOTIFICATION_ID, createControllerNotification())

        val connectionHasError = Transformations.map(spotifyDataRepository.getConnectionStatus()) { it.error != null }
        connectionHasError.observe(this) {
            if (it) updateNotification(createErrorNotification())
            else updateNotification(createControllerNotification())
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        Timber.d("onStartCommand executed with startId: $startId")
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

    @SuppressLint("WakelockTimeout")
    private fun startService() {
        if (isServiceStarted) return
        Timber.v("Starting controller service")
        isServiceStarted = true
        setServiceState(this, ServiceState.STARTED)

        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager).run {
            newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SpotifyControllerService::lock").apply {
                acquire()
            }
        }

        registerReceiver(spotifyActiveReceiver, spotifyActiveFilter)
        deregisterTask.start()

        pollSpotifyState()
    }

    private fun pollSpotifyState() {
        lifecycleScope.launch(Dispatchers.Default) {
            while (isServiceStarted) {
                val playerState = spotifyDataRepository.getPlayerState()
                if (playerState != null) {
                    processPlayerState(playerState)
                    lastPlayerState = playerState
                }
                delay(400)
            }
        }
    }

    private fun stopService() {
        Timber.v("Stopping controller service")
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
            unregisterReceiver(spotifyActiveReceiver)
            stopForeground(true)
            stopSelf()
        } catch (e: Exception) {
            Timber.d("Controller service stopped without being started: ${e.message}")
        }
        isServiceStarted = false
        setServiceState(this, ServiceState.STOPPED)
    }

    private suspend fun processPlayerState(playerState: PlayerState) {

        val track = playerState.track ?: return

        if (track.uri != lastPlayerState?.track?.uri) {
            seekJob?.run { if (isActive) cancel() }
            skipJob?.run { if (isActive) cancel() }
            processingTrackChange = false
            skippedIntro = false
            currentPlaybackRange = playbackRangeDao.getOnce(track.uri)
        }

        val playbackRange = currentPlaybackRange

        if (processingTrackChange || playbackRange == null) return

        if (playbackRange.skip) {
            Timber.d("Skipping track")
            processingTrackChange = true
            skipJob = lifecycleScope.launch(Dispatchers.Default) {
                try {
                    delay(1000)
                    spotifyDataRepository.skipNext()
                } catch (e: SpotifyDisconnectedException) {
                    Timber.d("Track skip failed")
                    processingTrackChange = false
                }
            }
            return
        }

        if (playbackRange.start > 0 && !skippedIntro) {
            skippedIntro = true
            Timber.d("Skipping intro")
            seekJob = lifecycleScope.launch(Dispatchers.Default) {
                try {
                    delay(1000)
                    spotifyDataRepository.seekTo(playbackRange.start)
                } catch (e: SpotifyDisconnectedException) {
                    Timber.d("Intro skip failed")
                    skippedIntro = false
                }
            }
            return
        }

        if (playbackRange.end < track.duration && playerState.playbackPosition >= playbackRange.end) {
            processingTrackChange = true
            Timber.d("Skipping outro")
            skipJob = lifecycleScope.launch(Dispatchers.Default) {
                try {
                    spotifyDataRepository.skipNext()
                } catch (e: SpotifyDisconnectedException) {
                    Timber.d("Outro skip failed")
                    processingTrackChange = false
                }
            }
        }
    }

    private fun createControllerNotification(contentText: String = getString(R.string.status_connected)): Notification {
        val builder = getNotificationBuilder(CONTROLLER_CHANNEL_ID)

        return builder
                .setContentText(contentText)
                .setPriority(Notification.PRIORITY_LOW) // for under android 26 compatibility
                .build()
    }

    private fun createErrorNotification(): Notification {
        val builder = getNotificationBuilder(CONNECTION_ERRORS_CHANNEL_ID)

        return builder
                .setContentText(getString(R.string.status_error))
                .setPriority(Notification.PRIORITY_HIGH) // for under android 26 compatibility
                .build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createControllerNotificationChannels() {
        createNotificationChannel(NotificationChannel(
                CONTROLLER_CHANNEL_ID,
                getString(R.string.controller_channel_name),
                NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        })

        createNotificationChannel(NotificationChannel(
                CONNECTION_ERRORS_CHANNEL_ID,
                getString(R.string.connection_errors_channel_name),
                NotificationManager.IMPORTANCE_HIGH
        ))
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun createNotificationChannel(channel: NotificationChannel) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun getNotificationBuilder(channelId: String) : Notification.Builder {
        val pendingIntent: PendingIntent = Intent(this, MainActivity::class.java).let { notificationIntent ->
            PendingIntent.getActivity(this, 0, notificationIntent, 0)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(
                this,
                channelId
        ) else Notification.Builder(this)

        builder.setContentIntent(pendingIntent)
                .setContentTitle(getString(R.string.controller_notification_title))
                .setSmallIcon(R.drawable.ic_service_notification)
                .setOngoing(true)

        return builder
    }

    private fun updateNotification(notification: Notification) {
        val mNotificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        mNotificationManager.notify(CONTROLLER_NOTIFICATION_ID, notification)
    }
}