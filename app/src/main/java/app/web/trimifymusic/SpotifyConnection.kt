package app.web.trimifymusic

import androidx.lifecycle.*
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.AuthenticationFailedException
import com.spotify.android.appremote.api.error.SpotifyConnectionTerminatedException
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import com.spotify.android.appremote.api.error.SpotifyRemoteServiceException
import com.spotify.protocol.error.SpotifyAppRemoteException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import javax.inject.Inject


class SpotifyConnection @Inject constructor(
        private val lifecycleOwner: LifecycleOwner
) : DefaultLifecycleObserver {

    init {
        lifecycleOwner.lifecycle.addObserver(this)
    }

    var autoRegister: Boolean = true
        set(value) {
            if (value) register()
            field = value
        }

    fun getStatus() : LiveData<ConnectionStatus> {
        return connectionStatus
    }

    fun getConnection() : SpotifyAppRemote? {
        return connectionStatus.value?.connection
    }

    private fun register() {
        if (!autoRegister) return
        val lifecycleOwnerCode = lifecycleOwner.hashCode()
        if (!connectedLifecycleOwners.contains(lifecycleOwnerCode)) {
            connectedLifecycleOwners[lifecycleOwnerCode] = true
            connect()
        }
    }

    private fun deregister() {
        connectedLifecycleOwners.remove(lifecycleOwner.hashCode())
        if (connectedLifecycleOwners.isNullOrEmpty()) {
            disconnect()
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)
        register()
    }

    override fun onStop(owner: LifecycleOwner) {
        super.onStop(owner)
        deregister()
    }

    companion object {
        private const val CLIENT_ID = "e641281f586947d0ad69f4573c9f067c"
        private const val REDIRECT_URI = "http://${BuildConfig.APPLICATION_ID}/callback"

        private var connectionStatus = MutableLiveData<ConnectionStatus>(ConnectionStatus.Disconnected())
        private val connectedLifecycleOwners: HashMap<Int, Boolean> = HashMap()
        private val mutex: Mutex = Mutex()

        fun connect(forceReconnect: Boolean = false) {
            CoroutineScope(Dispatchers.Main).launch {
                mutex.withLock {
                    if (connectionStatus.value !is ConnectionStatus.Connecting &&
                            ((connectionStatus.value?.connection?.isConnected != true && connectionStatus.value !is ConnectionStatus.Error)
                                    || forceReconnect)) {

                        connectionStatus.value = ConnectionStatus.Connecting()
                        Timber.d("connecting")
                        getSpotifyAppRemote()
                    }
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

        private fun getSpotifyAppRemote() {
            val connectionParams = ConnectionParams.Builder(CLIENT_ID)
                    .setRedirectUri(REDIRECT_URI)
                    .showAuthView(true)
                    .build()
            SpotifyAppRemote.disconnect(connectionStatus.value?.connection)
            SpotifyAppRemote.connect(TrimifyApp.getContext(), connectionParams,
                    object : Connector.ConnectionListener {
                        override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                            connectionStatus.value = ConnectionStatus.Connected(spotifyAppRemote)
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

                            // TODO: Should reconnect on AuthenticationFailedException
                            if (t is SpotifyDisconnectedException || t is SpotifyConnectionTerminatedException) {
                                disconnect()
                                CoroutineScope(Dispatchers.Main).launch {
                                    delay(1000)
                                    connect()
                                }
                                return
                            }

                            if (t is SpotifyRemoteServiceException || t is AuthenticationFailedException) {
                                Timber.e(t)
                            }

                            deliverError(t)
                        }
                    })
        }

    }
}