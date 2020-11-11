package app.web.trimifymusic

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.Track
import java.io.Serializable

@Entity
data class PlaybackRange(@ColumnInfo(name = "track_id") @PrimaryKey val trackId: String,
                         var start: Long,
                         var end: Long,
                         @ColumnInfo(defaultValue = "0") var skip: Boolean,
                         val name: String?,
                         val artist: String?,
                         val duration: Long,
                         @ColumnInfo(name = "image_uri") val imageUri: String?) : Serializable {

    constructor(track: Track) : this(trackId = track.uri,
            start = 0,
            end = track.duration,
            skip = false,
            name = track.name,
            artist = track.artist?.name,
            duration = track.duration,
            imageUri = track.imageUri?.raw)
}

data class TrackInfo(val name: String?, val artist: String?)