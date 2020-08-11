package com.brianprojects.outrobegone

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
class PlaybackRange(@field:ColumnInfo(name = "track_uid")
                    @field:PrimaryKey var trackUID: String,
                    @field:ColumnInfo(name = "start") var start: Int,
                    @field:ColumnInfo(name = "end") var end: Int)