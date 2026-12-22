package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.IOException

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * Selectable secondary surface tint palette:
 * - NONE: High-contrast inverted monochrome (black cards + white text in Light; white cards + black text in Dark)
 * - ROSE: Soft Rose pastel (Light) / subtle dark rose (Dark)
 * - MINT: Soft Mint pastel (Light) / subtle dark mint (Dark)
 * - SKY:  Soft Sky pastel  (Light) / subtle dark sky  (Dark)
 */
enum class SecondarySurfaceTone {
    NONE,
    ROSE,
    MINT,
    SKY
}

/**
 * Individually controllable UI box / zone targets across list and detail screens.
 * "Gruplar" (tracker list cards) and "Kişiler" (group member rows & detail center) are controlled separately.
 */
enum class UiElementKey {
    HEADER,
    INFO,
    CALENDAR,
    GROUP_CARDS,
    MEMBER_CARDS,
    ACTION
}

/**
 * Independent slider-driven typography styling for either Primary (titles/names) or
 * Secondary (subtitles/labels/ranges) text inside a box.
 * - [sizeScale]: 70f..145f (%)
 * - [weight]: 0f = inherit default weight, otherwise 200f..900f
 * - [serifSmoothness]: 0f (most smooth/geometric) .. 50f (balanced default) .. 100f (most serif)
 * - [offsetX]: -40f..+40f dp (horizontal shift left/right)
 * - [offsetY]: -24f..+24f dp (vertical shift up/down)
 */
@Immutable
data class ElementTextLayerStyle(
    val sizeScale: Float = 100f,
    val weight: Float = 0f,
    val serifSmoothness: Float = 50f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
) {
    val isDefault: Boolean
        get() = this == Default

    val scaleFactor: Float
        get() = (sizeScale / 100f).coerceIn(0.70f, 1.45f)

    val hasCustomWeight: Boolean
        get() = weight >= 100f

    val safeWeight: Int
        get() = weight.toInt().coerceIn(200, 900)

    val safeSerifSmoothness: Float
        get() = serifSmoothness.coerceIn(0f, 100f)

    val safeOffsetX: Float
        get() = offsetX.coerceIn(-40f, 40f)

    val safeOffsetY: Float
        get() = offsetY.coerceIn(-24f, 24f)

    companion object {
        val Default = ElementTextLayerStyle()
    }
}

/**
 * Per-box visual styling: width (50%..130%), height scale (60%..180%), corner radius,
 * background color, text color, Y-offset, inter-box spacing, and independent primary / secondary typography.
 */
@Immutable
data class ElementBoxStyle(
    val widthPercent: Float = 100f,
    val heightScale: Float = 100f,
    val cornerRadiusDp: Float = 32f,
    val bgColor: Long? = null,
    val textColor: Long? = null,
    val offsetY: Float = 0f,
    val spacingDp: Float = 10f,
    val primaryText: ElementTextLayerStyle = ElementTextLayerStyle.Default,
    val secondaryText: ElementTextLayerStyle = ElementTextLayerStyle.Default
) {
    val isDefault: Boolean
        get() = this == Default

    /** Fractional width up to 1.0 for standard fillMaxWidth calls. */
    val widthFraction: Float
        get() = (widthPercent / 100f).coerceIn(0.5f, 1f)

    /** Full width scale supporting expansion beyond 100% (0.50 .. 1.30). */
    val widthScale: Float
        get() = (widthPercent / 100f).coerceIn(0.5f, 1.3f)

    /** Horizontal side padding that gracefully shrinks from basePadDp to 0dp as widthPercent goes 100% -> 114%. */
    fun horizontalPaddingDp(basePadDp: Float = 16f): Float {
        if (widthPercent <= 100f) return basePadDp
        val expandRatio = ((widthPercent - 100f) / 14f).coerceIn(0f, 1f)
        return basePadDp * (1f - expandRatio)
    }

    /** Extra horizontal scale applied when widthPercent exceeds 114% (up to 130%). */
    val extraWidthScaleX: Float
        get() = if (widthPercent <= 114f) 1f else (1f + (widthPercent - 114f) / 145f).coerceIn(1f, 1.12f)

    val heightFactor: Float
        get() = (heightScale / 100f).coerceIn(0.6f, 1.8f)

    val cornerDp: Float
        get() = cornerRadiusDp.coerceIn(0f, 48f)

    val safeSpacingDp: Float
        get() = spacingDp.coerceIn(0f, 36f)

    companion object {
        val Default = ElementBoxStyle()
    }
}

