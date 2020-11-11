package app.web.trimifymusic

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class SelectTrackFragment : Fragment() {

    private val viewModel: PlaybackRangeViewModel by activityViewModels()
    private lateinit var list: RecyclerView
    private lateinit var viewAdapter: PlaybackRangeListAdapter
    private lateinit var viewManager: RecyclerView.LayoutManager

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_tracks_list, container, false)

        val navController = findNavController()

        viewManager = LinearLayoutManager(activity)
        viewAdapter = PlaybackRangeListAdapter(requireContext())
        viewAdapter.itemClickListener = {
            viewModel.onPlaybackRangeSelected(it)
            navController.navigateUp()
        }
        viewAdapter.activeTrimChangedListener = { viewModel.setActiveTrim(it) }
        viewAdapter.stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY

        list = view.findViewById(R.id.playback_range_list)
        list.run {
            setHasFixedSize(true)
            layoutManager = viewManager
            adapter = viewAdapter
            if (viewModel.playbackRangesListState != null) {
                layoutManager?.onRestoreInstanceState(viewModel.playbackRangesListState)
                viewModel.playbackRangesListState = null
            }
        }

        viewModel.allPlaybackRanges.observe(viewLifecycleOwner) {
            viewAdapter.setPlaybackRanges(it)
        }

        if (viewModel.isPremium.value == false) {
            viewModel.activeTrimId.observe(viewLifecycleOwner) {
                viewAdapter.activeTrimId = it
            }
        }

        return view
    }

    override fun onDestroyView() {
        super.onDestroyView()
        viewModel.playbackRangesListState = list.layoutManager?.onSaveInstanceState()
    }
}

class PlaybackRangeListAdapter internal constructor(
        private val context: Context
) : RecyclerView.Adapter<PlaybackRangeListAdapter.PlaybackRangeViewHolder>() {

    var itemClickListener: ((PlaybackRange) -> Unit)? = null
    var activeTrimChangedListener: ((String) -> Unit)? = null

    private var playbackRanges = emptyList<PlaybackRange>()
    var activeTrimId: String? = null
    private var currentActiveTrimButton: RadioButton? = null

    class PlaybackRangeViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val primaryText: TextView = itemView.findViewById(R.id.primary_text)
        val secondaryText: TextView = itemView.findViewById(R.id.secondary_text)
        val metadataPrimaryText: TextView = itemView.findViewById(R.id.metadata_primary_text)
        val metadataSecondaryText: TextView = itemView.findViewById(R.id.metadata_secondary_text)
        val activeTrimButton: RadioButton = itemView.findViewById(R.id.active_trim_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaybackRangeViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.playback_range_item, parent, false)
        return PlaybackRangeViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: PlaybackRangeViewHolder, position: Int) {
        val currentItem = playbackRanges[position]
        holder.primaryText.text =  currentItem.name
        holder.secondaryText.text = currentItem.artist

        if (currentItem.skip) {
            holder.metadataPrimaryText.text = context.getString(R.string.skipped)
            holder.metadataSecondaryText.visibility = View.GONE
        } else {
            holder.metadataPrimaryText.text = formatTimeRange(currentItem.start, currentItem.end)
            holder.metadataSecondaryText.text = formatTime(currentItem.duration)
        }

        if (activeTrimId != null) {
            holder.activeTrimButton.visibility = View.VISIBLE
            if (activeTrimId == currentItem.trackId) {
                currentActiveTrimButton = holder.activeTrimButton
                holder.activeTrimButton.isChecked = true
            } else holder.activeTrimButton.isChecked = false

            holder.activeTrimButton.setOnClickListener {
                if (currentItem.trackId != activeTrimId) {
                    activeTrimId = currentItem.trackId
                    currentActiveTrimButton?.isChecked = false
                    currentActiveTrimButton = it as RadioButton
                    activeTrimChangedListener?.let { it(currentItem.trackId) }
                }
            }
        }

        itemClickListener?.let { holder.itemView.setOnClickListener { it(currentItem) } }
    }

    internal fun setPlaybackRanges(playbackRanges: List<PlaybackRange>) {
        this.playbackRanges = playbackRanges
        notifyDataSetChanged()
    }

    override fun getItemCount() = playbackRanges.size
}