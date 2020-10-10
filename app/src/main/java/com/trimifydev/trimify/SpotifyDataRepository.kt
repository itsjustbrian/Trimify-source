package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.lifecycle.LifecycleOwner
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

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
        runSpotifyCommand { it.playerApi.skipNext() }
    }

    suspend fun seekTo(position: Long) {
        runSpotifyCommand { it.playerApi.seekTo(position) }
    }

    suspend fun getImage(uri: ImageUri) : Bitmap? {
        return runSpotifyCommand { it.imagesApi.getImage(uri) }
    }

    suspend fun getPlayerState() : PlayerState? {
        return runSpotifyCommand { it.playerApi.playerState }
    }

    private suspend fun <T> runSpotifyCommand(f: (SpotifyAppRemote) -> CallResult<T>) = suspendCoroutine<T?> { cont ->
        val spotifyAppRemote = this.spotifyAppRemote
        if (spotifyAppRemote != null) {
            f(spotifyAppRemote).setResultCallback {
                cont.resume(it)
            }
        } else cont.resume(null)
    }
}