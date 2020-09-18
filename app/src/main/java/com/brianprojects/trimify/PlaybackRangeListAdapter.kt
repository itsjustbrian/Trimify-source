package com.brianprojects.trimify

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
        val primaryText: TextView = itemView.findViewById(R.id.primary_text_view)
        val secondaryText: TextView = itemView.findViewById(R.id.secondary_text_view)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PlaybackRangeViewHolder {
        val itemView = inflater.inflate(R.layout.recyclerview_item, parent, false)
        return PlaybackRangeViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: PlaybackRangeViewHolder, position: Int) {
        val currentItem = playbackRanges[position]
        holder.primaryText.text = currentItem.name
        holder.secondaryText.text = currentItem.artist
        holder.itemView.setOnClickListener { listener(currentItem) }
    }

    internal fun setPlaybackRanges(playbackRanges: List<PlaybackRange>) {
        this.playbackRanges = playbackRanges
        notifyDataSetChanged()
    }

    override fun getItemCount() = playbackRanges.size
}
