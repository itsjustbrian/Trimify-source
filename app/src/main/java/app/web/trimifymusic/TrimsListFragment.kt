package app.web.trimifymusic

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.constraintlayout.widget.Group
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class TrimsListFragment : Fragment() {

    private val viewModel: TrimViewModel by activityViewModels()
    private lateinit var list: RecyclerView
    private lateinit var viewAdapter: PlaybackRangeListAdapter
    private lateinit var viewManager: RecyclerView.LayoutManager

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.trims_list_fragment, container, false)

        val navController = findNavController()

        val noTrimsGroup: Group = view.findViewById(R.id.noTrimsGroup)

        viewManager = LinearLayoutManager(activity)
        viewAdapter = PlaybackRangeListAdapter(requireContext())
        viewAdapter.itemClickListener = {
            viewModel.onTrimSelected(it)
            navController.navigateUp()
        }
        viewAdapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY

        list = view.findViewById(R.id.playback_range_list)
        list.run {
            setHasFixedSize(true)
            layoutManager = viewManager
            adapter = viewAdapter
            if (viewModel.trimListState != null) {
                layoutManager?.onRestoreInstanceState(viewModel.trimListState)
                viewModel.trimListState = null
            }
        }

        viewModel.allTrims.observe(viewLifecycleOwner) {
            if (it.isNullOrEmpty()) {
                noTrimsGroup.visibility = View.VISIBLE
                list.visibility = View.GONE
            } else {
                noTrimsGroup.visibility = View.GONE
                list.visibility = View.VISIBLE
            }
            viewAdapter.setTrims(it)
        }

        return view
    }

    override fun onDestroyView() {
        super.onDestroyView()
        viewModel.trimListState = list.layoutManager?.onSaveInstanceState()
    }
}

class PlaybackRangeListAdapter internal constructor(
        private val context: Context
) : RecyclerView.Adapter<PlaybackRangeListAdapter.PlaybackRangeViewHolder>() {

    var itemClickListener: ((Trim) -> Unit)? = null

    private var trims = emptyList<Trim>()

    class PlaybackRangeViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val primaryText: TextView = itemView.findViewById(R.id.primary_text)
        val secondaryText: TextView = itemView.findViewById(R.id.secondary_text)
        val metadataPrimaryText: TextView = itemView.findViewById(R.id.metadata_primary_text)
        val metadataSecondaryText: TextView = itemView.findViewById(R.id.metadata_secondary_text)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaybackRangeViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.playback_range_item, parent, false)
        return PlaybackRangeViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: PlaybackRangeViewHolder, position: Int) {
        val currentItem = trims[position]
        holder.primaryText.text =  currentItem.name
        holder.secondaryText.text = currentItem.artist

        holder.metadataPrimaryText.text = if (currentItem.skip) context.getString(R.string.skipped)
            else formatTimeRange(currentItem.start, currentItem.end)
        holder.metadataSecondaryText.text = formatTime(currentItem.duration)

        itemClickListener?.let { holder.itemView.setOnClickListener { it(currentItem) } }
    }

    internal fun setTrims(trims: List<Trim>) {
        this.trims = trims
        notifyDataSetChanged()
    }

    override fun getItemCount() = trims.size
}