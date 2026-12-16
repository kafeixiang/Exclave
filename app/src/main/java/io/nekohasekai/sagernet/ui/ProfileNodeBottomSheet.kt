package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.database.ProxyGroup
import io.nekohasekai.sagernet.database.SagerDatabase
import io.nekohasekai.sagernet.databinding.ItemProfileNodeRowBinding
import io.nekohasekai.sagernet.databinding.LayoutProfileNodeSheetBinding
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.VLESSBean
import io.nekohasekai.sagernet.ktx.applyItemEntryAnimation
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import io.nekohasekai.sagernet.ktx.runOnMainDispatcher
import io.nekohasekai.sagernet.utils.Theme

class ProfileNodeBottomSheet : CupertinoBottomSheetDialogFragment {

    override val cupertinoBlurBehindRadius: Int = 80

    private var onSelectedChanged: (() -> Unit)? = null

    constructor() : super()

    constructor(onSelectedChanged: () -> Unit) : super() {
        this.onSelectedChanged = onSelectedChanged
    }

    private var _binding: LayoutProfileNodeSheetBinding? = null
    private val binding get() = _binding!!

    private var currentFilterGroupId: Long = -999L
    private var allGroups: List<ProxyGroup> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = LayoutProfileNodeSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        applyThemeStyles()

        binding.sheetRecycler.layoutManager = LinearLayoutManager(context)
        binding.sheetRecycler.itemAnimator = null

        binding.btnSheetUrlTest.setOnClickListener {
            val mainActivity = activity as? MainActivity ?: return@setOnClickListener
            if (mainActivity.state != BaseService.State.Connected) {
                mainActivity.snackbar(getString(R.string.not_connected)).show()
                return@setOnClickListener
            }
            binding.btnSheetUrlTest.isEnabled = false
            runOnDefaultDispatcher {
                try {
                    val elapsed = mainActivity.urlTest()
                    runOnMainDispatcher {
                        if (elapsed > 0) {
                            mainActivity.snackbar(getString(R.string.connection_test_available, elapsed)).show()
                        } else {
                            mainActivity.snackbar(getString(R.string.connection_test_error, getString(R.string.connection_test_timeout))).show()
                        }
                    }
                } catch (e: Exception) {
                    runOnMainDispatcher {
                        mainActivity.snackbar(getString(R.string.connection_test_error, e.message ?: e.toString())).show()
                    }
                } finally {
                    runOnMainDispatcher {
                        if (_binding != null) {
                            binding.btnSheetUrlTest.isEnabled = true
                        }
                    }
                    loadData()
                }
            }
        }

