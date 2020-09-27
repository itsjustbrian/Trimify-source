package com.trimifydev.trimify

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
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SpotifyAppRemoteSingleton @Inject constructor(
        private val lifecycleOwner: LifecycleOwner
) : LifecycleObserver {

    fun getConnection() : LiveData<ConnectionStatus> {
        val lifecycleOwnerCode = lifecycleOwner.hashCode()
        if (!connectedLifecycleOwners.contains(lifecycleOwnerCode)) {
            connectedLifecycleOwners[lifecycleOwnerCode] = true
            lifecycleOwner.lifecycle.addObserver(this)
            lifecycleOwner.lifecycleScope.launch(Dispatchers.Main) {
                connect()
            }
        }
        return connectionStatus
    }

    fun removeConnection() {
        connectedLifecycleOwners.remove(lifecycleOwner.hashCode())
        lifecycleOwner.lifecycle.removeObserver(this)
        if (connectedLifecycleOwners.isNullOrEmpty()) {
            disconnect()
        }
    }

    @OnLifecycleEvent(Lifecycle.Event.ON_RESUME)
    fun onResume() = getConnection()

    @OnLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    fun onPause() = removeConnection()

    @OnLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun onStop() = removeConnection()

    @OnLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    fun onDestroy() = removeConnection()

    companion object {
        private val CLIENT_ID = "e641281f586947d0ad69f4573c9f067c"
        private val REDIRECT_URI = "http://com.trimifydev.trimify/callback"

        // Singleton allows only one connection
        @Volatile
        private var connectionStatus = MutableLiveData<ConnectionStatus>()

        private val connectedLifecycleOwners: HashMap<Int, Boolean> = HashMap()

        fun connect() {
            synchronized(this) {
                println("this should print before")
                if (connectionStatus.value is ConnectionStatus.Disconnected ||
                        connectionStatus.value is ConnectionStatus.Error) {
                    connectionStatus.value = ConnectionStatus.Connecting()
                } else return
            }
            println("this")
            getSpotifyAppRemote()
        }

        private fun disconnect() {
            SpotifyAppRemote.disconnect(connectionStatus.value?.connection)
            connectionStatus.value = ConnectionStatus.Disconnected()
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
                            CoroutineScope(Dispatchers.Default).launch {
                                delay(1000 * 60 * 30)
                                if (connectionStatus.value is ConnectionStatus.Connected) {
                                    disconnect()
                                    connect()
                                }
                            }
                        }

                        override fun onFailure(t: Throwable) {
                            if (t is SpotifyRemoteServiceException || t is AuthenticationFailedException) {
                                Timber.e(t)
                            }
                            connectionStatus.value = ConnectionStatus.Error(t as SpotifyAppRemoteException)
                            if (t is SpotifyDisconnectedException || t is SpotifyConnectionTerminatedException) {
                                CoroutineScope(Dispatchers.Default).launch {
                                    delay(1000)
                                    connect()
                                }
                            }
                        }
                    })
        }

    }
}