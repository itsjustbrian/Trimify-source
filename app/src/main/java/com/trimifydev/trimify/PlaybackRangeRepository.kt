package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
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

            if (playbackRange != null) {
                start = playbackRange.start
                end = playbackRange.end
            }

            return PlaybackRange(track.uri,
                    start,
                    end,
                    track.name ?: "",
                    track.artist.name ?: "",
                    track.duration,
                    track.imageUri?.raw)
        }

        init {
            var playerState: PlayerState? = null
            var playbackRange: PlaybackRange?

            this.addSource(realtimePlayerState) { newPlayerState ->
                val lastTrackId = playerState?.track?.uri
                val newTrackId = newPlayerState?.track?.uri
                playerState = newPlayerState
                if (newTrackId != lastTrackId) {
                    lastTrackId?.let { this.removeSource(playbackRangeDao.get(lastTrackId)) }
                    newTrackId?.let { this.addSource(playbackRangeDao.get(newTrackId)) { newPlaybackRange ->
                        playbackRange = newPlaybackRange
                        this.value = combine(playerState, playbackRange) }}
                }
            }
        }
    }

    suspend fun insert(playbackRange: PlaybackRange) {
        playbackRangeDao.insert(playbackRange)
    }

    suspend fun delete(playbackRange: PlaybackRange) {
        playbackRangeDao.delete(playbackRange)
    }

    fun getPlaybackRange(id: String): LiveData<PlaybackRange?> {
        return playbackRangeDao.get(id)
    }
}