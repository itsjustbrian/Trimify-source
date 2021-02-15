package app.web.trimifymusic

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
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.OnLifecycleEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.distinctUntilChanged
import app.web.trimifymusic.billingrepo.PremiumRepository
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject


private const val CONTROLLER_NOTIFICATION_ID = 1
private const val CONTROLLER_CHANNEL_ID = "ControllerNotification"
private const val CONNECTION_ERRORS_CHANNEL_ID = "ConnectionErrors"
private const val SPOTIFY_ACTIVE_INTENT = "com.spotify.music.active"

sealed class ControllerState {
    object Initial : ControllerState()
    object Standby : ControllerState()
    object Error : ControllerState()
    object Connecting : ControllerState()
    sealed class Connected : ControllerState() {
        object TrimmerOn : Connected()
        object TrimmerOff : Connected()
    }
}

@AndroidEntryPoint
class SpotifyControllerService : LifecycleService(), LifecycleObserver {
    @Inject lateinit var trimDao: TrimDao
    @Inject lateinit var spotifyDataRepository: SpotifyDataRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var spotifyConnection: SpotifyConnection
    @Inject lateinit var editingStateRepository: EditingStateRepository

    // Service
    private var wakeLock: PowerManager.WakeLock? = null
    private var isServiceStarted = false

    // State
    private var controllerState: ControllerState = ControllerState.Initial
    private var trimmerJob: Job? = null
    private var isProcessBackgroundLiveData = MutableLiveData<Boolean>()
    private var trimmerEnabled: MediatorLiveData<Boolean>? = null
    private val spotifyActiveReceiver: BroadcastReceiver = SpotifyActiveBroadcastReceiver()
    private val spotifyActiveFilter = IntentFilter().apply { addAction(SPOTIFY_ACTIVE_INTENT) }

    // Controller
    private var currentTrim: Trim? = null
    private var lastPlayerState: PlayerState? = null
    private var processingTrackChange = false
    private var skippedIntro = false
    private var seekJob: Job? = null
    private var skipJob: Job? = null
    private var trimmerDelay = 1000L

    private val standbyTask : TimedTask = TimedTask(1000 * 60 * 30, lifecycleScope) {
        if (controllerState is ControllerState.Connected) transitionToStandby()
    }

    inner class SpotifyActiveBroadcastReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (controllerState is ControllerState.Standby)
                transitionToConnecting()
        }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_START)
    fun onProcessForeground() { isProcessBackgroundLiveData.value = false }

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onProcessBackground() { isProcessBackgroundLiveData.value = true }

    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) createControllerNotificationChannels()
        startForeground(CONTROLLER_NOTIFICATION_ID, createControllerNotification())

        registerReceiver(spotifyActiveReceiver, spotifyActiveFilter)
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        spotifyDataRepository.getConnectionStatus().observe(this) {
            Timber.d("Connection status changed: $it")
            if (it is ConnectionStatus.Connected) {
                if (controllerState is ControllerState.Connecting)
                    transitionToConnected()
                else if (controllerState is ControllerState.Error)
                    transitionToStandby()
            }

            if (it is ConnectionStatus.Error)
                transitionToError()
        }

        settingsRepository.getSetting(Settings.TRIMMER_DELAY).observe(this) {
            trimmerDelay = it.toLong()
        }

        trimmerEnabled = MediatorLiveData<Boolean>().apply {
            var isEditing = false
            var isProcessBackground = false

            fun onDependentsChanged(isEditing: Boolean, isProcessBackground: Boolean) {
                value = !isEditing || isProcessBackground
            }

            addSource(editingStateRepository.isEditing) {
                isEditing = it
                onDependentsChanged(isEditing, isProcessBackground)
            }

            addSource(isProcessBackgroundLiveData) {
                isProcessBackground = it
                onDependentsChanged(isEditing, isProcessBackground)
            }

            observe(this@SpotifyControllerService) {
                if (it && controllerState is ControllerState.Connected.TrimmerOff)
                    transitionToTrimmerOn()
                else if (!it && controllerState is ControllerState.Connected.TrimmerOn)
                    transitionToTrimmerOff()
            }
        }

        transitionToConnecting()
    }

    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(spotifyActiveReceiver)
        ProcessLifecycleOwner.get().lifecycle.removeObserver(this)
    }

    private fun transitionToStandby() {
        Timber.d("Transition: Standby")
        controllerState = ControllerState.Standby
        spotifyConnection.deregister(this)
        updateNotification(createControllerNotification(getString(R.string.status_standby)))
    }

    private fun transitionToConnecting() {
        Timber.d("Transition: Connecting")
        controllerState = ControllerState.Connecting
        spotifyConnection.register(this)
        if (spotifyDataRepository.getConnectionStatus().value is ConnectionStatus.Connected)
            transitionToConnected()
    }

    private fun transitionToConnected() {
        Timber.d("Transition: Connected")
        updateNotification(createControllerNotification())
        transitionToTrimmerOn()
    }

    private fun transitionToTrimmerOn() {
        Timber.d("Transition: Trimmer On")
        controllerState = ControllerState.Connected.TrimmerOn
        //if (BuildConfig.DEBUG) updateNotification(createControllerNotification("Connected: Trimmer On"))
        startTrimmer()
    }

    private fun transitionToTrimmerOff() {
        Timber.d("Transition: Trimmer Off")
        controllerState = ControllerState.Connected.TrimmerOff
        //if (BuildConfig.DEBUG) updateNotification(createControllerNotification("Connected: Trimmer Off"))
        stopTrimmer()
    }

    private fun transitionToError() {
        Timber.d("Transition: Error")
        controllerState = ControllerState.Error
        standbyTask.cancel()
        updateNotification(createErrorNotification())
    }

    private fun startTrimmer() {
        stopTrimmer()
        trimmerJob = lifecycleScope.launch(Dispatchers.Default) {
            withContext(Dispatchers.IO) { refreshTrim() }
            while (isActive) {
                val playerState = spotifyDataRepository.getPlayerState()
                if (playerState != null) {

                    if (playerState.isPaused && !standbyTask.isActive) standbyTask.start()
                    if (!playerState.isPaused && standbyTask.isActive) standbyTask.cancel()

                    processPlayerState(playerState)
                    lastPlayerState = playerState
                }
                delay(400)
            }
        }
    }

    private fun stopTrimmer() = trimmerJob?.cancel()

    private suspend fun refreshTrim() = lastPlayerState?.track?.uri?.let {
        currentTrim = trimDao.getOnce(it)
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
                    delay(trimmerDelay)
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
                    delay(trimmerDelay)
                    spotifyDataRepository.seekTo(trim.start)
                    if (trimmerDelay >= DELAY_COMPATIBLE) {
                        spotifyDataRepository.pause()
                        spotifyDataRepository.resume()
                    }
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

    private fun createControllerNotification(contentText: String = getString(R.string.status_connected)): Notification {
        val builder = getNotificationBuilder(CONTROLLER_CHANNEL_ID)

        @Suppress("DEPRECATION")
        return builder
                .setContentText(contentText)
                .setPriority(Notification.PRIORITY_LOW) // for under android 26 compatibility
                .build()
    }

    private fun createErrorNotification(): Notification {
        val builder = getNotificationBuilder(CONNECTION_ERRORS_CHANNEL_ID)

        @Suppress("DEPRECATION")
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

        @Suppress("DEPRECATION") val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(
                this,
                channelId
        ) else Notification.Builder(this)

        builder.setContentIntent(pendingIntent)
                .setContentTitle(getString(R.string.trimmer_notification_title))
                .setSmallIcon(R.drawable.ic_trimify_notification_icon)
                .setColor(ContextCompat.getColor(this, R.color.colorAccent))
                .setOngoing(true)

        return builder
    }

    private fun updateNotification(notification: Notification) {
        val mNotificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        mNotificationManager.notify(CONTROLLER_NOTIFICATION_ID, notification)
    }
}