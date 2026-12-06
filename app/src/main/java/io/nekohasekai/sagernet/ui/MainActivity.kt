/******************************************************************************
 *                                                                            *
 * Copyright (C) 2021 by nekohasekai <contact-sagernet@sekai.icu>             *
 * Copyright (C) 2021 by Max Lv <max.c.lv@gmail.com>                          *
 * Copyright (C) 2021 by Mygod Studio <contact-shadowsocks-android@mygod.be>  *
 *                                                                            *
 * This program is free software: you can redistribute it and/or modify       *
 * it under the terms of the GNU General Public License as published by       *
 * the Free Software Foundation, either version 3 of the License, or          *
 *  (at your option) any later version.                                       *
 *                                                                            *
 * This program is distributed in the hope that it will be useful,            *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of             *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the              *
 * GNU General Public License for more details.                               *
 *                                                                            *
 * You should have received a copy of the GNU General Public License          *
 * along with this program. If not, see <http://www.gnu.org/licenses/>.       *
 *                                                                            *
 ******************************************************************************/

package io.nekohasekai.sagernet.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.Shader
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.view.ViewOutlineProvider
import android.util.TypedValue
import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.RemoteException
import android.provider.Settings
import android.text.util.Linkify
import android.view.KeyEvent
import android.view.MenuItem
import android.view.WindowManager
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.annotation.IdRes
import androidx.appcompat.app.AlertDialog
import io.nekohasekai.sagernet.bg.test.UrlTestManager
import io.nekohasekai.sagernet.utils.Theme
import io.nekohasekai.sagernet.utils.WallpaperManager
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.setPadding
import androidx.core.view.updatePadding
import androidx.preference.PreferenceDataStore
import com.google.android.material.bottomappbar.BottomAppBar.FAB_ALIGNMENT_MODE_CENTER
import com.google.android.material.bottomappbar.BottomAppBar.FAB_ALIGNMENT_MODE_END
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.navigation.NavigationView
import com.google.android.material.snackbar.Snackbar
import io.nekohasekai.sagernet.*
import io.nekohasekai.sagernet.aidl.AppStats
import io.nekohasekai.sagernet.aidl.ISagerNetService
import io.nekohasekai.sagernet.aidl.TrafficStats
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.SagerConnection
import io.nekohasekai.sagernet.database.*
import io.nekohasekai.sagernet.database.preference.OnPreferenceDataStoreChangeListener
import io.nekohasekai.sagernet.databinding.LayoutMainBinding
import io.nekohasekai.sagernet.fmt.AbstractBean
import io.nekohasekai.sagernet.fmt.Alerts
import io.nekohasekai.sagernet.fmt.PluginEntry
import io.nekohasekai.sagernet.group.GroupInterfaceAdapter
import io.nekohasekai.sagernet.group.GroupUpdater
import io.nekohasekai.sagernet.ktx.*
import io.nekohasekai.sagernet.utils.PackageCache
import io.noties.markwon.Markwon
import libexclavecore.Libexclavecore
import android.widget.ImageView

