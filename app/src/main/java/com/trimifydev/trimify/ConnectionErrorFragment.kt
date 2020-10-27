package com.trimifydev.trimify

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.spotify.android.appremote.api.error.*
import com.spotify.protocol.error.SpotifyAppRemoteException
import timber.log.Timber

class ConnectionErrorFragment : Fragment() {

    private val viewModel: PlaybackRangeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_connection_error, container, false)

        val errorMessage: TextView = view.findViewById(R.id.welcome_message)
        val reconnectButton: Button = view.findViewById(R.id.reconnect_button)

        reconnectButton.setOnClickListener {
            viewModel.connectToSpotify()
        }

        viewModel.getConnectionStatus().observe(viewLifecycleOwner) {
            if (it.connection != null) findNavController().navigate(R.id.action_connectionErrorFragment_to_editPlaybackRangeFragment)
            else if (it.error != null) errorMessage.text = getErrorMessage(it.error)
        }

        return view
    }

    private fun getErrorMessage(error: SpotifyAppRemoteException) : String {
        return when (error) {
            is CouldNotFindSpotifyApp -> getString(R.string.could_not_spotify_app_error_message)
            is NotLoggedInException -> getString(R.string.spotify_logged_out_error_message)
            is UserNotAuthorizedException -> getString(R.string.spotify_user_auth_error_message)
            is UnsupportedFeatureVersionException -> getString(R.string.spotify_connect_unsupported_error_message)
            is OfflineModeException -> getString(R.string.spotify_offline_error_message)
            is SpotifyRemoteServiceException -> getString(R.string.unexpected_spotify_error_message)
            is AuthenticationFailedException -> getString(R.string.unexpected_spotify_error_message)
            else -> getString(R.string.unexpected_spotify_error_message)
        }
    }
}