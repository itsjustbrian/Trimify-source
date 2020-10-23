package com.trimifydev.trimify

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber

class SelectTrackFragment : Fragment() {

    private val viewModel: PlaybackRangesViewModel by activityViewModels()
    private lateinit var viewAdapter: PlaybackRangeListAdapter
    private lateinit var viewManager: RecyclerView.LayoutManager

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_select_track, container, false)

        val navController = findNavController()

        viewManager = LinearLayoutManager(activity)
        viewAdapter = PlaybackRangeListAdapter {
            viewModel.onPlaybackRangeSelected(it.trackUID)
            val bundle = bundleOf(PLAYBACK_RANGE_KEY to it)
            navController.navigate(R.id.action_selectTrackFragment_to_editPlaybackRangeFragment, bundle)
        }

        view.findViewById<RecyclerView>(R.id.playback_range_list).run {
            setHasFixedSize(true)
            layoutManager = viewManager
            adapter = viewAdapter
        }

        viewModel.allPlaybackRanges.observe(viewLifecycleOwner) {
            viewAdapter.setPlaybackRanges(it)
        }

        return view
    }

    companion object {
        const val PLAYBACK_RANGE_KEY = "test"
    }
}

class PlaybackRangeListAdapter internal constructor(
        private val listener: (PlaybackRange) -> Unit
) : RecyclerView.Adapter<PlaybackRangeListAdapter.PlaybackRangeViewHolder>() {

    private var playbackRanges = emptyList<PlaybackRange>()

    class PlaybackRangeViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val primaryText: TextView = itemView.findViewById(R.id.primary_text)
        val secondaryText: TextView = itemView.findViewById(R.id.secondary_text)
        val metadataPrimaryText: TextView = itemView.findViewById(R.id.metadata_primary_text)
        val metadataSecondaryText: TextView = itemView.findViewById(R.id.metadata_secondary_text)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaybackRangeViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.recyclerview_item, parent, false)
        return PlaybackRangeViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: PlaybackRangeViewHolder, position: Int) {
        val currentItem = playbackRanges[position]
        holder.primaryText.text = currentItem.name
        holder.secondaryText.text = currentItem.artist
        holder.metadataPrimaryText.text = formatTimeRange(currentItem.start, currentItem.end)
        holder.metadataSecondaryText.text = formatTime(currentItem.duration)
        holder.itemView.setOnClickListener { listener(currentItem) }
    }

    internal fun setPlaybackRanges(playbackRanges: List<PlaybackRange>) {
        this.playbackRanges = playbackRanges
        notifyDataSetChanged()
    }

    override fun getItemCount() = playbackRanges.size
}