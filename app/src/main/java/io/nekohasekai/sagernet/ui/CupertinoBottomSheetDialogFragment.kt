package io.nekohasekai.sagernet.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.card.MaterialCardView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.aidl.AppStats
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.getColorAttr
import io.nekohasekai.sagernet.utils.Theme
import io.nekohasekai.sagernet.utils.WallpaperManager

/**
 * Shared base class for Cupertino frosted-glass bottom sheets.
 * Centralizes transparent dialog chrome, height clamping, frosted blur background,
 * ambient theme glow, and classic Material fallback styling.
 */
abstract class CupertinoBottomSheetDialogFragment : BottomSheetDialogFragment() {

    protected open val maxHeightFraction: Float = 0.72f
    protected open val cupertinoDimAmount: Float = 0.28f
    protected open val cupertinoBlurBehindRadius: Int? = null

    override fun getTheme(): Int = R.style.ThemeOverlay_SagerNet_BottomSheetDialog_Transparent

    override fun onStart() {
        super.onStart()
        // Eliminate sharp right angles by clearing any backgrounds on the container frame and window
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            if (Theme.isCupertino()) {
                setDimAmount(cupertinoDimAmount)
                val blurRadius = cupertinoBlurBehindRadius
                if (blurRadius != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    attributes = attributes.apply { blurBehindRadius = blurRadius }
                }
            }
        }
        (dialog as? BottomSheetDialog)?.findViewById<FrameLayout>(
            com.google.android.material.R.id.design_bottom_sheet
        )?.let { bottomSheet ->
            ViewCompat.setBackground(bottomSheet, null)
            ViewCompat.setBackgroundTintList(bottomSheet, ColorStateList.valueOf(Color.TRANSPARENT))

            val behavior = BottomSheetBehavior.from(bottomSheet)
            behavior.isFitToContents = true
            behavior.skipCollapsed = true
            behavior.state = BottomSheetBehavior.STATE_EXPANDED
            behavior.maxHeight = (resources.displayMetrics.heightPixels * maxHeightFraction).toInt()

            bottomSheet.layoutParams = bottomSheet.layoutParams.apply {
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }
        (view?.parent as? View)?.let { parent ->
            parent.background = null
        }
    }

