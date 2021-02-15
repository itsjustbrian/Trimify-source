package app.web.trimifymusic

import android.os.Bundle
import android.view.*
import android.widget.Button
import android.widget.TextView
import androidx.constraintlayout.widget.Group
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController

class PremiumFragment : Fragment() {

    private val viewModel: PremiumViewModel by activityViewModels()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.premium_fragment, container, false)

        val navController = findNavController()

        val purchaseButton: Button = view.findViewById(R.id.purchase_button)
        val premiumGroup: Group = view.findViewById(R.id.premiumGroup)
        val unlockPrice: TextView = view.findViewById(R.id.price)
        val pendingGroup: Group = view.findViewById(R.id.pendingGroup)

        purchaseButton.setOnClickListener {
            activity?.let { viewModel.onPurchaseClicked(it) }
        }

        viewModel.premiumStatus.observe(viewLifecycleOwner) {
            if (it) navController.navigate(R.id.editTrimFragment)
        }

        viewModel.premiumDetails.observe(viewLifecycleOwner) {
            unlockPrice.text = it?.price
        }

        viewModel.purchasePending.observe(viewLifecycleOwner) {
            if (it) {
                premiumGroup.visibility = View.INVISIBLE
                pendingGroup.visibility = View.VISIBLE
            } else {
                premiumGroup.visibility = View.VISIBLE
                pendingGroup.visibility = View.GONE
            }
        }

        return view
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setHasOptionsMenu(true)
    }

    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        super.onCreateOptionsMenu(menu, inflater)
        menu.findItem(R.id.action_global_settingsFragment).isVisible = false
    }
}