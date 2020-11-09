package app.web.trimifymusic

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Query

@Dao
abstract class PlaybackRangeDao : BaseDao<PlaybackRange> {

    @Query("SELECT * FROM playbackrange WHERE track_id = :trackId LIMIT 1")
    abstract fun get(trackId: String): LiveData<PlaybackRange?>

    @Query("SELECT * FROM playbackrange WHERE track_id = :trackId LIMIT 1")
    abstract suspend fun getOnce(trackId: String): PlaybackRange?

    @Query("SELECT * FROM playbackrange")
    abstract fun getAll(): LiveData<List<PlaybackRange>>

    @Query("SELECT COUNT(track_id) FROM playbackrange")
    abstract suspend fun count(): Int
}