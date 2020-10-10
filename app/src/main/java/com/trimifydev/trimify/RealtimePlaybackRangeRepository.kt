package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import kotlinx.coroutines.*
import timber.log.Timber
import javax.inject.Inject

class RealtimePlaybackRangeRepository @Inject constructor(
        private val playbackRangeDao: PlaybackRangeDao,
        playerStateSubscription: SpotifyPlayerStateSubscription
) {
    private val realtimePlaybackRange = MediatorLiveData<PlaybackRange>()

    init {
        var job: Job? = null
        realtimePlaybackRange.addSource(playerStateSubscription.getPlayerState()) {
            if (job?.isActive == true) job?.cancel()
            job = CoroutineScope(Dispatchers.IO).launch {
                val track = it.track
                if (track == null || realtimePlaybackRange.value?.trackUID == track.uri) return@launch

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

    fun getRealtimePlaybackRange() : LiveData<PlaybackRange> {
        return realtimePlaybackRange
    }
}