        loadData()
    }

    private fun applyThemeStyles() {
        val b = _binding ?: return
        val context = context ?: return
        applyCupertinoSheetChrome(
            rootView = b.root,
            contentContainer = b.sheetContentContainer,
            backgroundContainer = b.sheetBackgroundContainer,
            bgMesh = b.sheetBgMesh,
            ambientGlow = b.sheetAmbientGlow,
            frostedTint = b.sheetFrostedTint,
        )

        val isNight = Theme.usingNightMode()
        val accent = Theme.getAccentColor(context)
        // Refined Frosted Glass "全部测速" button (Capsule border & accent tint)
        b.btnSheetUrlTest.strokeColor = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, if (isNight) 160 else 180))
        b.btnSheetUrlTest.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, if (isNight) 36 else 22))
        b.btnSheetUrlTest.setTextColor(accent)
    }

    private fun loadData() {
        val ctx = context ?: return
        runOnDefaultDispatcher {
            val groups = SagerDatabase.groupDao.allGroups()
            allGroups = groups

            val allProxies = SagerDatabase.proxyDao.getAll()
            val totalCount = allProxies.size
            val groupCounts = allProxies.groupingBy { it.groupId }.eachCount()

            if (currentFilterGroupId == -999L) {
                currentFilterGroupId = DataStore.selectedGroup.takeIf { it > 0L }
                    ?: (if (groups.size > 1) -1L else groups.firstOrNull()?.id ?: 0L)
            }

            val proxies = when {
                currentFilterGroupId == -1L -> allProxies
                currentFilterGroupId > 0L -> SagerDatabase.proxyDao.getByGroup(currentFilterGroupId)
                else -> emptyList()
            }

            val selectedProxyId = DataStore.selectedProxy

            runOnMainDispatcher {
                val b = _binding ?: return@runOnMainDispatcher
                if (!isAdded) return@runOnMainDispatcher

                // 1. Update Subtitle: e.g. "3 个可用节点 · 当前连接正常"
                val isZh = ctx.resources.configuration.locales[0].language.startsWith("zh")
                val isConnected = (activity as? MainActivity)?.state == BaseService.State.Connected
                val statusDesc = if (isZh) {
                    if (isConnected) "当前连接正常" else "未连接"
                } else {
                    if (isConnected) "Connected" else "Disconnected"
                }
                b.sheetSubtitle.text = if (isZh) {
                    "${proxies.size} 个可用节点 · $statusDesc"
                } else {
                    "${proxies.size} available nodes · $statusDesc"
                }

                // 2. Setup Segmented Group Tabs with counts and even distribution
                setupGroupTabs(groups, groupCounts, totalCount)

                // 3. Dynamic Height & Empty State
                updateStatsContainerHeight(b.emptyText, b.sheetRecycler, b.recyclerContainer, proxies.size)

                // 4. Update Adapter
                b.sheetRecycler.adapter = ProxyAdapter(proxies, selectedProxyId)
            }
        }
    }

    private fun setupGroupTabs(
        groups: List<ProxyGroup>,
        groupCounts: Map<Long, Int>,
        totalCount: Int
    ) {
        val b = _binding ?: return
        val ctx = context ?: return
        if (groups.size <= 1) {
            b.scrollGroupTabs.isVisible = false
            return
        }

        b.scrollGroupTabs.isVisible = true
        b.layoutGroupTabs.removeAllViews()

        val isNight = Theme.usingNightMode()
        val totalTabs = 1 + groups.size
        val shouldDistributeEvenly = totalTabs <= 4

        // Helper to add a tab
        fun addTab(title: String, groupId: Long) {
            val isSelected = currentFilterGroupId == groupId
            val tab = TextView(ctx).apply {
                text = title
                gravity = Gravity.CENTER
                textSize = 12f
                typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

                layoutParams = if (shouldDistributeEvenly) {
                    LinearLayout.LayoutParams(0, dp2px(32), 1f).apply {
                        setMargins(dp2px(1), 0, dp2px(1), 0)
                    }
                } else {
                    setPadding(dp2px(14), 0, dp2px(14), 0)
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp2px(32)).apply {
                        setMargins(dp2px(2), 0, dp2px(2), 0)
                    }
                }

                if (isSelected) {
                    setBackgroundResource(R.drawable.bg_segment_tab_selected)
                    setTextColor(if (isNight) Color.WHITE else Color.BLACK)
                } else {
                    setBackgroundResource(R.drawable.bg_segment_tab_unselected)
                    setTextColor(if (isNight) Color.parseColor("#999999") else Color.parseColor("#666666"))
                }

                setOnClickListener {
                    if (currentFilterGroupId != groupId) {
                        currentFilterGroupId = groupId
                        if (groupId > 0L) {
                            DataStore.selectedGroup = groupId
                        }
                        loadData()
                    }
                }
            }
            b.layoutGroupTabs.addView(tab)
        }

        // "全部" Tab with count
        val isZh = ctx.resources.configuration.locales[0].language.startsWith("zh")
        val allLabel = if (isZh) "全部 ($totalCount)" else "All ($totalCount)"
        addTab(allLabel, -1L)

        // Groups with counts
        groups.forEach { group ->
            val count = groupCounts[group.id] ?: 0
            val groupLabel = "${group.displayName()} ($count)"
            addTab(groupLabel, group.id)
        }
    }

    private inner class ProxyAdapter(
        private val list: List<ProxyEntity>,
        private val selectedProxyId: Long
    ) : RecyclerView.Adapter<ProxyAdapter.ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val inflater = LayoutInflater.from(parent.context)
            return ViewHolder(ItemProfileNodeRowBinding.inflate(inflater, parent, false))
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.itemView.applyItemEntryAnimation(position)
            holder.bind(list[position])
        }

        override fun getItemCount(): Int = list.size

        inner class ViewHolder(val binding: ItemProfileNodeRowBinding) :
            RecyclerView.ViewHolder(binding.root) {

            @SuppressLint("SetTextI18n")
            fun bind(proxy: ProxyEntity) {
                val ctx = itemView.context
                val isNight = Theme.usingNightMode()
                val accent = Theme.getAccentColor(ctx)
                val isSelected = proxy.id == selectedProxyId

                // 1. Authentic Cupertino Frosted Liquid Glass Card Styling
                binding.cardNode.setCardBackgroundColor(Theme.getCardBackgroundColor(ctx, isSelected))
                binding.cardNode.strokeColor = Theme.getCardStrokeColor(ctx, isSelected)
                binding.cardNode.strokeWidth =
                    if (isSelected) (1.5f * resources.displayMetrics.density + 0.5f).toInt() else dp2px(1)
                binding.cardNode.radius = dp2px(16).toFloat()

                // 2. Node Icon Container: Paper plane proxy glyph
                binding.itemIcon.setImageResource(R.drawable.ic_paper_plane_up)
                if (isSelected) {
                    binding.iconContainer.backgroundTintList = ColorStateList.valueOf(
                        ColorUtils.setAlphaComponent(accent, if (isNight) 55 else 36)
                    )
                    binding.itemIcon.imageTintList = ColorStateList.valueOf(accent)
                } else {
                    binding.iconContainer.backgroundTintList = ColorStateList.valueOf(
                        if (isNight) Color.argb(40, 255, 255, 255) else Color.argb(18, 0, 0, 0)
                    )
                    binding.itemIcon.imageTintList = ColorStateList.valueOf(
                        if (isNight) Color.parseColor("#9A9AA6") else Color.parseColor("#6E6E73")
                    )
                }

                // 3. Node Title
                binding.itemTitle.text = proxy.displayName()

                // 4. Protocol Type Pill (Restrained Apple-style micro-capsule)
                binding.itemTypePill.text = proxy.displayDetailedType()
                val pillBg = if (isNight) Color.argb(180, 50, 50, 58) else Color.argb(160, 230, 232, 238)
                val pillText = if (isNight) Color.parseColor("#E0E0E6") else Color.parseColor("#3C3C43")
                binding.itemTypePill.backgroundTintList = ColorStateList.valueOf(pillBg)
                binding.itemTypePill.setTextColor(pillText)

                // 5. Subtitle (Reality / Vision / Transport / Port or Group Name)
                val address = try { proxy.displayAddress() } catch (_: Exception) { "" }
                val groupName = allGroups.find { it.id == proxy.groupId }?.displayName() ?: ""
                val bean = try { proxy.requireBean() } catch (_: Exception) { null }
                val isZh = ctx.resources.configuration.locales[0].language.startsWith("zh")

                val details = mutableListOf<String>()
                if (bean is StandardV2RayBean) {
                    if (!bean.security.isNullOrBlank() && bean.security != "none") {
                        details.add(bean.security.replaceFirstChar { it.uppercase() })
                    }
                    if (!bean.type.isNullOrBlank()) {
                        details.add(bean.type.uppercase())
                    }
                    if (bean is VLESSBean && !bean.flow.isNullOrBlank() && bean.flow.contains("vision", ignoreCase = true)) {
                        details.add("Vision")
                    }
                    if (bean.serverPort != null && bean.serverPort > 0) {
                        details.add(if (isZh) "端口 ${bean.serverPort}" else "Port ${bean.serverPort}")
                    }
                } else if (bean != null) {
                    if (bean.serverPort != null && bean.serverPort > 0) {
                        details.add(if (isZh) "端口 ${bean.serverPort}" else "Port ${bean.serverPort}")
                    }
                }

                val subText = when {
                    details.isNotEmpty() -> details.joinToString(" · ")
                    address.isNotBlank() && address != proxy.displayName() -> address
                    groupName.isNotBlank() -> groupName
                    else -> address
                }
                binding.itemSubtitle.text = subText
                binding.itemSubtitle.isVisible = subText.isNotBlank()

                // 6. Ping Latency Pill with circular signal dot
                val pingBg = if (isNight) Color.argb(180, 42, 42, 50) else Color.argb(160, 236, 238, 242)
                binding.itemPingContainer.backgroundTintList = ColorStateList.valueOf(pingBg)
                when {
                    proxy.status == 1 && proxy.ping > 0 -> {
                        binding.itemPingDot.isVisible = true
                        val dotColor = when {
                            proxy.ping <= 500 -> ContextCompat.getColor(ctx, R.color.cupertino_green)
                            proxy.ping <= 1000 -> Color.parseColor("#FF9500")
                            else -> ContextCompat.getColor(ctx, R.color.material_red_500)
                        }
                        binding.itemPingDot.backgroundTintList = ColorStateList.valueOf(dotColor)
                        binding.itemPingPill.text = "${proxy.ping} ms"
                        binding.itemPingPill.setTextColor(if (isNight) Color.parseColor("#E0E0E6") else Color.parseColor("#2C2C2E"))
                    }
                    proxy.status == 2 || proxy.status == 3 || proxy.status < 0 -> {
                        binding.itemPingDot.isVisible = false
                        binding.itemPingPill.text = ctx.getString(R.string.unavailable)
                        binding.itemPingPill.setTextColor(ContextCompat.getColor(ctx, R.color.material_red_500))
                    }
                    else -> {
                        binding.itemPingDot.isVisible = false
                        binding.itemPingPill.text = "-- ms"
                        binding.itemPingPill.setTextColor(ContextCompat.getColor(ctx, R.color.material_grey_500))
                    }
                }

                // 7. Active Circular Checkmark Badge
                if (isSelected) {
                    binding.itemCheck.isVisible = true
                    binding.itemCheck.backgroundTintList = ColorStateList.valueOf(accent)
                    binding.itemCheck.imageTintList = ColorStateList.valueOf(Color.WHITE)
                } else {
                    binding.itemCheck.isVisible = false
                }

                // 8. Card Click
                binding.cardNode.setOnClickListener {
                    DataStore.selectedGroup = proxy.groupId
                    DataStore.selectedProxy = proxy.id
                    if (SagerNet.started) {
                        SagerNet.reloadService()
                    }
                    onSelectedChanged?.invoke()
                    dismiss()
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
