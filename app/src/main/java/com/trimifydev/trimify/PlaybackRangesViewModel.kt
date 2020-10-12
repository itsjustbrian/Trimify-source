package com.trimifydev.trimify

import androidx.hilt.lifecycle.ViewModelInject
import androidx.lifecycle.ViewModel

class PlaybackRangesViewModel @ViewModelInject constructor(
        playbackRangeRepository: PlaybackRangeRepository,
        spotifyConnection: SpotifyConnection
) : ViewModel() {

    val allPlaybackRanges = playbackRangeRepository.allPlaybackRanges
}