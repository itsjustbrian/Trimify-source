package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.lifecycle.LifecycleOwner
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.types.Empty
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.resume

class SpotifyDataRepository @Inject constructor(
        spotifyConnection: SpotifyConnection,
        lifecycleOwner: LifecycleOwner
) {

    private var spotifyAppRemote: SpotifyAppRemote? = null

    init {
        spotifyConnection.getStatus().observe(lifecycleOwner) {
            spotifyAppRemote = it.connection
        }
    }

    suspend fun skipNext() {
        return runPlayerCommand(5000) { it.playerApi.skipNext() }
    }

    suspend fun seekTo(position: Long) {
        return runPlayerCommand(5000) { it.playerApi.seekTo(position) }
    }

    suspend fun getImage(uri: ImageUri) : Bitmap? {
        return runDataCommand(2000) { it.imagesApi.getImage(uri) }
    }

    suspend fun getPlayerState() : PlayerState? {
        return runDataCommand(1000) { it.playerApi.playerState }
    }

    private suspend fun runPlayerCommand(timeoutMillis: Long, f: (SpotifyAppRemote) -> CallResult<Empty>) {
        return withTimeout(timeoutMillis) {
            suspendCancellableCoroutine { cont ->
                spotifyAppRemote?.run {
                    f(this).setResultCallback { cont.resume(Unit) }
                            .setErrorCallback { throw SpotifyDisconnectedException() }
                } ?: throw SpotifyDisconnectedException()
            }
        }
    }

    private suspend fun <T> runDataCommand(timeoutMillis: Long, f: (SpotifyAppRemote) -> CallResult<T>): T? {
        return withTimeoutOrNull(timeoutMillis) {
            suspendCancellableCoroutine { cont ->
                spotifyAppRemote?.run {
                    f(this).setResultCallback { if (cont.isActive) cont.resume(it) }
                            .setErrorCallback { if (cont.isActive) cont.resume(null) }
                } ?: cont.resume(null)
            }
        }
    }
}