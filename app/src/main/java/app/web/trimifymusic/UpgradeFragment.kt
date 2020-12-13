package app.web.trimifymusic

import android.os.Bundle
import android.view.*
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.constraintlayout.widget.Group
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController

class UpgradeFragment : Fragment() {

    private val viewModel: UpgradeViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.upgrade_fragment, container, false)

        val navController = findNavController()

        val upgradeButton: Button = view.findViewById(R.id.purchase_button)
        val upgradeGroup: Group = view.findViewById(R.id.upgradeGroup)
        val premiumPrice: TextView = view.findViewById(R.id.price)
        val pendingGroup: Group = view.findViewById(R.id.pendingGroup)

        upgradeButton.setOnClickListener {
            viewModel.onUpgradeClicked()
        }

        viewModel.premiumStatus.observe(viewLifecycleOwner) {
            if (it) navController.navigate(R.id.editTrimFragment)
        }

        viewModel.premiumDetails.observe(viewLifecycleOwner) {
            premiumPrice.text = it?.price
        }

        viewModel.purchasePending.observe(viewLifecycleOwner) {
            if (it) {
                upgradeGroup.visibility = View.INVISIBLE
                pendingGroup.visibility = View.VISIBLE
            } else {
                upgradeGroup.visibility = View.VISIBLE
                pendingGroup.visibility = View.GONE
            }
        }

        return view
    }
}