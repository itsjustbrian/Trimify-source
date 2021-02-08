package app.web.trimifymusic

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController

class WelcomeFragment : Fragment() {

    private val viewModel: TrimViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.welcome_fragment, container, false)

        val navController = findNavController()

        val connectButton: Button = view.findViewById(R.id.connect_button)
        val connectionProgress: ProgressBar = view.findViewById(R.id.connectionProgress)

        connectButton.setOnClickListener {
            context?.let { viewModel.forceConnect(it) }
        }

        viewModel.getConnectionStatus().observe(viewLifecycleOwner) {
            if (it is ConnectionStatus.Connected) {
                viewModel.onWelcomePageFinished()
                navController.navigate(R.id.action_welcomeFragment_to_editTrimFragment)
            } else if (it is ConnectionStatus.Connecting) {
                connectionProgress.visibility = View.VISIBLE
                connectButton.visibility = View.INVISIBLE
            }
        }

        return view
    }
}