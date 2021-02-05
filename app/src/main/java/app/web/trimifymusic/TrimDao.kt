package app.web.trimifymusic

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query

@Dao
abstract class TrimDao : BaseDao<Trim> {

    @Query("SELECT * FROM trim WHERE track_id = :trackId LIMIT 1")
    abstract fun get(trackId: String): LiveData<Trim?>

    @Query("SELECT * FROM trim WHERE track_id = :trackId LIMIT 1")
    abstract suspend fun getOnce(trackId: String): Trim?

    @Query("SELECT * FROM trim")
    abstract fun getAll(): LiveData<List<Trim>>

    @Query("SELECT COUNT(track_id) FROM trim")
    abstract suspend fun count(): Int

    @Query("SELECT * FROM trim LIMIT 1")
    abstract suspend fun getOne(): Trim?

    @Query("DELETE FROM trim WHERE track_id IN (:trimIds)")
    abstract suspend fun delete(trimIds: List<String>)

    suspend fun deleteOne() {
        getOne()?.let { delete(it) }
    }
}