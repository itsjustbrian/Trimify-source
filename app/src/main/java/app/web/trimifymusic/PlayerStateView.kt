package app.web.trimifymusic

import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.Track

class PlayerStateView(playerState: PlayerState) {

    var playbackPosition = playerState.playbackPosition
    var isPaused = playerState.isPaused
    var track = playerState.track

    inner class TrackView(track: Track) {
        var duration = track.duration
    }
}