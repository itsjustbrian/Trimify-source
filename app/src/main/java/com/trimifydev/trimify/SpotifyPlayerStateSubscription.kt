package com.trimifydev.trimify

import androidx.lifecycle.*
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ActivityScoped
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

class SpotifyPlayerStateSubscription @Inject constructor (
        private val spotifyConnection: SpotifyConnection,
) {

    private val playerStateStream = object: MutableLiveData<PlayerState?>() {
        val mutableLiveData = this
        var playerStateSubscription: Subscription<PlayerState?>? = null

        val observer = Observer<ConnectionStatus> { connectionStatus ->
            playerStateSubscription = connectionStatus.connection?.run {
                playerApi.subscribeToPlayerState().setEventCallback(debounce(100, Dispatchers.Main) {
                    mutableLiveData.value = it
                })
            }
        }

        override fun onActive() {
            super.onActive()
            spotifyConnection.getStatus().observeForever(observer)
        }

        override fun onInactive() {
            super.onInactive()
            playerStateSubscription?.cancel()
            spotifyConnection.getStatus().removeObserver(observer)
        }
    }

    fun getPlayerState() : LiveData<PlayerState?> = playerStateStream
}