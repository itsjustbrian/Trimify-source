package com.brianprojects.outrobegone;

import java.util.List;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface PlaybackRangeDao {

    @Query("SELECT * FROM playbackrange WHERE track_uid = :trackUID")
    PlaybackRange get(String trackUID);

    @Query("SELECT * FROM playbackrange")
    List<PlaybackRange> getAll();

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(PlaybackRange playbackRange);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(PlaybackRange... playbackRanges);

    @Delete
    void delete(PlaybackRange playbackRange);
}
