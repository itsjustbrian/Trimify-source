package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.lifecycle.*
import androidx.lifecycle.Observer
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.SpotifyDisconnectedException
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.Empty
import com.spotify.protocol.types.ImageUri
import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.VolumeState
import kotlinx.coroutines.*
import timber.log.Timber
import java.util.*
import javax.inject.Inject
import kotlin.coroutines.resume

class SpotifyDataRepository @Inject constructor(
        private val spotifyConnection: SpotifyConnection,
) {

    suspend fun pause() {
        return runPlayerCommand(4000) { it.playerApi.pause() }
    }

    suspend fun resume() {
        return runPlayerCommand(4000) { it.playerApi.resume() }
    }

    suspend fun skipNext() {
        return runPlayerCommand( 4000) { it.playerApi.skipNext() }
    }

    suspend fun seekTo(position: Long) {
        return runPlayerCommand( 4000) { it.playerApi.seekTo(position) }
    }

    val volumeState = object: MutableLiveData<VolumeState>() {
        val mutableLiveData = this
        var playerStateSubscription: Subscription<VolumeState>? = null

        val observer = Observer<ConnectionStatus> { connectionStatus ->
            playerStateSubscription = connectionStatus.connection?.run {
                spotifyConnection.getConnection()?.run { connectApi.subscribeToVolumeState().setEventCallback {
                    mutableLiveData.value = it
                }}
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

    fun getImage(uri: ImageUri) : LiveData<Bitmap?> {
        return object: MutableLiveData<Bitmap?>() {
            private val mutableLiveData = this
            private var job: Job? = null
            private var succeeded = false

            val observer = Observer<ConnectionStatus> { connectionStatus ->
                if (!succeeded && connectionStatus.connection != null && job?.isActive != false) {
                    job = CoroutineScope(Dispatchers.Default).launch {
                        val image = runDataCommand(connectionStatus.connection, 2000) { it.imagesApi.getImage(uri) }
                        mutableLiveData.postValue(image)
                        if (image != null) succeeded = true
                    }
                }
            }

            override fun onActive() {
                super.onActive()
                spotifyConnection.getStatus().observeForever(observer)
            }

            override fun onInactive() {
                super.onInactive()
                spotifyConnection.getStatus().removeObserver(observer)
            }
        }
    }

    suspend fun getPlayerState() : PlayerState? {
        return runDataCommand(spotifyConnection.getConnection(),1000) { it.playerApi.playerState }
    }

    private suspend fun runPlayerCommand(timeoutMillis: Long, f: (SpotifyAppRemote) -> CallResult<Empty>) {
        return withTimeout(timeoutMillis) {
            runSpotifyCommand(spotifyConnection.getConnection(), f)
        }
    }

    private suspend fun <T> runDataCommand(spotifyAppRemote: SpotifyAppRemote?, timeoutMillis: Long, f: (SpotifyAppRemote) -> CallResult<T>): T? {
        return withTimeoutOrNull(timeoutMillis) {
            runSpotifyCommand(spotifyAppRemote, f)
        }
    }

    private suspend fun <T> runSpotifyCommand(spotifyAppRemote: SpotifyAppRemote?, f: (SpotifyAppRemote) -> CallResult<T>): T? = suspendCancellableCoroutine { cont ->
        spotifyAppRemote?.run {
            f(this).setResultCallback { if (cont.isActive) cont.resume(it) }
                    .setErrorCallback { if (cont.isActive) cont.resume(null) }
        } ?: cont.resume(null)
    }
}