class MainActivity : ThemedActivity(),
    SagerConnection.Callback,
    OnPreferenceDataStoreChangeListener,
    NavigationView.OnNavigationItemSelectedListener {

    lateinit var binding: LayoutMainBinding
    lateinit var navigation: NavigationView

    val userInterface by lazy { GroupInterfaceAdapter(this) }

    override val onBackPressedCallback = object : OnBackPressedCallback(enabled = false) {
        override fun handleOnBackPressed() {
            displayFragmentWithId(R.id.nav_configuration)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runOnDefaultDispatcher {
            SagerNet.setDynamicShortcuts(this@MainActivity, DataStore.disableToggleShortcut)
        }

        binding = LayoutMainBinding.inflate(layoutInflater)

        if (themeResId !in intArrayOf(
                R.style.Theme_SagerNet_Black, R.style.Theme_SagerNet_LightBlack
            )
        ) {
            navigation = binding.navView
            binding.drawerLayout.removeView(binding.navViewBlack)
        } else {
            navigation = binding.navViewBlack
            binding.drawerLayout.removeView(binding.navView)
        }
        navigation.setNavigationItemSelectedListener(this)
        binding.drawerLayout.setDrawerElevation(0f)
        binding.drawerLayout.setScrimColor(Color.TRANSPARENT)
        navigation.backgroundTintList = null

        val isRtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val insetPx = dp2px(12)
        val cornerRadiusPx = dp2pxf(24)

        navigation.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (isRtl) {
                    outline.setRoundRect(0, 0, view.width - insetPx, view.height, cornerRadiusPx)
                } else {
                    outline.setRoundRect(insetPx, 0, view.width, view.height, cornerRadiusPx)
                }
            }
        }
        navigation.clipToOutline = true
        navigation.elevation = dp2pxf(8)

        val initLp = navigation.layoutParams as? androidx.drawerlayout.widget.DrawerLayout.LayoutParams
        if (initLp != null) {
            initLp.topMargin = dp2px(64)
            initLp.bottomMargin = dp2px(36)
            navigation.layoutParams = initLp
        }
        if (isRtl) {
            navigation.setPadding(0, dp2px(12), insetPx, dp2px(12))
        } else {
            navigation.setPadding(insetPx, dp2px(12), 0, dp2px(12))
        }

        ViewCompat.setOnApplyWindowInsetsListener(navigation) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars()
                        or WindowInsetsCompat.Type.displayCutout()
            )
            val topMargin = bars.top + dp2px(12)
            val bottomMargin = bars.bottom + dp2px(12)
            val lp = v.layoutParams as? androidx.drawerlayout.widget.DrawerLayout.LayoutParams
            if (lp != null && (lp.topMargin != topMargin || lp.bottomMargin != bottomMargin)) {
                lp.topMargin = topMargin
                lp.bottomMargin = bottomMargin
                v.layoutParams = lp
            }
            if (isRtl) {
                v.setPadding(0, dp2px(12), insetPx, dp2px(12))
            } else {
                v.setPadding(insetPx, dp2px(12), 0, dp2px(12))
            }
            insets
        }

        if (savedInstanceState == null) {
            displayFragmentWithId(R.id.nav_configuration)
        }

        binding.cupertinoDock.fab.setOnClickListener {
            if (state.canStop) SagerNet.stopService() else connect.launch(null)
        }
        
        binding.cupertinoDock.speedLayout.setOnClickListener {
            if (state == BaseService.State.Connected) {
                runOnDefaultDispatcher {
                    onMainDispatcher { binding.cupertinoDock.speedLayout.isEnabled = false }
                    try {
                        val elapsed = urlTest()
                        onMainDispatcher {
                            if (elapsed > 0) {
                                snackbar("连接延迟: ${elapsed}ms").show()
                            } else {
                                snackbar("测试失败: 连接超时或无效").show()
                            }
                        }
                    } catch (e: Exception) {
                        onMainDispatcher {
                            snackbar("测试失败: ${e.message}").show()
                        }
                    } finally {
                        onMainDispatcher { binding.cupertinoDock.speedLayout.isEnabled = true }
                    }
                }
            } else {
                snackbar("未连接，无法执行测速").show()
            }
        }

        setContentView(binding.root)

        updateWallpaperBackground()
        
        updateCupertinoTheme()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.coordinator.setRenderEffect(null)
        }

        changeState(BaseService.State.Idle)
        connection.connect(this, this)
        DataStore.configurationStore.registerChangeListener(this)

        if (intent?.action != null) {
            onNewIntent(intent)
        }

        runOnMainDispatcher {
            fun getLicenseKeyName(only: Boolean): String {
                return if (only) "gplv3OnlyAccepted" else "gplv3OrLaterAccepted"
            }
            val only = Libexclavecore.buildWithClash()
            if (DataStore.configurationStore.getBoolean(getLicenseKeyName(only)) != true) {
                DataStore.configurationStore.putBoolean(getLicenseKeyName(only), true)
                DataStore.configurationStore.remove(getLicenseKeyName(!only))
                MaterialAlertDialogBuilder(this@MainActivity).apply {
                    setTitle(R.string.license)
                    setView(
                        TextView(this@MainActivity).apply {
                            setPadding(dp2px(16))
                            text = getString(if (only) {
                                R.string.license_gpl_v3_only
                            } else {
                                R.string.license_gpl_v3_or_later
                            })
                            setTextIsSelectable(true)
                            Linkify.addLinks(this, Linkify.EMAIL_ADDRESSES or Linkify.WEB_URLS)
                        }
                    )
                    setPositiveButton(android.R.string.ok) { _, _ ->
                        requestPermissions()
                    }
                    setOnCancelListener { _ ->
                        requestPermissions()
                    }
                }.create().apply { applyGlassBlur() }.show()
            } else {
                requestPermissions()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (DataStore.hideFromRecentApps) {
            applyHideFromRecentApps(true)
        }
    }

    fun applyHideFromRecentApps(hide: Boolean) {
        try {
            val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
            val tasks = activityManager.appTasks
            if (tasks.isNotEmpty()) {
                val task = tasks[0]
                task.setExcludeFromRecents(hide)
            }
        } catch (e: Exception) {
            Logs.w("Failed to set excludeFromRecents: ${e.message}")
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        if (intent.action == UrlTestManager.ACTION_OPEN_URL_TEST) {
            val currentFragment = supportFragmentManager.findFragmentById(R.id.fragment_holder)
            if (currentFragment is ConfigurationFragment) {
                currentFragment.urlTest()
            } else {
                displayFragment(ConfigurationFragment().apply {
                    arguments = androidx.core.os.bundleOf("open_url_test" to true)
                })
            }
            return
        }

        val uri = intent.data ?: return

        runOnDefaultDispatcher {
            if (uri.scheme == "exclave" && uri.host == "subscription") {
                uri.getQueryParameter("url")?.let {
                    importSubscription(it)
                }
            } else {
                importProfile(uri)
            }
        }
    }

    private fun requestPermissions() {
        if (!DataStore.getInstalledPackagesInited) {
            // For bullshit Chinese OEMs
            DataStore.getInstalledPackagesInited = true
            runOnDefaultDispatcher {
                PackageCache.register()
            }
        }
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!DataStore.postNotificationsPermissionRequested) {
                DataStore.postNotificationsPermissionRequested = true
                if (app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN) {
            if (!DataStore.accessLocalNetworkPermissionRequested) {
                DataStore.accessLocalNetworkPermissionRequested = true
                if (app.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED) {
                    permissions.add(Manifest.permission.ACCESS_LOCAL_NETWORK)
                }
            }
        }
        if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this@MainActivity, permissions.toTypedArray(), 0)
        }
    }

    fun urlTest(): Int {
        val service = connection.service ?: error("not started")
        if (state != BaseService.State.Connected) {
            error("not started")
        }
        return service.urlTest()
    }

    suspend fun importSubscription(uri: String) {
        val group = ProxyGroup(type = GroupType.SUBSCRIPTION).apply {
            subscription = SubscriptionBean().apply {
                link = uri
                name = getString(R.string.subscription)
            }
        }

        onMainDispatcher {

            displayFragmentWithId(R.id.nav_group)

            MaterialAlertDialogBuilder(this@MainActivity).setTitle(R.string.subscription_import)
                .setMessage(getString(R.string.subscription_import_message, uri))
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    runOnDefaultDispatcher {
                        finishImportSubscription(group)
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .create().apply { applyGlassBlur() }.show()

        }

    }

    private suspend fun finishImportSubscription(subscription: ProxyGroup) {
        GroupManager.createGroup(subscription)
        GroupUpdater.startUpdate(subscription, true)
    }

    suspend fun importProfile(uri: Uri) {
        val profile = try {
            parseShareLinks(uri.toString()).getOrNull(0) ?: error(getString(R.string.no_proxies_found))
        } catch (e: Exception) {
            onMainDispatcher {
                alert(e.readableMessage).show()
            }
            return
        }

        onMainDispatcher {
            MaterialAlertDialogBuilder(this@MainActivity).setTitle(R.string.profile_import)
                .setMessage(getString(R.string.profile_import_message, profile.displayName()))
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    runOnDefaultDispatcher {
                        finishImportProfile(profile)
                    }
                }
                .setNegativeButton(android.R.string.cancel, null)
                .create().apply { applyGlassBlur() }.show()
        }

    }

    private suspend fun finishImportProfile(profile: AbstractBean) {
        val targetId = DataStore.selectedGroupForImport()

        ProfileManager.createProfile(targetId, profile)

        onMainDispatcher {
            displayFragmentWithId(R.id.nav_configuration)

            snackbar(resources.getQuantityString(R.plurals.added, 1, 1)).show()
        }
    }

    override fun missingPlugin(profileName: String, pluginName: String) {
        val pluginEntity = PluginEntry.find(pluginName)
        if (pluginEntity == null) {
            snackbar(getString(R.string.plugin_unknown, pluginName)).show()
            return
        }

        MaterialAlertDialogBuilder(this).setTitle(R.string.missing_plugin)
            .setMessage(
                getString(
                    R.string.profile_requiring_plugin, profileName, getString(pluginEntity.nameId)
                )
            ).create().apply { applyGlassBlur() }.show()
    }

    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        if (item.isChecked) binding.drawerLayout.closeDrawers() else {
            return displayFragmentWithId(item.itemId)
        }
        return true
    }


    fun updateWallpaperBackground() {
        val bgImage = findViewById<ImageView>(R.id.global_bg_image) ?: return
        val isNight = Theme.usingNightMode()
        val isPureBlack = isNight && DataStore.amoledPureBlack
        val blurRadius = DataStore.wallpaperBlurRadius.toFloat().coerceIn(0f, 80f)

        if (isPureBlack && !Theme.isWallpaperTheme()) {
            bgImage.setImageDrawable(null)
            binding.coordinator.setBackgroundColor(Color.BLACK)
            window.setBackgroundDrawable(ColorDrawable(Color.BLACK))
            return
        }

        if (Theme.isWallpaperTheme()) {
            val drawable = WallpaperManager.loadWallpaperDrawable(this, DataStore.currentWallpaperPath)
            if (drawable != null) {
                bgImage.setImageDrawable(drawable)
                bgImage.alpha = if (isNight) 0.85f else 0.92f
                binding.coordinator.setBackgroundColor(
                    if (isNight) Color.parseColor("#33000000") else Color.parseColor("#1AFFFFFF")
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (blurRadius > 0f) {
                        bgImage.setRenderEffect(RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP))
                    } else {
                        bgImage.setRenderEffect(null)
                    }
                }
                return
            }
        }
        bgImage.setImageResource(R.drawable.bg_mesh_gradient)
        bgImage.alpha = if (isNight) 0.70f else 0.88f
        binding.coordinator.setBackgroundResource(R.color.cupertino_window_bg)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (blurRadius > 0f) {
                bgImage.setRenderEffect(RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP))
            } else {
                bgImage.setRenderEffect(null)
            }
        }
    }

    fun displayFragment(fragment: ToolbarFragment) {
        binding.cupertinoDock.animate().translationY(0f).setDuration(225).start()
        binding.cupertinoDock.showPanel()
        updateWallpaperBackground()

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_holder, fragment)
            .commitAllowingStateLoss()
        binding.drawerLayout.closeDrawers()
    }

    fun displayFragmentWithId(@IdRes id: Int): Boolean {
        when (id) {
            R.id.nav_configuration -> {
                displayFragment(ConfigurationFragment())
                connection.bandwidthTimeout = connection.bandwidthTimeout
            }
            R.id.nav_group -> displayFragment(GroupFragment())
            R.id.nav_route -> displayFragment(RouteFragment())
            R.id.nav_settings -> displayFragment(SettingsFragment())
            R.id.nav_traffic -> {
                displayFragment(TrafficFragment())
                connection.trafficTimeout = connection.trafficTimeout
            }
            R.id.nav_tools -> displayFragment(ToolsFragment())
            R.id.nav_logcat -> displayFragment(LogcatFragment())
            R.id.nav_about -> displayFragment(AboutFragment())
            else -> return false
        }
        navigation.menu.findItem(id).isChecked = true
        return true
    }

    fun ruleCreated() {
        navigation.menu.findItem(R.id.nav_route).isChecked = true
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_holder, RouteFragment())
            .commitAllowingStateLoss()
        if (SagerNet.started) {
            snackbar(getString(R.string.restart)).setAction(R.string.apply) {
                SagerNet.reloadService()
            }.show()
        }
    }

    var state = BaseService.State.Idle

    private fun updateCupertinoTheme() {
        val colorAccent = Theme.getAccentColor(this)
        binding.cupertinoDock.setAccentColor(colorAccent)
        
        val isNight = io.nekohasekai.sagernet.utils.Theme.usingNightMode()
        
        binding.ambientGlow.backgroundTintList = ColorStateList.valueOf(colorAccent)
        binding.ambientGlow.alpha = if (isNight) 0f else 0.1f
        binding.ambientGlow.visibility = if (isNight) View.GONE else View.VISIBLE
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.ambientGlow.setRenderEffect(
                RenderEffect.createBlurEffect(40f, 40f, Shader.TileMode.DECAL)
            )
        }
        
        if (isNight) {
            window.navigationBarColor = android.graphics.Color.BLACK
        }
    }

    private fun changeState(
        state: BaseService.State,
        msg: String? = null,
        animate: Boolean = false,
    ) {
        val started = state == BaseService.State.Connected

        if (!started) {
            statsUpdated(emptyList())
        }

        binding.cupertinoDock.changeState(state)
        if (msg != null) snackbar(msg).show()
        this.state = state

        when (state) {
            BaseService.State.Connected, BaseService.State.Stopped -> {
                statsUpdated(emptyList())
                runOnDefaultDispatcher {
                    // refresh view
                    ProfileManager.postUpdate(DataStore.currentProfile)
                }
            }
            else -> {}
        }
    }

    override fun snackbarInternal(text: CharSequence): Snackbar {
        return Snackbar.make(binding.coordinator, text, Snackbar.LENGTH_LONG).apply {
            anchorView = binding.cupertinoDock.fab
        }
    }

    override fun stateChanged(state: BaseService.State, profileName: String?, msg: String?) {
        changeState(state, msg, true)
        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_holder)
        (fragment as? DashboardFragment)?.stateChanged(state, profileName)
        (fragment as? ConfigurationFragment)?.apply {
            stateChanged(state, profileName)
            refreshAllSelections()
        }
    }

    private fun hasActiveStatsSheet(fm: androidx.fragment.app.FragmentManager): Boolean {
        return fm.fragments.any { fragment ->
            ((fragment is SpeedStatsBottomSheet || fragment is ConnectionsBottomSheet) &&
                fragment.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) ||
                (fragment.isAdded && hasActiveStatsSheet(fragment.childFragmentManager))
        }
    }

    fun updateTrafficTimeout() {
        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_holder)
        val hasActiveSheet = hasActiveStatsSheet(supportFragmentManager)
        val desired = when {
            hasActiveSheet -> 1000L
            fragment is TrafficFragment && fragment.isResumed -> 1500L
            fragment is ConfigurationFragment &&
                fragment.needsAppStatsUpdates() -> 1500L
            else -> 0L
        }
        if (connection.trafficTimeout != desired) {
            connection.trafficTimeout = desired
        }
    }

    override fun statsUpdated(stats: List<AppStats>) {
        (supportFragmentManager.findFragmentById(R.id.fragment_holder) as? TrafficFragment)?.emitStats(
            stats
        )
        (supportFragmentManager.findFragmentById(R.id.fragment_holder) as? ConfigurationFragment)?.appStatsUpdated(
            stats
        )
        (supportFragmentManager.findFragmentById(R.id.fragment_holder) as? DashboardFragment)?.appStatsUpdated(
            stats
        )
    }

    override fun routeAlert(type: Int, routeName: String) {
        val markwon = Markwon.create(this)
        when (type) {
            Alerts.ROUTE_ALERT_NOT_VPN -> {
                val message = markwon.toMarkdown(getString(R.string.route_need_vpn, routeName))
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
            Alerts.ROUTE_ALERT_NEED_COARSE_LOCATION_ACCESS -> {
                val message = markwon.toMarkdown(getString(R.string.route_need_coarse_location, routeName))
                MaterialAlertDialogBuilder(this).setTitle(R.string.missing_permission)
                    .setMessage(message)
                    .setNeutralButton(R.string.open_settings) { _, _ ->
                        try {
                            startActivity(Intent().apply {
                                action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                data = Uri.fromParts(
                                    "package", packageName, null
                                )
                            })
                        } catch (e: Exception) {
                            snackbar(e.readableMessage).show()
                        }
                    }
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            Alerts.ROUTE_ALERT_NEED_FINE_LOCATION_ACCESS -> {
                val message = markwon.toMarkdown(getString(R.string.route_need_fine_location, routeName))
                MaterialAlertDialogBuilder(this).setTitle(R.string.missing_permission)
                    .setMessage(message)
                    .setNeutralButton(R.string.open_settings) { _, _ ->
                        try {
                            startActivity(Intent().apply {
                                action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                data = Uri.fromParts(
                                    "package", packageName, null
                                )
                            })
                        } catch (e: Exception) {
                            snackbar(e.readableMessage).show()
                        }
                    }
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            Alerts.ROUTE_ALERT_NEED_BACKGROUND_LOCATION_ACCESS -> {
                val message = markwon.toMarkdown(getString(R.string.route_need_background_location, routeName))
                MaterialAlertDialogBuilder(this).setTitle(R.string.missing_permission)
                    .setMessage(message)
                    .setNeutralButton(R.string.open_settings) { _, _ ->
                        try {
                            startActivity(Intent().apply {
                                action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                data = Uri.fromParts(
                                    "package", packageName, null
                                )
                            })
                        } catch (e: Exception) {
                            snackbar(e.readableMessage).show()
                        }
                    }
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            Alerts.ROUTE_ALERT_LOCATION_DISABLED -> {
                val message = markwon.toMarkdown(getString(R.string.route_need_location_enabled, routeName))
                MaterialAlertDialogBuilder(this).setTitle(R.string.location_disabled)
                    .setMessage(message)
                    .setNeutralButton(R.string.open_settings) { _, _ ->
                        try {
                            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (e: Exception) {
                            snackbar(e.readableMessage).show()
                        }
                    }
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }
            Alerts.ROUTE_ALERT_ALL_PACKAGES_UNINSTALLED -> {
                val message = markwon.toMarkdown("Ignored $routeName because all packages are uninstalled.")
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    val connection = SagerConnection(true)
    override fun onServiceConnected(service: ISagerNetService) = changeState(try {
        BaseService.State.entries[service.state].also {
            SagerNet.started = it.canStop
        }
    } catch (_: RemoteException) {
        BaseService.State.Idle
    })

    override fun onServiceDisconnected() = changeState(BaseService.State.Idle)
    override fun onBinderDied() {
        connection.disconnect(this)
        connection.connect(this, this)
    }

    private val connect = registerForActivityResult(VpnRequestActivity.StartService()) {
        if (it) snackbar(R.string.vpn_permission_denied).show()
    }

    override fun trafficUpdated(profileId: Long, stats: TrafficStats, isCurrent: Boolean) {
        if (profileId == 0L) return

        if (isCurrent) {
            binding.cupertinoDock.updateTraffic(stats.txRateProxy, stats.rxRateProxy)
            val fragment = supportFragmentManager.findFragmentById(R.id.fragment_holder)
            (fragment as? DashboardFragment)?.trafficUpdated(stats)
            (fragment as? ConfigurationFragment)?.trafficUpdated(stats)
        }

        runOnDefaultDispatcher {
            ProfileManager.postTrafficUpdated(profileId, stats)
        }
    }

    override fun profilePersisted(profileId: Long) {
        runOnDefaultDispatcher {
            ProfileManager.postUpdate(profileId)
        }
    }

    override fun observatoryResultsUpdated(groupId: Long) {
        runOnDefaultDispatcher {
            GroupManager.postReload(groupId)
        }
    }

    override fun onPreferenceDataStoreChanged(store: PreferenceDataStore, key: String) {
        when (key) {
            Key.WALLPAPER_THEME_ENABLED, Key.CURRENT_WALLPAPER_PATH -> {
                runOnMainDispatcher {
                    updateWallpaperBackground()
                }
            }
            Key.SERVICE_MODE -> onBinderDied()
            Key.PROXY_APPS, Key.BYPASS_MODE, Key.INDIVIDUAL -> {
                if (state.canStop) {
                    snackbar(getString(R.string.restart)).setAction(R.string.apply) {
                        SagerNet.reloadService()
                    }.show()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        connection.bandwidthTimeout = 1000
        GroupManager.userInterface = userInterface
    }

    override fun onStop() {
        connection.bandwidthTimeout = 0
        GroupManager.userInterface = null
        super.onStop()
    }

    override fun onDestroy() {
        if (GroupManager.userInterface === userInterface) {
            GroupManager.userInterface = null
        }
        DataStore.configurationStore.unregisterChangeListener(this)
        connection.disconnect(this)
        super.onDestroy()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                if (super.onKeyDown(keyCode, event)) return true
                binding.drawerLayout.open()
                navigation.requestFocus()
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                if (binding.drawerLayout.isOpen) {
                    binding.drawerLayout.close()
                    return true
                }
            }
        }

        if (super.onKeyDown(keyCode, event)) return true
        if (binding.drawerLayout.isOpen) return false

        val fragment = supportFragmentManager.findFragmentById(R.id.fragment_holder) as? ToolbarFragment
        return fragment != null && fragment.onKeyDown(keyCode, event)
    }

}