/**
 * Granular, real-time UI customization profile (stored independently for Light Mode and Dark Mode).
 * Supports global color overrides (including Completed/Done Box color & Completed Ring color)
 * AND per-box width, height, corner radius, bg color, text color, Y-offset, and inter-box spacing.
 */
@Immutable
data class UiCustomization(
    val primaryBgColor: Long? = null,
    val secondaryBgColor: Long? = null,
    val tertiaryBgColor: Long? = null,
    val primaryTextColor: Long? = null,
    val secondaryTextColor: Long? = null,
    val completedAccentColor: Long? = null,
    val completedBoxColor: Long? = null,
    val header: ElementBoxStyle = ElementBoxStyle.Default,
    val info: ElementBoxStyle = ElementBoxStyle.Default,
    val calendar: ElementBoxStyle = ElementBoxStyle.Default,
    val groupCards: ElementBoxStyle = ElementBoxStyle.Default,
    val memberCards: ElementBoxStyle = ElementBoxStyle.Default,
    val action: ElementBoxStyle = ElementBoxStyle.Default,
    val scrollBlurLengthDp: Float = 6f,
    val scrollBlurStrengthDp: Float = 5f,
    val widgetUnreadBgColor: Long? = null,
    val widgetCompletedBgColor: Long? = null,
    val calendarRingScale: Float = 100f,
    val calendarWeekdayGapDp: Float = 8f
) {
    val isDefault: Boolean
        get() = this == Default

    val safeScrollBlurLengthDp: Float
        get() = scrollBlurLengthDp.coerceIn(0f, 60f)

    val safeScrollBlurStrengthDp: Float
        get() = scrollBlurStrengthDp.coerceIn(0f, 28f)

    val safeCalendarRingScale: Float
        get() = calendarRingScale.coerceIn(70f, 140f)

    val safeCalendarWeekdayGapDp: Float
        get() = calendarWeekdayGapDp.coerceIn(-2f, 26f)

    fun styleFor(key: UiElementKey): ElementBoxStyle = when (key) {
        UiElementKey.HEADER -> header
        UiElementKey.INFO -> info
        UiElementKey.CALENDAR -> calendar
        UiElementKey.GROUP_CARDS -> groupCards
        UiElementKey.MEMBER_CARDS -> memberCards
        UiElementKey.ACTION -> action
    }

    fun updateElement(
        key: UiElementKey,
        transform: (ElementBoxStyle) -> ElementBoxStyle
    ): UiCustomization = when (key) {
        UiElementKey.HEADER -> copy(header = transform(header))
        UiElementKey.INFO -> copy(info = transform(info))
        UiElementKey.CALENDAR -> copy(calendar = transform(calendar))
        UiElementKey.GROUP_CARDS -> copy(groupCards = transform(groupCards))
        UiElementKey.MEMBER_CARDS -> copy(memberCards = transform(memberCards))
        UiElementKey.ACTION -> copy(action = transform(action))
    }

    fun updateElements(
        keys: Set<UiElementKey>,
        transform: (ElementBoxStyle) -> ElementBoxStyle
    ): UiCustomization {
        var next = this
        keys.forEach { key ->
            next = next.updateElement(key, transform)
        }
        return next
    }

    companion object {
        val Default = UiCustomization()

        val DefaultLight = UiCustomization(
            secondaryBgColor = 0xFFFFEFEFL,
            completedAccentColor = 0xFF53E182L,
            completedBoxColor = 0xFFA3FBBDL,
            header = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 20f,
                bgColor = null,
                offsetY = 0f,
                spacingDp = 10f
            ),
            info = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 20f,
                bgColor = 0xFFFFF2F2L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            calendar = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 180f,
                cornerRadiusDp = 32f,
                bgColor = 0xFFFFF2F2L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            groupCards = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 48f,
                bgColor = 0xFFFFF2F2L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            memberCards = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 110f,
                cornerRadiusDp = 48f,
                bgColor = 0xFFFFF2F2L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            action = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 32f,
                bgColor = 0xFFFFF2F2L,
                offsetY = 0f,
                spacingDp = 10f
            )
        )

        val DefaultDark = UiCustomization(
            secondaryBgColor = 0xFF05062AL,
            completedBoxColor = 0xFF5CCC82L,
            header = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 32f,
                bgColor = null,
                offsetY = 0f,
                spacingDp = 10f
            ),
            info = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 32f,
                bgColor = 0xFF050728L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            calendar = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 180f,
                cornerRadiusDp = 32f,
                bgColor = 0xFF050728L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            groupCards = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 110f,
                cornerRadiusDp = 48f,
                bgColor = 0xFF050728L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            memberCards = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 110f,
                cornerRadiusDp = 48f,
                bgColor = 0xFF050728L,
                offsetY = 0f,
                spacingDp = 10f
            ),
            action = ElementBoxStyle(
                widthPercent = 100f,
                heightScale = 100f,
                cornerRadiusDp = 32f,
                bgColor = 0xFF050728L,
                offsetY = 0f,
                spacingDp = 10f
            )
        )

        fun defaultFor(isDark: Boolean): UiCustomization =
            if (isDark) DefaultDark else DefaultLight

        const val DEFAULT_WIDGET_UNREAD_LIGHT: Long = 0xFFFFF5F5L
        const val DEFAULT_WIDGET_COMPLETED_LIGHT: Long = 0xFFA3FBBDL
        const val DEFAULT_WIDGET_UNREAD_DARK: Long = 0xFF0D0D0DL
        const val DEFAULT_WIDGET_COMPLETED_DARK: Long = 0xFF1E7350L

        fun defaultWidgetUnreadColor(isDark: Boolean): Long =
            if (isDark) DEFAULT_WIDGET_UNREAD_DARK else DEFAULT_WIDGET_UNREAD_LIGHT

        fun defaultWidgetCompletedColor(isDark: Boolean): Long =
            if (isDark) DEFAULT_WIDGET_COMPLETED_DARK else DEFAULT_WIDGET_COMPLETED_LIGHT
    }
}

