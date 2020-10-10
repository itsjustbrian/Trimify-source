package com.trimifydev.trimify

import androidx.lifecycle.LiveData
import javax.inject.Inject

class PlaybackRangeRepository @Inject constructor(
    private val playbackRangeDao: PlaybackRangeDao
) {
    val allPlaybackRanges: LiveData<List<PlaybackRange>> = playbackRangeDao.getAll()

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