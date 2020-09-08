package com.brianprojects.trimify

import android.content.Context
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class SpotifyAppRemoteSingleton {

    companion object {
        // Singleton allows only one connection
        @Volatile
        private var INSTANCE: SpotifyAppRemote? = null

        suspend fun getConnection(context: Context): SpotifyAppRemote? = suspendCancellableCoroutine { cont ->
            val tempInstance = INSTANCE
            if (tempInstance != null) {
                cont.resume(tempInstance)
                return@suspendCancellableCoroutine
            }
            synchronized(this) {
                val connectionParams = ConnectionParams.Builder(CLIENT_ID)
                        .setRedirectUri(REDIRECT_URI)
                        .showAuthView(true)
                        .build()
                SpotifyAppRemote.disconnect(INSTANCE)
                SpotifyAppRemote.connect(context.applicationContext, connectionParams,
                        object : Connector.ConnectionListener {
                            override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                                INSTANCE = spotifyAppRemote
                                cont.resume(spotifyAppRemote)
                                println("Service Connected! Yay!")
                            }

                            override fun onFailure(throwable: Throwable) {
                                println("Error with connection: ${throwable.message}")
                                INSTANCE = null
                                if (cont.isActive) {
                                    cont.resume(null)
                                }
                            }
                        })
            }
        }

        fun disconnect() {
            if (INSTANCE != null) {
                SpotifyAppRemote.disconnect(INSTANCE)
                INSTANCE = null
            }
        }

        fun isConnected() : Boolean {
            return INSTANCE != null
        }
    }
}