data class ThemeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val secondaryTone: SecondarySurfaceTone = SecondarySurfaceTone.MINT,
    val gradientEnabled: Boolean = true,
    val lightUiCustomization: UiCustomization = UiCustomization.DefaultLight,
    val darkUiCustomization: UiCustomization = UiCustomization.DefaultDark
) {
    fun customizationFor(isDark: Boolean): UiCustomization =
        if (isDark) darkUiCustomization else lightUiCustomization

    val hasAnyCustomization: Boolean
        get() = lightUiCustomization != UiCustomization.DefaultLight ||
            darkUiCustomization != UiCustomization.DefaultDark

    /**
     * Produces a human-readable, pretty-printed JSON snapshot of both Light and Dark
     * visual customization profiles (with hex color codes and exact geometry/position values)
     * so users can share or back up their design settings.
     */
    fun toShareableJson(): String {
        fun Long.toHex(): String = String.format("#%06X", (this and 0x00FFFFFFL).toInt())

        fun textLayerToJson(layer: ElementTextLayerStyle): JSONObject = JSONObject().apply {
            put("sizeScale", layer.sizeScale.toInt())
            put("weight", layer.weight.toInt())
            put("serifSmoothness", layer.serifSmoothness.toInt())
            put("offsetX", layer.offsetX.toInt())
            put("offsetY", layer.offsetY.toInt())
        }

        fun elementToJson(style: ElementBoxStyle): JSONObject = JSONObject().apply {
            put("widthPercent", style.widthPercent.toInt())
            put("heightScale", style.heightScale.toInt())
            put("cornerRadiusDp", style.cornerRadiusDp.toInt())
            put("offsetY", style.offsetY.toInt())
            put("spacingDp", style.spacingDp.toInt())
            if (!style.primaryText.isDefault) put("primaryText", textLayerToJson(style.primaryText))
            if (!style.secondaryText.isDefault) put("secondaryText", textLayerToJson(style.secondaryText))
            if (style.bgColor != null) put("bgColor", style.bgColor.toHex())
            if (style.textColor != null) put("textColor", style.textColor.toHex())
        }

        fun profileToJson(profile: UiCustomization): JSONObject = JSONObject().apply {
            if (profile.primaryBgColor != null) put("primaryBg", profile.primaryBgColor.toHex())
            if (profile.secondaryBgColor != null) put("secondaryBg", profile.secondaryBgColor.toHex())
            if (profile.tertiaryBgColor != null) put("tertiaryBg", profile.tertiaryBgColor.toHex())
            if (profile.primaryTextColor != null) put("primaryText", profile.primaryTextColor.toHex())
            if (profile.secondaryTextColor != null) put("secondaryText", profile.secondaryTextColor.toHex())
            if (profile.completedAccentColor != null) put("completedRing", profile.completedAccentColor.toHex())
            if (profile.completedBoxColor != null) put("completedBox", profile.completedBoxColor.toHex())
            put("scrollBlurLengthDp", profile.safeScrollBlurLengthDp.toInt())
            put("scrollBlurStrengthDp", profile.safeScrollBlurStrengthDp.toInt())
            put("calendarRingScale", profile.safeCalendarRingScale.toInt())
            put("calendarWeekdayGapDp", profile.safeCalendarWeekdayGapDp.toInt())
            if (profile.widgetUnreadBgColor != null) put("widgetUnreadBg", profile.widgetUnreadBgColor.toHex())
            if (profile.widgetCompletedBgColor != null) put("widgetCompletedBg", profile.widgetCompletedBgColor.toHex())

            val boxes = JSONObject()
            if (!profile.header.isDefault) boxes.put("header", elementToJson(profile.header))
            if (!profile.info.isDefault) boxes.put("info", elementToJson(profile.info))
            if (!profile.calendar.isDefault) boxes.put("calendar", elementToJson(profile.calendar))
            if (!profile.groupCards.isDefault) boxes.put("groupCards", elementToJson(profile.groupCards))
            if (!profile.memberCards.isDefault) boxes.put("memberCards", elementToJson(profile.memberCards))
            if (!profile.action.isDefault) boxes.put("action", elementToJson(profile.action))
            if (boxes.length() > 0) put("boxes", boxes)
        }

        val root = JSONObject().apply {
            put("app", "Okudum")
            put("themeMode", themeMode.name)
            put("secondaryTone", secondaryTone.name)
            put("gradientEnabled", gradientEnabled)
            put("light", profileToJson(lightUiCustomization))
            put("dark", profileToJson(darkUiCustomization))
        }
        return root.toString(2)
    }
}

