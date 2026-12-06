package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.lifecycle.LifecycleOwner
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.aidl.AppStats
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.ItemSpeedStatRowBinding
import io.nekohasekai.sagernet.databinding.LayoutSpeedStatsSheetBinding
import io.nekohasekai.sagernet.ktx.runOnMainDispatcher
import io.nekohasekai.sagernet.utils.FormatFileSizeCompat
import io.nekohasekai.sagernet.utils.PackageCache

class SpeedStatsBottomSheet : CupertinoBottomSheetDialogFragment() {

    enum class SortOption {
        ALL, SPEED, CONNS
    }

    private var _binding: LayoutSpeedStatsSheetBinding? = null
    private val binding get() = _binding!!
    private val lifecycleOwnerOrNull: () -> LifecycleOwner? = {
        if (_binding != null && isAdded) viewLifecycleOwner else null
    }
    private val adapter = SpeedStatsAdapter(lifecycleOwnerOrNull)
    private var rawStatsList: List<AppStats> = emptyList()
    private var currentSort = SortOption.ALL

    private val statsUpdater = AppStatsListUpdater(
        lifecycleOwnerProvider = lifecycleOwnerOrNull,
        currentDataProvider = { adapter.data },
        applyResult = { sortedList, diffResult ->
            val b = _binding ?: return@AppStatsListUpdater
            updateStatsContainerHeight(b.emptyText, b.sheetRecycler, b.recyclerContainer, sortedList.size)
            val context = context ?: return@AppStatsListUpdater
            val totalUp = sortedList.sumOf { it.uplinkTotal }
            val totalDown = sortedList.sumOf { it.downlinkTotal }
            val maxTraffic = sortedList.maxOfOrNull { it.uplinkTotal + it.downlinkTotal } ?: 0L

            b.badgeActiveCount.text = "${sortedList.size} 应用"
            b.textHudUp.text = FormatFileSizeCompat.formatFileSize(context, totalUp, DataStore.useIECUnit)
            b.textHudDown.text = FormatFileSizeCompat.formatFileSize(context, totalDown, DataStore.useIECUnit)

            adapter.updateData(sortedList, maxTraffic, diffResult)
        }
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutSpeedStatsSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        applyCupertinoSheetChrome(
            rootView = binding.root,
            contentContainer = binding.sheetContentContainer,
            backgroundContainer = binding.sheetBackgroundContainer,
            bgMesh = binding.sheetBgMesh,
            ambientGlow = binding.sheetAmbientGlow,
            frostedTint = binding.sheetFrostedTint,
        )
        applyCardThemeStyle(binding.cardHudUp)
        applyCardThemeStyle(binding.cardHudDown)
        applySegmentContainerStyle(binding.layoutFilterSegment)

        binding.btnFilterAll.setOnClickListener { setSort(SortOption.ALL) }
        binding.btnFilterSpeed.setOnClickListener { setSort(SortOption.SPEED) }
        binding.btnFilterConns.setOnClickListener { setSort(SortOption.CONNS) }
        updateFilterTabStyles()

        binding.sheetRecycler.layoutManager = LinearLayoutManager(context)
        // Disabling item animator prevents card overlapping during real-time 1s diff updates
        binding.sheetRecycler.itemAnimator = null
        binding.sheetRecycler.adapter = adapter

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

    private fun setSort(option: SortOption) {
        if (currentSort == option) return
        currentSort = option
        updateFilterTabStyles()
        processAndDisplayStats(rawStatsList)
    }

    private fun updateFilterTabStyles() {
        val b = _binding ?: return
        applySegmentTabStyles(
            listOf(
                b.btnFilterAll to (currentSort == SortOption.ALL),
                b.btnFilterSpeed to (currentSort == SortOption.SPEED),
                b.btnFilterConns to (currentSort == SortOption.CONNS),
            )
        )
    }

    private fun processAndDisplayStats(statsList: List<AppStats>) {
        val snapshot = statsList.toList()
        statsUpdater.submit(
            computeList = {
                val mergedValues = mergeAppStatsByUid(snapshot, includeTotals = true)
                when (currentSort) {
                    SortOption.ALL -> mergedValues.sortedWith(
                        compareByDescending<AppStats> { it.uplinkTotal + it.downlinkTotal }
                            .thenByDescending { it.tcpConnections + it.udpConnections }
                            .thenBy { it.uid }
                    )
                    SortOption.SPEED -> mergedValues.sortedWith(
                        compareByDescending<AppStats> { it.uplinkTotal + it.downlinkTotal }
                            .thenBy { it.uid }
                    )
                    SortOption.CONNS -> mergedValues.sortedWith(
                        compareByDescending<AppStats> { it.tcpConnections + it.udpConnections }
                            .thenBy { it.uid }
                    )
                }
            },
            diffCallbackFactory = { oldList, newList -> SpeedStatsDiffCallback(oldList, newList) }
        )
    }

    private class SpeedStatsDiffCallback(
        private val oldList: List<AppStats>,
        private val newList: List<AppStats>
    ) : DiffUtil.Callback() {
        override fun getOldListSize(): Int = oldList.size
        override fun getNewListSize(): Int = newList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldList[oldItemPosition].uid == newList[newItemPosition].uid
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            val old = oldList[oldItemPosition]
            val new = newList[newItemPosition]
            return old.tcpConnections == new.tcpConnections &&
                    old.udpConnections == new.udpConnections &&
                    old.uplink == new.uplink &&
                    old.downlink == new.downlink &&
                    old.uplinkTotal == new.uplinkTotal &&
                    old.downlinkTotal == new.downlinkTotal
        }

        override fun getChangePayload(oldItemPosition: Int, newItemPosition: Int): Any {
            return PAYLOAD_SPEED_CHANGE
        }
    }

