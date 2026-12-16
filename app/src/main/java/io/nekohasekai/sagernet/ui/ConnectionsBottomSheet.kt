package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import io.nekohasekai.sagernet.aidl.AppStats
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.ItemConnectionRowBinding
import io.nekohasekai.sagernet.databinding.LayoutConnectionsSheetBinding
import io.nekohasekai.sagernet.utils.FormatFileSizeCompat

class ConnectionsBottomSheet : BaseAppStatsBottomSheet<
    LayoutConnectionsSheetBinding,
    ItemConnectionRowBinding,
    ConnectionsBottomSheet.SortOption,
    >(SortOption.ALL) {

    enum class SortOption {
        ALL, CONNS, TRAFFIC
    }

    override val includeTotalsInMerge: Boolean = false
    override val changePayload: String = "payload_connections_change"

    override fun inflateSheetBinding(inflater: LayoutInflater, container: ViewGroup?) =
        LayoutConnectionsSheetBinding.inflate(inflater, container, false)

    override fun extractSheetViews(binding: LayoutConnectionsSheetBinding) = SheetViews(
        root = binding.root,
        contentContainer = binding.sheetContentContainer,
        backgroundContainer = binding.sheetBackgroundContainer,
        bgMesh = binding.sheetBgMesh,
        ambientGlow = binding.sheetAmbientGlow,
        frostedTint = binding.sheetFrostedTint,
        cardHudUp = binding.cardHudUp,
        cardHudDown = binding.cardHudDown,
        filterSegment = binding.layoutFilterSegment,
        emptyText = binding.emptyText,
        recycler = binding.sheetRecycler,
        recyclerContainer = binding.recyclerContainer,
        badgeActiveCount = binding.badgeActiveCount,
        textHudUp = binding.textHudUp,
        textHudDown = binding.textHudDown,
    )

    override fun filterTabs(binding: LayoutConnectionsSheetBinding) = listOf(
        binding.btnFilterAll to SortOption.ALL,
        binding.btnFilterConns to SortOption.CONNS,
        binding.btnFilterSpeed to SortOption.TRAFFIC,
    )

    override fun sortMergedStats(merged: Collection<AppStats>, sort: SortOption): List<AppStats> = when (sort) {
        SortOption.ALL -> merged.sortedWith(
            compareByDescending<AppStats> { it.tcpConnections + it.udpConnections }
                .thenByDescending { it.uplink + it.downlink }
                .thenBy { it.uid }
        )
        SortOption.CONNS -> merged.sortedWith(
            compareByDescending<AppStats> { it.tcpConnections + it.udpConnections }
                .thenBy { it.uid }
        )
        SortOption.TRAFFIC -> merged.sortedWith(
            compareByDescending<AppStats> { it.uplink + it.downlink }
                .thenByDescending { it.tcpConnections + it.udpConnections }
                .thenBy { it.uid }
        )
    }

    override fun areStatsContentsSame(old: AppStats, new: AppStats): Boolean =
        old.tcpConnections == new.tcpConnections &&
            old.udpConnections == new.udpConnections &&
            old.uplink == new.uplink &&
            old.downlink == new.downlink

    @SuppressLint("SetTextI18n")
    override fun bindHudAndGetMaxTraffic(context: Context, views: SheetViews, sortedList: List<AppStats>): Long {
        val totalUp = sortedList.sumOf { it.uplink }
        val totalDown = sortedList.sumOf { it.downlink }
        views.badgeActiveCount.text = "${sortedList.size} 活跃"
        views.textHudUp.text = FormatFileSizeCompat.formatFileSize(context, totalUp, DataStore.useIECUnit) + "/s"
        views.textHudDown.text = FormatFileSizeCompat.formatFileSize(context, totalDown, DataStore.useIECUnit) + "/s"
        return sortedList.maxOfOrNull { it.uplink + it.downlink } ?: 0L
    }

    override fun inflateRowBinding(inflater: LayoutInflater, parent: ViewGroup) =
        ItemConnectionRowBinding.inflate(inflater, parent, false)

    override fun rowAppName(row: ItemConnectionRowBinding): TextView = row.appName
    override fun rowAppIcon(row: ItemConnectionRowBinding): ImageView = row.appIcon

    @SuppressLint("SetTextI18n")
    override fun bindRowStats(row: ItemConnectionRowBinding, context: Context, stats: AppStats, maxTraffic: Long) {
        row.badgeTcp.text = "TCP ${stats.tcpConnections}"
        row.badgeUdp.text = "UDP ${stats.udpConnections}"

        val up = FormatFileSizeCompat.formatFileSize(context, stats.uplink, DataStore.useIECUnit)
        val down = FormatFileSizeCompat.formatFileSize(context, stats.downlink, DataStore.useIECUnit)
        row.uploadSpeed.text = "↑ $up/s"
        row.downloadSpeed.text = "↓ $down/s"

        val currentTraffic = stats.uplink + stats.downlink
        if (maxTraffic > 0 && currentTraffic > 0) {
            row.trafficProgress.progress = ((currentTraffic * 100) / maxTraffic).toInt().coerceIn(1, 100)
            row.trafficProgress.isVisible = true
        } else {
            row.trafficProgress.isVisible = false
        }
    }
}
