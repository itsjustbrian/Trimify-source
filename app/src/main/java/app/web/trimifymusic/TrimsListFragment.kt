package app.web.trimifymusic

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.constraintlayout.widget.Group
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.selection.*
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class TrimsListFragment : Fragment() {

    private val viewModel: TrimViewModel by activityViewModels()
    private lateinit var list: RecyclerView
    private lateinit var viewAdapter: TrimListAdapter
    private lateinit var viewManager: RecyclerView.LayoutManager
    private var selectionTracker: SelectionTracker<String>? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.trims_list_fragment, container, false)
        val navController = findNavController()
        val noTrimsGroup: Group = view.findViewById(R.id.noTrimsGroup)

        viewManager = LinearLayoutManager(activity)
        viewAdapter = TrimListAdapter(requireContext())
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

        selectionTracker = SelectionTracker.Builder(
                "trimListSelection",
                list,
                TrimItemKeyProvider(viewAdapter),
                TrimItemDetailsLookup(list),
                StorageStrategy.createStringStorage()
        ).withSelectionPredicate(
                SelectionPredicates.createSelectAnything()
        ).build()

        selectionTracker?.addObserver(object : SelectionTracker.SelectionObserver<String>() {
            override fun onSelectionChanged() {
                super.onSelectionChanged()
                viewModel.onTrimListSelectionChanged(selectionTracker?.selection)
            }
        })

        viewAdapter.selectionTracker = selectionTracker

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

        viewModel.trimListSelection.observe(viewLifecycleOwner) {
            if (it == null) selectionTracker?.clearSelection()
        }

        return view
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        selectionTracker?.onSaveInstanceState(outState)
    }

    override fun onViewStateRestored(savedInstanceState: Bundle?) {
        super.onViewStateRestored(savedInstanceState)
        selectionTracker?.onRestoreInstanceState(savedInstanceState)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        viewModel.trimListState = list.layoutManager?.onSaveInstanceState()
    }
}

class TrimListAdapter internal constructor(
        private val context: Context
) : RecyclerView.Adapter<TrimListAdapter.TrimViewHolder>() {

    var itemClickListener: ((Trim) -> Unit)? = null

    private var trims = emptyList<Trim>()
    var selectionTracker: SelectionTracker<String>? = null

    inner class TrimViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val primaryText: TextView = itemView.findViewById(R.id.primary_text)
        val secondaryText: TextView = itemView.findViewById(R.id.secondary_text)
        val metadataPrimaryText: TextView = itemView.findViewById(R.id.metadata_primary_text)
        val metadataSecondaryText: TextView = itemView.findViewById(R.id.metadata_secondary_text)

        fun getItemDetails(): ItemDetailsLookup.ItemDetails<String> =
                object : ItemDetailsLookup.ItemDetails<String>() {
                    override fun getPosition(): Int = bindingAdapterPosition
                    override fun getSelectionKey(): String = trims[bindingAdapterPosition].trackId
                }
    }

    fun getItem(position: Int) = trims[position]
    fun getPosition(key: String) = trims.indexOfFirst { it.trackId == key }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrimViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.trim_list_item, parent, false)
        return TrimViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: TrimViewHolder, position: Int) {
        val currentItem = trims[position]
        holder.primaryText.text =  currentItem.name
        holder.secondaryText.text = currentItem.artist

        holder.metadataPrimaryText.text = if (currentItem.skip) context.getString(R.string.skipped)
            else formatTimeRange(currentItem.start, currentItem.end)
        holder.metadataSecondaryText.text = formatTime(currentItem.duration)

        itemClickListener?.let { holder.itemView.setOnClickListener { it(currentItem) } }

        selectionTracker?.let {
            holder.itemView.isActivated = it.isSelected(currentItem.trackId)
        }
    }

    internal fun setTrims(trims: List<Trim>) {
        this.trims = trims
        notifyDataSetChanged()
    }

    override fun getItemCount() = trims.size
}

class TrimItemDetailsLookup(private val recyclerView: RecyclerView) :
        ItemDetailsLookup<String>() {
    override fun getItemDetails(event: MotionEvent): ItemDetails<String>? {
        val view = recyclerView.findChildViewUnder(event.x, event.y)
        if (view != null) {
            return (recyclerView.getChildViewHolder(view) as TrimListAdapter.TrimViewHolder)
                    .getItemDetails()
        }
        return null
    }
}

class TrimItemKeyProvider(private val adapter: TrimListAdapter): ItemKeyProvider<String>(SCOPE_CACHED) {
    override fun getKey(position: Int): String = adapter.getItem(position).trackId
    override fun getPosition(key: String): Int = adapter.getPosition(key)
}