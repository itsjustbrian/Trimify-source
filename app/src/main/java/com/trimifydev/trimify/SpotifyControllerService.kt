package com.trimifydev.trimify

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.types.Empty
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@AndroidEntryPoint
class SpotifyControllerService : LifecycleService() {
    @Inject lateinit var playbackRangeRepository: PlaybackRangeRepository
    @Inject lateinit var spotifyConnection: SpotifyConnection

    val CHANNEL_ID = "PersistentNotification"
    private var wakeLock: PowerManager.WakeLock? = null

    private var isServiceStarted = false
    private var spotifyAppRemote: SpotifyAppRemote? = null

    var currentPlaybackRange: PlaybackRange? = null
    var currentPlayerState: PlayerState? = null
    var testcont: Continuation<PlayerState>? = null
    var lastPlayerState: PlayerState? = null
    var processingTrackChange = false
    var processingSeek = false

    override fun onCreate() {
        super.onCreate()

        startForeground(1, createNotification())

        spotifyConnection.getStatus().observe(this, {
            spotifyAppRemote = it.connection
        })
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

        pollSpotifyState()
    }

    private fun pollSpotifyState() {
        lifecycleScope.launch(Dispatchers.Default) {
            while(true) {
                val playerState = takePlayerState()
                val pro = processPlayerState(playerState)
                lastPlayerState = playerState
            }
        }
        lifecycleScope.launch(Dispatchers.Default) {
            while (isServiceStarted) {
                val playerState = getPlayerState()
                if (playerState != null) postPlayerState(playerState)
                delay(250)
            }
        }
    }

    private fun postPlayerState(playerState: PlayerState) {
        currentPlayerState = playerState
        if (testcont != null) {
            testcont?.resume(playerState)
            testcont = null
            currentPlayerState = null
        }
    }

    private suspend fun takePlayerState() = suspendCoroutine<PlayerState> { cont ->
        val playerState = currentPlayerState
        if (playerState != null) {
            cont.resume(playerState)
            currentPlayerState = null
        }
        else testcont = cont
    }

    private fun stopService() {
        Timber.v("Stopping controller service")
        try {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
            stopForeground(true)
            stopSelf()
        } catch (e: Exception) {
            Timber.d("Controller service stopped without being started: ${e.message}")
        }
        isServiceStarted = false
        setServiceState(this, ServiceState.STOPPED)
    }

    private suspend fun processPlayerState(playerState: PlayerState) { spotifyAppRemote?.run {
        val track = playerState.track ?: return

        if (track.uri != lastPlayerState?.track?.uri) {
            processingTrackChange = false
            processingSeek = false
            currentPlaybackRange = playbackRangeRepository.getPlaybackRange(track.uri)
        }

        val playbackRange = currentPlaybackRange

        if (processingTrackChange || playbackRange == null) return

        if (playerState.playbackPosition >= playbackRange.start) {
            processingSeek = false
        }

        if (playbackRange.start > 0 && playerState.playbackPosition < playbackRange.start && !processingSeek) {
            processingSeek = true
            runPlayerCommand {
                return@runPlayerCommand playerApi.seekTo(playbackRange.start)
            }
        }

        if (playbackRange.end < track.duration && playerState.playbackPosition >= playbackRange.end) {
            processingTrackChange = true
            runPlayerCommand {
                return@runPlayerCommand playerApi.skipNext()
            }
        }
    }}

    private suspend fun runPlayerCommand(f: () -> CallResult<Empty>) = suspendCancellableCoroutine<Empty> { cont ->
        val pending = f()
        pending.setResultCallback {
            cont.invokeOnCancellation {
                pending.cancel()
            }
            cont.resume(it)
        }
    }

    private suspend fun getPlayerState() = suspendCoroutine<PlayerState?> { cont ->
        spotifyAppRemote?.run {
            playerApi.playerState.setResultCallback { cont.resume(it) }
            return@suspendCoroutine
        }
        cont.resume(null)
    }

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