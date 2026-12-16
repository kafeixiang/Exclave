/******************************************************************************
 *                                                                            *
 * Copyright (C) 2021 by nekohasekai <contact-sagernet@sekai.icu>             *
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

package io.nekohasekai.sagernet.utils

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.graphics.ColorUtils
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ktx.getColorAttr

object Theme {

    const val RED = 1
    const val PINK = 2
    const val PURPLE = 3
    const val DEEP_PURPLE = 4
    const val INDIGO = 5
    const val BLUE = 6
    const val LIGHT_BLUE = 7
    const val CYAN = 8
    const val TEAL = 9
    const val GREEN = 10
    const val LIGHT_GREEN = 11
    const val LIME = 12
    const val YELLOW = 13
    const val AMBER = 14
    const val ORANGE = 15
    const val DEEP_ORANGE = 16

    const val BROWN = 17
    const val GREY = 18
    const val BLUE_GREY = 19
    const val BLACK = 20

    const val VERDANT_MINT = 22

    const val DYNAMIC = 21

    const val CUPERTINO_PINK = 101
    const val CUPERTINO_BLUE = 102
    const val CUPERTINO_ORANGE = 103
    const val CUPERTINO_GREEN = 104
    const val CUPERTINO_PURPLE = 105
    const val CUPERTINO_AMBER = 106
    const val CUPERTINO_MINT = 107
    const val CUPERTINO_CORAL = 108
    const val CUPERTINO_ROSE_GOLD = 109
    const val CUPERTINO_PISTACHIO = 110
    const val CUPERTINO_SUNFLOWER = 111
    const val CUPERTINO_VIOLET = 112
    const val CUPERTINO_WHITE = 113
    const val CUPERTINO_SKY = 114
    const val CUPERTINO_MORANDI = 115
    const val CUPERTINO_WINE = 116
    const val CUPERTINO_SAGE = 117
    const val CUPERTINO_WHEAT = 118
    const val CUPERTINO_ICE = 119
    const val CUPERTINO_EMERALD = 120
    const val CUPERTINO_CHAMPAGNE = 121
    const val CUPERTINO_SILVER = 122
    const val CUPERTINO_UNICORN = 123

    private fun defaultTheme() = CUPERTINO_PINK

    fun apply(context: Context) {
        context.setTheme(getTheme())
    }

    fun applyDialog(context: Context) {
        context.setTheme(getDialogTheme())
    }

    fun getTheme(): Int {
        if (DataStore.customColorEnabled && DataStore.customColor != 0) {
            return getTheme(findClosestTheme(DataStore.customColor))
        }
        return getTheme(DataStore.appTheme)
    }

    fun getDialogTheme(): Int {
        if (DataStore.customColorEnabled && DataStore.customColor != 0) {
            return getDialogTheme(findClosestTheme(DataStore.customColor))
        }
        return getDialogTheme(DataStore.appTheme)
    }

    fun getTheme(theme: Int): Int {
        return when (theme) {
            RED -> R.style.Theme_SagerNet_Red
            PINK -> R.style.Theme_SagerNet
            PURPLE -> R.style.Theme_SagerNet_Purple
            DEEP_PURPLE -> R.style.Theme_SagerNet_DeepPurple
            INDIGO -> R.style.Theme_SagerNet_Indigo
            BLUE -> R.style.Theme_SagerNet_Blue
            LIGHT_BLUE -> R.style.Theme_SagerNet_LightBlue
            CYAN -> R.style.Theme_SagerNet_Cyan
            TEAL -> R.style.Theme_SagerNet_Teal
            GREEN -> R.style.Theme_SagerNet_Green
            LIGHT_GREEN -> R.style.Theme_SagerNet_LightGreen
            LIME -> R.style.Theme_SagerNet_Lime
            YELLOW -> R.style.Theme_SagerNet_Yellow
            AMBER -> R.style.Theme_SagerNet_Amber
            ORANGE -> R.style.Theme_SagerNet_Orange
            DEEP_ORANGE -> R.style.Theme_SagerNet_DeepOrange
            BROWN -> R.style.Theme_SagerNet_Brown
            GREY -> R.style.Theme_SagerNet_Grey
            BLUE_GREY -> R.style.Theme_SagerNet_BlueGrey
            BLACK -> if (usingNightMode()) R.style.Theme_SagerNet_Black else R.style.Theme_SagerNet_LightBlack
            VERDANT_MINT -> R.style.Theme_SagerNet_VerdantMint
            DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) R.style.Theme_SagerNet_Dynamic else getTheme(defaultTheme())
            CUPERTINO_PINK -> R.style.Theme_SagerNet_Cupertino_Pink
            CUPERTINO_BLUE -> R.style.Theme_SagerNet_Cupertino_Blue
            CUPERTINO_ORANGE -> R.style.Theme_SagerNet_Cupertino_Orange
            CUPERTINO_GREEN -> R.style.Theme_SagerNet_Cupertino_Green
            CUPERTINO_PURPLE -> R.style.Theme_SagerNet_Cupertino_Purple
            CUPERTINO_AMBER -> R.style.Theme_SagerNet_Cupertino_Amber
            CUPERTINO_MINT -> R.style.Theme_SagerNet_Cupertino_Mint
            CUPERTINO_CORAL -> R.style.Theme_SagerNet_Cupertino_Coral
            CUPERTINO_ROSE_GOLD -> R.style.Theme_SagerNet_Cupertino_RoseGold
            CUPERTINO_PISTACHIO -> R.style.Theme_SagerNet_Cupertino_Pistachio
            CUPERTINO_SUNFLOWER -> R.style.Theme_SagerNet_Cupertino_Sunflower
            CUPERTINO_VIOLET -> R.style.Theme_SagerNet_Cupertino_Violet
            CUPERTINO_WHITE -> R.style.Theme_SagerNet_Cupertino_White
            CUPERTINO_SKY -> R.style.Theme_SagerNet_Cupertino_Sky
            CUPERTINO_MORANDI -> R.style.Theme_SagerNet_Cupertino_Morandi
            CUPERTINO_WINE -> R.style.Theme_SagerNet_Cupertino_Wine
            CUPERTINO_SAGE -> R.style.Theme_SagerNet_Cupertino_Sage
            CUPERTINO_WHEAT -> R.style.Theme_SagerNet_Cupertino_Wheat
            CUPERTINO_ICE -> R.style.Theme_SagerNet_Cupertino_Ice
            CUPERTINO_EMERALD -> R.style.Theme_SagerNet_Cupertino_Emerald
            CUPERTINO_CHAMPAGNE -> R.style.Theme_SagerNet_Cupertino_Champagne
            CUPERTINO_SILVER -> R.style.Theme_SagerNet_Cupertino_Silver
            CUPERTINO_UNICORN -> R.style.Theme_SagerNet_Cupertino_Unicorn
            else -> getTheme(defaultTheme())
        }
    }

    fun getDialogTheme(theme: Int): Int {
        return when (theme) {
            RED -> R.style.Theme_SagerNet_Dialog_Red
            PINK -> R.style.Theme_SagerNet_Dialog
            PURPLE -> R.style.Theme_SagerNet_Dialog_Purple
            DEEP_PURPLE -> R.style.Theme_SagerNet_Dialog_DeepPurple
            INDIGO -> R.style.Theme_SagerNet_Dialog_Indigo
            BLUE -> R.style.Theme_SagerNet_Dialog_Blue
            LIGHT_BLUE -> R.style.Theme_SagerNet_Dialog_LightBlue
            CYAN -> R.style.Theme_SagerNet_Dialog_Cyan
            TEAL -> R.style.Theme_SagerNet_Dialog_Teal
            GREEN -> R.style.Theme_SagerNet_Dialog_Green
            LIGHT_GREEN -> R.style.Theme_SagerNet_Dialog_LightGreen
            LIME -> R.style.Theme_SagerNet_Dialog_Lime
            YELLOW -> R.style.Theme_SagerNet_Dialog_Yellow
            AMBER -> R.style.Theme_SagerNet_Dialog_Amber
            ORANGE -> R.style.Theme_SagerNet_Dialog_Orange
            DEEP_ORANGE -> R.style.Theme_SagerNet_Dialog_DeepOrange
            BROWN -> R.style.Theme_SagerNet_Dialog_Brown
            GREY -> R.style.Theme_SagerNet_Dialog_Grey
            BLUE_GREY -> R.style.Theme_SagerNet_Dialog_BlueGrey
            BLACK -> if (usingNightMode()) R.style.Theme_SagerNet_Dialog_Black else R.style.Theme_SagerNet_Dialog_LightBlack
            VERDANT_MINT -> R.style.Theme_SagerNet_Dialog_VerdantMint
            DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) R.style.Theme_SagerNet_Dialog_Dynamic else getDialogTheme(defaultTheme())
            CUPERTINO_PINK -> R.style.Theme_SagerNet_Dialog_Cupertino_Pink
            CUPERTINO_BLUE -> R.style.Theme_SagerNet_Dialog_Cupertino_Blue
            CUPERTINO_ORANGE -> R.style.Theme_SagerNet_Dialog_Cupertino_Orange
            CUPERTINO_GREEN -> R.style.Theme_SagerNet_Dialog_Cupertino_Green
            CUPERTINO_PURPLE -> R.style.Theme_SagerNet_Dialog_Cupertino_Purple
            CUPERTINO_AMBER -> R.style.Theme_SagerNet_Dialog_Cupertino_Amber
            CUPERTINO_MINT -> R.style.Theme_SagerNet_Dialog_Cupertino_Mint
            CUPERTINO_CORAL -> R.style.Theme_SagerNet_Dialog_Cupertino_Coral
            CUPERTINO_ROSE_GOLD -> R.style.Theme_SagerNet_Dialog_Cupertino_RoseGold
            CUPERTINO_PISTACHIO -> R.style.Theme_SagerNet_Dialog_Cupertino_Pistachio
            CUPERTINO_SUNFLOWER -> R.style.Theme_SagerNet_Dialog_Cupertino_Sunflower
            CUPERTINO_VIOLET -> R.style.Theme_SagerNet_Dialog_Cupertino_Violet
            CUPERTINO_WHITE -> R.style.Theme_SagerNet_Dialog_Cupertino_White
            CUPERTINO_SKY -> R.style.Theme_SagerNet_Dialog_Cupertino_Sky
            CUPERTINO_MORANDI -> R.style.Theme_SagerNet_Dialog_Cupertino_Morandi
            CUPERTINO_WINE -> R.style.Theme_SagerNet_Dialog_Cupertino_Wine
            CUPERTINO_SAGE -> R.style.Theme_SagerNet_Dialog_Cupertino_Sage
            CUPERTINO_WHEAT -> R.style.Theme_SagerNet_Dialog_Cupertino_Wheat
            CUPERTINO_ICE -> R.style.Theme_SagerNet_Dialog_Cupertino_Ice
            CUPERTINO_EMERALD -> R.style.Theme_SagerNet_Dialog_Cupertino_Emerald
            CUPERTINO_CHAMPAGNE -> R.style.Theme_SagerNet_Dialog_Cupertino_Champagne
            CUPERTINO_SILVER -> R.style.Theme_SagerNet_Dialog_Cupertino_Silver
            CUPERTINO_UNICORN -> R.style.Theme_SagerNet_Dialog_Cupertino_Unicorn
            else -> getDialogTheme(defaultTheme())
        }
    }

    var currentNightMode = -1
    fun getNightMode(): Int {
        if (currentNightMode == -1) {
            currentNightMode = DataStore.nightTheme
        }
        return getNightMode(currentNightMode)
    }

    fun getNightMode(mode: Int): Int {
        return when (mode) {
            0 -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            1 -> AppCompatDelegate.MODE_NIGHT_YES
            2 -> AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY
        }
    }

    fun usingNightMode(): Boolean {
        return when (DataStore.nightTheme) {
            1 -> true
            2 -> false
            else -> (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    fun applyNightTheme() {
        AppCompatDelegate.setDefaultNightMode(getNightMode())
    }

    fun isCupertino(theme: Int = DataStore.appTheme): Boolean {
        return theme in CUPERTINO_PINK..CUPERTINO_UNICORN
    }

    fun isWallpaperTheme(): Boolean {
        return DataStore.wallpaperThemeEnabled && DataStore.currentWallpaperPath.isNotEmpty()
    }

    fun getAccentColor(context: Context): Int {
        if (DataStore.customColorEnabled && DataStore.customColor != 0) {
            return DataStore.customColor
        }
        return context.getColorAttr(androidx.appcompat.R.attr.colorAccent)
    }

    fun findClosestTheme(targetColor: Int): Int {
        val cupertinoColors = app.resources.getIntArray(R.array.cupertino_colors)
        var closestTheme = CUPERTINO_PINK
        var minDistance = Double.MAX_VALUE

        for ((i, color) in cupertinoColors.withIndex()) {
            val dist = colorDistance(targetColor, color)
            if (dist < minDistance) {
                minDistance = dist
                closestTheme = i + 101
            }
        }
        return closestTheme
    }

    private fun colorDistance(c1: Int, c2: Int): Double {
        val rDiff = Color.red(c1) - Color.red(c2)
        val gDiff = Color.green(c1) - Color.green(c2)
        val bDiff = Color.blue(c1) - Color.blue(c2)
        return (rDiff * rDiff + gDiff * gDiff + bDiff * bDiff).toDouble()
    }

    fun getCustomColors(): MutableList<Int> {
        val raw = DataStore.customColorsList
        if (raw.isBlank()) return mutableListOf()
        return raw.split(",")
            .mapNotNull {
                it.trim().toLongOrNull(16)?.toInt()
            }
            .toMutableList()
    }

    fun saveCustomColors(colors: List<Int>) {
        DataStore.customColorsList = colors.joinToString(",") { Integer.toHexString(it) }
    }

    fun addCustomColor(color: Int) {
        val list = getCustomColors()
        if (!list.contains(color)) {
            list.add(0, color)
            saveCustomColors(list)
        }
    }

    fun deleteCustomColor(color: Int) {
        val list = getCustomColors()
        list.remove(color)
        saveCustomColors(list)
        if (DataStore.customColor == color) {
            if (list.isNotEmpty()) {
                DataStore.customColor = list.first()
            } else {
                DataStore.customColorEnabled = false
            }
        }
    }

    /**
     * Cupertino base window surface color:
     * - Night mode: pure OLED black (#000000)
     * - Light mode: soft neutral-tinted base so translucent glass cards & white specular rims stand out cleanly
     */
    fun getCupertinoSurfaceColor(context: Context, accentOverride: Int = 0): Int {
        if (usingNightMode()) return Color.BLACK
        val accent = if (accentOverride != 0) accentOverride else getAccentColor(context)
        return ColorUtils.blendARGB(Color.rgb(242, 242, 247), accent, 0.06f)
    }

    private fun computeMorandiHsl(accent: Int, intensity: Int): FloatArray {
        val k = intensity.coerceIn(0, 100) / 100f
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(accent, hsl)
        val origS = hsl[1]
        val ms = if (origS < 0.08f) origS else (origS * 0.64f).coerceIn(0.42f, 0.52f + k * 0.12f)
        val ml = (0.72f - k * 0.10f).coerceIn(0.58f, 0.76f)
        return floatArrayOf(hsl[0], ms, ml)
    }

    /**
     * Computes Option D (琉璃双色韵) calibrated primary halo color for [accent], balancing vibrant
     * glass luminance with controlled saturation so bright themes glow cleanly without glare.
     */
    fun getMorandiGlowColor(context: Context, accentOverride: Int = 0, intensityOverride: Int = -1): Int {
        val accent = if (accentOverride != 0) accentOverride else getAccentColor(context)
        val intensity = (if (intensityOverride >= 0) intensityOverride else DataStore.backdropGlowIntensity).coerceIn(0, 100)
        return ColorUtils.HSLToColor(computeMorandiHsl(accent, intensity))
    }

    /**
     * Option D (琉璃双色韵 / Dual-Tone Glass Halo) Cupertino backdrop (paired with Gaussian blur):
     * - Night mode: pure black (#000000)
     * - Light mode: airy bright canvas with a primary top-left orb, a +48° dual-tone companion orb
     *   at mid-right, and a -38° subtle counter-reflection orb at lower-left, controlled by
     *   [DataStore.backdropGlowIntensity] (default 65%).
     */
    fun createCupertinoBackdropDrawable(
        context: Context,
        accentOverride: Int = 0,
        intensityOverride: Int = -1,
        referenceWidthPx: Int = 0,
        nightModeOverride: Boolean? = null
    ): Drawable {
        if (nightModeOverride ?: usingNightMode()) return ColorDrawable(Color.BLACK)
        val accent = if (accentOverride != 0) accentOverride else getAccentColor(context)
        val intensity = (if (intensityOverride >= 0) intensityOverride else DataStore.backdropGlowIntensity).coerceIn(0, 100)
        val k = intensity / 100f

        if (intensity == 0) {
            return ColorDrawable(ColorUtils.blendARGB(Color.rgb(247, 248, 252), accent, 0.03f))
        }

        val morandiHsl = computeMorandiHsl(accent, intensity)
        val h1 = morandiHsl[0]
        val h2 = (h1 + 48f) % 360f
        val h3 = (h1 + 322f) % 360f
        val ms = morandiHsl[1]
        val ml = morandiHsl[2]

        val refW = (if (referenceWidthPx > 0) referenceWidthPx else context.resources.displayMetrics.widthPixels)
            .toFloat().coerceAtLeast(180f)

        // 1. Clean airy dual-tone tinted canvas
        val baseStart = ColorUtils.HSLToColor(floatArrayOf(h1, (ms * 0.32f).coerceIn(0f, 1f), (0.96f - k * 0.02f).coerceIn(0.90f, 0.98f)))
        val baseMid = Color.rgb(247, 248, 252)
        val baseEnd = ColorUtils.HSLToColor(floatArrayOf(h2, (ms * 0.35f).coerceIn(0f, 1f), (0.94f - k * 0.02f).coerceIn(0.88f, 0.97f)))
        val baseLayer = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(baseStart, baseMid, baseEnd)
        )

        // 2. Top-left primary glass halo orb
        val a1 = (0.50f + k * 0.44f).coerceIn(0f, 1f)
        val orb1Core = ColorUtils.setAlphaComponent(
            ColorUtils.HSLToColor(floatArrayOf(h1, ms, ml)),
            (255 * a1).toInt().coerceIn(0, 255)
        )
        val orb1Mid = ColorUtils.setAlphaComponent(
            ColorUtils.HSLToColor(floatArrayOf(h1, (ms * 0.88f).coerceIn(0f, 1f), (ml + 0.07f).coerceAtMost(0.92f))),
            (255 * a1 * 0.48f).toInt().coerceIn(0, 255)
        )
        val orb1Layer = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            setGradientCenter(0.14f, 0.16f)
            gradientRadius = refW * 0.84f
            colors = intArrayOf(orb1Core, orb1Mid, Color.TRANSPARENT)
        }

        // 3. Mid-right +48 deg dual-tone companion halo orb
        val a2 = (0.46f + k * 0.44f).coerceIn(0f, 1f)
        val orb2Core = ColorUtils.setAlphaComponent(
            ColorUtils.HSLToColor(floatArrayOf(h2, (ms * 0.90f).coerceIn(0f, 1f), (ml + 0.02f).coerceAtMost(0.90f))),
            (255 * a2).toInt().coerceIn(0, 255)
        )
        val orb2Mid = ColorUtils.setAlphaComponent(
            ColorUtils.HSLToColor(floatArrayOf(h2, (ms * 0.82f).coerceIn(0f, 1f), (ml + 0.08f).coerceAtMost(0.94f))),
            (255 * a2 * 0.45f).toInt().coerceIn(0, 255)
        )
        val orb2Layer = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            setGradientCenter(0.88f, 0.52f)
            gradientRadius = refW * 0.90f
            colors = intArrayOf(orb2Core, orb2Mid, Color.TRANSPARENT)
        }

        // 4. Lower-left -38 deg counter-reflection orb
        val a3 = (0.36f + k * 0.38f).coerceIn(0f, 1f)
        val orb3Core = ColorUtils.setAlphaComponent(
            ColorUtils.HSLToColor(floatArrayOf(h3, (ms * 0.82f).coerceIn(0f, 1f), (ml + 0.04f).coerceAtMost(0.92f))),
            (255 * a3).toInt().coerceIn(0, 255)
        )
        val orb3Layer = GradientDrawable().apply {
            gradientType = GradientDrawable.RADIAL_GRADIENT
            setGradientCenter(0.24f, 0.88f)
            gradientRadius = refW * 0.78f
            colors = intArrayOf(orb3Core, Color.TRANSPARENT)
        }

        return LayerDrawable(arrayOf(baseLayer, orb1Layer, orb2Layer, orb3Layer))
    }

    fun getGlassCardBaseColor(isNight: Boolean, opacity: Int = DataStore.cardGlassOpacity): Int {
        val rawOpacity = opacity.coerceIn(15, 100)
        val t = (rawOpacity - 15) / 85f // 0.0 .. 1.0
        val baseAlpha = if (isNight) {
            // Dark mode: 25% (64) to 60% (153)
            (64 + t * 89).toInt().coerceIn(40, 180)
        } else {
            // Light mode: 20% (50) to 56% (142)
            (50 + t * 92).toInt().coerceIn(40, 160)
        }
        return if (isNight) {
            Color.argb(baseAlpha, 22, 22, 28)
        } else {
            Color.argb(baseAlpha, 255, 255, 255)
        }
    }

    fun getCardBackgroundColor(
        context: Context,
        isSelected: Boolean = false,
        isNightOverride: Boolean? = null,
        isCupertinoOverride: Boolean? = null,
        isWallpaperOverride: Boolean? = null,
        pureBlackOverride: Boolean? = null,
        opacityOverride: Int? = null,
        accentOverride: Int = 0,
    ): Int {
        val isNight = isNightOverride ?: usingNightMode()
        val isWallpaper = isWallpaperOverride ?: isWallpaperTheme()
        val pureBlack = pureBlackOverride ?: DataStore.amoledPureBlack
        val isPureBlack = isNight && pureBlack
        val accent = if (accentOverride != 0) accentOverride else getAccentColor(context)

        if (isCupertinoOverride == false) {
            val baseClassic = if (isNight) {
                if (pureBlack) Color.rgb(16, 16, 18) else Color.rgb(30, 30, 34)
            } else {
                Color.WHITE
            }
            return if (isSelected) {
                ColorUtils.compositeColors(
                    ColorUtils.setAlphaComponent(accent, if (isNight) 48 else 28),
                    baseClassic
                )
            } else {
                baseClassic
            }
        }

        if (isPureBlack && !isWallpaper) {
            val baseBlack = Color.rgb(8, 8, 8)
            return if (isSelected) {
                ColorUtils.compositeColors(
                    ColorUtils.setAlphaComponent(accent, 55),
                    baseBlack
                )
            } else {
                baseBlack
            }
        }

        val baseGlass = getGlassCardBaseColor(isNight, opacityOverride ?: DataStore.cardGlassOpacity)
        return if (isSelected) {
            val selectAlpha = if (isNight) 55 else 48
            ColorUtils.compositeColors(
                ColorUtils.setAlphaComponent(accent, selectAlpha),
                baseGlass
            )
        } else {
            baseGlass
        }
    }

    fun getCardStrokeColor(
        context: Context,
        isSelected: Boolean = false,
        isNightOverride: Boolean? = null,
        isCupertinoOverride: Boolean? = null,
        accentOverride: Int = 0,
    ): Int {
        val isNight = isNightOverride ?: usingNightMode()
        val accent = if (accentOverride != 0) accentOverride else getAccentColor(context)

        if (isSelected) {
            return ColorUtils.setAlphaComponent(accent, 210)
        }

        if (isCupertinoOverride == false) {
            return if (isNight) 0x22FFFFFF else 0x16000000
        }

        // iOS Liquid Glass: Pure physical white specular highlight rim (纯白高光反射描边)
        return if (isNight) {
            // Dark mode: Crisp 34% white specular edge reflection
            Color.argb(86, 255, 255, 255)
        } else {
            // Light mode: Luminous 76% pure white specular rim (brighter than the translucent body)
            Color.argb(195, 255, 255, 255)
        }
    }

    fun getClassicListBackgroundColor(
        isNightOverride: Boolean? = null,
        pureBlackOverride: Boolean? = null,
    ): Int {
        val isNight = isNightOverride ?: usingNightMode()
        val pureBlack = pureBlackOverride ?: DataStore.amoledPureBlack
        return if (isNight) {
            if (pureBlack) Color.BLACK else Color.rgb(18, 18, 20)
        } else {
            Color.rgb(0xF2, 0xF2, 0xF7)
        }
    }

}