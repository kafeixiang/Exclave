package io.nekohasekai.sagernet.widget

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.setPadding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayout
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.findActivity
import io.nekohasekai.sagernet.ktx.getColorAttr
import io.nekohasekai.sagernet.ui.MainActivity
import io.nekohasekai.sagernet.utils.Theme
import io.nekohasekai.sagernet.utils.WallpaperManager

/**
 * Full-screen Cupertino Theme Studio (方案 1) invoked by [ColorPickerPreference].
 * Features a solid non-bleeding canvas, fixed real mini-dashboard live preview stage,
 * 3-segment tabs (Colors / Texture / Wallpaper), draft-state live previewing, and a
 * unified bottom Apply CTA button.
 */
internal class ThemeCenterDialog(
    private val context: Context,
    private val title: CharSequence?,
    private val persistTheme: (Int) -> Unit,
    private val onThemeChanged: (Int) -> Unit,
    private val onPickWallpaper: (() -> Unit)?,
) {

    private enum class StudioTab { COLOR, TEXTURE, WALLPAPER }

    private lateinit var dialog: Dialog
    private var activeSubDialog: AlertDialog? = null

    // Draft state (previewed live, persisted only when user taps "Apply Theme")
    private var draftTheme = DataStore.appTheme
    private var draftCustomColorEnabled = DataStore.customColorEnabled
    private var draftCustomColor = DataStore.customColor
    private var draftIsCupertino = draftCustomColorEnabled || Theme.isCupertino(draftTheme)
    private var draftNightTheme = DataStore.nightTheme
    private var draftPureBlack = DataStore.amoledPureBlack
    private var draftBlurRadius = DataStore.wallpaperBlurRadius.coerceIn(0, 60)
    private var draftGlowIntensity = DataStore.backdropGlowIntensity.coerceIn(0, 100)
    private var draftCardOpacity = DataStore.cardGlassOpacity.coerceIn(15, 100)
    private var draftWallpaperEnabled = DataStore.wallpaperThemeEnabled
    private var draftWallpaperPath = DataStore.currentWallpaperPath

    private var activeTab = StudioTab.COLOR
    private var cupertinoExpanded = !draftCustomColorEnabled && draftTheme in 111..123
    private var materialExpanded = !draftCustomColorEnabled && !Theme.isCupertino(draftTheme) && draftTheme > 10

    // Translucent frosted glass chrome matching Exclave's applyGlassBlur() dialog style
    private val studioIsNight = Theme.usingNightMode()
    private val studioCanvasColor = if (studioIsNight) Color.argb(145, 14, 14, 18) else Color.argb(125, 250, 251, 255)
    private val studioCardColor = Theme.getCardBackgroundColor(context, false)
    private val studioCardStroke = Theme.getCardStrokeColor(context, false)
    private val studioSegTrackColor = if (studioIsNight) Color.argb(95, 28, 28, 34) else Color.argb(95, 255, 255, 255)
    private val studioSegSelectedColor = if (studioIsNight) Color.argb(165, 58, 58, 68) else Color.argb(205, 255, 255, 255)
    private val studioPrimaryText = if (studioIsNight) Color.WHITE else Color.parseColor("#1C1C1E")
    private val studioSecondaryText = if (studioIsNight) Color.parseColor("#B8B8C0") else Color.parseColor("#48484D")
    private val studioGroupCards = mutableListOf<MaterialCardView>()

    // Live UI references
    private lateinit var headerBadge: TextView
    private lateinit var previewStage: MaterialCardView
    private lateinit var previewBgImage: ImageView
    private lateinit var previewScrim: View
    private lateinit var previewStatusCard: MaterialCardView
    private lateinit var previewStatusDot: View
    private lateinit var previewStatusTitle: TextView
    private lateinit var previewStatusSub: TextView
    private lateinit var previewPlayCircle: FrameLayout
    private lateinit var previewNodeCard: MaterialCardView
    private lateinit var previewNodeName: TextView
    private lateinit var previewNodeMeta: TextView
    private lateinit var previewNodePing: TextView
    private lateinit var previewModeChip: TextView

    private val tabButtons = mutableMapOf<StudioTab, TextView>()
    private lateinit var panelColor: LinearLayout
    private lateinit var panelTexture: LinearLayout
    private lateinit var panelWallpaper: LinearLayout

    // Color tab dynamic views
    private lateinit var styleBtnCupertino: TextView
    private lateinit var styleBtnClassic: TextView
    private lateinit var cupertinoPaletteContainer: LinearLayout
    private lateinit var materialPaletteContainer: LinearLayout
    private lateinit var customSwatchesFlex: FlexboxLayout
    private lateinit var cupertinoMainFlex: FlexboxLayout
    private lateinit var cupertinoMoreFlex: FlexboxLayout
    private lateinit var materialMainFlex: FlexboxLayout
    private lateinit var materialMoreFlex: FlexboxLayout
    private val nightModeButtons = mutableListOf<Pair<Int, TextView>>()
    private lateinit var pureBlackSwitch: SwitchCompat

    // Texture tab dynamic views
    private lateinit var classicTextureHint: TextView
    private lateinit var blurSeekBar: SeekBar
    private lateinit var blurValueText: TextView
    private lateinit var glowSeekBar: SeekBar
    private lateinit var glowValueText: TextView
    private lateinit var opacitySeekBar: SeekBar
    private lateinit var opacityValueText: TextView
    private lateinit var resetTextureBtn: TextView

    // Wallpaper tab dynamic views
    private lateinit var wallpaperSwitch: SwitchCompat
    private lateinit var wallpaperContainer: LinearLayout

    // Bottom CTA button
    private lateinit var applyButton: TextView

    fun show() {
        dialog = Dialog(context, Theme.getDialogTheme()).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(studioCanvasColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val header = buildStudioHeader()
        root.addView(header)

        // Fixed preview stage + 3-segment tabs (always visible while scrolling tab body)
        val topFixed = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(16), dp2px(4), dp2px(16), dp2px(10))
        }
        topFixed.addView(buildLivePreviewStage())
        topFixed.addView(buildSegmentedTabs())
        root.addView(topFixed)

        // Scrollable tab content area
        val contentHost = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        panelColor = buildColorTabPanel()
        panelTexture = buildTextureTabPanel()
        panelWallpaper = buildWallpaperTabPanel()
        contentHost.addView(panelColor)
        contentHost.addView(panelTexture)
        contentHost.addView(panelWallpaper)

        val scrollView = NestedScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setPadding(dp2px(16), dp2px(2), dp2px(16), dp2px(12))
            clipToPadding = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(contentHost)
        }
        root.addView(scrollView)

        val bottomBar = buildBottomApplyBar()
        root.addView(bottomBar)

        dialog.setContentView(root)

        dialog.window?.let { win ->
            win.setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            win.setWindowAnimations(R.style.Animation_FlClash_Dialog)
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            win.setDimAmount(0.32f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                win.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                win.attributes = win.attributes.apply {
                    blurBehindRadius = 60
                }
                win.setBackgroundBlurRadius(60)
            }
            win.statusBarColor = Color.TRANSPARENT
            win.navigationBarColor = Color.TRANSPARENT
            WindowCompat.setDecorFitsSystemWindows(win, false)
            WindowCompat.getInsetsController(win, root).apply {
                isAppearanceLightStatusBars = !studioIsNight
                isAppearanceLightNavigationBars = !studioIsNight
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            header.setPadding(
                dp2px(14),
                sysBars.top + dp2px(8),
                dp2px(16),
                dp2px(8)
            )
            bottomBar.setPadding(
                dp2px(16),
                dp2px(10),
                dp2px(16),
                sysBars.bottom + dp2px(14)
            )
            insets
        }

        val lifecycleOwner = context.findActivity<Activity>() as? LifecycleOwner
        val destroyObserver = object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                dismissActiveSubDialog()
                if (dialog.isShowing) dialog.dismiss()
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(destroyObserver)
        dialog.setOnDismissListener {
            lifecycleOwner?.lifecycle?.removeObserver(destroyObserver)
            dismissActiveSubDialog()
        }

        syncAllViews()
        dialog.show()
    }

    // =========================================================================
    // Header & Live Mini-Dashboard Preview Stage
    // =========================================================================

    private fun buildStudioHeader(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp2px(14), dp2px(12), dp2px(16), dp2px(8))

        val closeBtn = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp2px(36), dp2px(36)).apply {
                marginEnd = dp2px(10)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(studioSegTrackColor)
            }
            addView(ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.CENTER)
                setImageResource(R.drawable.ic_navigation_close)
                imageTintList = ColorStateList.valueOf(studioPrimaryText)
            })
            setOnClickListener { dialog.dismiss() }
        }
        addView(closeBtn)

        addView(View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        })

        headerBadge = TextView(context).apply {
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp2px(10), dp2px(4), dp2px(10), dp2px(4))
        }
        addView(headerBadge)
    }

    private fun buildLivePreviewStage(): MaterialCardView {
        previewStage = MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp2px(188)
            ).apply {
                bottomMargin = dp2px(12)
            }
            radius = dp2px(22).toFloat()
            cardElevation = 0f
            maxCardElevation = 0f
            strokeWidth = dp2px(1)
            strokeColor = studioCardStroke
            setCardBackgroundColor(studioCardColor)
        }

        val stageFrame = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        previewBgImage = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        stageFrame.addView(previewBgImage)

        previewScrim = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        stageFrame.addView(previewScrim)

        // Realistic mini Exclave Dashboard cards layered on top
        val cardsColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp2px(14), dp2px(30), dp2px(14), dp2px(14))
        }

        // 1. Mini Status Card
        previewStatusCard = MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp2px(9)
            }
            radius = dp2px(16).toFloat()
            cardElevation = 0f
            maxCardElevation = 0f
            strokeWidth = dp2px(1)
        }
        val statusRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp2px(14), dp2px(11), dp2px(12), dp2px(11))
        }
        val statusTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val statusTopLine = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        previewStatusDot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp2px(7), dp2px(7)).apply {
                marginEnd = dp2px(6)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#34C759"))
            }
        }
        statusTopLine.addView(previewStatusDot)
        previewStatusTitle = TextView(context).apply {
            text = context.getString(R.string.theme_preview_running)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
        }
        statusTopLine.addView(previewStatusTitle)
        statusTextCol.addView(statusTopLine)

        previewStatusSub = TextView(context).apply {
            text = "207.32.218.89 · US"
            textSize = 11f
            setPadding(0, dp2px(2), 0, 0)
        }
        statusTextCol.addView(previewStatusSub)
        statusRow.addView(statusTextCol)

        previewPlayCircle = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp2px(36), dp2px(36))
            addView(ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp2px(16), dp2px(16), Gravity.CENTER)
                setImageResource(R.drawable.ic_vpn_play)
                imageTintList = ColorStateList.valueOf(Color.WHITE)
            })
        }
        statusRow.addView(previewPlayCircle)
        previewStatusCard.addView(statusRow)
        cardsColumn.addView(previewStatusCard)

        // 2. Mini Selected Node Card
        previewNodeCard = MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            radius = dp2px(16).toFloat()
            cardElevation = 0f
            maxCardElevation = 0f
            strokeWidth = dp2px(1)
        }
        val nodeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp2px(14), dp2px(10), dp2px(14), dp2px(10))
        }
        val nodeTextCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        previewNodeName = TextView(context).apply {
            text = context.getString(R.string.theme_preview_node)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
        }
        nodeTextCol.addView(previewNodeName)
        previewNodeMeta = TextView(context).apply {
            text = "VLESS · REALITY"
            textSize = 10.5f
            setPadding(0, dp2px(1), 0, 0)
        }
        nodeTextCol.addView(previewNodeMeta)
        nodeRow.addView(nodeTextCol)

        previewNodePing = TextView(context).apply {
            text = "42 ms"
            textSize = 11.5f
            setTypeface(null, Typeface.BOLD)
        }
        nodeRow.addView(previewNodePing)
        previewNodeCard.addView(nodeRow)
        cardsColumn.addView(previewNodeCard)

        stageFrame.addView(cardsColumn)

        // Subtle floating mode chip in top-right corner
        previewModeChip = TextView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins(0, dp2px(8), dp2px(10), 0)
            }
            textSize = 10f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp2px(8), dp2px(2), dp2px(8), dp2px(2))
        }
        stageFrame.addView(previewModeChip)

        previewStage.addView(stageFrame)
        return previewStage
    }

    private fun buildSegmentedTabs(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setPadding(dp2px(4), dp2px(4), dp2px(4), dp2px(4))
        background = GradientDrawable().apply {
            cornerRadius = dp2px(14).toFloat()
            setColor(studioSegTrackColor)
        }

        val tabs = listOf(
            StudioTab.COLOR to context.getString(R.string.theme_tab_color),
            StudioTab.TEXTURE to context.getString(R.string.theme_tab_texture),
            StudioTab.WALLPAPER to context.getString(R.string.theme_tab_wallpaper),
        )
        for ((tab, label) in tabs) {
            val btn = TextView(context).apply {
                text = label
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(0, dp2px(9), 0, dp2px(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (activeTab != tab) {
                        activeTab = tab
                        updateTabSelection()
                    }
                }
            }
            tabButtons[tab] = btn
            addView(btn)
        }
    }

    // =========================================================================
    // Tab 1: Colors & Appearance Mode
    // =========================================================================

    private fun buildColorTabPanel(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        // Card 1: Style Switcher + Swatch Palette
        val paletteCard = createStudioCard()
        val paletteBody = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(16), dp2px(14), dp2px(16), dp2px(14))
        }

        // Style row: "主题风格" + [Cupertino | 经典] capsule
        val styleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp2px(12)
            }
        }
        styleRow.addView(TextView(context).apply {
            text = context.getString(R.string.theme_style_label)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(studioPrimaryText)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        val stylePill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp2px(3), dp2px(3), dp2px(3), dp2px(3))
            background = GradientDrawable().apply {
                cornerRadius = dp2px(11).toFloat()
                setColor(studioSegTrackColor)
            }
        }
        styleBtnCupertino = TextView(context).apply {
            text = context.getString(R.string.theme_style_cupertino)
            textSize = 12f
            setPadding(dp2px(12), dp2px(5), dp2px(12), dp2px(5))
            setOnClickListener {
                if (!draftIsCupertino) {
                    draftIsCupertino = true
                    if (!draftCustomColorEnabled && !Theme.isCupertino(draftTheme)) {
                        draftTheme = Theme.CUPERTINO_PINK
                    }
                    syncAllViews()
                }
            }
        }
        styleBtnClassic = TextView(context).apply {
            text = context.getString(R.string.theme_style_classic)
            textSize = 12f
            setPadding(dp2px(12), dp2px(5), dp2px(12), dp2px(5))
            setOnClickListener {
                if (draftIsCupertino) {
                    draftIsCupertino = false
                    draftCustomColorEnabled = false
                    if (Theme.isCupertino(draftTheme)) {
                        draftTheme = Theme.PINK
                    }
                    syncAllViews()
                }
            }
        }
        stylePill.addView(styleBtnCupertino)
        stylePill.addView(styleBtnClassic)
        styleRow.addView(stylePill)
        paletteBody.addView(styleRow)

        // Cupertino palette container (Custom RGB + 23 presets)
        cupertinoPaletteContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        cupertinoPaletteContainer.addView(createFieldLabel(context.getString(R.string.theme_custom_colors)))
        customSwatchesFlex = createWrapFlexbox()
        cupertinoPaletteContainer.addView(customSwatchesFlex)
        cupertinoPaletteContainer.addView(createDivider(topDp = 10, bottomDp = 10))
        cupertinoPaletteContainer.addView(createFieldLabel(context.getString(R.string.theme_cupertino_presets)))
        val (cupMain, cupMore) = addExpandablePresetGrid(
            parent = cupertinoPaletteContainer,
            initialExpanded = cupertinoExpanded,
            expandLabel = context.getString(R.string.expand_more_cupertino)
        ) { cupertinoExpanded = it }
        cupertinoMainFlex = cupMain
        cupertinoMoreFlex = cupMore
        paletteBody.addView(cupertinoPaletteContainer)

        // Material Classic palette container (21 presets)
        materialPaletteContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        materialPaletteContainer.addView(createFieldLabel(context.getString(R.string.theme_material_presets)))
        val (matMain, matMore) = addExpandablePresetGrid(
            parent = materialPaletteContainer,
            initialExpanded = materialExpanded,
            expandLabel = context.getString(R.string.expand_more_material)
        ) { materialExpanded = it }
        materialMainFlex = matMain
        materialMoreFlex = matMore
        paletteBody.addView(materialPaletteContainer)

        paletteCard.addView(paletteBody)
        addView(paletteCard)

        // Card 2: Appearance Mode & AMOLED Pure Black
        val modeCard = createStudioCard()
        val modeBody = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(16), dp2px(14), dp2px(16), dp2px(14))
        }
        modeBody.addView(TextView(context).apply {
            text = context.getString(R.string.theme_appearance_mode)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(studioPrimaryText)
            setPadding(0, 0, 0, dp2px(10))
        })

        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp2px(3), dp2px(3), dp2px(3), dp2px(3))
            background = GradientDrawable().apply {
                cornerRadius = dp2px(12).toFloat()
                setColor(studioSegTrackColor)
            }
        }
        nightModeButtons.clear()
        val modes = listOf(
            0 to context.getString(R.string.theme_mode_system),
            2 to context.getString(R.string.theme_mode_light),
            1 to context.getString(R.string.theme_mode_dark),
        )
        for ((modeVal, label) in modes) {
            val btn = TextView(context).apply {
                text = label
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(0, dp2px(8), 0, dp2px(8))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (draftNightTheme != modeVal) {
                        draftNightTheme = modeVal
                        syncAllViews()
                    }
                }
            }
            nightModeButtons.add(modeVal to btn)
            modeRow.addView(btn)
        }
        modeBody.addView(modeRow)

        modeBody.addView(createDivider(topDp = 12, bottomDp = 10))

        val pureBlackRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val pureBlackTexts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp2px(12)
            }
        }
        pureBlackTexts.addView(TextView(context).apply {
            text = context.getString(R.string.theme_pure_black)
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(studioPrimaryText)
        })
        pureBlackTexts.addView(TextView(context).apply {
            text = context.getString(R.string.theme_pure_black_desc)
            textSize = 11.5f
            setTextColor(studioSecondaryText)
            setPadding(0, dp2px(2), 0, 0)
        })
        pureBlackRow.addView(pureBlackTexts)

        pureBlackSwitch = SwitchCompat(context).apply {
            isChecked = draftPureBlack
            setOnCheckedChangeListener { _, isChecked ->
                draftPureBlack = isChecked
                refreshLivePreview()
            }
        }
        pureBlackRow.addView(pureBlackSwitch)
        modeBody.addView(pureBlackRow)

        modeCard.addView(modeBody)
        addView(modeCard)
    }

    // =========================================================================
    // Tab 2: Texture (Blur, Dual-Tone Aura Intensity, Card Glass Opacity)
    // =========================================================================

    private fun buildTextureTabPanel(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        classicTextureHint = TextView(context).apply {
            text = context.getString(R.string.theme_classic_texture_hint)
            textSize = 12f
            setTextColor(studioSecondaryText)
            setPadding(dp2px(14), dp2px(10), dp2px(14), dp2px(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp2px(10)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp2px(14).toFloat()
                setColor(studioSegTrackColor)
            }
        }
        addView(classicTextureHint)

        val card = createStudioCard()
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(16), dp2px(16), dp2px(16), dp2px(14))
        }

        val (bSeek, bVal) = addSliderRow(
            parent = body,
            label = context.getString(R.string.theme_background_blur),
            maxVal = 60,
            initialVal = draftBlurRadius,
            topMarginDp = 0,
            formatValue = { "$it dp" }
        ) { progress ->
            draftBlurRadius = progress
            refreshLivePreview()
        }
        blurSeekBar = bSeek
        blurValueText = bVal

        val (gSeek, gVal) = addSliderRow(
            parent = body,
            label = context.getString(R.string.theme_backdrop_glow_intensity),
            maxVal = 100,
            initialVal = draftGlowIntensity,
            topMarginDp = 10,
            formatValue = { "$it%" }
        ) { progress ->
            draftGlowIntensity = progress
            refreshLivePreview()
        }
        glowSeekBar = gSeek
        glowValueText = gVal

        val (oSeek, oVal) = addSliderRow(
            parent = body,
            label = context.getString(R.string.theme_card_opacity),
            maxVal = 100,
            initialVal = draftCardOpacity,
            topMarginDp = 10,
            formatValue = { "${it.coerceAtLeast(15)}%" }
        ) { progress ->
            draftCardOpacity = progress.coerceAtLeast(15)
            refreshLivePreview()
        }
        opacitySeekBar = oSeek
        opacityValueText = oVal

        body.addView(createDivider(topDp = 10, bottomDp = 8))

        resetTextureBtn = TextView(context).apply {
            text = context.getString(R.string.theme_reset_texture)
            textSize = 12.5f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp2px(6), 0, dp2px(4))
            setOnClickListener {
                draftBlurRadius = 40
                draftGlowIntensity = 65
                draftCardOpacity = 45
                blurSeekBar.progress = draftBlurRadius
                glowSeekBar.progress = draftGlowIntensity
                opacitySeekBar.progress = draftCardOpacity
                blurValueText.text = "${draftBlurRadius} dp"
                glowValueText.text = "${draftGlowIntensity}%"
                opacityValueText.text = "${draftCardOpacity}%"
                refreshLivePreview()
            }
        }
        body.addView(resetTextureBtn)

        card.addView(body)
        addView(card)
    }

    // =========================================================================
    // Tab 3: Wallpaper Gallery
    // =========================================================================

    private fun buildWallpaperTabPanel(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        val card = createStudioCard()
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(16), dp2px(14), dp2px(16), dp2px(16))
        }

        val switchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val switchTexts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp2px(12)
            }
        }
        switchTexts.addView(TextView(context).apply {
            text = context.getString(R.string.enable_wallpaper_theme)
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(studioPrimaryText)
        })
        switchTexts.addView(TextView(context).apply {
            text = context.getString(R.string.theme_wallpaper_desc)
            textSize = 11.5f
            setTextColor(studioSecondaryText)
            setPadding(0, dp2px(2), 0, 0)
        })
        switchRow.addView(switchTexts)

        wallpaperSwitch = SwitchCompat(context).apply {
            isChecked = draftWallpaperEnabled
            setOnCheckedChangeListener { _, isChecked ->
                draftWallpaperEnabled = isChecked
                if (isChecked && draftWallpaperPath.isEmpty()) {
                    draftWallpaperPath = WallpaperManager.PRESET_MESH
                }
                populateWallpaperGallery()
                refreshLivePreview()
            }
        }
        switchRow.addView(wallpaperSwitch)
        body.addView(switchRow)

        body.addView(createDivider(topDp = 12, bottomDp = 12))

        val scrollGallery = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
        }
        wallpaperContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        scrollGallery.addView(wallpaperContainer)
        body.addView(scrollGallery)

        card.addView(body)
        addView(card)
    }

    // =========================================================================
    // Bottom Primary Apply CTA
    // =========================================================================

    private fun buildBottomApplyBar(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.TRANSPARENT)
        setPadding(dp2px(16), dp2px(10), dp2px(16), dp2px(16))

        applyButton = TextView(context).apply {
            text = context.getString(R.string.theme_apply_button)
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp2px(50)
            )
            setOnClickListener { commitAndApply() }
        }
        addView(applyButton)
    }

    // =========================================================================
    // Live Sync & Preview Rendering
    // =========================================================================

    private fun resolvePreviewAccent(): Int {
        if (draftIsCupertino && draftCustomColorEnabled && draftCustomColor != 0) {
            return draftCustomColor
        }
        if (draftIsCupertino) {
            val colors = context.resources.getIntArray(R.array.cupertino_colors)
            val idx = draftTheme - Theme.CUPERTINO_PINK
            if (idx in colors.indices) return colors[idx]
        } else {
            val colors = context.resources.getIntArray(R.array.material_colors)
            val idx = if (draftTheme == Theme.VERDANT_MINT) 20 else draftTheme - 1
            if (idx in colors.indices) return colors[idx]
        }
        return Theme.getAccentColor(context)
    }

    private fun resolvePreviewNight(): Boolean = when (draftNightTheme) {
        1 -> true
        2 -> false
        else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    private fun syncAllViews() {
        val accent = resolvePreviewAccent()

        // Header style badge
        headerBadge.text = if (draftIsCupertino) {
            context.getString(R.string.theme_style_cupertino)
        } else {
            context.getString(R.string.theme_style_classic)
        }
        headerBadge.setTextColor(accent)
        headerBadge.background = GradientDrawable().apply {
            cornerRadius = dp2px(10).toFloat()
            setColor(ColorUtils.setAlphaComponent(accent, if (studioIsNight) 48 else 28))
        }

        // Style capsule buttons
        applyCapsuleButtonStyle(styleBtnCupertino, draftIsCupertino, accent)
        applyCapsuleButtonStyle(styleBtnClassic, !draftIsCupertino, accent)
        cupertinoPaletteContainer.isVisible = draftIsCupertino
        materialPaletteContainer.isVisible = !draftIsCupertino

        // Night mode buttons
        for ((modeVal, btn) in nightModeButtons) {
            applyCapsuleButtonStyle(btn, draftNightTheme == modeVal, accent)
        }

        // Texture tab tinting & hint
        classicTextureHint.isVisible = !draftIsCupertino
        val accentTint = ColorStateList.valueOf(accent)
        for (sb in listOf(blurSeekBar, glowSeekBar, opacitySeekBar)) {
            sb.thumbTintList = accentTint
            sb.progressTintList = accentTint
        }
        blurValueText.setTextColor(accent)
        glowValueText.setTextColor(accent)
        opacityValueText.setTextColor(accent)
        resetTextureBtn.setTextColor(accent)

        // Apply CTA pill
        applyButton.background = GradientDrawable().apply {
            cornerRadius = dp2px(16).toFloat()
            setColor(accent)
        }
        val isDarkAccent = ColorUtils.calculateLuminance(accent) < 0.65
        applyButton.setTextColor(if (isDarkAccent) Color.WHITE else Color.parseColor("#1C1C1E"))

        updateTabSelection()
        populateColorSwatches()
        populateWallpaperGallery()
        refreshLivePreview()
    }

    private fun updateTabSelection() {
        for ((tab, btn) in tabButtons) {
            val selected = tab == activeTab
            btn.setTextColor(if (selected) studioPrimaryText else studioSecondaryText)
            btn.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            btn.background = if (selected) {
                GradientDrawable().apply {
                    cornerRadius = dp2px(10).toFloat()
                    setColor(studioSegSelectedColor)
                }
            } else {
                null
            }
        }
        panelColor.isVisible = activeTab == StudioTab.COLOR
        panelTexture.isVisible = activeTab == StudioTab.TEXTURE
        panelWallpaper.isVisible = activeTab == StudioTab.WALLPAPER
    }

    private fun refreshLivePreview() {
        val isNight = resolvePreviewNight()
        val accent = resolvePreviewAccent()
        val isWallpaper = draftWallpaperEnabled && draftWallpaperPath.isNotEmpty()
        val isPureBlack = isNight && (draftIsCupertino || draftPureBlack)

        if (isPureBlack && !isWallpaper) {
            previewBgImage.setImageDrawable(null)
            previewBgImage.setBackgroundColor(Color.BLACK)
            previewScrim.setBackgroundColor(Color.TRANSPARENT)
        } else if (isWallpaper) {
            val drawable = if (draftWallpaperPath == WallpaperManager.PRESET_MESH) {
                Theme.createCupertinoBackdropDrawable(
                    context = context,
                    accentOverride = accent,
                    intensityOverride = draftGlowIntensity,
                    referenceWidthPx = dp2px(320),
                    nightModeOverride = isNight
                )
            } else {
                WallpaperManager.loadWallpaperDrawable(context, draftWallpaperPath)
            }
            previewBgImage.setBackgroundColor(Color.TRANSPARENT)
            previewBgImage.setImageDrawable(drawable)
            previewScrim.setBackgroundColor(if (isNight) Color.parseColor("#44000000") else Color.parseColor("#1AFFFFFF"))
        } else if (draftIsCupertino) {
            previewBgImage.setBackgroundColor(Color.TRANSPARENT)
            previewBgImage.setImageDrawable(
                Theme.createCupertinoBackdropDrawable(
                    context = context,
                    accentOverride = accent,
                    intensityOverride = draftGlowIntensity,
                    referenceWidthPx = dp2px(320),
                    nightModeOverride = false
                )
            )
            previewScrim.setBackgroundColor(Color.TRANSPARENT)
        } else {
            previewBgImage.setImageDrawable(null)
            val classicBg = if (isNight) {
                if (draftPureBlack) Color.BLACK else Color.rgb(18, 18, 20)
            } else {
                Color.rgb(0xF2, 0xF2, 0xF7)
            }
            previewBgImage.setBackgroundColor(classicBg)
            previewScrim.setBackgroundColor(Color.TRANSPARENT)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blur = if (isWallpaper || (draftIsCupertino && !isNight)) {
                draftBlurRadius.toFloat().coerceIn(0f, 60f)
            } else {
                0f
            }
            previewBgImage.setRenderEffect(
                if (blur > 0f) RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP) else null
            )
        }

        // Exact Liquid Glass card calculation matching Theme.getCardBackgroundColor & getCardStrokeColor
        val t = (draftCardOpacity.coerceIn(15, 100) - 15) / 85f
        val unselectedCardBg = when {
            !draftIsCupertino -> if (isNight) {
                if (draftPureBlack) Color.rgb(16, 16, 18) else Color.rgb(30, 30, 34)
            } else {
                Color.WHITE
            }
            isNight && draftPureBlack && !isWallpaper -> Color.rgb(8, 8, 8)
            else -> {
                val baseAlpha = if (isNight) (64 + t * 89).toInt().coerceIn(40, 180)
                else (50 + t * 92).toInt().coerceIn(40, 160)
                if (isNight) Color.argb(baseAlpha, 22, 22, 28) else Color.argb(baseAlpha, 255, 255, 255)
            }
        }
        val selectedCardBg = if (!draftIsCupertino) {
            ColorUtils.compositeColors(ColorUtils.setAlphaComponent(accent, if (isNight) 48 else 28), unselectedCardBg)
        } else {
            ColorUtils.compositeColors(ColorUtils.setAlphaComponent(accent, if (isNight) 55 else 48), unselectedCardBg)
        }
        val unselectedStroke = if (!draftIsCupertino) {
            if (isNight) 0x22FFFFFF else 0x16000000
        } else {
            if (isNight) Color.argb(86, 255, 255, 255) else Color.argb(195, 255, 255, 255)
        }
        val selectedStroke = ColorUtils.setAlphaComponent(accent, 210)

        previewStatusCard.setCardBackgroundColor(unselectedCardBg)
        previewStatusCard.strokeColor = unselectedStroke
        previewNodeCard.setCardBackgroundColor(selectedCardBg)
        previewNodeCard.strokeColor = selectedStroke

        // Live sync studio frosted cards with current card opacity slider
        val studioBaseAlpha = if (studioIsNight) {
            (64 + t * 89).toInt().coerceIn(40, 180)
        } else {
            (50 + t * 92).toInt().coerceIn(40, 160)
        }
        val liveStudioCardBg = if (studioIsNight) {
            Color.argb(studioBaseAlpha, 22, 22, 28)
        } else {
            Color.argb(studioBaseAlpha, 255, 255, 255)
        }
        for (card in studioGroupCards) {
            card.setCardBackgroundColor(liveStudioCardBg)
            card.strokeColor = studioCardStroke
        }

        val primaryTextCol = if (isNight) Color.WHITE else Color.parseColor("#1C1C1E")
        val secondaryTextCol = if (isNight) Color.parseColor("#AEAEB2") else Color.parseColor("#636366")
        previewStatusTitle.setTextColor(primaryTextCol)
        previewStatusSub.setTextColor(secondaryTextCol)
        previewNodeName.setTextColor(primaryTextCol)
        previewNodeMeta.setTextColor(secondaryTextCol)
        previewNodePing.setTextColor(accent)

        previewPlayCircle.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accent)
        }

        val modeLabel = when {
            isNight && (draftIsCupertino || draftPureBlack) && !isWallpaper -> context.getString(R.string.theme_mode_dark) + " · OLED"
            isNight -> context.getString(R.string.theme_mode_dark)
            else -> context.getString(R.string.theme_mode_light)
        }
        previewModeChip.text = modeLabel
        previewModeChip.setTextColor(if (isNight) Color.WHITE else Color.parseColor("#3A3A3C"))
        previewModeChip.background = GradientDrawable().apply {
            cornerRadius = dp2px(9).toFloat()
            setColor(if (isNight) 0x55FFFFFF else 0x88FFFFFF.toInt())
        }
    }

    // =========================================================================
    // Swatch Population & Wallpaper Gallery
    // =========================================================================

    private fun populateColorSwatches() {
        customSwatchesFlex.removeAllViews()
        cupertinoMainFlex.removeAllViews()
        cupertinoMoreFlex.removeAllViews()
        materialMainFlex.removeAllViews()
        materialMoreFlex.removeAllViews()

        val accent = resolvePreviewAccent()

        // + Add Custom RGB Swatch Button
        val addSize = dp2px(44)
        val addFrame = FrameLayout(context).apply {
            layoutParams = ViewGroup.MarginLayoutParams(addSize, addSize).apply {
                val m = dp2px(3)
                setMargins(m, m, m, m)
            }
        }
        val addCircle = FrameLayout(context).apply {
            val circleSize = dp2px(36)
            layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(studioSegTrackColor)
                setStroke(dp2px(1), accent)
            }
            addView(ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.CENTER)
                setImageResource(R.drawable.ic_action_add)
                imageTintList = ColorStateList.valueOf(accent)
            })
        }
        addFrame.addView(addCircle)
        addFrame.setOnClickListener { showCustomColorDialog() }
        customSwatchesFlex.addView(addFrame)

        for (color in Theme.getCustomColors()) {
            val isSelected = draftIsCupertino && draftCustomColorEnabled && draftCustomColor == color
            val swatch = createColorSwatch(color, isSelected) {
                draftIsCupertino = true
                draftCustomColor = color
                draftCustomColorEnabled = true
                draftTheme = Theme.findClosestTheme(color)
                syncAllViews()
            }
            swatch.setOnLongClickListener {
                val confirmDialog = MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.delete_color_confirm)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        Theme.deleteCustomColor(color)
                        if (draftCustomColor == color) {
                            val remaining = Theme.getCustomColors()
                            if (remaining.isNotEmpty()) {
                                draftCustomColor = remaining.first()
                            } else {
                                draftCustomColorEnabled = false
                            }
                        }
                        syncAllViews()
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .create()
                showSubDialog(confirmDialog)
                true
            }
            customSwatchesFlex.addView(swatch)
        }

        populatePresetPalette(
            colors = context.resources.getIntArray(R.array.cupertino_colors),
            mainFlex = cupertinoMainFlex,
            moreFlex = cupertinoMoreFlex,
            themeIdMapper = { i -> i + 101 },
            isCupertinoTarget = true
        )

        populatePresetPalette(
            colors = context.resources.getIntArray(R.array.material_colors),
            mainFlex = materialMainFlex,
            moreFlex = materialMoreFlex,
            themeIdMapper = { i -> if (i == 20) Theme.VERDANT_MINT else i + 1 },
            isCupertinoTarget = false
        )
    }

    private fun populatePresetPalette(
        colors: IntArray,
        mainFlex: FlexboxLayout,
        moreFlex: FlexboxLayout,
        themeIdMapper: (Int) -> Int,
        isCupertinoTarget: Boolean
    ) {
        val curatedCount = minOf(10, colors.size)
        for (i in colors.indices) {
            val color = colors[i]
            val themeId = themeIdMapper(i)
            val isSelected = (draftIsCupertino == isCupertinoTarget) && !draftCustomColorEnabled && draftTheme == themeId
            val swatch = createColorSwatch(color, isSelected) {
                draftIsCupertino = isCupertinoTarget
                draftCustomColorEnabled = false
                draftTheme = themeId
                syncAllViews()
            }
            if (i < curatedCount) mainFlex.addView(swatch) else moreFlex.addView(swatch)
        }
    }

    private fun createColorSwatch(color: Int, isSelected: Boolean, onClick: () -> Unit): View {
        val size = dp2px(44)
        val frame = FrameLayout(context).apply {
            layoutParams = ViewGroup.MarginLayoutParams(size, size).apply {
                val m = dp2px(3)
                setMargins(m, m, m, m)
            }
        }
        if (isSelected) {
            frame.addView(View(context).apply {
                val ringSize = dp2px(42)
                layoutParams = FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke(dp2px(2), color)
                }
            })
        }
        val circle = View(context).apply {
            val circleSize = dp2px(34)
            layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                if (!isSelected) {
                    setStroke(dp2px(1), if (studioIsNight) 0x26FFFFFF else 0x1A000000)
                }
            }
        }
        frame.addView(circle)
        if (isSelected) {
            frame.addView(ImageView(context).apply {
                val checkSize = dp2px(16)
                layoutParams = FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER)
                setImageResource(R.drawable.ic_action_done)
                val isDark = ColorUtils.calculateLuminance(color) < 0.55
                imageTintList = ColorStateList.valueOf(if (isDark) Color.WHITE else Color.BLACK)
            })
        }
        frame.setOnClickListener { onClick() }
        return frame
    }

    private fun populateWallpaperGallery() {
        wallpaperContainer.removeAllViews()
        val accent = resolvePreviewAccent()

        // + Upload local image card
        val uploadCard = MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp2px(84), dp2px(116)).apply {
                marginEnd = dp2px(10)
            }
            radius = dp2px(14).toFloat()
            cardElevation = 0f
            maxCardElevation = 0f
            strokeWidth = dp2px(1)
            strokeColor = ColorUtils.setAlphaComponent(accent, 140)
            setCardBackgroundColor(studioSegTrackColor)

            val content = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                addView(ImageView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp2px(24), dp2px(24))
                    setImageResource(R.drawable.ic_image_photo)
                    imageTintList = ColorStateList.valueOf(accent)
                })
                addView(TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp2px(6)
                    }
                    text = context.getString(R.string.upload_wallpaper)
                    textSize = 11f
                    setTextColor(accent)
                    setTypeface(null, Typeface.BOLD)
                })
            }
            addView(content)
            setOnClickListener {
                dialog.dismiss()
                if (onPickWallpaper != null) {
                    onPickWallpaper.invoke()
                } else {
                    val act = context as? Activity
                    try {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "image/*"
                        }
                        act?.startActivityForResult(intent, 9981)
                    } catch (_: Exception) {
                    }
                }
            }
        }
        wallpaperContainer.addView(uploadCard)

        val wallpapers = WallpaperManager.getAllWallpapers(context)
        for (item in wallpapers) {
            val isSelected = draftWallpaperEnabled &&
                (draftWallpaperPath == item.path || (draftWallpaperPath.isEmpty() && item.path == WallpaperManager.PRESET_MESH))

            val card = MaterialCardView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp2px(84), dp2px(116)).apply {
                    marginEnd = dp2px(10)
                }
                radius = dp2px(14).toFloat()
                cardElevation = 0f
                maxCardElevation = 0f
                strokeWidth = if (isSelected) dp2px(2) else dp2px(1)
                strokeColor = if (isSelected) accent else studioCardStroke
                setCardBackgroundColor(studioSegTrackColor)
            }

            val frame = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val thumb = if (item.path == WallpaperManager.PRESET_MESH) {
                Theme.createCupertinoBackdropDrawable(
                    context = context,
                    accentOverride = accent,
                    intensityOverride = draftGlowIntensity,
                    referenceWidthPx = dp2px(84),
                    nightModeOverride = false
                )
            } else {
                WallpaperManager.getThumbnail(context, item, dp2px(84), dp2px(116))
            }

            frame.addView(ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageDrawable(thumb)
            })

            frame.addView(TextView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
                )
                text = item.name
                textSize = 10f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(dp2px(4), dp2px(4), dp2px(4), dp2px(4))
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.TRANSPARENT, 0xB8000000.toInt())
                )
            })

            if (isSelected) {
                frame.addView(ImageView(context).apply {
                    layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.TOP or Gravity.START).apply {
                        setMargins(dp2px(5), dp2px(5), 0, 0)
                    }
                    setImageResource(R.drawable.ic_action_done)
                    imageTintList = ColorStateList.valueOf(Color.WHITE)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(accent)
                    }
                    setPadding(dp2px(3))
                })
            }

            if (!item.isPreset) {
                frame.addView(ImageView(context).apply {
                    layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.TOP or Gravity.END).apply {
                        setMargins(0, dp2px(5), dp2px(5), 0)
                    }
                    setImageResource(R.drawable.ic_action_delete)
                    imageTintList = ColorStateList.valueOf(Color.WHITE)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(0x99000000.toInt())
                    }
                    setPadding(dp2px(3))
                    setOnClickListener {
                        val confirmDialog = MaterialAlertDialogBuilder(context)
                            .setTitle(R.string.delete_wallpaper_confirm)
                            .setPositiveButton(android.R.string.ok) { _, _ ->
                                WallpaperManager.deleteWallpaper(context, item.path)
                                if (draftWallpaperPath == item.path) {
                                    draftWallpaperPath = WallpaperManager.PRESET_MESH
                                }
                                populateWallpaperGallery()
                                refreshLivePreview()
                            }
                            .setNegativeButton(android.R.string.cancel, null)
                            .create()
                        showSubDialog(confirmDialog)
                    }
                })
            }

            card.addView(frame)
            card.setOnClickListener {
                draftWallpaperEnabled = true
                draftWallpaperPath = item.path
                wallpaperSwitch.isChecked = true
                populateWallpaperGallery()
                refreshLivePreview()
            }
            wallpaperContainer.addView(card)
        }
    }

    // =========================================================================
    // Custom RGB Color Picker Sub-Dialog
    // =========================================================================

    private fun showCustomColorDialog(
        initialColor: Int = if (draftCustomColor != 0) draftCustomColor else resolvePreviewAccent()
    ) {
        var currentColor = initialColor
        val colorDialogView = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(20), dp2px(14), dp2px(20), dp2px(8))
        }

        val previewRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp2px(14)
            }
        }

        val largeColorCircle = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp2px(46), dp2px(46)).apply {
                marginEnd = dp2px(14)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(currentColor)
                setStroke(dp2px(1), studioCardStroke)
            }
        }
        previewRow.addView(largeColorCircle)

        val hexInputLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        hexInputLayout.addView(TextView(context).apply {
            text = context.getString(R.string.hex_code)
            textSize = 11.5f
            setTextColor(studioSecondaryText)
        })
        val hexEdit = EditText(context).apply {
            setText(String.format("#%06X", 0xFFFFFF and currentColor))
            textSize = 15f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
            isSingleLine = true
        }
        hexInputLayout.addView(hexEdit)
        previewRow.addView(hexInputLayout)
        colorDialogView.addView(previewRow)

        var isUpdatingFromSliders = false
        var isUpdatingFromHex = false

        lateinit var seekR: SeekBar
        lateinit var seekG: SeekBar
        lateinit var seekB: SeekBar
        lateinit var labelR: TextView
        lateinit var labelG: TextView
        lateinit var labelB: TextView

        fun updateColorFromSliders() {
            if (isUpdatingFromHex) return
            isUpdatingFromSliders = true
            val r = seekR.progress
            val g = seekG.progress
            val b = seekB.progress
            currentColor = Color.rgb(r, g, b)
            labelR.text = "R: $r"
            labelG.text = "G: $g"
            labelB.text = "B: $b"
            (largeColorCircle.background as? GradientDrawable)?.setColor(currentColor)
            val hexStr = String.format("#%06X", 0xFFFFFF and currentColor)
            if (hexEdit.text.toString().uppercase() != hexStr) {
                hexEdit.setText(hexStr)
                hexEdit.setSelection(hexStr.length)
            }
            isUpdatingFromSliders = false
        }

        fun createRgbRow(channelColor: Int, initialVal: Int, prefix: String): Pair<SeekBar, TextView> {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp2px(4), 0, dp2px(4))
            }
            val label = TextView(context).apply {
                text = "$prefix: $initialVal"
                textSize = 12f
                setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
                setTextColor(channelColor)
                layoutParams = LinearLayout.LayoutParams(dp2px(52), ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            val seek = SeekBar(context).apply {
                max = 255
                progress = initialVal
                thumbTintList = ColorStateList.valueOf(channelColor)
                progressTintList = ColorStateList.valueOf(channelColor)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) updateColorFromSliders()
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            row.addView(label)
            row.addView(seek)
            colorDialogView.addView(row)
            return seek to label
        }

        val (sr, lr) = createRgbRow(Color.parseColor("#FF3B30"), Color.red(currentColor), "R")
        seekR = sr; labelR = lr
        val (sg, lg) = createRgbRow(Color.parseColor("#34C759"), Color.green(currentColor), "G")
        seekG = sg; labelG = lg
        val (sb, lb) = createRgbRow(Color.parseColor("#007AFF"), Color.blue(currentColor), "B")
        seekB = sb; labelB = lb

        hexEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (isUpdatingFromSliders) return
                val str = s?.toString()?.trim() ?: return
                val clean = if (str.startsWith("#")) str else "#$str"
                if (clean.length == 7) {
                    try {
                        val parsed = Color.parseColor(clean)
                        isUpdatingFromHex = true
                        currentColor = parsed
                        seekR.progress = Color.red(parsed)
                        seekG.progress = Color.green(parsed)
                        seekB.progress = Color.blue(parsed)
                        labelR.text = "R: ${Color.red(parsed)}"
                        labelG.text = "G: ${Color.green(parsed)}"
                        labelB.text = "B: ${Color.blue(parsed)}"
                        (largeColorCircle.background as? GradientDrawable)?.setColor(parsed)
                        isUpdatingFromHex = false
                    } catch (_: Exception) {
                    }
                }
            }
        })

        val subDialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.custom_color_title)
            .setView(colorDialogView)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                Theme.addCustomColor(currentColor)
                draftIsCupertino = true
                draftCustomColor = currentColor
                draftCustomColorEnabled = true
                draftTheme = Theme.findClosestTheme(currentColor)
                syncAllViews()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        showSubDialog(subDialog)
    }

    // =========================================================================
    // Commit & Apply
    // =========================================================================

    private fun commitAndApply() {
        DataStore.customColorEnabled = draftIsCupertino && draftCustomColorEnabled
        if (DataStore.customColorEnabled) {
            DataStore.customColor = draftCustomColor
        }
        DataStore.appTheme = draftTheme
        persistTheme(draftTheme)

        DataStore.nightTheme = draftNightTheme
        Theme.currentNightMode = draftNightTheme
        DataStore.amoledPureBlack = draftPureBlack
        DataStore.wallpaperBlurRadius = draftBlurRadius
        DataStore.backdropGlowIntensity = draftGlowIntensity
        DataStore.cardGlassOpacity = draftCardOpacity
        DataStore.wallpaperThemeEnabled = draftWallpaperEnabled
        DataStore.currentWallpaperPath = draftWallpaperPath

        dismissActiveSubDialog()
        if (dialog.isShowing) dialog.dismiss()

        Theme.applyNightTheme()
        onThemeChanged(draftTheme)
        (context as? MainActivity)?.updateWallpaperBackground()
        context.findActivity<Activity>()?.let { act -> ActivityCompat.recreate(act) }
    }

    // =========================================================================
    // Shared Studio UI Helpers
    // =========================================================================

    private fun createStudioCard(): MaterialCardView = MaterialCardView(context).apply {
        radius = dp2px(20).toFloat()
        cardElevation = 0f
        maxCardElevation = 0f
        strokeWidth = context.resources.getDimensionPixelSize(R.dimen.card_stroke_width)
        strokeColor = studioCardStroke
        setCardBackgroundColor(studioCardColor)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp2px(12)
        }
    }.also { studioGroupCards.add(it) }

    private fun createFieldLabel(label: String): TextView = TextView(context).apply {
        text = label
        textSize = 12f
        setTypeface(null, Typeface.BOLD)
        setTextColor(studioSecondaryText)
        setPadding(dp2px(2), dp2px(2), dp2px(2), dp2px(6))
    }

    private fun createDivider(topDp: Int = 8, bottomDp: Int = 8): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp2px(1)
        ).apply {
            topMargin = dp2px(topDp)
            bottomMargin = dp2px(bottomDp)
        }
        setBackgroundColor(if (studioIsNight) 0x1AFFFFFF else 0x10000000)
    }

    private fun createWrapFlexbox(): FlexboxLayout = FlexboxLayout(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        flexWrap = FlexWrap.WRAP
    }

    private fun addExpandablePresetGrid(
        parent: LinearLayout,
        initialExpanded: Boolean,
        expandLabel: String,
        onToggle: (Boolean) -> Unit
    ): Pair<FlexboxLayout, FlexboxLayout> {
        val mainFlex = createWrapFlexbox()
        parent.addView(mainFlex)

        var isExpanded = initialExpanded
        val moreFlex = createWrapFlexbox().apply {
            visibility = if (isExpanded) View.VISIBLE else View.GONE
        }
        parent.addView(moreFlex)

        val collapseLabel = context.getString(R.string.collapse_colors)
        val btnExpand = TextView(context).apply {
            text = if (isExpanded) collapseLabel else expandLabel
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(studioSecondaryText)
            gravity = Gravity.CENTER
            setPadding(0, dp2px(10), 0, dp2px(2))
            setOnClickListener {
                isExpanded = !isExpanded
                onToggle(isExpanded)
                moreFlex.visibility = if (isExpanded) View.VISIBLE else View.GONE
                text = if (isExpanded) collapseLabel else expandLabel
            }
        }
        parent.addView(btnExpand)
        return mainFlex to moreFlex
    }

    private fun addSliderRow(
        parent: LinearLayout,
        label: String,
        maxVal: Int,
        initialVal: Int,
        topMarginDp: Int,
        formatValue: (Int) -> String,
        onChanged: (Int) -> Unit,
    ): Pair<SeekBar, TextView> {
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            if (topMarginDp > 0) {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp2px(topMarginDp)
                }
            }
        }
        headerRow.addView(TextView(context).apply {
            text = label
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(studioPrimaryText)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueText = TextView(context).apply {
            text = formatValue(initialVal)
            textSize = 12.5f
            setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        }
        headerRow.addView(valueText)
        parent.addView(headerRow)

        val seekBar = SeekBar(context).apply {
            max = maxVal
            progress = initialVal
            setPadding(dp2px(4), dp2px(6), dp2px(4), dp2px(6))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    valueText.text = formatValue(progress)
                    if (fromUser) onChanged(progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(seekBar)
        return seekBar to valueText
    }

    private fun applyCapsuleButtonStyle(btn: TextView, selected: Boolean, accent: Int) {
        if (selected) {
            val isDarkAccent = ColorUtils.calculateLuminance(accent) < 0.65
            btn.setTextColor(if (isDarkAccent) Color.WHITE else Color.parseColor("#1C1C1E"))
            btn.setTypeface(null, Typeface.BOLD)
            btn.background = GradientDrawable().apply {
                cornerRadius = dp2px(9).toFloat()
                setColor(accent)
            }
        } else {
            btn.setTextColor(studioSecondaryText)
            btn.setTypeface(null, Typeface.NORMAL)
            btn.background = null
        }
    }

    private fun showSubDialog(subDialog: AlertDialog) {
        dismissActiveSubDialog()
        activeSubDialog = subDialog
        subDialog.setOnDismissListener {
            if (activeSubDialog === subDialog) {
                activeSubDialog = null
            }
        }
        subDialog.show()
    }

    private fun dismissActiveSubDialog() {
        activeSubDialog?.let {
            if (it.isShowing) it.dismiss()
        }
        activeSubDialog = null
    }
}
