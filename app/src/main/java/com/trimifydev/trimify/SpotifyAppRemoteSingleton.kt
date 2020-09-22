package com.trimifydev.trimify

import android.content.Context
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp
import com.spotify.android.appremote.api.error.NotLoggedInException
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber
import kotlin.coroutines.resume


class SpotifyAppRemoteSingleton {

    companion object {
        // Singleton allows only one connection
        @Volatile
        private var INSTANCE: SpotifyAppRemote? = null

        private val mutex: Mutex = Mutex()
        private val connectionsMap: HashMap<String, (() -> Unit)?> = HashMap()

        suspend fun getConnection(context: Context): SpotifyAppRemote? {
            if (!connectionsMap.contains(context.toString())) connectionsMap[context.toString()] = null
            mutex.withLock {
                val tempInstance = INSTANCE
                if (tempInstance != null) {
                    return tempInstance
                }
                val spotifyAppRemote = getSpotifyAppRemote(context)
                INSTANCE = spotifyAppRemote
                return spotifyAppRemote
            }
        }

        suspend fun getSpotifyAppRemote(context: Context): SpotifyAppRemote? = suspendCancellableCoroutine { cont ->
            val connectionParams = ConnectionParams.Builder(CLIENT_ID)
                    .setRedirectUri(REDIRECT_URI)
                    .showAuthView(true)
                    .build()
            SpotifyAppRemote.disconnect(INSTANCE)
            SpotifyAppRemote.connect(context.applicationContext, connectionParams,
                    object : Connector.ConnectionListener {
                        override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                            cont.resume(spotifyAppRemote)
                            CoroutineScope(Dispatchers.Default).launch {
                                delay(1000 * 60 * 30)
                                disconnect()
                            }
                        }

                        override fun onFailure(t: Throwable) {
                            if (t !is CouldNotFindSpotifyApp && t !is NotLoggedInException) {
                                Timber.e(t)
                            }
                            disconnect(null, t)
                            if (cont.isActive) {
                                cont.resume(null)
                            }
                        }
                    })
        }

        fun disconnect(context: Context? = null, t: Throwable? = null) {
            if (context != null) {
                connectionsMap.remove(context.toString())
            }
            if (context == null || connectionsMap.isNullOrEmpty()) {
                SpotifyAppRemote.disconnect(INSTANCE)
                INSTANCE = null
            }
            // Run disconnect callbacks if planned disconnect. TODO: this shouldn't be the final logic
            if (t == null) {
                for (connection in connectionsMap) {
                    val callback = connection.value
                    if (callback != null) callback()
                }
            }
        }

        fun onDisconnect(context: Context, callback: () -> Unit) {
            connectionsMap[context.toString()] = callback
        }

        fun isConnected() : Boolean {
            return INSTANCE != null
        }
    }
}