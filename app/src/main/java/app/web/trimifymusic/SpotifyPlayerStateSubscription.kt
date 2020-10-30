package app.web.trimifymusic

import androidx.lifecycle.*
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.Dispatchers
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