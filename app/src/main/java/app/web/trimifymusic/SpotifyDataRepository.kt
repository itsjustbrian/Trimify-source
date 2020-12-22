package app.web.trimifymusic

import android.graphics.Bitmap
import androidx.lifecycle.*
import androidx.lifecycle.Observer
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.client.PendingResult
import com.spotify.protocol.types.Empty
import com.spotify.protocol.types.ImageUri
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject
import kotlin.coroutines.resume

private const val SPOTIFY_COMMAND_TIMEOUT: Long = 1000

class SpotifyDataRepository @Inject constructor(
        spotifyPlayerStateSubscription: SpotifyPlayerStateSubscription
) {

    val realtimePlayerState = spotifyPlayerStateSubscription.playerStateStream

    suspend fun play(trackId: String) {
        return runPlayerCommand { it.playerApi.play(trackId) }
    }

    suspend fun pause() {
        return runPlayerCommand { it.playerApi.pause() }
    }

    suspend fun resume() {
        return runPlayerCommand { it.playerApi.resume() }
    }

    suspend fun skipNext() {
        return runPlayerCommand { it.playerApi.skipNext() }
    }

    suspend fun skipPrevious() {
        return runPlayerCommand { it.playerApi.skipPrevious() }
    }

    suspend fun seekTo(position: Long) {
        return runPlayerCommand { it.playerApi.seekTo(position) }
    }

    suspend fun seekRelative(relativePosition: Long) {
        return runPlayerCommand { it.playerApi.seekToRelativePosition(relativePosition) }
    }

    suspend fun switchToLocalDevice() {
        return runPlayerCommand { it.connectApi.connectSwitchToLocalDevice() }
    }

    private var cachedImage: Pair<ImageUri, Bitmap>? = null
    fun getImage(uri: ImageUri) : LiveData<Bitmap?> {
        val cached = cachedImage
        if (cached?.first == uri) return MutableLiveData(cached.second)

        return object: MutableLiveData<Bitmap?>(null) {
            private val mutableLiveData = this
            private var job: Job? = null
            private var succeeded = false

            val observer = Observer<ConnectionStatus> { connectionStatus ->
                if (!succeeded && connectionStatus.connection != null && job?.isActive != false) {
                    job = CoroutineScope(Dispatchers.Default).launch {
                        val image = runDataCommand(connectionStatus.connection, 2000) { it.imagesApi.getImage(uri) }
                        mutableLiveData.postValue(image)
                        if (image != null) {
                            succeeded = true
                            cachedImage = Pair(uri, image)
                        }
                    }
                }
            }

            override fun onActive() {
                super.onActive()
                SpotifyConnection.getStatus().observeForever(observer)
            }

            override fun onInactive() {
                super.onInactive()
                SpotifyConnection.getStatus().removeObserver(observer)
            }
        }
    }

    suspend fun getPlayerState() : PlayerState? {
        val state = runDataCommand(SpotifyConnection.getConnection(),1000) { it.playerApi.playerState }
        return state?.let { PlayerState(it) }
    }

    fun getConnectionStatus() : LiveData<ConnectionStatus> {
        return SpotifyConnection.getStatus()
    }

    private suspend fun runPlayerCommand(timeoutMillis: Long = SPOTIFY_COMMAND_TIMEOUT, f: (SpotifyAppRemote) -> CallResult<Empty>) {
        withTimeoutOrNull(timeoutMillis) {
            runSpotifyCommand(SpotifyConnection.getConnection(), f)
        }
    }

    private suspend fun <T> runDataCommand(spotifyAppRemote: SpotifyAppRemote?, timeoutMillis: Long, f: (SpotifyAppRemote) -> CallResult<T>): T? {
        return withTimeoutOrNull(timeoutMillis) {
            runSpotifyCommand(spotifyAppRemote, f)
        }
    }

    private suspend fun <T> runSpotifyCommand(spotifyAppRemote: SpotifyAppRemote?, f: (SpotifyAppRemote) -> CallResult<T>): T? = suspendCancellableCoroutine { cont ->
        var task: PendingResult<T>? = null
        cont.invokeOnCancellation { task?.cancel() }
        spotifyAppRemote?.run {
            task = f(this).setResultCallback { if (cont.isActive) cont.resume(it) }
                    .setErrorCallback { if (cont.isActive) cont.resume(null) }
        } ?: cont.resume(null)
    }
}