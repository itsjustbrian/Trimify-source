package app.web.trimifymusic

import androidx.lifecycle.*
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.*
import com.spotify.protocol.error.SpotifyAppRemoteException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpotifyConnection @Inject constructor() : DefaultLifecycleObserver {

    fun register(lifecycleOwner: LifecycleOwner) {
        lifecycleOwner.lifecycle.addObserver(this)
    }

    fun deregister(lifecycleOwner: LifecycleOwner) {
        lifecycleOwner.lifecycle.removeObserver(this)
        disconnectLifecycleOwner(lifecycleOwner)
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
        connectLifecycleOwner(owner)
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        disconnectLifecycleOwner(owner)
    }

    companion object {
        private const val CLIENT_ID = "e641281f586947d0ad69f4573c9f067c"
        private const val REDIRECT_URI = "http://${BuildConfig.APPLICATION_ID}/callback"

        private var connectionStatus = MutableLiveData<ConnectionStatus>(ConnectionStatus.Disconnected())
        private val connectedLifecycleOwners: HashMap<Int, Boolean> = HashMap()
        private val mutex: Mutex = Mutex()
        private var numConnectionAttempts = AtomicInteger(0)
        private var connectionAttemptInProgress = false

        private fun connectLifecycleOwner(lifecycleOwner: LifecycleOwner) {
            val lifecycleOwnerCode = lifecycleOwner.hashCode()
            if (!connectedLifecycleOwners.contains(lifecycleOwnerCode)) {
                connectedLifecycleOwners[lifecycleOwnerCode] = true
                connect()
            }
        }

        private fun disconnectLifecycleOwner(lifecycleOwner: LifecycleOwner) {
            connectedLifecycleOwners.remove(lifecycleOwner.hashCode())
            if (connectedLifecycleOwners.isNullOrEmpty()) {
                disconnect()
            }
        }

        fun getStatus() : LiveData<ConnectionStatus> {
            return connectionStatus
        }

        fun getConnection() : SpotifyAppRemote? {
            return connectionStatus.value?.connection
        }

        fun connect(forceReconnect: Boolean = false) = CoroutineScope(Dispatchers.Main).launch {
            mutex.withLock {
                if (!connectionAttemptInProgress &&
                        ((connectionStatus.value?.connection?.isConnected != true && connectionStatus.value !is ConnectionStatus.Error)
                                || forceReconnect)) {
                    val oldConnection = connectionStatus.value?.connection
                    connectionStatus.value = ConnectionStatus.Connecting()
                    connectionAttemptInProgress = true
                    Timber.d("connecting")
                    getSpotifyAppRemote(oldConnection)
                }
            }
        }

        fun disconnect() {
            Timber.d("disconnecting")
            SpotifyAppRemote.disconnect(connectionStatus.value?.connection)
            connectionStatus.value = ConnectionStatus.Disconnected()
        }

        fun deliverError(t: Throwable) {
            connectionStatus.value = ConnectionStatus.Error(t as SpotifyAppRemoteException)
        }

        private fun reconnect(delayMs: Long = 1000) {
            CoroutineScope(Dispatchers.Main).launch {
                delay(delayMs)
                connect(true)
            }
        }

        private fun getSpotifyAppRemote(oldConnection: SpotifyAppRemote? = null) {
            val connectionParams = ConnectionParams.Builder(CLIENT_ID)
                    .setRedirectUri(REDIRECT_URI)
                    .showAuthView(true)
                    .build()
            SpotifyAppRemote.disconnect(oldConnection)
            SpotifyAppRemote.connect(TrimifyApp.getContext(), connectionParams,
                    object : Connector.ConnectionListener {
                        override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                            connectionAttemptInProgress = false
                            connectionStatus.value = ConnectionStatus.Connected(spotifyAppRemote)
                            numConnectionAttempts.set(0)
                            // Reconnect every 30 minutes
                            CoroutineScope(Dispatchers.Main).launch {
                                delay(1000 * 60 * 30)
                                if (connectionStatus.value is ConnectionStatus.Connected) {
                                    connect(true)
                                }
                            }
                        }

                        override fun onFailure(t: Throwable) {
                            Timber.d(t)

                            connectionAttemptInProgress = false
                            if (t is SpotifyDisconnectedException || t is SpotifyConnectionTerminatedException ||
                                (t is UserNotAuthorizedException && t.message == "AUTHENTICATION_SERVICE_UNAVAILABLE")) {
                                reconnect()
                                return
                            } else if (t is AuthenticationFailedException || t is SpotifyRemoteServiceException) {
                                val numAttempts = numConnectionAttempts.getAndIncrement()
                                if (numAttempts < 3) {
                                    reconnect(1000L * (numAttempts + 1))
                                    return
                                } else numConnectionAttempts.set(0)
                            }

                            if (t is SpotifyRemoteServiceException) Timber.e(t)
                            deliverError(t)
                        }
                    })
        }

    }
}