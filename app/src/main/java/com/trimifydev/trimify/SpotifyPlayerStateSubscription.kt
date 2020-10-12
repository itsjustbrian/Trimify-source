package com.trimifydev.trimify

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ActivityScoped
import kotlinx.coroutines.Dispatchers
import timber.log.Timber
import javax.inject.Inject

class SpotifyPlayerStateSubscription @Inject constructor (
        spotifyConnection: SpotifyConnection,
        lifecycleOwner: LifecycleOwner
) {

    private val playerStateStream = MutableLiveData<PlayerState?>()
    private var playerStateSubscription: Subscription<PlayerState?>? = null

    init {
        val subsciptionCallback = debounce<PlayerState?>(100, Dispatchers.Default) {
            playerStateStream.postValue(it)
        }

        spotifyConnection.getStatus().observe(lifecycleOwner, {
            Timber.d("$it")
            playerStateSubscription = it.connection?.playerApi?.subscribeToPlayerState()
            playerStateSubscription?.setEventCallback(subsciptionCallback)
        })
    }

    fun getPlayerState() = playerStateStream
}