    private class SpeedStatsAdapter(
        private val lifecycleOwnerProvider: () -> LifecycleOwner?
    ) : RecyclerView.Adapter<SpeedStatsAdapter.ViewHolder>() {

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
            val inflater = LayoutInflater.from(parent.context)
            val binding = ItemSpeedStatRowBinding.inflate(inflater, parent, false)
            applyCardThemeStyle(binding.root as MaterialCardView)
            return ViewHolder(binding, lifecycleOwnerProvider)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
            if (payloads.isNotEmpty()) {
                holder.updateStatsOnly(data[position], maxTraffic)
            } else {
                super.onBindViewHolder(holder, position, payloads)
            }
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.itemView.animate().cancel()
            holder.itemView.translationY = 0f
            holder.itemView.alpha = 1f

            holder.bind(data[position], maxTraffic)
        }

        override fun getItemCount(): Int = data.size

        class ViewHolder(
            val binding: ItemSpeedStatRowBinding,
            private val lifecycleOwnerProvider: () -> LifecycleOwner?,
        ) : RecyclerView.ViewHolder(binding.root) {

            fun bind(stats: AppStats, maxTraffic: Long) {
                val packageName = PackageCache.resolvePackageName(stats.uid)
                val label = if (packageName != null) PackageCache.loadLabel(packageName) else "UID ${stats.uid}"

                binding.appName.text = label
                binding.appIcon.bindAppIcon(
                    lifecycleOwnerProvider = lifecycleOwnerProvider,
                    uid = stats.uid,
                    packageName = packageName,
                    fallbackRes = R.drawable.ic_baseline_compare_arrows_24,
                    fallbackTintRes = R.color.material_grey_500,
                )

                updateStatsOnly(stats, maxTraffic)
            }

            @SuppressLint("SetTextI18n")
            fun updateStatsOnly(stats: AppStats, maxTraffic: Long) {
                val context = itemView.context
                val upTotal = FormatFileSizeCompat.formatFileSize(context, stats.uplinkTotal, DataStore.useIECUnit)
                val downTotal = FormatFileSizeCompat.formatFileSize(context, stats.downlinkTotal, DataStore.useIECUnit)
                binding.uploadTotal.text = "↑ $upTotal"
                binding.downloadTotal.text = "↓ $downTotal"

                binding.badgeTcp.text = "TCP ${stats.tcpConnections}"
                binding.badgeUdp.text = "UDP ${stats.udpConnections}"

                val totalTraffic = stats.uplinkTotal + stats.downlinkTotal
                if (maxTraffic > 0 && totalTraffic > 0) {
                    val pct = ((totalTraffic * 100) / maxTraffic).toInt().coerceIn(1, 100)
                    binding.trafficProgress.progress = pct
                    binding.trafficProgress.isVisible = true
                } else {
                    binding.trafficProgress.isVisible = false
                }
            }
        }
    }

    override fun onDestroyView() {
        statsUpdater.cancel()
        _binding?.sheetRecycler?.adapter = null
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val PAYLOAD_SPEED_CHANGE = "payload_speed_change"
    }
}
