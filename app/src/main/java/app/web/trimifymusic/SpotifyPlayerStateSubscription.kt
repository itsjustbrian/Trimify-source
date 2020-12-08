package app.web.trimifymusic

import androidx.lifecycle.*
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject

class SpotifyPlayerStateSubscription @Inject constructor() {

    val playerStateStream: LiveData<PlayerState?> = object: MutableLiveData<PlayerState?>() {
        val mutableLiveData = this
        var playerStateSubscription: Subscription<PlayerState?>? = null

        val observer = Observer<ConnectionStatus> { connectionStatus ->
            playerStateSubscription = connectionStatus.connection?.run {
                playerApi.subscribeToPlayerState().setEventCallback {
                    if (stateIsValid(it)) mutableLiveData.value = it
                }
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

    private fun stateIsValid(playerState: PlayerState?) : Boolean {
        return playerState?.track != null &&
                playerState.playbackPosition >= 0 &&
                playerState.playbackPosition <= playerState.track.duration &&
                playerState.track.duration > 0
    }
}