package app.web.trimifymusic

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Transformations
import com.spotify.protocol.types.PlayerState
import javax.inject.Inject

class PlaybackRangeRepository @Inject constructor(
    private val playbackRangeDao: PlaybackRangeDao,
    playerStateSubscription: SpotifyPlayerStateSubscription
) {
    val allPlaybackRanges: LiveData<List<PlaybackRange>> = playbackRangeDao.getAll()

    private val realtimePlayerState = playerStateSubscription.playerStateStream
    val realtimePlaybackRange = object : MediatorLiveData<PlaybackRange?>() {
        fun combine(playerState: PlayerState?, playbackRange: PlaybackRange?) : PlaybackRange? {
            if (playerState?.track == null) return null

            val track = playerState.track
            val combinedPlaybackRange = PlaybackRange(track)

            if (playbackRange != null) {
                combinedPlaybackRange.start = playbackRange.start
                combinedPlaybackRange.end = playbackRange.end
                combinedPlaybackRange.skip = playbackRange.skip
            }

            return combinedPlaybackRange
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

    suspend fun count() : Int {
        return playbackRangeDao.count()
    }

    fun upsert(playbackRange: PlaybackRange) {
        playbackRangeDao.upsert(playbackRange)
    }

    suspend fun delete(playbackRange: PlaybackRange) {
        playbackRangeDao.delete(playbackRange)
    }
}