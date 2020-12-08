package app.web.trimifymusic

import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.Track

data class PlayerStateView(
    val isPaused: Boolean,
    val playbackPosition: Float,
    val trackDuration: Float,
    val playbackPositionFormatted: String?,
    val trackDurationFormatted: String?) {

    constructor(playerState: PlayerState?) : this(
            isPaused = playerState?.isPaused ?: true,
            playbackPosition = playerState?.playbackPosition?.toFloat() ?: 0F,
            trackDuration = playerState?.track?.duration?.toFloat() ?: MIN_SONG_LENGTH_MS.toFloat(),
            playbackPositionFormatted = playerState?.playbackPosition?.let { formatTime(it) },
            trackDurationFormatted = playerState?.track?.duration?.let { formatTime(it) }
    )
}