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
            playbackPosition = fixPlaybackPosition(playerState),
            track = playerState.track
    )

    companion object {
        private fun fixPlaybackPosition(playerState: PlayerState): Long {
            val position = playerState.playbackPosition
            val duration = playerState.track?.duration
            return if (position < 0) 0
                else if (duration != null && position > duration) duration
                else position
        }
    }
}