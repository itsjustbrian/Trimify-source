package com.trimifydev.trimify

import android.graphics.Bitmap
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import com.spotify.protocol.types.ImageUri
import dagger.hilt.DefineComponent
import dagger.hilt.android.components.ApplicationComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

class PlaybackRangeRepository @Inject constructor(
    private val playbackRangeDao: PlaybackRangeDao,
    private val playerStateSubscription: PlayerStateSubscription
) {
    val allPlaybackRanges: LiveData<List<PlaybackRange>> = playbackRangeDao.getAll()
    private val realtimePlaybackRange = MediatorLiveData<PlaybackRange>()

    init {
        realtimePlaybackRange.addSource(playerStateSubscription.getPlayerState()) {
            val track = it.track
            Timber.d("$track")
            if (track == null || realtimePlaybackRange.value?.trackUID == track.uri) return@addSource

            CoroutineScope(Dispatchers.IO).launch {
                val dbPlaybackRange = playbackRangeDao.get(track.uri)
                var start: Long = 0
                var end: Long = track.duration

                if (dbPlaybackRange != null) {
                    start = dbPlaybackRange.start
                    end = dbPlaybackRange.end
                }

                realtimePlaybackRange.postValue(PlaybackRange(track.uri,
                        start,
                        end,
                        track.name,
                        track.artist.name,
                        track.duration,
                        track.imageUri.raw))
            }
        }
    }

    suspend fun insert(playbackRange: PlaybackRange) {
        playbackRangeDao.insert(playbackRange)
    }

    suspend fun delete(playbackRange: PlaybackRange) {
        playbackRangeDao.delete(playbackRange)
    }

    suspend fun getPlaybackRange(id: String): PlaybackRange? {
        return playbackRangeDao.get(id)
    }

    suspend fun getImage(uri: ImageUri) : Bitmap? {
        return playerStateSubscription.getImage(uri)
    }

    fun getRealtimePlaybackRange() : LiveData<PlaybackRange> {
        return realtimePlaybackRange
    }
}