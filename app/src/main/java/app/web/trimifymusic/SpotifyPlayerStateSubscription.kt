package app.web.trimifymusic

import androidx.lifecycle.*
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import javax.inject.Inject

class SpotifyPlayerStateSubscription @Inject constructor() {

    val playerStateStream: LiveData<app.web.trimifymusic.PlayerState?> = object: MutableLiveData<app.web.trimifymusic.PlayerState?>() {
        val mutableLiveData = this
        var playerStateSubscription: Subscription<PlayerState?>? = null

        val observer = Observer<ConnectionStatus> { connectionStatus ->
            playerStateSubscription = connectionStatus.connection?.run {
                playerApi.subscribeToPlayerState().setEventCallback(debounce(100) {
                    val state = PlayerState(it)
                    if (stateIsValid(state)) mutableLiveData.value = state
                })
            }
        }

        override fun onActive() {
            super.onActive()
            SpotifyConnection.getStatus().observeForever(observer)
        }

        override fun onInactive() {
            super.onInactive()
            playerStateSubscription?.cancel()
            SpotifyConnection.getStatus().removeObserver(observer)
        }
    }

    private fun stateIsValid(playerState: app.web.trimifymusic.PlayerState?) : Boolean {
        return playerState?.track != null &&
                playerState.playbackPosition >= 0 &&
                playerState.playbackPosition <= playerState.track.duration &&
                playerState.track.duration > 0
    }
}