private val Context.okudumSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "okudum_theme_settings"
)

class ThemePreferencesRepository(
    private val context: Context
) {
    private val dataStore = context.applicationContext.okudumSettingsDataStore

    val themeSettingsFlow: Flow<ThemeSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
            val mode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.SYSTEM
            val toneName = prefs[KEY_SECONDARY_TONE] ?: SecondarySurfaceTone.MINT.name
            val tone = SecondarySurfaceTone.entries.firstOrNull { it.name == toneName }
                ?: SecondarySurfaceTone.MINT
            val gradientEnabled = prefs[KEY_GRADIENT_ENABLED] ?: true

            val lightCustom = deserializeCustomization(prefs[KEY_LIGHT_UI_CUSTOM_JSON], isDark = false)
            val darkCustom = deserializeCustomization(prefs[KEY_DARK_UI_CUSTOM_JSON], isDark = true)

            ThemeSettings(
                themeMode = mode,
                secondaryTone = tone,
                gradientEnabled = gradientEnabled,
                lightUiCustomization = lightCustom,
                darkUiCustomization = darkCustom
            )
        }

    val trackerOrderFlow: Flow<List<String>> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val raw = prefs[KEY_TRACKER_ORDER].orEmpty()
            if (raw.isBlank()) {
                emptyList()
            } else {
                raw.split(ORDER_DELIMITER).filter { it.isNotBlank() }
            }
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setSecondaryTone(tone: SecondarySurfaceTone) {
        dataStore.edit { prefs ->
            prefs[KEY_SECONDARY_TONE] = tone.name
            // Clear secondary/box background color overrides so selecting a tone pill in Settings takes visible effect
            val currentLight = deserializeCustomization(prefs[KEY_LIGHT_UI_CUSTOM_JSON], isDark = false)
            val currentDark = deserializeCustomization(prefs[KEY_DARK_UI_CUSTOM_JSON], isDark = true)
            prefs[KEY_LIGHT_UI_CUSTOM_JSON] = serializeCustomization(clearSurfaceColorOverrides(currentLight))
            prefs[KEY_DARK_UI_CUSTOM_JSON] = serializeCustomization(clearSurfaceColorOverrides(currentDark))
        }
    }

    private fun clearSurfaceColorOverrides(profile: UiCustomization): UiCustomization = profile.copy(
        secondaryBgColor = null,
        header = profile.header.copy(bgColor = null),
        info = profile.info.copy(bgColor = null),
        calendar = profile.calendar.copy(bgColor = null),
        groupCards = profile.groupCards.copy(bgColor = null),
        memberCards = profile.memberCards.copy(bgColor = null),
        action = profile.action.copy(bgColor = null)
    )

    suspend fun setGradientEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_GRADIENT_ENABLED] = enabled
        }
    }

    suspend fun setUiCustomization(isDark: Boolean, custom: UiCustomization) {
        dataStore.edit { prefs ->
            val key = if (isDark) KEY_DARK_UI_CUSTOM_JSON else KEY_LIGHT_UI_CUSTOM_JSON
            if (custom == UiCustomization.defaultFor(isDark)) {
                prefs.remove(key)
            } else {
                prefs[key] = serializeCustomization(custom)
            }
        }
    }

    suspend fun resetUiCustomization(isDark: Boolean) {
        dataStore.edit { prefs ->
            val key = if (isDark) KEY_DARK_UI_CUSTOM_JSON else KEY_LIGHT_UI_CUSTOM_JSON
            prefs.remove(key)
        }
    }

    suspend fun resetAllUiCustomizations() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_LIGHT_UI_CUSTOM_JSON)
            prefs.remove(KEY_DARK_UI_CUSTOM_JSON)
            prefs[KEY_SECONDARY_TONE] = SecondarySurfaceTone.MINT.name
            prefs[KEY_GRADIENT_ENABLED] = true
        }
    }

    suspend fun setTrackerOrder(orderKeys: List<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_TRACKER_ORDER] = orderKeys.joinToString(ORDER_DELIMITER)
        }
    }

    private fun serializeTextLayer(layer: ElementTextLayerStyle): JSONObject = JSONObject().apply {
        put("s", layer.sizeScale.coerceIn(70f, 145f).toDouble())
        put("w", layer.weight.coerceIn(0f, 900f).toDouble())
        put("sr", layer.serifSmoothness.coerceIn(0f, 100f).toDouble())
        put("x", layer.offsetX.coerceIn(-40f, 40f).toDouble())
        put("y", layer.offsetY.coerceIn(-24f, 24f).toDouble())
    }

    private fun deserializeTextLayer(obj: JSONObject?, fallback: ElementTextLayerStyle): ElementTextLayerStyle {
        if (obj == null) return fallback
        return ElementTextLayerStyle(
            sizeScale = obj.optDouble("s", fallback.sizeScale.toDouble()).toFloat().coerceIn(70f, 145f),
            weight = obj.optDouble("w", fallback.weight.toDouble()).toFloat().coerceIn(0f, 900f),
            serifSmoothness = obj.optDouble("sr", fallback.serifSmoothness.toDouble()).toFloat().coerceIn(0f, 100f),
            offsetX = obj.optDouble("x", fallback.offsetX.toDouble()).toFloat().coerceIn(-40f, 40f),
            offsetY = obj.optDouble("y", fallback.offsetY.toDouble()).toFloat().coerceIn(-24f, 24f)
        )
    }

    private fun serializeElement(style: ElementBoxStyle): JSONObject = JSONObject().apply {
        put("w", style.widthPercent.coerceIn(50f, 130f).toDouble())
        put("h", style.heightScale.coerceIn(60f, 180f).toDouble())
        put("r", style.cornerRadiusDp.coerceIn(0f, 48f).toDouble())
        if (style.bgColor != null) put("bg", style.bgColor)
        if (style.textColor != null) put("tx", style.textColor)
        put("y", style.offsetY.coerceIn(-120f, 120f).toDouble())
        put("sp", style.spacingDp.coerceIn(0f, 36f).toDouble())
        if (!style.primaryText.isDefault) put("pt", serializeTextLayer(style.primaryText))
        if (!style.secondaryText.isDefault) put("st", serializeTextLayer(style.secondaryText))
    }

    private fun deserializeElement(obj: JSONObject?, fallback: ElementBoxStyle): ElementBoxStyle {
        if (obj == null) return fallback
        return ElementBoxStyle(
            widthPercent = obj.optDouble("w", fallback.widthPercent.toDouble()).toFloat().coerceIn(50f, 130f),
            heightScale = obj.optDouble("h", fallback.heightScale.toDouble()).toFloat().coerceIn(60f, 180f),
            cornerRadiusDp = obj.optDouble("r", fallback.cornerRadiusDp.toDouble()).toFloat().coerceIn(0f, 48f),
            bgColor = if (obj.has("bg") && !obj.isNull("bg")) obj.optLong("bg") else null,
            textColor = if (obj.has("tx") && !obj.isNull("tx")) obj.optLong("tx") else null,
            offsetY = obj.optDouble("y", fallback.offsetY.toDouble()).toFloat().coerceIn(-120f, 120f),
            spacingDp = obj.optDouble("sp", fallback.spacingDp.toDouble()).toFloat().coerceIn(0f, 36f),
            primaryText = deserializeTextLayer(obj.optJSONObject("pt"), fallback.primaryText),
            secondaryText = deserializeTextLayer(obj.optJSONObject("st"), fallback.secondaryText)
        )
    }

    private fun serializeCustomization(custom: UiCustomization): String {
        val root = JSONObject()
        if (custom.primaryBgColor != null) root.put("pBg", custom.primaryBgColor)
        if (custom.secondaryBgColor != null) root.put("sBg", custom.secondaryBgColor)
        if (custom.tertiaryBgColor != null) root.put("tBg", custom.tertiaryBgColor)
        if (custom.primaryTextColor != null) root.put("pTx", custom.primaryTextColor)
        if (custom.secondaryTextColor != null) root.put("sTx", custom.secondaryTextColor)
        if (custom.completedAccentColor != null) root.put("cAcc", custom.completedAccentColor)
        if (custom.completedBoxColor != null) root.put("cBox", custom.completedBoxColor)
        root.put("header", serializeElement(custom.header))
        root.put("info", serializeElement(custom.info))
        root.put("calendar", serializeElement(custom.calendar))
        root.put("groupCards", serializeElement(custom.groupCards))
        root.put("memberCards", serializeElement(custom.memberCards))
        root.put("action", serializeElement(custom.action))
        root.put("bLen", custom.safeScrollBlurLengthDp.toDouble())
        root.put("bStr", custom.safeScrollBlurStrengthDp.toDouble())
        root.put("cRing", custom.safeCalendarRingScale.toDouble())
        root.put("cWGap3", custom.safeCalendarWeekdayGapDp.toDouble())
        if (custom.widgetUnreadBgColor != null) root.put("wUnr", custom.widgetUnreadBgColor)
        if (custom.widgetCompletedBgColor != null) root.put("wCmp", custom.widgetCompletedBgColor)
        return root.toString()
    }

    private fun deserializeCustomization(raw: String?, isDark: Boolean): UiCustomization {
        val fallback = UiCustomization.defaultFor(isDark)
        if (raw.isNullOrBlank()) return fallback
        return runCatching {
            val root = JSONObject(raw)
            val legacyCards = root.optJSONObject("cards")
            val groupCardsObj = root.optJSONObject("groupCards") ?: legacyCards
            val memberCardsObj = root.optJSONObject("memberCards") ?: legacyCards
            UiCustomization(
                primaryBgColor = if (root.has("pBg") && !root.isNull("pBg")) root.optLong("pBg") else null,
                secondaryBgColor = if (root.has("sBg") && !root.isNull("sBg")) root.optLong("sBg") else null,
                tertiaryBgColor = if (root.has("tBg") && !root.isNull("tBg")) root.optLong("tBg") else null,
                primaryTextColor = if (root.has("pTx") && !root.isNull("pTx")) root.optLong("pTx") else null,
                secondaryTextColor = if (root.has("sTx") && !root.isNull("sTx")) root.optLong("sTx") else null,
                completedAccentColor = if (root.has("cAcc") && !root.isNull("cAcc")) root.optLong("cAcc") else null,
                completedBoxColor = if (root.has("cBox") && !root.isNull("cBox")) root.optLong("cBox") else null,
                header = deserializeElement(root.optJSONObject("header"), fallback.header),
                info = deserializeElement(root.optJSONObject("info"), fallback.info),
                calendar = deserializeElement(root.optJSONObject("calendar"), fallback.calendar),
                groupCards = deserializeElement(groupCardsObj, fallback.groupCards),
                memberCards = deserializeElement(memberCardsObj, fallback.memberCards),
                action = deserializeElement(root.optJSONObject("action"), fallback.action),
                scrollBlurLengthDp = root.optDouble("bLen", fallback.scrollBlurLengthDp.toDouble())
                    .toFloat()
                    .coerceIn(0f, 60f),
                scrollBlurStrengthDp = root.optDouble("bStr", fallback.scrollBlurStrengthDp.toDouble())
                    .toFloat()
                    .coerceIn(0f, 28f),
                widgetUnreadBgColor = if (root.has("wUnr") && !root.isNull("wUnr")) root.optLong("wUnr") else null,
                widgetCompletedBgColor = if (root.has("wCmp") && !root.isNull("wCmp")) root.optLong("wCmp") else null,
                calendarRingScale = root.optDouble("cRing", fallback.calendarRingScale.toDouble())
                    .toFloat()
                    .coerceIn(70f, 140f),
                calendarWeekdayGapDp = root.optDouble("cWGap3", fallback.calendarWeekdayGapDp.toDouble())
                    .toFloat()
                    .coerceIn(-2f, 26f)
            )
        }.getOrDefault(fallback)
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SECONDARY_TONE = stringPreferencesKey("secondary_surface_tone")
        val KEY_GRADIENT_ENABLED = booleanPreferencesKey("gradient_background_enabled_v2")
        val KEY_TRACKER_ORDER = stringPreferencesKey("unified_tracker_order")

        val KEY_LIGHT_UI_CUSTOM_JSON = stringPreferencesKey("ui_custom_light_v3")
        val KEY_DARK_UI_CUSTOM_JSON = stringPreferencesKey("ui_custom_dark_v3")

        const val ORDER_DELIMITER = "|"
    }
}
