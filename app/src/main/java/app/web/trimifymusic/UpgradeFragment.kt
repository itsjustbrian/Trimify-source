package app.web.trimifymusic

import android.os.Bundle
import android.view.*
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels

class UpgradeFragment : Fragment() {

    private val viewModel: PlaybackRangeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_upgrade, container, false)
        return view
    }

    override fun onStart() {
        super.onStart()
    }
}