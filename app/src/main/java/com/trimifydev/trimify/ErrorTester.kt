package com.trimifydev.trimify

import com.spotify.android.appremote.api.error.*

fun couldNotFindSpotifyApp() = SpotifyConnection.deliverError(CouldNotFindSpotifyApp())
fun notLoggedInException() = SpotifyConnection.deliverError(NotLoggedInException("", Throwable()))
fun authenticationFailedException() = SpotifyConnection.deliverError(AuthenticationFailedException("", Throwable()))
fun userNotAuthorizedException() = SpotifyConnection.deliverError(UserNotAuthorizedException("", Throwable()))
fun unsupportedFeatureVersionException() = SpotifyConnection.deliverError(UnsupportedFeatureVersionException("", Throwable()))
fun offlineModeException() = SpotifyConnection.deliverError(OfflineModeException("", Throwable()))
fun spotifyDisconnectedException() = SpotifyConnection.deliverError(SpotifyDisconnectedException())
fun spotifyConnectionTerminatedException() = SpotifyConnection.deliverError(SpotifyConnectionTerminatedException())
fun spotifyRemoteServiceException() = SpotifyConnection.deliverError(SpotifyRemoteServiceException("", Throwable()))


