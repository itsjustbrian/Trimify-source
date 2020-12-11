package app.web.trimifymusic

import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.Track

data class PlayerState(
        val isPaused: Boolean,
        val playbackPosition: Long,
        val track: Track?
) {
    constructor(playerState: PlayerState) : this(
            isPaused = playerState.isPaused,
            playbackPosition = if (playerState.playbackPosition < 0) 0 else playerState.playbackPosition,
            track = playerState.track
    )
}