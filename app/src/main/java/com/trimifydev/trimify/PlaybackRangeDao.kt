package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import androidx.room.*

@Dao
interface PlaybackRangeDao {

    @Query("SELECT * FROM playbackrange WHERE track_uid = :trackUID LIMIT 1")
    fun get(trackUID: String): LiveData<PlaybackRange?>

    @Query("SELECT * FROM playbackrange WHERE track_uid = :trackUID LIMIT 1")
    suspend fun getOnce(trackUID: String): PlaybackRange?

    @Query("SELECT * FROM playbackrange")
    fun getAll(): LiveData<List<PlaybackRange>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insert(playbackRange: PlaybackRange): Long

    @Update(onConflict = OnConflictStrategy.REPLACE)
    fun update(playbackRange: PlaybackRange)

    @Transaction
    fun upsert(playbackRange: PlaybackRange) {
        val id = insert(playbackRange)
        if (id == -1L) {
            update(playbackRange)
        }
    }

    @Delete
    suspend fun delete(playbackRange: PlaybackRange?)
}