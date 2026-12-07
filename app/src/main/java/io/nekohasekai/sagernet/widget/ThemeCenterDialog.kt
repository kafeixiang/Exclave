package io.nekohasekai.sagernet.widget

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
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
import androidx.core.graphics.ColorUtils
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
import io.nekohasekai.sagernet.ktx.applyGlassBlur
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.getColorAttr
import io.nekohasekai.sagernet.ui.MainActivity
import io.nekohasekai.sagernet.utils.Theme
import io.nekohasekai.sagernet.utils.WallpaperManager

/**
 * FlClash-inspired Theme Center dialog extracted from [ColorPickerPreference].
 * Keeps appearance mode, Cupertino/Material color presets, custom RGB picker,
 * glass blur/opacity sliders, and wallpaper selection cleanly modularized.
 */
internal class ThemeCenterDialog(
    private val context: Context,
    private val title: CharSequence?,
    private val persistTheme: (Int) -> Unit,
    private val onThemeChanged: (Int) -> Unit,
    private val onPickWallpaper: (() -> Unit)?,
) {

    private lateinit var dialog: AlertDialog
    private var activeSubDialog: AlertDialog? = null
    private var currentSelectedTheme = DataStore.appTheme

    private lateinit var previewCard: MaterialCardView
    private lateinit var previewBgImage: ImageView
    private lateinit var previewScrim: View
    private lateinit var miniCard: MaterialCardView
    private lateinit var miniCardText: TextView
    private lateinit var miniStatusChip: TextView
    private lateinit var previewModeBadge: TextView

    private val themedGroupCards = mutableListOf<MaterialCardView>()

    private lateinit var customSwatchesFlex: FlexboxLayout
    private lateinit var cupertinoMainFlex: FlexboxLayout
    private lateinit var cupertinoMoreFlex: FlexboxLayout
    private lateinit var materialMainFlex: FlexboxLayout
    private lateinit var materialMoreFlex: FlexboxLayout

    fun show() {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        container.addView(buildLivePreviewCard())
        refreshLivePreview()

        buildAppearanceSection(container)
        buildCupertinoThemeSection(container)
        buildMaterialThemeSection(container)
        populateColors()
        buildGlassAndWallpaperSection(container)

        val scrollView = NestedScrollView(context).apply {
            setPadding(dp2px(14), dp2px(10), dp2px(14), dp2px(10))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            addView(container)
        }

        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(scrollView)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                applyThemeAndRecreate(DataStore.appTheme)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        val lifecycleOwner = context.findActivity() as? LifecycleOwner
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
        dialog.applyGlassBlur()
        dialog.show()
    }

    // =========================================================================
    // 1. Live Preview Card
    // =========================================================================

    private fun buildLivePreviewCard(): MaterialCardView {
        previewCard = MaterialCardView(context).apply {
            radius = dp2px(18).toFloat()
            cardElevation = dp2px(2).toFloat()
            maxCardElevation = dp2px(4).toFloat()
            strokeWidth = dp2px(1)
            strokeColor = Theme.getCardStrokeColor(context)
            setCardBackgroundColor(Theme.getCardBackgroundColor(context))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp2px(110)
            ).apply {
                bottomMargin = dp2px(12)
            }
        }

        val previewFrameLayout = FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        previewBgImage = ImageView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        previewFrameLayout.addView(previewBgImage)

        previewScrim = View(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        previewFrameLayout.addView(previewScrim)

        miniCard = MaterialCardView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            radius = dp2px(12).toFloat()
            cardElevation = 0f
            maxCardElevation = 0f
            strokeWidth = dp2px(1)
            strokeColor = Theme.getCardStrokeColor(context)
            setCardBackgroundColor(Theme.getCardBackgroundColor(context))
        }

        val miniCardContent = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp2px(12), dp2px(6), dp2px(12), dp2px(6))
        }

        miniCardText = TextView(context).apply {
            text = "Liquid Glass"
            textSize = 11f
            setTypeface(null, Typeface.BOLD)
            setTextColor(if (Theme.usingNightMode()) Color.WHITE else Color.BLACK)
        }
        miniCardContent.addView(miniCardText)

        miniStatusChip = TextView(context).apply {
            text = "Active"
            textSize = 9f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp2px(6), dp2px(1), dp2px(6), dp2px(1))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp2px(6)
            }
            background = GradientDrawable().apply {
                cornerRadius = dp2px(6).toFloat()
                setColor(Theme.getAccentColor(context))
            }
        }
        miniCardContent.addView(miniStatusChip)
        miniCard.addView(miniCardContent)
        previewFrameLayout.addView(miniCard)

        previewModeBadge = TextView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply {
                setMargins(0, dp2px(6), dp2px(6), 0)
            }
            textSize = 9f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(dp2px(6), dp2px(2), dp2px(6), dp2px(2))
            background = GradientDrawable().apply {
                cornerRadius = dp2px(8).toFloat()
                setColor(0x88000000.toInt())
                setStroke(dp2px(1), 0x33FFFFFF)
            }
        }
        previewFrameLayout.addView(previewModeBadge)

        previewCard.addView(previewFrameLayout)
        return previewCard
    }

    private fun refreshLivePreview() {
        val isNight = Theme.usingNightMode()
        val isWallpaper = Theme.isWallpaperTheme() && DataStore.currentWallpaperPath.isNotEmpty()
        val isCurrentCupertino = DataStore.customColorEnabled || Theme.isCupertino(currentSelectedTheme)
        val isPureBlack = isNight && (isCurrentCupertino || DataStore.amoledPureBlack)
        val curAccent = when {
            DataStore.customColorEnabled && DataStore.customColor != 0 -> DataStore.customColor
            Theme.isCupertino(currentSelectedTheme) -> {
                val colors = context.resources.getIntArray(R.array.cupertino_colors)
                val idx = currentSelectedTheme - Theme.CUPERTINO_PINK
                if (idx in colors.indices) colors[idx] else Theme.getAccentColor(context)
            }
            else -> Theme.getAccentColor(context)
        }

        if (isPureBlack && !isWallpaper) {
            previewBgImage.setImageDrawable(null)
            previewBgImage.setBackgroundColor(Color.BLACK)
            previewScrim.setBackgroundColor(Color.TRANSPARENT)
        } else if (isWallpaper) {
            val drawable = WallpaperManager.loadWallpaperDrawable(context, DataStore.currentWallpaperPath)
            previewBgImage.setBackgroundColor(Color.TRANSPARENT)
            previewBgImage.setImageDrawable(drawable ?: Theme.createCupertinoBackdropDrawable(context, curAccent))
            previewScrim.setBackgroundColor(if (isNight) Color.parseColor("#40000000") else Color.parseColor("#20FFFFFF"))
        } else if (isCurrentCupertino) {
            previewBgImage.setBackgroundColor(Theme.getCupertinoSurfaceColor(context, curAccent))
            previewBgImage.setImageDrawable(Theme.createCupertinoBackdropDrawable(context, curAccent))
            previewScrim.setBackgroundColor(Color.TRANSPARENT)
        } else {
            previewBgImage.setImageDrawable(null)
            previewBgImage.setBackgroundColor(Theme.getClassicListBackgroundColor())
            previewScrim.setBackgroundColor(Color.TRANSPARENT)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blur = if (isWallpaper || (isCurrentCupertino && !isNight)) {
                DataStore.wallpaperBlurRadius.toFloat().coerceIn(0f, 60f)
            } else {
                0f
            }
            previewBgImage.setRenderEffect(
                if (blur > 0f) RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP) else null
            )
        }

        val cardBg = Theme.getCardBackgroundColor(context)
        val strokeCol = Theme.getCardStrokeColor(context)

        previewCard.strokeColor = strokeCol
        previewCard.setCardBackgroundColor(cardBg)

        miniCard.strokeColor = strokeCol
        miniCard.setCardBackgroundColor(cardBg)
        miniCardText.setTextColor(if (isNight) Color.WHITE else Color.BLACK)
        miniCardText.text = if (isCurrentCupertino) "Liquid Glass" else "Material Card"

        miniStatusChip.background = GradientDrawable().apply {
            cornerRadius = dp2px(6).toFloat()
            setColor(curAccent)
        }

        for (card in themedGroupCards) {
            card.setCardBackgroundColor(cardBg)
            card.strokeColor = strokeCol
        }

        val modeStr = when {
            isPureBlack -> "🖤 AMOLED"
            DataStore.nightTheme == 1 -> "🌙 " + context.getString(R.string.theme_mode_dark)
            DataStore.nightTheme == 2 -> "☀️ " + context.getString(R.string.theme_mode_light)
            else -> "📱 " + context.getString(R.string.theme_mode_system)
        }
        val typeStr = if (isCurrentCupertino) "🍎 Cupertino" else "🤖 Material"
        previewModeBadge.text = "$modeStr · $typeStr"
    }

    // =========================================================================
    // 2. Appearance Mode & AMOLED Pure Black
    // =========================================================================

    private fun buildAppearanceSection(container: LinearLayout) {
        container.addView(createSectionHeader(context.getString(R.string.theme_appearance_mode), "☀️"))

        val modeGroupCard = createGroupCard()
        val modeGroupLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp2px(6), dp2px(6), dp2px(6), dp2px(6))
        }

        val modes = listOf(
            Triple(0, context.getString(R.string.theme_mode_system), "📱"),
            Triple(2, context.getString(R.string.theme_mode_light), "☀️"),
            Triple(1, context.getString(R.string.theme_mode_dark), "🌙")
        )

        fun populateModeButtons() {
            modeRow.removeAllViews()
            val curMode = DataStore.nightTheme
            val curAccent = Theme.getAccentColor(context)
            for ((modeVal, label, icon) in modes) {
                val isSelected = curMode == modeVal
                val btn = TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, dp2px(36), 1f).apply {
                        setMargins(dp2px(2), 0, dp2px(2), 0)
                    }
                    gravity = Gravity.CENTER
                    text = "$icon $label"
                    textSize = 12f
                    setTypeface(null, if (isSelected) Typeface.BOLD else Typeface.NORMAL)
                    if (isSelected) {
                        setTextColor(Color.WHITE)
                        background = GradientDrawable().apply {
                            cornerRadius = dp2px(12).toFloat()
                            setColor(curAccent)
                        }
                    } else {
                        setTextColor(context.getColorAttr(android.R.attr.textColorSecondary))
                        background = ColorDrawable(Color.TRANSPARENT)
                    }
                    setOnClickListener {
                        DataStore.nightTheme = modeVal
                        Theme.currentNightMode = -1
                        Theme.applyNightTheme()
                        populateModeButtons()
                        refreshLivePreview()
                        (context as? MainActivity)?.updateWallpaperBackground()
                    }
                }
                modeRow.addView(btn)
            }
        }

        populateModeButtons()
        modeGroupLayout.addView(modeRow)
        modeGroupLayout.addView(createDivider())

        val pureBlackRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp2px(14), dp2px(8), dp2px(14), dp2px(8))
        }
        val pureBlackTextLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        pureBlackTextLayout.addView(TextView(context).apply {
            text = "🖤 " + context.getString(R.string.theme_pure_black)
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
        })
        pureBlackRow.addView(pureBlackTextLayout)

        val pureBlackSwitch = SwitchCompat(context).apply {
            isChecked = DataStore.amoledPureBlack
            setOnCheckedChangeListener { _, isChecked ->
                DataStore.amoledPureBlack = isChecked
                refreshLivePreview()
                (context as? MainActivity)?.updateWallpaperBackground()
            }
        }
        pureBlackRow.addView(pureBlackSwitch)
        modeGroupLayout.addView(pureBlackRow)

        modeGroupCard.addView(modeGroupLayout)
        container.addView(modeGroupCard)
    }

    // =========================================================================
    // 3 & 4. Cupertino & Material Theme Swatch Sections
    // =========================================================================

    private fun buildCupertinoThemeSection(container: LinearLayout) {
        val isCupertinoActive = DataStore.customColorEnabled || Theme.isCupertino(currentSelectedTheme)
        container.addView(
            createSectionHeader(
                title = context.getString(R.string.theme_cupertino_category),
                icon = "🍎",
                isActive = isCupertinoActive,
                subtitle = context.getString(R.string.theme_cupertino_desc)
            )
        )

        val cupertinoCard = createGroupCard()
        val cupertinoLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(12), dp2px(12), dp2px(12), dp2px(12))
        }

        cupertinoLayout.addView(createSubsectionLabel("🎨 " + context.getString(R.string.theme_custom_colors)))
        customSwatchesFlex = createWrapFlexbox()
        cupertinoLayout.addView(customSwatchesFlex)

        cupertinoLayout.addView(createDivider().apply {
            (layoutParams as? LinearLayout.LayoutParams)?.let {
                it.topMargin = dp2px(8)
                it.bottomMargin = dp2px(8)
            }
        })

        cupertinoLayout.addView(createSubsectionLabel("🍎 " + context.getString(R.string.theme_cupertino_presets)))
        val (mainFlex, moreFlex) = addExpandablePresetGrid(
            parent = cupertinoLayout,
            initialExpanded = !DataStore.customColorEnabled && currentSelectedTheme in 111..123,
            expandLabel = context.getString(R.string.expand_more_cupertino)
        )
        cupertinoMainFlex = mainFlex
        cupertinoMoreFlex = moreFlex

        cupertinoCard.addView(cupertinoLayout)
        container.addView(cupertinoCard)
    }

    private fun buildMaterialThemeSection(container: LinearLayout) {
        val isMaterialActive = !DataStore.customColorEnabled && !Theme.isCupertino(currentSelectedTheme)
        container.addView(
            createSectionHeader(
                title = context.getString(R.string.theme_material_category),
                icon = "🤖",
                isActive = isMaterialActive,
                subtitle = context.getString(R.string.theme_material_desc)
            )
        )

        val materialCard = createGroupCard()
        val materialLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(12), dp2px(12), dp2px(12), dp2px(12))
        }

        materialLayout.addView(createSubsectionLabel("🤖 " + context.getString(R.string.theme_material_presets)))
        val (mainFlex, moreFlex) = addExpandablePresetGrid(
            parent = materialLayout,
            initialExpanded = !DataStore.customColorEnabled && currentSelectedTheme in 11..22,
            expandLabel = context.getString(R.string.expand_more_material)
        )
        materialMainFlex = mainFlex
        materialMoreFlex = moreFlex

        materialCard.addView(materialLayout)
        container.addView(materialCard)
    }

    private fun addExpandablePresetGrid(
        parent: LinearLayout,
        initialExpanded: Boolean,
        expandLabel: String,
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
            text = if (isExpanded) "▴ $collapseLabel" else "▾ $expandLabel"
            textSize = 11f
            setTextColor(context.getColorAttr(android.R.attr.textColorSecondary))
            gravity = Gravity.CENTER
            setPadding(0, dp2px(8), 0, dp2px(2))
            setOnClickListener {
                isExpanded = !isExpanded
                moreFlex.visibility = if (isExpanded) View.VISIBLE else View.GONE
                text = if (isExpanded) "▴ $collapseLabel" else "▾ $expandLabel"
            }
        }
        parent.addView(btnExpand)
        return mainFlex to moreFlex
    }

    private fun populateColors() {
        customSwatchesFlex.removeAllViews()
        cupertinoMainFlex.removeAllViews()
        cupertinoMoreFlex.removeAllViews()
        materialMainFlex.removeAllViews()
        materialMoreFlex.removeAllViews()

        val curAccent = Theme.getAccentColor(context)

        // 1. + Add Custom Color Button
        val addBtnSize = dp2px(42)
        val addFrame = FrameLayout(context).apply {
            layoutParams = ViewGroup.MarginLayoutParams(addBtnSize, addBtnSize).apply {
                val m = dp2px(3)
                setMargins(m, m, m, m)
            }
        }
        val addCircle = FrameLayout(context).apply {
            val circleSize = dp2px(34)
            layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Theme.getCardBackgroundColor(context))
                setStroke(dp2px(1), curAccent)
            }
            addView(ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.CENTER)
                setImageResource(R.drawable.ic_action_add)
                imageTintList = ColorStateList.valueOf(curAccent)
            })
        }
        addFrame.addView(addCircle)
        addFrame.setOnClickListener { showCustomColorDialog() }
        customSwatchesFlex.addView(addFrame)

        // 2. User Saved Custom Colors
        for (color in Theme.getCustomColors()) {
            val isSelected = DataStore.customColorEnabled && DataStore.customColor == color
            val swatch = createColorSwatch(color, isSelected) {
                DataStore.customColor = color
                DataStore.customColorEnabled = true
                val closestTheme = Theme.findClosestTheme(color)
                DataStore.appTheme = closestTheme
                persistTheme(closestTheme)
                applyThemeAndRecreate(closestTheme)
            }
            swatch.setOnLongClickListener {
                val confirmDialog = MaterialAlertDialogBuilder(context)
                    .setTitle(R.string.delete_color_confirm)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        Theme.deleteCustomColor(color)
                        populateColors()
                        refreshLivePreview()
                        applyThemeAndRecreate(DataStore.appTheme)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .create()
                showSubDialog(confirmDialog)
                true
            }
            customSwatchesFlex.addView(swatch)
        }

        // 3. Cupertino Preset Colors
        populatePresetPalette(
            colors = context.resources.getIntArray(R.array.cupertino_colors),
            mainFlex = cupertinoMainFlex,
            moreFlex = cupertinoMoreFlex,
            themeIdMapper = { i -> i + 101 }
        )

        // 4. Material Classic Colors
        populatePresetPalette(
            colors = context.resources.getIntArray(R.array.material_colors),
            mainFlex = materialMainFlex,
            moreFlex = materialMoreFlex,
            themeIdMapper = { i -> if (i == 20) Theme.VERDANT_MINT else i + 1 }
        )
    }

    private fun populatePresetPalette(
        colors: IntArray,
        mainFlex: FlexboxLayout,
        moreFlex: FlexboxLayout,
        themeIdMapper: (Int) -> Int,
    ) {
        val curatedCount = minOf(10, colors.size)
        for (i in colors.indices) {
            val color = colors[i]
            val themeId = themeIdMapper(i)
            val isSelected = !DataStore.customColorEnabled && currentSelectedTheme == themeId
            val swatch = createColorSwatch(color, isSelected) {
                currentSelectedTheme = themeId
                DataStore.customColorEnabled = false
                persistTheme(themeId)
                DataStore.appTheme = themeId
                applyThemeAndRecreate(themeId)
            }
            if (i < curatedCount) mainFlex.addView(swatch) else moreFlex.addView(swatch)
        }
    }

    private fun createColorSwatch(color: Int, isSelected: Boolean, onClick: () -> Unit): View {
        val size = dp2px(42)
        val frame = FrameLayout(context).apply {
            layoutParams = ViewGroup.MarginLayoutParams(size, size).apply {
                val m = dp2px(3)
                setMargins(m, m, m, m)
            }
        }
        val circle = View(context).apply {
            val circleSize = dp2px(34)
            layoutParams = FrameLayout.LayoutParams(circleSize, circleSize, Gravity.CENTER)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                if (isSelected) {
                    setStroke(dp2px(2), Color.WHITE)
                }
            }
        }
        frame.addView(circle)
        if (isSelected) {
            val check = ImageView(context).apply {
                val checkSize = dp2px(18)
                layoutParams = FrameLayout.LayoutParams(checkSize, checkSize, Gravity.CENTER)
                setImageResource(R.drawable.ic_action_done)
                val isDark = ColorUtils.calculateLuminance(color) < 0.5
                imageTintList = ColorStateList.valueOf(if (isDark) Color.WHITE else Color.BLACK)
            }
            frame.addView(check)
        }
        frame.setOnClickListener { onClick() }
        return frame
    }

    // =========================================================================
    // Custom RGB Color Picker Sub-Dialog
    // =========================================================================

    private fun showCustomColorDialog(
        initialColor: Int = if (DataStore.customColor != 0) DataStore.customColor else 0xFF007AFF.toInt()
    ) {
        var currentColor = initialColor
        val colorDialogView = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(18), dp2px(12), dp2px(18), dp2px(12))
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
            layoutParams = LinearLayout.LayoutParams(dp2px(48), dp2px(48)).apply {
                marginEnd = dp2px(14)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(currentColor)
                setStroke(dp2px(1), 0x33FFFFFF)
            }
        }
        previewRow.addView(largeColorCircle)

        val hexInputLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        hexInputLayout.addView(TextView(context).apply {
            text = context.getString(R.string.hex_code)
            textSize = 11f
            setTextColor(context.getColorAttr(android.R.attr.textColorSecondary))
        })

        val hexEditText = EditText(context).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setText(String.format("#%06X", 0xFFFFFF and currentColor))
            setSingleLine()
        }
        hexInputLayout.addView(hexEditText)
        previewRow.addView(hexInputLayout)
        colorDialogView.addView(previewRow)

        val quickPresets = intArrayOf(
            0xFF007AFF.toInt(), 0xFFFF2D55.toInt(), 0xFFAF52DE.toInt(), 0xFF30D158.toInt(),
            0xFFFF9500.toInt(), 0xFFFFD60A.toInt(), 0xFF64D2FF.toInt(), 0xFFFF3B30.toInt()
        )

        val quickScrollView = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp2px(12)
            }
        }
        val quickContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        quickScrollView.addView(quickContainer)

        lateinit var rSeek: SeekBar
        lateinit var gSeek: SeekBar
        lateinit var bSeek: SeekBar
        lateinit var rText: TextView
        lateinit var gText: TextView
        lateinit var bText: TextView
        var isInternalUpdating = false

        fun updateColor(newColor: Int, fromText: Boolean = false, fromSliders: Boolean = false) {
            currentColor = newColor
            (largeColorCircle.background as? GradientDrawable)?.setColor(newColor)
            if (!fromText) {
                isInternalUpdating = true
                hexEditText.setText(String.format("#%06X", 0xFFFFFF and newColor))
                isInternalUpdating = false
            }
            if (!fromSliders) {
                isInternalUpdating = true
                val r = Color.red(newColor)
                val g = Color.green(newColor)
                val b = Color.blue(newColor)
                rSeek.progress = r
                gSeek.progress = g
                bSeek.progress = b
                rText.text = "$r"
                gText.text = "$g"
                bText.text = "$b"
                isInternalUpdating = false
            }
        }

        for (pColor in quickPresets) {
            val chip = View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp2px(28), dp2px(28)).apply {
                    setMargins(dp2px(3), 0, dp2px(3), 0)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(pColor)
                    setStroke(dp2px(1), 0x33FFFFFF)
                }
                setOnClickListener { updateColor(pColor) }
            }
            quickContainer.addView(chip)
        }
        colorDialogView.addView(quickScrollView)

        fun createChannelSlider(
            title: String,
            colorTint: Int,
            initVal: Int,
            onValChanged: (Int) -> Unit
        ): Pair<SeekBar, TextView> {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp2px(2)
                }
            }
            row.addView(TextView(context).apply {
                text = title
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(colorTint)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            val valText = TextView(context).apply {
                text = "$initVal"
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
            }
            row.addView(valText)
            colorDialogView.addView(row)

            val seek = SeekBar(context).apply {
                max = 255
                progress = initVal
                thumbTintList = ColorStateList.valueOf(colorTint)
                progressTintList = ColorStateList.valueOf(colorTint)
                setPadding(dp2px(4), dp2px(4), dp2px(4), dp2px(6))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        valText.text = "$progress"
                        if (fromUser && !isInternalUpdating) {
                            onValChanged(progress)
                        }
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            }
            colorDialogView.addView(seek)
            return seek to valText
        }

        val (rs, rt) = createChannelSlider(context.getString(R.string.color_red), 0xFFFF3B30.toInt(), Color.red(currentColor)) { r ->
            updateColor(Color.rgb(r, Color.green(currentColor), Color.blue(currentColor)), fromSliders = true)
        }
        rSeek = rs
        rText = rt

        val (gs, gt) = createChannelSlider(context.getString(R.string.color_green), 0xFF34C759.toInt(), Color.green(currentColor)) { g ->
            updateColor(Color.rgb(Color.red(currentColor), g, Color.blue(currentColor)), fromSliders = true)
        }
        gSeek = gs
        gText = gt

        val (bs, bt) = createChannelSlider(context.getString(R.string.color_blue), 0xFF007AFF.toInt(), Color.blue(currentColor)) { b ->
            updateColor(Color.rgb(Color.red(currentColor), Color.green(currentColor), b), fromSliders = true)
        }
        bSeek = bs
        bText = bt

        hexEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isInternalUpdating) return
                val text = s?.toString()?.trim() ?: ""
                if (text.startsWith("#") && (text.length == 7 || text.length == 9)) {
                    try {
                        updateColor(Color.parseColor(text), fromText = true)
                    } catch (_: Exception) {}
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val customDialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.custom_color_title)
            .setView(colorDialogView)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                Theme.addCustomColor(currentColor)
                DataStore.customColor = currentColor
                DataStore.customColorEnabled = true
                val closestTheme = Theme.findClosestTheme(currentColor)
                DataStore.appTheme = closestTheme
                persistTheme(closestTheme)
                applyThemeAndRecreate(closestTheme)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        customDialog.applyGlassBlur()
        showSubDialog(customDialog)
    }

    // =========================================================================
    // 5. Glass Sliders & Wallpaper Section
    // =========================================================================

    private fun buildGlassAndWallpaperSection(container: LinearLayout) {
        container.addView(
            createSectionHeader(
                title = context.getString(R.string.theme_wallpaper_category),
                icon = "✨",
                subtitle = context.getString(R.string.theme_wallpaper_desc)
            )
        )

        val glassWallpaperCard = createGroupCard()
        val glassWallpaperLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp2px(14), dp2px(12), dp2px(14), dp2px(12))
        }

        val curAccent = Theme.getAccentColor(context)

        // Background Blur Slider
        addLabeledSlider(
            parent = glassWallpaperLayout,
            label = "💧 " + context.getString(R.string.theme_background_blur),
            accent = curAccent,
            maxVal = 60,
            initialVal = DataStore.wallpaperBlurRadius.coerceIn(0, 60),
            topMarginDp = 0,
            formatValue = { "$it dp" },
            onChanged = { progress ->
                DataStore.wallpaperBlurRadius = progress
                refreshLivePreview()
                (context as? MainActivity)?.updateWallpaperBackground()
            }
        )

        // Backdrop Aura Intensity Slider (controls Morandi soft glow density)
        addLabeledSlider(
            parent = glassWallpaperLayout,
            label = "✨ " + context.getString(R.string.theme_backdrop_glow_intensity),
            accent = curAccent,
            maxVal = 100,
            initialVal = DataStore.backdropGlowIntensity.coerceIn(0, 100),
            topMarginDp = 2,
            formatValue = { "$it%" },
            onChanged = { progress ->
                DataStore.backdropGlowIntensity = progress
                refreshLivePreview()
                (context as? MainActivity)?.updateWallpaperBackground()
            }
        )

        // Card Glass Opacity Slider
        addLabeledSlider(
            parent = glassWallpaperLayout,
            label = "🪟 " + context.getString(R.string.theme_card_opacity),
            accent = curAccent,
            maxVal = 100,
            initialVal = DataStore.cardGlassOpacity.coerceIn(15, 100),
            topMarginDp = 2,
            formatValue = { "${it.coerceAtLeast(15)}%" },
            onChanged = { progress ->
                DataStore.cardGlassOpacity = progress.coerceAtLeast(15)
                refreshLivePreview()
            }
        )

        glassWallpaperLayout.addView(createDivider().apply {
            (layoutParams as? LinearLayout.LayoutParams)?.let {
                it.topMargin = dp2px(6)
                it.bottomMargin = dp2px(8)
            }
        })

        // Wallpaper Toggle Switch Row
        val wpSwitchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        wpSwitchRow.addView(TextView(context).apply {
            text = context.getString(R.string.enable_wallpaper_theme)
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        val toggleSwitch = SwitchCompat(context).apply {
            isChecked = DataStore.wallpaperThemeEnabled
        }
        wpSwitchRow.addView(toggleSwitch)
        glassWallpaperLayout.addView(wpSwitchRow)

        val wallpaperScrollView = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(0, dp2px(6), 0, 0)
        }
        val wallpaperContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        wallpaperScrollView.addView(wallpaperContainer)
        glassWallpaperLayout.addView(wallpaperScrollView)

        fun populateWallpapers() {
            populateWallpaperCarousel(wallpaperContainer, curAccent, toggleSwitch) { populateWallpapers() }
        }

        populateWallpapers()

        toggleSwitch.setOnCheckedChangeListener { _, isChecked ->
            DataStore.wallpaperThemeEnabled = isChecked
            if (isChecked && DataStore.currentWallpaperPath.isEmpty()) {
                DataStore.currentWallpaperPath = WallpaperManager.PRESET_MESH
            }
            populateWallpapers()
            refreshLivePreview()
            (context as? MainActivity)?.updateWallpaperBackground()
        }

        glassWallpaperCard.addView(glassWallpaperLayout)
        container.addView(glassWallpaperCard)
    }

    private fun addLabeledSlider(
        parent: LinearLayout,
        label: String,
        accent: Int,
        maxVal: Int,
        initialVal: Int,
        topMarginDp: Int,
        formatValue: (Int) -> String,
        onChanged: (Int) -> Unit,
    ) {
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
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueText = TextView(context).apply {
            text = formatValue(initialVal)
            textSize = 12f
            setTextColor(accent)
            setTypeface(null, Typeface.BOLD)
        }
        headerRow.addView(valueText)
        parent.addView(headerRow)

        val seekBar = SeekBar(context).apply {
            max = maxVal
            progress = initialVal
            thumbTintList = ColorStateList.valueOf(accent)
            progressTintList = ColorStateList.valueOf(accent)
            setPadding(dp2px(4), dp2px(4), dp2px(4), dp2px(8))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    valueText.text = formatValue(progress)
                    onChanged(progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        parent.addView(seekBar)
    }

    private fun populateWallpaperCarousel(
        wallpaperContainer: LinearLayout,
        curAccent: Int,
        toggleSwitch: SwitchCompat,
        onRefreshWallpapers: () -> Unit,
    ) {
        wallpaperContainer.removeAllViews()

        // + Upload Wallpaper Card
        val uploadCard = MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp2px(75), dp2px(105)).apply {
                marginEnd = dp2px(8)
            }
            radius = dp2px(12).toFloat()
            cardElevation = 0f
            maxCardElevation = 0f
            strokeWidth = dp2px(1)
            strokeColor = Theme.getCardStrokeColor(context)
            setCardBackgroundColor(Theme.getCardBackgroundColor(context))

            val uploadContent = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                addView(ImageView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(dp2px(26), dp2px(26))
                    setImageResource(R.drawable.ic_image_photo)
                    imageTintList = ColorStateList.valueOf(curAccent)
                })
                addView(TextView(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply {
                        topMargin = dp2px(4)
                    }
                    text = context.getString(R.string.upload_wallpaper)
                    textSize = 11f
                    setTextColor(curAccent)
                    setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER
                })
            }
            addView(uploadContent)
            setOnClickListener {
                dialog.dismiss()
                if (onPickWallpaper != null) {
                    onPickWallpaper.invoke()
                } else {
                    val act = context as? Activity
                    try {
                        val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
                        act?.startActivity(intent)
                    } catch (_: Exception) {}
                }
            }
        }
        wallpaperContainer.addView(uploadCard)

        val currentPath = DataStore.currentWallpaperPath
        val isThemeEnabled = DataStore.wallpaperThemeEnabled
        val wallpapers = WallpaperManager.getAllWallpapers(context)

        wallpapers.forEach { item ->
            val isSelected = isThemeEnabled && (
                currentPath == item.path || (currentPath.isEmpty() && item.path == WallpaperManager.PRESET_MESH)
            )
            val card = MaterialCardView(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp2px(75), dp2px(105)).apply {
                    marginEnd = dp2px(8)
                }
                radius = dp2px(12).toFloat()
                cardElevation = 0f
                maxCardElevation = 0f
                if (isSelected) {
                    strokeWidth = dp2px(2)
                    strokeColor = curAccent
                } else {
                    strokeWidth = dp2px(1)
                    strokeColor = Theme.getCardStrokeColor(context)
                }
                setCardBackgroundColor(Theme.getCardBackgroundColor(context))
            }

            val frame = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }

            val imageView = ImageView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                val thumb = WallpaperManager.getThumbnail(context, item, dp2px(75), dp2px(105))
                if (thumb != null) {
                    setImageDrawable(thumb)
                } else {
                    setBackgroundColor(0xFF222222.toInt())
                }
            }
            frame.addView(imageView)

            val scrimView = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp2px(30),
                    Gravity.BOTTOM
                )
                background = GradientDrawable(
                    GradientDrawable.Orientation.BOTTOM_TOP,
                    intArrayOf(0xCC000000.toInt(), 0x00000000)
                )
            }
            frame.addView(scrimView)

            val titleView = TextView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                ).apply {
                    setPadding(dp2px(2), 0, dp2px(2), dp2px(2))
                }
                text = item.name
                textSize = 9f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
            }
            frame.addView(titleView)

            if (isSelected) {
                val badge = ImageView(context).apply {
                    layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.TOP or Gravity.START).apply {
                        setMargins(dp2px(3), dp2px(3), 0, 0)
                    }
                    setImageResource(R.drawable.ic_action_done)
                    imageTintList = ColorStateList.valueOf(Color.WHITE)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(curAccent)
                    }
                    setPadding(dp2px(2))
                }
                frame.addView(badge)
            }

            if (!item.isPreset) {
                val deleteBtn = ImageView(context).apply {
                    layoutParams = FrameLayout.LayoutParams(dp2px(18), dp2px(18), Gravity.TOP or Gravity.END).apply {
                        setMargins(0, dp2px(3), dp2px(3), 0)
                    }
                    setImageResource(R.drawable.ic_action_delete)
                    imageTintList = ColorStateList.valueOf(Color.WHITE)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(0x99000000.toInt())
                    }
                    setPadding(dp2px(2))
                    setOnClickListener {
                        val confirmDialog = MaterialAlertDialogBuilder(context)
                            .setTitle(R.string.delete_wallpaper_confirm)
                            .setPositiveButton(android.R.string.ok) { _, _ ->
                                WallpaperManager.deleteWallpaper(context, item.path)
                                onRefreshWallpapers()
                                refreshLivePreview()
                                (context as? MainActivity)?.updateWallpaperBackground()
                            }
                            .setNegativeButton(android.R.string.cancel, null)
                            .create()
                        showSubDialog(confirmDialog)
                    }
                }
                frame.addView(deleteBtn)
            }

            card.addView(frame)
            card.setOnClickListener {
                DataStore.wallpaperThemeEnabled = true
                DataStore.currentWallpaperPath = item.path
                toggleSwitch.isChecked = true
                onRefreshWallpapers()
                refreshLivePreview()
                (context as? MainActivity)?.updateWallpaperBackground()
            }

            wallpaperContainer.addView(card)
        }
    }

    // =========================================================================
    // Shared UI Builders & Dialog Lifecycle Helpers
    // =========================================================================

    private fun createSectionHeader(
        title: String,
        icon: String,
        isActive: Boolean = false,
        subtitle: String? = null
    ): View = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp2px(2), dp2px(12), dp2px(2), dp2px(6))

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        titleRow.addView(TextView(context).apply {
            text = "$icon  $title"
            textSize = 13.5f
            setTypeface(null, Typeface.BOLD)
            setTextColor(context.getColorAttr(android.R.attr.textColorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        if (isActive) {
            val activeBadge = TextView(context).apply {
                text = "● " + context.getString(R.string.theme_active_badge)
                textSize = 10f
                setTypeface(null, Typeface.BOLD)
                val curAccent = Theme.getAccentColor(context)
                setTextColor(curAccent)
                setPadding(dp2px(8), dp2px(2), dp2px(8), dp2px(2))
                background = GradientDrawable().apply {
                    cornerRadius = dp2px(8).toFloat()
                    setColor(ColorUtils.setAlphaComponent(curAccent, 40))
                }
            }
            titleRow.addView(activeBadge)
        }

        addView(titleRow)

        if (subtitle != null) {
            addView(TextView(context).apply {
                text = subtitle
                textSize = 11f
                setTextColor(context.getColorAttr(android.R.attr.textColorSecondary))
                setPadding(dp2px(2), dp2px(2), 0, 0)
            })
        }
    }

    private fun createSubsectionLabel(title: String): View = TextView(context).apply {
        text = title
        textSize = 11.5f
        setTypeface(null, Typeface.BOLD)
        setTextColor(context.getColorAttr(android.R.attr.textColorSecondary))
        setPadding(dp2px(2), dp2px(6), dp2px(2), dp2px(4))
    }

    private fun createGroupCard(): MaterialCardView = MaterialCardView(context).apply {
        radius = dp2px(18).toFloat()
        cardElevation = 0f
        maxCardElevation = 0f
        strokeWidth = context.resources.getDimensionPixelSize(R.dimen.card_stroke_width)
        strokeColor = Theme.getCardStrokeColor(context)
        setCardBackgroundColor(Theme.getCardBackgroundColor(context))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp2px(12)
        }
    }.also { themedGroupCards.add(it) }

    private fun createDivider(): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp2px(1)
        )
        val isNight = Theme.usingNightMode()
        setBackgroundColor(if (isNight) 0x1EFFFFFF.toInt() else 0x12000000.toInt())
    }

    private fun createWrapFlexbox(): FlexboxLayout = FlexboxLayout(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        flexWrap = FlexWrap.WRAP
    }

    private fun applyThemeAndRecreate(themeId: Int) {
        dismissActiveSubDialog()
        if (dialog.isShowing) dialog.dismiss()
        onThemeChanged(themeId)
        context.findActivity()?.let { act -> ActivityCompat.recreate(act) }
    }

    private fun showSubDialog(subDialog: AlertDialog) {
        dismissActiveSubDialog()
        activeSubDialog = subDialog
        subDialog.setOnDismissListener {
            if (activeSubDialog === subDialog) activeSubDialog = null
        }
        subDialog.show()
    }

    private fun dismissActiveSubDialog() {
        activeSubDialog?.takeIf { it.isShowing }?.dismiss()
        activeSubDialog = null
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
