package com.trimifydev.trimify

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class PlaybackRangeListAdapter internal constructor(
        context: Context,
        private val listener: (PlaybackRange) -> Unit
) : RecyclerView.Adapter<PlaybackRangeListAdapter.PlaybackRangeViewHolder>() {

    private val inflater: LayoutInflater = LayoutInflater.from(context)
    private var playbackRanges = emptyList<PlaybackRange>() // Cached copy of words

    class PlaybackRangeViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val primaryText: TextView = itemView.findViewById(R.id.primary_text)
        val secondaryText: TextView = itemView.findViewById(R.id.secondary_text)
        val metadataPrimaryText: TextView = itemView.findViewById(R.id.metadata_primary_text)
        val metadataSecondaryText: TextView = itemView.findViewById(R.id.metadata_secondary_text)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaybackRangeViewHolder {
        val itemView = inflater.inflate(R.layout.recyclerview_item, parent, false)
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
