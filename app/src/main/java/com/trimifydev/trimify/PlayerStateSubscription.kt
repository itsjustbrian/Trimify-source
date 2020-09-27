package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import javax.inject.Inject

class PlayerStateSubscription @Inject constructor (
        lifecycleOwner: LifecycleOwner
) {
    private val spotifyAppRemoteSingleton = SpotifyAppRemoteSingleton(lifecycleOwner)
    private val playerStateStream = MutableLiveData<PlayerState>()
    private var spotifyAppRemote: SpotifyAppRemote? = null
    private var playerStateSubscription: Subscription<PlayerState>? = null

    init {
        spotifyAppRemoteSingleton.getConnection().observe(lifecycleOwner, Observer {
            spotifyAppRemote = it.connection
            if (it.connection != null) {
                playerStateSubscription = it.connection.playerApi.subscribeToPlayerState()
                playerStateSubscription?.setEventCallback { playerState ->
                    playerStateStream.postValue(playerState)
                }
            } else playerStateSubscription?.cancel()
        })
    }

    fun getPlayerState() = playerStateStream

    // TODO error handling. maybe move to different class
    fun getImage(uri: ImageUri) : LiveData<Bitmap?> {
        val image = MutableLiveData<Bitmap?>()
        val spotifyAppRemote = this.spotifyAppRemote
        if (spotifyAppRemote != null)
            spotifyAppRemote.imagesApi.getImage(uri).setResultCallback {
                image.value = it
            }
        else image.value = null
        return image
    }
}