package com.trimifydev.trimify

import android.app.Activity
import android.graphics.Bitmap
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class PlayerStateSubscription @Inject constructor (
        spotifyConnection: SpotifyConnection,
        lifecycleOwner: LifecycleOwner
) {
    private val playerStateStream = MutableLiveData<PlayerState>()
    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var playerStateSubscription: Subscription<PlayerState>? = null

    init {
        spotifyConnection.getStatus().observe(lifecycleOwner, {
            spotifyAppRemote = it.connection
            if (it.connection != null) {
                playerStateSubscription = it.connection.playerApi.subscribeToPlayerState()
                playerStateSubscription?.setEventCallback { playerState ->
                    playerStateStream.postValue(playerState)
                }
            }
        })
    }

    fun getPlayerState() = playerStateStream

    // TODO maybe move to different class
    suspend fun getImage(uri: ImageUri) : Bitmap? = suspendCoroutine { cont ->
        val spotifyAppRemote = this.spotifyAppRemote
        if (spotifyAppRemote != null) {
            val getImage = spotifyAppRemote.imagesApi.getImage(uri)
            getImage.setResultCallback { cont.resume(it) }
            getImage.setErrorCallback { cont.resume(null) }
        } else cont.resume(null)
    }
}