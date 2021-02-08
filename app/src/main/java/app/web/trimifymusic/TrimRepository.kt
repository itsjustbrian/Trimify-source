package app.web.trimifymusic

import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Transformations
import javax.inject.Inject

const val MIN_TRIM_RANGE_SEPARATION_MS = 1000L // 1 second
const val MIN_SONG_LENGTH_MS = 5000L // 5 seconds

class TrimRepository @Inject constructor(
        private val trimDao: TrimDao,
        playerStateSubscription: SpotifyPlayerStateSubscription
) {
    val allTrims: LiveData<List<Trim>> = trimDao.getAll()

    private val realtimePlayerState = playerStateSubscription.playerStateStream
    val realtimeTrim = object : MediatorLiveData<Trim?>() {
        fun combine(playerState: PlayerState?, trim: Trim?) : Trim? {
            if (playerState?.track == null) return null

            val track = playerState.track
            val combinedTrim = Trim(track)

            if (trim != null) {
                combinedTrim.start = trim.start
                if (trim.end > track.duration) trim.end = track.duration
                combinedTrim.end = trim.end
                combinedTrim.skip = trim.skip
            }

            return if (trimIsValid(combinedTrim)) combinedTrim else null
        }

        init {
            var playerState: PlayerState? = null

            val currentTrackId = Transformations.map(realtimePlayerState) {
                playerState = it
                it?.track?.uri
            }

            val currentTrim = Transformations.switchMap(currentTrackId) {
               it?.let { trimDao.get(it) } ?: MutableLiveData(null)
            }

            this.addSource(currentTrim) {
                this.value = combine(playerState, it)
            }
        }

        override fun onActive() {
            super.onActive()
            this.value = null
        }
    }

    private fun trimIsValid(trim: Trim) : Boolean {
        return trim.start >= 0 && trim.start < trim.end && trim.end <= trim.duration
    }

    fun get(id: String) : LiveData<Trim?> {
        return trimDao.get(id)
    }

    suspend fun getOnce(id: String) : Trim? {
        return trimDao.getOnce(id)
    }

    suspend fun count() : Int {
        return trimDao.count()
    }

    fun liveCount() : LiveData<Int> {
        return trimDao.liveCount()
    }

    fun upsert(trim: Trim) {
        trimDao.upsert(trim)
    }

    suspend fun delete(trim: Trim) {
        trimDao.delete(trim)
    }

    suspend fun delete(trimIds: List<String>) {
        trimDao.delete(trimIds)
    }
}