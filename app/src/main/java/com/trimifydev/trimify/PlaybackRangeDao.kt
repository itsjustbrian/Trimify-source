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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(playbackRange: PlaybackRange)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(vararg playbackRanges: PlaybackRange)

    @Delete
    suspend fun delete(playbackRange: PlaybackRange?)
}