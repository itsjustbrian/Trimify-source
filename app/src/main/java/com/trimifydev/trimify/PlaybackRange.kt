package com.trimifydev.trimify

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity
data class PlaybackRange(@field:ColumnInfo(name = "track_uid")
                    @field:PrimaryKey var trackUID: String,
                    @field:ColumnInfo(name = "start") var start: Long,
                    @field:ColumnInfo(name = "end") var end: Long,
                    @field:ColumnInfo(name = "skip", defaultValue = "0") var skip: Boolean,
                    @field:ColumnInfo(name = "name") var name: String,
                    @field:ColumnInfo(name = "artist") var artist: String,
                    @field:ColumnInfo(name = "duration") var duration: Long,
                    @field:ColumnInfo(name = "imageUri") var imageUri: String?) : Serializable