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
import io.nekohasekai.sagernet.databinding.ItemSpeedStatRowBinding
import io.nekohasekai.sagernet.databinding.LayoutSpeedStatsSheetBinding
import io.nekohasekai.sagernet.utils.FormatFileSizeCompat

class SpeedStatsBottomSheet : BaseAppStatsBottomSheet<
    LayoutSpeedStatsSheetBinding,
    ItemSpeedStatRowBinding,
    SpeedStatsBottomSheet.SortOption,
    >(SortOption.ALL) {

    enum class SortOption {
        ALL, SPEED, CONNS
    }

    override val includeTotalsInMerge: Boolean = true
    override val changePayload: String = "payload_speed_change"

    override fun inflateSheetBinding(inflater: LayoutInflater, container: ViewGroup?) =
        LayoutSpeedStatsSheetBinding.inflate(inflater, container, false)

    override fun extractSheetViews(binding: LayoutSpeedStatsSheetBinding) = SheetViews(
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

    override fun filterTabs(binding: LayoutSpeedStatsSheetBinding) = listOf(
        binding.btnFilterAll to SortOption.ALL,
        binding.btnFilterSpeed to SortOption.SPEED,
        binding.btnFilterConns to SortOption.CONNS,
    )

    override fun sortMergedStats(merged: Collection<AppStats>, sort: SortOption): List<AppStats> = when (sort) {
        SortOption.ALL -> merged.sortedWith(
            compareByDescending<AppStats> { it.uplinkTotal + it.downlinkTotal }
                .thenByDescending { it.tcpConnections + it.udpConnections }
                .thenBy { it.uid }
        )
        SortOption.SPEED -> merged.sortedWith(
            compareByDescending<AppStats> { it.uplinkTotal + it.downlinkTotal }
                .thenBy { it.uid }
        )
        SortOption.CONNS -> merged.sortedWith(
            compareByDescending<AppStats> { it.tcpConnections + it.udpConnections }
                .thenBy { it.uid }
        )
    }

    override fun areStatsContentsSame(old: AppStats, new: AppStats): Boolean =
        old.tcpConnections == new.tcpConnections &&
            old.udpConnections == new.udpConnections &&
            old.uplink == new.uplink &&
            old.downlink == new.downlink &&
            old.uplinkTotal == new.uplinkTotal &&
            old.downlinkTotal == new.downlinkTotal

    @SuppressLint("SetTextI18n")
    override fun bindHudAndGetMaxTraffic(context: Context, views: SheetViews, sortedList: List<AppStats>): Long {
        val totalUp = sortedList.sumOf { it.uplinkTotal }
        val totalDown = sortedList.sumOf { it.downlinkTotal }
        views.badgeActiveCount.text = "${sortedList.size} 应用"
        views.textHudUp.text = FormatFileSizeCompat.formatFileSize(context, totalUp, DataStore.useIECUnit)
        views.textHudDown.text = FormatFileSizeCompat.formatFileSize(context, totalDown, DataStore.useIECUnit)
        return sortedList.maxOfOrNull { it.uplinkTotal + it.downlinkTotal } ?: 0L
    }

    override fun inflateRowBinding(inflater: LayoutInflater, parent: ViewGroup) =
        ItemSpeedStatRowBinding.inflate(inflater, parent, false)

    override fun rowAppName(row: ItemSpeedStatRowBinding): TextView = row.appName
    override fun rowAppIcon(row: ItemSpeedStatRowBinding): ImageView = row.appIcon

    @SuppressLint("SetTextI18n")
    override fun bindRowStats(row: ItemSpeedStatRowBinding, context: Context, stats: AppStats, maxTraffic: Long) {
        val upTotal = FormatFileSizeCompat.formatFileSize(context, stats.uplinkTotal, DataStore.useIECUnit)
        val downTotal = FormatFileSizeCompat.formatFileSize(context, stats.downlinkTotal, DataStore.useIECUnit)
        row.uploadTotal.text = "↑ $upTotal"
        row.downloadTotal.text = "↓ $downTotal"

        row.badgeTcp.text = "TCP ${stats.tcpConnections}"
        row.badgeUdp.text = "UDP ${stats.udpConnections}"

        val totalTraffic = stats.uplinkTotal + stats.downlinkTotal
        if (maxTraffic > 0 && totalTraffic > 0) {
            row.trafficProgress.progress = ((totalTraffic * 100) / maxTraffic).toInt().coerceIn(1, 100)
            row.trafficProgress.isVisible = true
        } else {
            row.trafficProgress.isVisible = false
        }
    }
}
