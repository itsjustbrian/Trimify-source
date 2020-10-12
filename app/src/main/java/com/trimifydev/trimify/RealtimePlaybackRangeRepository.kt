package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import com.spotify.protocol.types.PlayerState
import dagger.hilt.android.scopes.ActivityRetainedScoped
import dagger.hilt.android.scopes.ActivityScoped
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

class RealtimePlaybackRangeRepository @Inject constructor(
        private val playbackRangeDao: PlaybackRangeDao,
        playerStateSubscription: SpotifyPlayerStateSubscription
) {
    private val realtimePlayerState = playerStateSubscription.getPlayerState()
    private var livePlaybackRange = MediatorLiveData<PlaybackRange?>()
    private val realtimePlaybackRange = MediatorLiveData<PlaybackRange?>()

    init {
        var playerState: PlayerState? = null
        var playbackRange: PlaybackRange?
        realtimePlaybackRange.addSource(realtimePlayerState) { newPlayerState ->
            val currentTrackId = playerState?.track?.uri
            val newTrackId = newPlayerState?.track?.uri
            playerState = newPlayerState
            if (currentTrackId != newTrackId) {
                currentTrackId?.let { livePlaybackRange.removeSource(playbackRangeDao.get(currentTrackId)) }
                newTrackId?.let {
                    livePlaybackRange.addSource(playbackRangeDao.get(newTrackId)) {
                        livePlaybackRange.value = it
                    }
                }
            }
        }

        realtimePlaybackRange.addSource(livePlaybackRange) {
            playbackRange = it
            realtimePlaybackRange.value = combine(playerState, playbackRange)
        }
    }

    private fun combine(playerState: PlayerState?, playbackRange: PlaybackRange?) : PlaybackRange? {
        if (playerState == null) return null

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
                track.name,
                track.artist.name,
                track.duration,
                track.imageUri.raw)
    }

    fun getRealtimePlaybackRange() : LiveData<PlaybackRange?> {
        return realtimePlaybackRange
    }
}