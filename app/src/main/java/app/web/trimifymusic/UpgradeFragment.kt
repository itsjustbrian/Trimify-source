package app.web.trimifymusic

import android.os.Bundle
import android.view.*
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController

class UpgradeFragment : Fragment() {

    private val viewModel: UpgradeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_upgrade, container, false)

        val navController = findNavController()

        val upgradeButton = view.findViewById<Button>(R.id.purchase_button)
        upgradeButton.setOnClickListener {
            viewModel.onUpgradeClicked()
        }

        viewModel.premiumStatus.observe(viewLifecycleOwner) {
            if (it) navController.navigate(R.id.editPlaybackRangeFragment)
        }

//        val premiumPrice = view.findViewById<TextView>(R.id.premium_price)
//        val premiumTitle = view.findViewById<TextView>(R.id.premium_title)
//        val premiumDescription = view.findViewById<TextView>(R.id.premium_description)
//        viewModel.premiumDetails.observe(viewLifecycleOwner) {
//            premiumPrice.text = it?.price
//            premiumTitle.text = it?.title
//            premiumDescription.text = it?.description
//        }

        return view
    }
}