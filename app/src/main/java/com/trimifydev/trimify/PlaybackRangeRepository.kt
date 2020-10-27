package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Transformations
import com.spotify.protocol.types.PlayerState
import timber.log.Timber
import javax.inject.Inject

class PlaybackRangeRepository @Inject constructor(
    private val playbackRangeDao: PlaybackRangeDao,
    playerStateSubscription: SpotifyPlayerStateSubscription
) {
    val allPlaybackRanges: LiveData<List<PlaybackRange>> = playbackRangeDao.getAll()

    private val realtimePlayerState = playerStateSubscription.getPlayerState()
    val realtimePlaybackRange = object : MediatorLiveData<PlaybackRange?>() {
        fun combine(playerState: PlayerState?, playbackRange: PlaybackRange?) : PlaybackRange? {
            if (playerState?.track == null) return null

            val track = playerState.track
            var start: Long = 0
            var end: Long = track.duration
            var skipped = false

            if (playbackRange != null) {
                start = playbackRange.start
                end = playbackRange.end
                skipped = playbackRange.skip
            }

            return PlaybackRange(track.uri,
                    start,
                    end,
                    skipped,
                    track.name ?: "",
                    track.artist.name ?: "",
                    track.duration,
                    track.imageUri?.raw)
        }

        init {
            var playerState: PlayerState? = null

            val currentTrackId = Transformations.map(realtimePlayerState) {
                playerState = it
                it?.track?.uri
            }

            val currentPlaybackRange = Transformations.switchMap(currentTrackId) {
               it?.let { playbackRangeDao.get(it) } ?: MutableLiveData(null)
            }

            this.addSource(currentPlaybackRange) {
                this.value = combine(playerState, it)
            }
        }

        override fun onActive() {
            super.onActive()
            this.value = null
        }
    }

    fun get(id: String) : LiveData<PlaybackRange?> {
        return playbackRangeDao.get(id)
    }

    fun upsert(playbackRange: PlaybackRange) {
        playbackRangeDao.upsert(playbackRange)
    }

    suspend fun delete(playbackRange: PlaybackRange) {
        playbackRangeDao.delete(playbackRange)
    }
}