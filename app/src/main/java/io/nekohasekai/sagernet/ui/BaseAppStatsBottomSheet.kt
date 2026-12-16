package io.nekohasekai.sagernet.ui

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.google.android.material.card.MaterialCardView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.aidl.AppStats
import io.nekohasekai.sagernet.ktx.runOnMainDispatcher
import io.nekohasekai.sagernet.utils.PackageCache

/**
 * Shared base class for AppStats-backed Cupertino bottom sheets
 * ([ConnectionsBottomSheet] and [SpeedStatsBottomSheet]).
 */
abstract class BaseAppStatsBottomSheet<VB : ViewBinding, RVB : ViewBinding, SortKey : Enum<SortKey>>(
    initialSort: SortKey,
) : CupertinoBottomSheetDialogFragment() {

    protected class SheetViews(
        val root: View,
        val contentContainer: View,
        val backgroundContainer: View,
        val bgMesh: ImageView,
        val ambientGlow: View,
        val frostedTint: View,
        val cardHudUp: MaterialCardView,
        val cardHudDown: MaterialCardView,
        val filterSegment: View,
        val emptyText: View,
        val recycler: RecyclerView,
        val recyclerContainer: View,
        val badgeActiveCount: TextView,
        val textHudUp: TextView,
        val textHudDown: TextView,
    )

    protected var _binding: VB? = null
        private set
    protected val binding get() = _binding!!

    protected var currentSort: SortKey = initialSort
        private set

    private var rawStatsList: List<AppStats> = emptyList()

    private val lifecycleOwnerOrNull: () -> LifecycleOwner? = {
        if (_binding != null && isAdded) viewLifecycleOwner else null
    }

    private val adapter = StatsAdapter()

    private val statsUpdater = AppStatsListUpdater(
        lifecycleOwnerProvider = lifecycleOwnerOrNull,
        currentDataProvider = { adapter.data },
        applyResult = { sortedList, diffResult ->
            val b = _binding ?: return@AppStatsListUpdater
            val views = extractSheetViews(b)
            updateStatsContainerHeight(views.emptyText, views.recycler, views.recyclerContainer, sortedList.size)
            val context = context ?: return@AppStatsListUpdater
            val maxTraffic = bindHudAndGetMaxTraffic(context, views, sortedList)
            adapter.updateData(sortedList, maxTraffic, diffResult)
        }
    )

    protected abstract val includeTotalsInMerge: Boolean
    protected abstract val changePayload: String

    protected abstract fun inflateSheetBinding(inflater: LayoutInflater, container: ViewGroup?): VB
    protected abstract fun extractSheetViews(binding: VB): SheetViews
    protected abstract fun filterTabs(binding: VB): List<Pair<TextView, SortKey>>
    protected abstract fun sortMergedStats(merged: Collection<AppStats>, sort: SortKey): List<AppStats>
    protected abstract fun areStatsContentsSame(old: AppStats, new: AppStats): Boolean
    protected abstract fun bindHudAndGetMaxTraffic(context: Context, views: SheetViews, sortedList: List<AppStats>): Long

    protected abstract fun inflateRowBinding(inflater: LayoutInflater, parent: ViewGroup): RVB
    protected abstract fun rowAppName(row: RVB): TextView
    protected abstract fun rowAppIcon(row: RVB): ImageView
    protected abstract fun bindRowStats(row: RVB, context: Context, stats: AppStats, maxTraffic: Long)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val b = inflateSheetBinding(inflater, container)
        _binding = b
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val views = extractSheetViews(binding)

        applyCupertinoSheetChrome(
            rootView = views.root,
            contentContainer = views.contentContainer,
            backgroundContainer = views.backgroundContainer,
            bgMesh = views.bgMesh,
            ambientGlow = views.ambientGlow,
            frostedTint = views.frostedTint,
        )
        applyCardThemeStyle(views.cardHudUp)
        applyCardThemeStyle(views.cardHudDown)
        applySegmentContainerStyle(views.filterSegment)

        for ((tab, sortKey) in filterTabs(binding)) {
            tab.setOnClickListener { setSort(sortKey) }
        }
        updateFilterTabStyles()

        views.recycler.layoutManager = LinearLayoutManager(context)
        // Disabling item animator prevents card overlapping during real-time 1s diff updates
        views.recycler.itemAnimator = null
        views.recycler.adapter = adapter

        processAndDisplayStats(rawStatsList)
    }

    override fun onStart() {
        super.onStart()
        (activity as? MainActivity)?.updateTrafficTimeout()
    }

    override fun onStop() {
        super.onStop()
        (activity as? MainActivity)?.updateTrafficTimeout()
    }

    fun updateStats(statsList: List<AppStats>) {
        runOnMainDispatcher {
            rawStatsList = statsList
            if (_binding != null && isAdded) {
                processAndDisplayStats(statsList)
            }
        }
    }

    private fun setSort(option: SortKey) {
        if (currentSort == option) return
        currentSort = option
        updateFilterTabStyles()
        processAndDisplayStats(rawStatsList)
    }

    private fun updateFilterTabStyles() {
        val b = _binding ?: return
        applySegmentTabStyles(filterTabs(b).map { (tab, key) -> tab to (currentSort == key) })
    }

    private fun processAndDisplayStats(statsList: List<AppStats>) {
        val snapshot = statsList.toList()
        val sort = currentSort
        statsUpdater.submit(
            computeList = {
                val mergedValues = mergeAppStatsByUid(snapshot, includeTotals = includeTotalsInMerge)
                sortMergedStats(mergedValues, sort)
            },
            diffCallbackFactory = { oldList, newList ->
                object : DiffUtil.Callback() {
                    override fun getOldListSize(): Int = oldList.size
                    override fun getNewListSize(): Int = newList.size
                    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                        return oldList[oldItemPosition].uid == newList[newItemPosition].uid
                    }
                    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
                        return areStatsContentsSame(oldList[oldItemPosition], newList[newItemPosition])
                    }
                    override fun getChangePayload(oldItemPosition: Int, newItemPosition: Int): Any = changePayload
                }
            }
        )
    }

    private inner class StatsAdapter : RecyclerView.Adapter<StatsAdapter.ViewHolder>() {

        var data: List<AppStats> = emptyList()
            private set
        var maxTraffic: Long = 0L
            private set

        init {
            setHasStableIds(true)
        }

        override fun getItemId(position: Int): Long {
            return data.getOrNull(position)?.uid?.toLong() ?: RecyclerView.NO_ID
        }

        fun updateData(newList: List<AppStats>, newMaxTraffic: Long, diffResult: DiffUtil.DiffResult?) {
            data = newList
            maxTraffic = newMaxTraffic
            if (diffResult != null) {
                diffResult.dispatchUpdatesTo(this)
            } else {
                notifyDataSetChanged()
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val rowBinding = inflateRowBinding(LayoutInflater.from(parent.context), parent)
            applyCardThemeStyle(rowBinding.root as MaterialCardView)
            return ViewHolder(rowBinding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
            if (payloads.isNotEmpty()) {
                holder.updateStatsOnly(data[position], maxTraffic)
            } else {
                super.onBindViewHolder(holder, position, payloads)
            }
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(data[position], maxTraffic)
        }

        override fun getItemCount(): Int = data.size

        inner class ViewHolder(val rowBinding: RVB) : RecyclerView.ViewHolder(rowBinding.root) {
            fun bind(stats: AppStats, maxTraffic: Long) {
                val packageName = PackageCache.resolvePackageName(stats.uid)
                val label = if (packageName != null) PackageCache.loadLabel(packageName) else "UID ${stats.uid}"
                rowAppName(rowBinding).text = label
                rowAppIcon(rowBinding).bindAppIcon(
                    lifecycleOwnerProvider = lifecycleOwnerOrNull,
                    uid = stats.uid,
                    packageName = packageName,
                    fallbackRes = R.drawable.ic_baseline_compare_arrows_24,
                    fallbackTintRes = R.color.material_grey_500,
                )
                updateStatsOnly(stats, maxTraffic)
            }

            fun updateStatsOnly(stats: AppStats, maxTraffic: Long) {
                bindRowStats(rowBinding, itemView.context, stats, maxTraffic)
            }
        }
    }

    override fun onDestroyView() {
        statsUpdater.cancel()
        _binding?.let { extractSheetViews(it).recycler.adapter = null }
        super.onDestroyView()
        _binding = null
    }
}
