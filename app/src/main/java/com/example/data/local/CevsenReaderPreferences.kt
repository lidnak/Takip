package com.example.data.local

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable
import com.example.R

/**
 * Selectable paper textures and solid reading backgrounds for the full-screen Cevşen reader.
 */
enum class CevsenBackgroundStyle(
    val label: String,
    @DrawableRes val drawableRes: Int?,
    val baseColorHex: Long,
    val isTexture: Boolean
) {
    PAPER_PARCHMENT(
        label = "Krem Sayfa",
        drawableRes = R.drawable.img_paper_parchment_1797810849214,
        baseColorHex = 0xFFF6EAD7L,
        isTexture = true
    ),
    PAPER_OTTOMAN(
        label = "Osmanlı Parşömen",
        drawableRes = R.drawable.img_paper_ottoman_1797810850619,
        baseColorHex = 0xFFEBD9B7L,
        isTexture = true
    ),
    PAPER_LINEN(
        label = "Keten Kağıt",
        drawableRes = R.drawable.img_paper_linen_1797810849413,
        baseColorHex = 0xFFF7F5F0L,
        isTexture = true
    ),
    PAPER_NIGHT(
        label = "Gece Dokusu",
        drawableRes = R.drawable.img_paper_night_1797810885518,
        baseColorHex = 0xFF1D1B18L,
        isTexture = true
    ),
    SOLID_CREAM(
        label = "Düz Krem",
        drawableRes = null,
        baseColorHex = 0xFFFBF3E0L,
        isTexture = false
    ),
    SOLID_WHITE(
        label = "Saf Beyaz",
        drawableRes = null,
        baseColorHex = 0xFFFFFFFFL,
        isTexture = false
    ),
    SOLID_SEPIA(
        label = "Sepya",
        drawableRes = null,
        baseColorHex = 0xFFEFE2C8L,
        isTexture = false
    ),
    SOLID_DARK(
        label = "Gece Siyahı",
        drawableRes = null,
        baseColorHex = 0xFF161513L,
        isTexture = false
    ),
    SOLID_PURE_BLACK(
        label = "Tam Siyah",
        drawableRes = null,
        baseColorHex = 0xFF000000L,
        isTexture = false
    ),
    SOLID_NAVY(
        label = "Lacivert",
        drawableRes = null,
        baseColorHex = 0xFF0F172AL,
        isTexture = false
    ),
    CUSTOM_COLOR(
        label = "Özel Renk",
        drawableRes = null,
        baseColorHex = 0xFFFBF3E0L,
        isTexture = false
    )
}

@Immutable
data class CevsenReaderSettings(
    val backgroundStyle: CevsenBackgroundStyle = CevsenBackgroundStyle.SOLID_WHITE,
    val customBgColor: Long = 0xFFFFFFFFL,
    val fontScale: Float = 1.20f,
    val showArabic: Boolean = true,
    val showTranslit: Boolean = false,
    val showMeaning: Boolean = false
) {
    fun effectiveBgColorLong(): Long = if (backgroundStyle == CevsenBackgroundStyle.CUSTOM_COLOR) {
        customBgColor
    } else {
        backgroundStyle.baseColorHex
    }
}

object CevsenReaderPreferences {
    private const val PREFS_NAME = "okudum_cevsen_reader_prefs"
    private const val KEY_BG_STYLE_LIGHT = "bg_style_light_v2"
    private const val KEY_BG_STYLE_DARK = "bg_style_dark_v2"
    private const val KEY_CUSTOM_BG = "custom_bg"
    private const val KEY_FONT_SCALE = "font_scale_v2"
    private const val KEY_SHOW_ARABIC = "show_arabic"
    private const val KEY_SHOW_TRANSLIT = "show_translit"
    private const val KEY_SHOW_MEANING = "show_meaning"

    fun defaultBackgroundStyle(appIsDark: Boolean): CevsenBackgroundStyle =
        if (appIsDark) CevsenBackgroundStyle.SOLID_PURE_BLACK else CevsenBackgroundStyle.SOLID_WHITE

    fun load(context: Context, appIsDark: Boolean): CevsenReaderSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultBg = defaultBackgroundStyle(appIsDark)
        val modeKey = if (appIsDark) KEY_BG_STYLE_DARK else KEY_BG_STYLE_LIGHT
        val bgName = prefs.getString(modeKey, null)
        val bgStyle = CevsenBackgroundStyle.entries.firstOrNull { it.name == bgName } ?: defaultBg

        val defaultCustomHex = if (appIsDark) 0xFF000000L else 0xFFFFFFFFL
        val customBg = prefs.getLong(KEY_CUSTOM_BG, defaultCustomHex)
        val fontScale = prefs.getFloat(KEY_FONT_SCALE, 1.20f).coerceIn(0.78f, 1.65f)
        val showArabic = prefs.getBoolean(KEY_SHOW_ARABIC, true)
        val showTranslit = prefs.getBoolean(KEY_SHOW_TRANSLIT, false)
        val showMeaning = prefs.getBoolean(KEY_SHOW_MEANING, false)

        return CevsenReaderSettings(
            backgroundStyle = bgStyle,
            customBgColor = customBg,
            fontScale = fontScale,
            showArabic = if (!showArabic && !showTranslit && !showMeaning) true else showArabic,
            showTranslit = showTranslit,
            showMeaning = showMeaning
        )
    }

    fun save(context: Context, settings: CevsenReaderSettings, appIsDark: Boolean = false) {
        val modeKey = if (appIsDark) KEY_BG_STYLE_DARK else KEY_BG_STYLE_LIGHT
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(modeKey, settings.backgroundStyle.name)
            .putLong(KEY_CUSTOM_BG, settings.customBgColor)
            .putFloat(KEY_FONT_SCALE, settings.fontScale.coerceIn(0.78f, 1.65f))
            .putBoolean(KEY_SHOW_ARABIC, settings.showArabic)
            .putBoolean(KEY_SHOW_TRANSLIT, settings.showTranslit)
            .putBoolean(KEY_SHOW_MEANING, settings.showMeaning)
            .apply()
    }
}
