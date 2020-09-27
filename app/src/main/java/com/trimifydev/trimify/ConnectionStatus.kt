package com.trimifydev.trimify

import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.error.SpotifyAppRemoteException

sealed class ConnectionStatus(
        val connection: SpotifyAppRemote? = null,
        val error: SpotifyAppRemoteException? = null
) {
    class Connected(connection: SpotifyAppRemote) : ConnectionStatus(connection)
    class Connecting(connection: SpotifyAppRemote? = null) : ConnectionStatus(connection)
    class Disconnected(connection: SpotifyAppRemote? = null) : ConnectionStatus(connection)
    class Error(error: SpotifyAppRemoteException, connection: SpotifyAppRemote? = null) : ConnectionStatus(connection, error)
}