    protected fun applyCupertinoSheetChrome(
        rootView: View,
        contentContainer: View,
        backgroundContainer: View,
        bgMesh: ImageView,
        ambientGlow: View,
        frostedTint: View,
    ) {
        val context = context ?: return
        val isCupertino = Theme.isCupertino()
        val isNight = Theme.usingNightMode()
        val isPureBlack = isNight && DataStore.amoledPureBlack
        val accent = Theme.getAccentColor(context)
        val topRadius = dp2px(28).toFloat()

        // 1. Root container outline clipping (guarantees top 28dp corners with zero leakage)
        rootView.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height + topRadius.toInt(), topRadius)
            }
        }
        rootView.clipToOutline = true

        // Keep background container height strictly synchronized with content container height
        contentContainer.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val h = bottom - top
            if (h > 0 && backgroundContainer.layoutParams.height != h) {
                backgroundContainer.layoutParams = backgroundContainer.layoutParams.apply {
                    height = h
                }
            }
        }
        val currentContentH = contentContainer.height
        if (currentContentH > 0 && backgroundContainer.layoutParams.height != currentContentH) {
            backgroundContainer.layoutParams = backgroundContainer.layoutParams.apply {
                height = currentContentH
            }
        }

        if (isCupertino) {
            val isWallpaper = Theme.isWallpaperTheme()
            backgroundContainer.isVisible = true

            if (isWallpaper) {
                val windowBgColor = if (isNight) {
                    if (isPureBlack) Color.BLACK else Color.parseColor("#121216")
                } else {
                    ContextCompat.getColor(context, R.color.cupertino_window_bg)
                }
                backgroundContainer.setBackgroundColor(windowBgColor)

                val wallpaper = WallpaperManager.loadWallpaperDrawable(context, DataStore.currentWallpaperPath)
                bgMesh.isVisible = true
                bgMesh.setImageDrawable(wallpaper ?: Theme.createCupertinoBackdropDrawable(context))
                bgMesh.alpha = if (isNight) 0.70f else 0.88f

                val blurRadius = DataStore.wallpaperBlurRadius.toFloat().coerceIn(30f, 80f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bgMesh.setRenderEffect(
                        RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP)
                    )
                }

                ambientGlow.isVisible = !isNight
                if (!isNight) {
                    ambientGlow.backgroundTintList = ColorStateList.valueOf(accent)
                    ambientGlow.alpha = 0.14f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        ambientGlow.setRenderEffect(
                            RenderEffect.createBlurEffect(50f, 50f, Shader.TileMode.DECAL)
                        )
                    }
                }

                val baseTint = if (isNight) Color.argb(165, 18, 18, 24) else Color.argb(135, 242, 244, 248)
                val accentHint = ColorUtils.setAlphaComponent(accent, if (isNight) 20 else 12)
                frostedTint.isVisible = true
                frostedTint.setBackgroundColor(ColorUtils.compositeColors(accentHint, baseTint))
            } else if (isNight) {
                // Pure OLED black bottom sheet in Cupertino night mode (FlClash style)
                backgroundContainer.setBackgroundColor(Color.BLACK)
                bgMesh.isVisible = false
                bgMesh.setImageDrawable(null)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bgMesh.setRenderEffect(null)
                }
                ambientGlow.isVisible = false
                frostedTint.isVisible = false
            } else {
                // Soft pastel Gaussian-blurred backdrop preserving original Liquid Glass logic
                backgroundContainer.setBackgroundColor(ContextCompat.getColor(context, R.color.cupertino_window_bg))
                bgMesh.isVisible = true
                bgMesh.setImageDrawable(Theme.createCupertinoBackdropDrawable(context))
                bgMesh.alpha = 0.85f
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bgMesh.setRenderEffect(
                        RenderEffect.createBlurEffect(45f, 45f, Shader.TileMode.CLAMP)
                    )
                }
                val glowIntensity = DataStore.backdropGlowIntensity.coerceIn(0, 100)
                val morandiGlow = Theme.getMorandiGlowColor(context)
                ambientGlow.isVisible = glowIntensity > 0
                if (glowIntensity > 0) {
                    ambientGlow.backgroundTintList = ColorStateList.valueOf(morandiGlow)
                    ambientGlow.alpha = 0.06f + (glowIntensity / 100f) * 0.14f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        ambientGlow.setRenderEffect(
                            RenderEffect.createBlurEffect(50f, 50f, Shader.TileMode.DECAL)
                        )
                    }
                }
                val baseTint = Color.argb(110, 242, 244, 248)
                val accentHint = ColorUtils.setAlphaComponent(morandiGlow, (14 * (glowIntensity / 100f)).toInt())
                frostedTint.isVisible = true
                frostedTint.setBackgroundColor(ColorUtils.compositeColors(accentHint, baseTint))
            }

            val rimStrokeColor = if (isNight) Color.argb(45, 255, 255, 255) else Color.argb(80, 255, 255, 255)
            rootView.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    topRadius, topRadius,
                    topRadius, topRadius,
                    0f, 0f,
                    0f, 0f
                )
                setColor(Color.TRANSPARENT)
                setStroke(dp2px(1), rimStrokeColor)
            }
        } else {
            backgroundContainer.isVisible = false
            bgMesh.isVisible = false
            ambientGlow.isVisible = false
            frostedTint.isVisible = false
            rootView.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadii = floatArrayOf(
                    topRadius, topRadius,
                    topRadius, topRadius,
                    0f, 0f,
                    0f, 0f
                )
                setColor(Theme.getClassicListBackgroundColor())
            }
        }
    }

    protected fun applySegmentContainerStyle(segmentContainer: View) {
        val context = context ?: return
        val isCupertino = Theme.isCupertino()
        val isNight = Theme.usingNightMode()
        val accent = Theme.getAccentColor(context)
        val segmentBgColor = if (isCupertino) {
            val base = if (isNight) Color.argb(140, 32, 32, 38) else Color.argb(140, 222, 224, 230)
            ColorUtils.compositeColors(ColorUtils.setAlphaComponent(accent, if (isNight) 20 else 14), base)
        } else {
            if (isNight) Color.rgb(36, 36, 40) else Color.rgb(230, 230, 235)
        }
        segmentContainer.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp2px(11).toFloat()
            setColor(segmentBgColor)
        }
    }

    protected fun applySegmentTabStyles(tabs: List<Pair<TextView, Boolean>>) {
        val context = context ?: return
        val textColorPrimary = context.getColorAttr(android.R.attr.textColorPrimary)
        val textColorSecondary = context.getColorAttr(android.R.attr.textColorSecondary)

        for ((tab, selected) in tabs) {
            tab.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp2px(9).toFloat()
                if (selected) {
                    setColor(Theme.getCardBackgroundColor(context, false))
                    setStroke(dp2px(1), Theme.getCardStrokeColor(context, false))
                } else {
                    setColor(Color.TRANSPARENT)
                }
            }
            tab.setTextColor(if (selected) textColorPrimary else textColorSecondary)
        }
    }

    protected fun updateStatsContainerHeight(
        emptyView: View,
        recyclerView: View,
        recyclerContainer: View,
        itemCount: Int,
    ) {
        val isEmpty = itemCount == 0
        if (emptyView.isVisible != isEmpty) {
            emptyView.isVisible = isEmpty
        }
        if (recyclerView.isVisible == isEmpty) {
            recyclerView.isVisible = !isEmpty
        }
        val targetHeight = when {
            isEmpty -> dp2px(140)
            itemCount <= 4 -> ViewGroup.LayoutParams.WRAP_CONTENT
            else -> dp2px(360)
        }
        if (recyclerContainer.layoutParams.height != targetHeight) {
            recyclerContainer.layoutParams = recyclerContainer.layoutParams.apply {
                height = targetHeight
            }
        }
    }

    companion object {
        fun applyCardThemeStyle(card: MaterialCardView) {
            val ctx = card.context
            card.setCardBackgroundColor(Theme.getCardBackgroundColor(ctx, false))
            card.strokeColor = Theme.getCardStrokeColor(ctx, false)
            card.strokeWidth = dp2px(1)
            card.radius = dp2px(16).toFloat()
            card.cardElevation = 0f
            card.maxCardElevation = 0f
            card.preventCornerOverlap = false
            card.useCompatPadding = false
        }

        fun mergeAppStatsByUid(snapshot: List<AppStats>, includeTotals: Boolean): Collection<AppStats> {
            val merged = LinkedHashMap<Int, AppStats>(snapshot.size)
            for (entry in snapshot) {
                val existing = merged[entry.uid]
                if (existing != null) {
                    existing.tcpConnections += entry.tcpConnections
                    existing.udpConnections += entry.udpConnections
                    existing.uplink += entry.uplink
                    existing.downlink += entry.downlink
                    if (includeTotals) {
                        existing.uplinkTotal += entry.uplinkTotal
                        existing.downlinkTotal += entry.downlinkTotal
                    }
                } else {
                    merged[entry.uid] = entry.copy()
                }
            }
            return merged.values
        }
    }
}
