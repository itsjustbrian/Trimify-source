package com.trimifydev.trimify

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController

class WelcomeFragment : Fragment() {

    private val viewModel: PlaybackRangesViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_welcome, container, false)

        val connectButton = view.findViewById<View>(R.id.connect_button)
        connectButton.setOnClickListener {
            viewModel.connectToSpotify()
        }

        viewModel.getConnectionStatus().observe(viewLifecycleOwner) {
            if (it.connection != null) {
                viewModel.onWelcomePageFinished()
                findNavController().navigate(R.id.action_welcomeFragment_to_editPlaybackRangeFragment)
            }
        }

        return view
    }

    override fun onStart() {
        super.onStart()
    }
}