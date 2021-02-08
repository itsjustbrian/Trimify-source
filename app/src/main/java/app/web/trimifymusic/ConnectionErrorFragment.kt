package app.web.trimifymusic

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import com.spotify.android.appremote.api.error.*
import com.spotify.protocol.error.SpotifyAppRemoteException

class ConnectionErrorFragment : Fragment() {

    private val viewModel: TrimViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.connection_error_fragment, container, false)
        val navController = findNavController()

        val errorTitle: TextView = view.findViewById(R.id.errorTitle)
        val errorMessage: TextView = view.findViewById(R.id.errorMessage)
        val reconnectButton: Button = view.findViewById(R.id.reconnect_button)
        val reconnectProgress: ProgressBar = view.findViewById(R.id.reconnectProgress)

        reconnectButton.setOnClickListener {
            context?.let { viewModel.forceConnect(it) }
        }

        viewModel.getConnectionStatus().observe(viewLifecycleOwner) {
            if (it is ConnectionStatus.Connected) navController.navigate(R.id.action_connectionErrorFragment_to_editTrimFragment)
            else if (it.error != null) {
                errorTitle.text = getErrorTitle(it.error)
                errorMessage.text = getErrorMessage(it.error)
            }
            if (it is ConnectionStatus.Connecting) {
                reconnectProgress.visibility = View.VISIBLE
                reconnectButton.visibility = View.INVISIBLE
            } else {
                reconnectProgress.visibility = View.INVISIBLE
                reconnectButton.visibility = View.VISIBLE
            }
        }

        return view
    }

    private fun getErrorTitle(error: SpotifyAppRemoteException) : String {
        return when (error) {
            is CouldNotFindSpotifyApp -> getString(R.string.could_not_find_spotify_app_error_title)
            is NotLoggedInException -> getString(R.string.spotify_logged_out_error_title)
            is UserNotAuthorizedException -> getString(R.string.spotify_user_auth_error_title)
            is UnsupportedFeatureVersionException -> getString(R.string.spotify_connect_unsupported_error_title)
            is OfflineModeException -> getString(R.string.spotify_offline_error_title)
            is AuthenticationFailedException -> getString(R.string.spotify_authentication_error_title)
            is SpotifyRemoteServiceException -> getString(R.string.unexpected_spotify_error_title)
            else -> getString(R.string.unexpected_spotify_error_title)
        }
    }

    private fun getErrorMessage(error: SpotifyAppRemoteException) : String {
        return when (error) {
            is CouldNotFindSpotifyApp -> getString(R.string.could_not_find_spotify_app_error_message)
            is NotLoggedInException -> getString(R.string.spotify_logged_out_error_message)
            is UserNotAuthorizedException -> getString(R.string.spotify_user_auth_error_message)
            is UnsupportedFeatureVersionException -> getString(R.string.spotify_connect_unsupported_error_message)
            is OfflineModeException -> getString(R.string.spotify_offline_error_message)
            is AuthenticationFailedException -> getRawErrorMessage(error)
            is SpotifyRemoteServiceException -> getRawErrorMessage(error)
            else -> getRawErrorMessage(error)
        }
    }

    private fun getRawErrorMessage(error: SpotifyAppRemoteException) : String {
        return "${getString(R.string.error_message)}: ${error.message}"
    }
}