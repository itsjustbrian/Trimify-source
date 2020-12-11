package app.web.trimifymusic

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.annotation.RequiresApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.OnLifecycleEvent
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject


private const val CONTROLLER_NOTIFICATION_ID = 1
private const val CONTROLLER_CHANNEL_ID = "ControllerNotification"
private const val CONNECTION_ERRORS_CHANNEL_ID = "ConnectionErrors"

@AndroidEntryPoint
class SpotifyControllerService : LifecycleService() {
    @Inject lateinit var trimDao: TrimDao
    @Inject lateinit var spotifyDataRepository: SpotifyDataRepository
    @Inject lateinit var premiumRepository: PremiumRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var spotifyConnection: SpotifyConnection
    @Inject lateinit var editingStateRepository: EditingStateRepository

    private var wakeLock: PowerManager.WakeLock? = null
    private var isServiceStarted = false
    private var currentTrim: Trim? = null
    private var lastPlayerState: PlayerState? = null
    private var processingTrackChange = false
    private var skippedIntro = false
    private var seekJob: Job? = null
    private var skipJob: Job? = null
    private var trimmerJob: Job? = null
    private var service = this

    private val processLifecycleObserver = object: LifecycleObserver {
        @OnLifecycleEvent(Lifecycle.Event.ON_START)
        fun onStart() {
            spotifyConnection.register(service)
        }

        @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
        fun onStop() {
            spotifyConnection.deregister(service)
            updateNotification(createControllerNotification("Disabled: Purchase premium for background trimming"))
        }
    }

    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) createControllerNotificationChannels()
        startForeground(CONTROLLER_NOTIFICATION_ID, createControllerNotification())

        spotifyDataRepository.getConnectionStatus().observe(this) {
            if (it.connection != null && editingStateRepository.isEditing.value != true) {
                startTrimmer()
                updateNotification(createControllerNotification())
            } else stopTrimmer()

            if (it.error != null) updateNotification(createErrorNotification())
        }

        premiumRepository.isPremium.observe(this) { isPremium ->
            ProcessLifecycleOwner.get().lifecycle.removeObserver(processLifecycleObserver)
            if (isPremium) {
                spotifyConnection.register(service)
            } else {
                ProcessLifecycleOwner.get().lifecycle.addObserver(processLifecycleObserver)
            }
        }

        editingStateRepository.isEditing.observe(this) {
            if (it) stopTrimmer()
            else if (spotifyDataRepository.getConnectionStatus().value?.connection != null) startTrimmer()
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

        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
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
    }

    private fun startTrimmer() {
        stopTrimmer()
        trimmerJob = lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                val playerState = spotifyDataRepository.getPlayerState()
                if (playerState != null) {
                    processPlayerState(playerState)
                    lastPlayerState = playerState
                }
                delay(400)
            }
        }
    }

    private fun stopTrimmer() = trimmerJob?.cancel()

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
        stopTrimmer()
        setServiceState(this, ServiceState.STOPPED)
    }

    private suspend fun processPlayerState(playerState: PlayerState) {

        val track = playerState.track ?: return

        if (track.uri != lastPlayerState?.track?.uri) {
            seekJob?.run { if (isActive) cancel() }
            skipJob?.run { if (isActive) cancel() }
            processingTrackChange = false
            skippedIntro = false
            currentTrim = trimDao.getOnce(track.uri)
        }

        val trim = currentTrim

        if (processingTrackChange || trim == null) return

        if (trim.skip) {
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

        if (trim.start > 0 && !skippedIntro) {
            skippedIntro = true
            Timber.d("Skipping intro")
            seekJob = lifecycleScope.launch(Dispatchers.Default) {
                try {
                    delay(1000)
                    spotifyDataRepository.seekTo(trim.start)
                } catch (e: SpotifyDisconnectedException) {
                    Timber.d("Intro skip failed")
                    skippedIntro = false
                }
            }
            return
        }

        if (trim.end < track.duration && playerState.playbackPosition >= trim.end) {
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
                getString(R.string.trimmer_channel_name),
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
                .setContentTitle(getString(R.string.trimmer_notification_title))
                .setSmallIcon(R.drawable.ic_service_notification)
                .setOngoing(true)

        return builder
    }

    private fun updateNotification(notification: Notification) {
        val mNotificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        mNotificationManager.notify(CONTROLLER_NOTIFICATION_ID, notification)
    }
}