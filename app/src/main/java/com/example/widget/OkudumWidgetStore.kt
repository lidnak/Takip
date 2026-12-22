package com.example.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.example.R
import com.example.data.ReadingPresetCatalog
import com.example.data.ReadingPresetKind
import com.example.data.SimpleDate
import com.example.data.local.SecondarySurfaceTone
import com.example.data.local.ThemeMode
import com.example.data.local.ThemeSettings
import com.example.data.local.UiCustomization
import com.example.ui.ReadingUiState
import com.example.ui.findMissedPastDates
import com.example.ui.theme.resolveBaseExtendedColors
import org.json.JSONArray
import org.json.JSONObject

data class WidgetPalette(
    val cardUnreadBg: Int,
    val cardCompletedBg: Int,
    val primaryText: Int,
    val mutedText: Int,
    val completedText: Int,
    val ringUnreadFilled: Int,
    val ringCompletedFilled: Int,
    val ringTrackUnread: Int,
    val ringTrackCompleted: Int,
    val chipBgUnread: Int,
    val chipBgCompleted: Int,
    val cornerRadiusDp: Float
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("cardUnreadBg", cardUnreadBg)
        put("cardCompletedBg", cardCompletedBg)
        put("primaryText", primaryText)
        put("mutedText", mutedText)
        put("completedText", completedText)
        put("ringUnreadFilled", ringUnreadFilled)
        put("ringCompletedFilled", ringCompletedFilled)
        put("ringTrackUnread", ringTrackUnread)
        put("ringTrackCompleted", ringTrackCompleted)
        put("chipBgUnread", chipBgUnread)
        put("chipBgCompleted", chipBgCompleted)
        put("cornerRadiusDp", cornerRadiusDp.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?, fallback: WidgetPalette): WidgetPalette {
            if (obj == null) return fallback
            return WidgetPalette(
                cardUnreadBg = obj.optInt("cardUnreadBg", fallback.cardUnreadBg),
                cardCompletedBg = obj.optInt("cardCompletedBg", fallback.cardCompletedBg),
                primaryText = obj.optInt("primaryText", fallback.primaryText),
                mutedText = obj.optInt("mutedText", fallback.mutedText),
                completedText = obj.optInt("completedText", fallback.completedText),
                ringUnreadFilled = obj.optInt("ringUnreadFilled", fallback.ringUnreadFilled),
                ringCompletedFilled = obj.optInt("ringCompletedFilled", fallback.ringCompletedFilled),
                ringTrackUnread = obj.optInt("ringTrackUnread", fallback.ringTrackUnread),
                ringTrackCompleted = obj.optInt("ringTrackCompleted", fallback.ringTrackCompleted),
                chipBgUnread = obj.optInt("chipBgUnread", fallback.chipBgUnread),
                chipBgCompleted = obj.optInt("chipBgCompleted", fallback.chipBgCompleted),
                cornerRadiusDp = obj.optDouble("cornerRadiusDp", fallback.cornerRadiusDp.toDouble())
                    .toFloat()
                    .coerceIn(12f, 48f)
            )
        }

        fun resolveFromSettings(
            isDark: Boolean,
            secondaryTone: SecondarySurfaceTone,
            custom: UiCustomization
        ): WidgetPalette {
            val base = resolveBaseExtendedColors(isDark, secondaryTone)
            val customCompletedAccent = custom.completedAccentColor?.let { Color(it.toInt()) }

            val resolvedCardUnread = custom.widgetUnreadBgColor?.let { Color(it.toInt()) }
                ?: Color(UiCustomization.defaultWidgetUnreadColor(isDark).toInt())

            val resolvedCompletedBg = custom.widgetCompletedBgColor?.let { Color(it.toInt()) }
                ?: Color(UiCustomization.defaultWidgetCompletedColor(isDark).toInt())

            val unreadIsDark = resolvedCardUnread.luminance() < 0.42f
            val resolvedPrimaryText = if (unreadIsDark) Color.White else Color(0xFF141923)
            val resolvedMutedText = if (unreadIsDark) {
                Color.White.copy(alpha = 0.74f)
            } else {
                Color(0xFF475569)
            }
            val resolvedRingUnread = customCompletedAccent
                ?: if (unreadIsDark) Color(0xFF4ADE80) else base.completedGreen
            val ringTrackUnread = if (unreadIsDark) {
                Color.White.copy(alpha = 0.22f)
            } else {
                Color(0xFF141923).copy(alpha = 0.14f)
            }
            val chipUnread = if (unreadIsDark) {
                Color.White.copy(alpha = 0.14f)
            } else {
                Color(0xFF141923).copy(alpha = 0.08f)
            }

            val completedIsDark = resolvedCompletedBg.luminance() < 0.48f
            val resolvedCompletedText = if (completedIsDark) {
                Color.White
            } else {
                lerp(resolvedCompletedBg, Color(0xFF0A2918), 0.78f)
            }
            val resolvedRingCompleted = if (completedIsDark) {
                Color.White
            } else {
                lerp(resolvedCompletedBg, Color(0xFF0B6B38), 0.72f)
            }
            val ringTrackCompleted = if (completedIsDark) {
                Color.White.copy(alpha = 0.26f)
            } else {
                Color(0xFF0A2918).copy(alpha = 0.16f)
            }
            val chipCompleted = if (completedIsDark) {
                Color.White.copy(alpha = 0.18f)
            } else {
                Color(0xFF0A2918).copy(alpha = 0.10f)
            }

            return WidgetPalette(
                cardUnreadBg = resolvedCardUnread.toArgb(),
                cardCompletedBg = resolvedCompletedBg.toArgb(),
                primaryText = resolvedPrimaryText.toArgb(),
                mutedText = resolvedMutedText.toArgb(),
                completedText = resolvedCompletedText.toArgb(),
                ringUnreadFilled = resolvedRingUnread.toArgb(),
                ringCompletedFilled = resolvedRingCompleted.toArgb(),
                ringTrackUnread = ringTrackUnread.toArgb(),
                ringTrackCompleted = ringTrackCompleted.toArgb(),
                chipBgUnread = chipUnread.toArgb(),
                chipBgCompleted = chipCompleted.toArgb(),
                cornerRadiusDp = 48f
            )
        }

        val DefaultLight: WidgetPalette by lazy {
            resolveFromSettings(false, SecondarySurfaceTone.MINT, UiCustomization.DefaultLight)
        }

        val DefaultDark: WidgetPalette by lazy {
            resolveFromSettings(true, SecondarySurfaceTone.MINT, UiCustomization.DefaultDark)
        }
    }
}

data class WidgetMissedDay(
    val dateIso: String,
    val shortDateLabel: String,
    val rangeHeadline: String,
    val rawRangeText: String,
    val completedCount: Int = 0,
    val totalSlots: Int = 1
) {
    val safeTotalSlots: Int
        get() = totalSlots.coerceAtLeast(1)

    val safeCompletedCount: Int
        get() = completedCount.coerceIn(0, safeTotalSlots)

    val progressFraction: Float
        get() = (safeCompletedCount.toFloat() / safeTotalSlots.toFloat()).coerceIn(0f, 1f)

    fun toJson(): JSONObject = JSONObject().apply {
        put("dateIso", dateIso)
        put("shortDateLabel", shortDateLabel)
        put("rangeHeadline", rangeHeadline)
        put("rawRangeText", rawRangeText)
        put("completedCount", safeCompletedCount)
        put("totalSlots", safeTotalSlots)
    }

    companion object {
        fun fromJson(obj: JSONObject?): WidgetMissedDay? {
            if (obj == null) return null
            val dateIso = obj.optString("dateIso", "")
            if (dateIso.isBlank()) return null
            val slots = obj.optInt("totalSlots", 1).coerceAtLeast(1)
            return WidgetMissedDay(
                dateIso = dateIso,
                shortDateLabel = obj.optString("shortDateLabel", ""),
                rangeHeadline = obj.optString("rangeHeadline", ""),
                rawRangeText = obj.optString("rawRangeText", ""),
                completedCount = obj.optInt("completedCount", 0).coerceIn(0, slots),
                totalSlots = slots
            )
        }
    }
}

data class WidgetReadingItem(
    val isGroup: Boolean,
    val id: String,
    val title: String,
    val rangeHeadline: String,
    val dateIso: String,
    val isCompletedToday: Boolean,
    val rawRangeText: String,
    val completedCount: Int = 0,
    val totalSlots: Int = 1,
    val badgeLabel: String = "",
    val guideKind: String = "",
    val guideHeadline: String = "",
    val missedDays: List<WidgetMissedDay> = emptyList()
) {
    val hasReadingGuide: Boolean
        get() = guideKind.isNotBlank()

    val hasMissedDays: Boolean
        get() = missedDays.isNotEmpty()

    val firstMissedDay: WidgetMissedDay?
        get() = missedDays.firstOrNull()

    val effectiveCompletedCount: Int
        get() = completedCount.coerceIn(0, totalSlots.coerceAtLeast(1))

    val safeTotalSlots: Int
        get() = totalSlots.coerceAtLeast(1)

    val progressFraction: Float
        get() = (effectiveCompletedCount.toFloat() / safeTotalSlots.toFloat()).coerceIn(0f, 1f)
}

data class WidgetSnapshot(
    val items: List<WidgetReadingItem> = emptyList(),
    val selectedIndex: Int = 0,
    val isSignedIn: Boolean = false,
    val userId: String = "",
    val userDisplayName: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lightPalette: WidgetPalette = WidgetPalette.DefaultLight,
    val darkPalette: WidgetPalette = WidgetPalette.DefaultDark,
    val missedModeActive: Boolean = false,
    val missedResolvedDay: WidgetMissedDay? = null
) {
    val activeItem: WidgetReadingItem?
        get() = items.getOrNull(selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0)))

    /** Non-null when viewing an unread missed past day (crimson card). */
    val activeUnreadMissedDay: WidgetMissedDay?
        get() = if (missedModeActive && missedResolvedDay == null) activeItem?.firstMissedDay else null

    /** Non-null when viewing a just-completed missed past day (stays green until user taps Forward). */
    val activeResolvedMissedDay: WidgetMissedDay?
        get() = if (missedModeActive) missedResolvedDay else null

    fun resolvePalette(context: Context): WidgetPalette {
        val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val isDark = when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        return if (isDark) darkPalette else lightPalette
    }
}

/**
 * SharedPreferences cache powering the 1x4 and 2x4 Okudum Home Screen Widgets.
 * Syncs live tracker progress, missed past-day readings (including per-day group completion counts),
 * resolved-missed-day hold state, reading guide links, and custom palettes.
 */
object OkudumWidgetStore {
    private const val PREFS_NAME = "okudum_widget_snapshot"
    private const val KEY_ITEMS_JSON = "items_json"
    private const val KEY_SELECTED_ID = "selected_id"
    private const val KEY_IS_SIGNED_IN = "is_signed_in"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_LIGHT_PALETTE_JSON = "light_palette_json"
    private const val KEY_DARK_PALETTE_JSON = "dark_palette_json"
    private const val KEY_SHOWING_TODAY_OVERRIDE = "showing_today_override"
    private const val KEY_MISSED_RESOLVED_JSON = "missed_resolved_json"

    fun syncFromUiState(
        context: Context,
        state: ReadingUiState,
        themeSettings: ThemeSettings = ThemeSettings()
    ) {
        if (state.isLoading) return

        val builtItems = buildList {
            val groupItems = state.groupTrackers.mapNotNull { group ->
                val gid = group.inviteCode.ifBlank { group.id }
                if (gid in state.pausedGroupIds) return@mapNotNull null
                val gToday = group.currentGroupDate(state.today)
                val gTodayIso = gToday.toIsoString()
                val rawRange = group.targetTextForDate(gToday, state.currentUserId)
                val displayTitle = group.displayTitle()
                val displayUnit = group.displayUnitName()
                val enriched = ReadingPresetCatalog.enrichedAssignmentSubtitle(
                    itemName = "$displayTitle $displayUnit ${group.itemName}",
                    rangeText = rawRange,
                    totalParts = group.totalParts.toInt()
                )
                val done = gid in state.groupCompletedTodayIds
                val totalSlots = group.effectiveTotalSlots()
                val dayCounts = state.allGroupDayCompletedCounts[gid].orEmpty()
                val completedUidsToday = buildSet {
                    addAll(
                        group.memberLastCompletedIso
                            .filterValues { it == gTodayIso }
                            .keys
                    )
                    if (done) add(state.currentUserId)
                }.let { set ->
                    if (group.memberUids.isEmpty()) set else set.intersect(group.memberUids.toSet())
                }
                val completedCount = maxOf(
                    completedUidsToday.size,
                    dayCounts[gTodayIso] ?: 0
                ).coerceIn(0, totalSlots)
                val rawHeadline = enriched ?: "$rawRange $displayUnit"
                val baseHeadline = if (
                    displayTitle.contains("cevşen", ignoreCase = true) &&
                    rawHeadline.contains(" · Cevşen-ül Kebir")
                ) {
                    rawHeadline.replace(" · Cevşen-ül Kebir", "")
                } else {
                    rawHeadline
                }
                val badge = when {
                    group.isSinglePersonMode() -> context.getString(R.string.unified_badge_personal)
                    group.isEffectivelyFlexible() -> context.getString(
                        R.string.group_flexible_badge,
                        group.resolvedTargetDays()
                    )
                    else -> context.getString(R.string.unified_badge_group, totalSlots)
                }
                val guide = ReadingPresetCatalog.buildGuideForGroup(
                    group = group,
                    date = gToday,
                    userId = state.currentUserId
                )

                val missedDates = findMissedPastDates(
                    startDate = SimpleDate.fromIsoString(group.startDateIso) ?: gToday,
                    today = gToday,
                    completedDates = state.allGroupCompletedDates[gid].orEmpty()
                )
                val widgetMissedDays = missedDates.map { missedDate ->
                    val missedIso = missedDate.toIsoString()
                    val missedRawRange = group.targetTextForDate(missedDate, state.currentUserId)
                    val missedEnriched = ReadingPresetCatalog.enrichedAssignmentSubtitle(
                        itemName = "$displayTitle $displayUnit ${group.itemName}",
                        rangeText = missedRawRange,
                        totalParts = group.totalParts.toInt()
                    )
                    val missedBase = (missedEnriched ?: "$missedRawRange $displayUnit").let { text ->
                        if (displayTitle.contains("cevşen", ignoreCase = true) && text.contains(" · Cevşen-ül Kebir")) {
                            text.replace(" · Cevşen-ül Kebir", "")
                        } else {
                            text
                        }
                    }
                    val shortDate = missedDate.shortDayMonthLabelTurkish()
                    val missedDayCompletedCount = (dayCounts[missedIso] ?: 0).coerceIn(0, totalSlots)
                    WidgetMissedDay(
                        dateIso = missedIso,
                        shortDateLabel = shortDate,
                        rangeHeadline = "$shortDate · $missedBase",
                        rawRangeText = missedRawRange,
                        completedCount = missedDayCompletedCount,
                        totalSlots = totalSlots
                    )
                }

                WidgetReadingItem(
                    isGroup = true,
                    id = gid,
                    title = displayTitle,
                    rangeHeadline = baseHeadline,
                    dateIso = gTodayIso,
                    isCompletedToday = done,
                    rawRangeText = rawRange,
                    completedCount = completedCount,
                    totalSlots = totalSlots,
                    badgeLabel = badge,
                    guideKind = guide?.kind?.name.orEmpty(),
                    guideHeadline = guide?.assignmentHeadline ?: baseHeadline,
                    missedDays = widgetMissedDays
                )
            }

            val personalItems = state.personalTrackers.mapNotNull { tracker ->
                if (!tracker.enabled) return@mapNotNull null
                val todayIso = state.today.toIsoString()
                val done = tracker.id in state.personalCompletedTodayIds
                val headline = "${tracker.targetText()} ${tracker.itemName}"
                val completedSet = state.allPersonalCompletedDates[tracker.id].orEmpty()
                val guide = ReadingPresetCatalog.buildGuideForPersonal(
                    tracker = tracker,
                    completedCountSoFar = completedSet.size
                )
                val missedDates = findMissedPastDates(
                    startDate = tracker.resolvedStartDate(),
                    today = state.today,
                    completedDates = completedSet
                )
                val widgetMissedDays = missedDates.map { missedDate ->
                    val shortDate = missedDate.shortDayMonthLabelTurkish()
                    WidgetMissedDay(
                        dateIso = missedDate.toIsoString(),
                        shortDateLabel = shortDate,
                        rangeHeadline = "$shortDate · $headline",
                        rawRangeText = tracker.targetText(),
                        completedCount = 0,
                        totalSlots = 1
                    )
                }

                WidgetReadingItem(
                    isGroup = false,
                    id = tracker.id,
                    title = tracker.itemName,
                    rangeHeadline = headline,
                    dateIso = todayIso,
                    isCompletedToday = done,
                    rawRangeText = tracker.targetText(),
                    completedCount = if (done) 1 else 0,
                    totalSlots = 1,
                    badgeLabel = context.getString(R.string.unified_badge_personal),
                    guideKind = guide?.kind?.name.orEmpty(),
                    guideHeadline = guide?.assignmentHeadline ?: headline,
                    missedDays = widgetMissedDays
                )
            }

            val activeId = state.activeGroupTracker?.let { it.inviteCode.ifBlank { it.id } }
                ?: state.activePersonalTracker?.id
            val combined = groupItems + personalItems
            val sorted = combined.sortedWith(
                compareByDescending<WidgetReadingItem> { !it.isCompletedToday }
                    .thenByDescending { it.id == activeId }
            )
            addAll(sorted)
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevSelectedId = prefs.getString(KEY_SELECTED_ID, null)
        val newSelectedId = if (prevSelectedId != null && builtItems.any { it.id == prevSelectedId }) {
            prevSelectedId
        } else {
            builtItems.firstOrNull()?.id
        }
        val selectedItem = builtItems.firstOrNull { it.id == newSelectedId }
        val existingResolved = runCatching {
            prefs.getString(KEY_MISSED_RESOLVED_JSON, null)?.let {
                WidgetMissedDay.fromJson(JSONObject(it))
            }
        }.getOrNull()
        val keepResolved = existingResolved != null &&
            selectedItem != null &&
            selectedItem.missedDays.none { it.dateIso == existingResolved.dateIso }
        // Default to showing unread missed days first whenever they exist; only keep today override
        // if user explicitly switched to today while missed days were already present.
        val keepTodayOverride = prefs.getBoolean(KEY_SHOWING_TODAY_OVERRIDE, false) &&
            selectedItem?.hasMissedDays == true &&
            !keepResolved

        val lightPalette = WidgetPalette.resolveFromSettings(
            isDark = false,
            secondaryTone = themeSettings.secondaryTone,
            custom = themeSettings.lightUiCustomization
        )
        val darkPalette = WidgetPalette.resolveFromSettings(
            isDark = true,
            secondaryTone = themeSettings.secondaryTone,
            custom = themeSettings.darkUiCustomization
        )

        prefs.edit()
            .putString(KEY_ITEMS_JSON, serializeItems(builtItems).toString())
            .putString(KEY_SELECTED_ID, newSelectedId)
            .putBoolean(KEY_IS_SIGNED_IN, state.isSignedIn)
            .putString(KEY_USER_ID, state.currentUserId)
            .putString(KEY_DISPLAY_NAME, state.userDisplayName)
            .putString(KEY_THEME_MODE, themeSettings.themeMode.name)
            .putString(KEY_LIGHT_PALETTE_JSON, lightPalette.toJson().toString())
            .putString(KEY_DARK_PALETTE_JSON, darkPalette.toJson().toString())
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, keepTodayOverride)
            .apply {
                if (!keepResolved) remove(KEY_MISSED_RESOLVED_JSON)
            }
            .apply()

        OkudumWidgetProvider.requestUpdate(context)
    }

    fun syncThemeOnly(context: Context, themeSettings: ThemeSettings) {
        val lightPalette = WidgetPalette.resolveFromSettings(
            isDark = false,
            secondaryTone = themeSettings.secondaryTone,
            custom = themeSettings.lightUiCustomization
        )
        val darkPalette = WidgetPalette.resolveFromSettings(
            isDark = true,
            secondaryTone = themeSettings.secondaryTone,
            custom = themeSettings.darkUiCustomization
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, themeSettings.themeMode.name)
            .putString(KEY_LIGHT_PALETTE_JSON, lightPalette.toJson().toString())
            .putString(KEY_DARK_PALETTE_JSON, darkPalette.toJson().toString())
            .apply()
        OkudumWidgetProvider.requestUpdate(context)
    }

    fun readSnapshot(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = prefs.getString(KEY_ITEMS_JSON, null).orEmpty()
        val selectedId = prefs.getString(KEY_SELECTED_ID, null)
        val todayIso = SimpleDate.today().toIsoString()

        val items = mutableListOf<WidgetReadingItem>()
        if (rawJson.isNotBlank()) {
            try {
                val arr = JSONArray(rawJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val storedDate = obj.optString("dateIso", todayIso)
                    val isSameDay = storedDate == todayIso
                    val totalSlots = obj.optInt("totalSlots", 1).coerceAtLeast(1)
                    val completedCount = if (isSameDay) {
                        obj.optInt("completedCount", if (obj.optBoolean("isCompletedToday", false)) 1 else 0)
                            .coerceIn(0, totalSlots)
                    } else {
                        0
                    }

                    val missedList = mutableListOf<WidgetMissedDay>()
                    val missedArr = obj.optJSONArray("missedDays")
                    if (missedArr != null) {
                        for (m in 0 until missedArr.length()) {
                            WidgetMissedDay.fromJson(missedArr.optJSONObject(m))?.let { missedList.add(it) }
                        }
                    }

                    items.add(
                        WidgetReadingItem(
                            isGroup = obj.optBoolean("isGroup", false),
                            id = obj.optString("id", ""),
                            title = obj.optString("title", ""),
                            rangeHeadline = obj.optString("rangeHeadline", ""),
                            dateIso = if (storedDate.isBlank()) todayIso else storedDate,
                            isCompletedToday = isSameDay && obj.optBoolean("isCompletedToday", false),
                            rawRangeText = obj.optString("rawRangeText", ""),
                            completedCount = completedCount,
                            totalSlots = totalSlots,
                            badgeLabel = obj.optString("badgeLabel", ""),
                            guideKind = obj.optString("guideKind", ""),
                            guideHeadline = obj.optString("guideHeadline", ""),
                            missedDays = missedList
                        )
                    )
                }
            } catch (_: Exception) {
                // Ignore malformed cached snapshot
            }
        }

        val idx = if (selectedId != null) {
            items.indexOfFirst { it.id == selectedId }.takeIf { it >= 0 } ?: 0
        } else {
            0
        }

        val modeName = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        val mode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.SYSTEM

        val lightPalette = runCatching {
            prefs.getString(KEY_LIGHT_PALETTE_JSON, null)?.let {
                WidgetPalette.fromJson(JSONObject(it), WidgetPalette.DefaultLight)
            }
        }.getOrNull() ?: WidgetPalette.DefaultLight

        val darkPalette = runCatching {
            prefs.getString(KEY_DARK_PALETTE_JSON, null)?.let {
                WidgetPalette.fromJson(JSONObject(it), WidgetPalette.DefaultDark)
            }
        }.getOrNull() ?: WidgetPalette.DefaultDark

        val activeItem = items.getOrNull(idx.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
        val resolvedMissed = runCatching {
            prefs.getString(KEY_MISSED_RESOLVED_JSON, null)?.let {
                WidgetMissedDay.fromJson(JSONObject(it))
            }
        }.getOrNull()
        val showingTodayOverride = prefs.getBoolean(KEY_SHOWING_TODAY_OVERRIDE, false)
        // Prioritize unread missed days first by default whenever missedDays is non-empty!
        val missedMode = resolvedMissed != null || (!showingTodayOverride && activeItem?.hasMissedDays == true)

        return WidgetSnapshot(
            items = items,
            selectedIndex = idx,
            isSignedIn = prefs.getBoolean(KEY_IS_SIGNED_IN, false),
            userId = prefs.getString(KEY_USER_ID, "") ?: "",
            userDisplayName = prefs.getString(KEY_DISPLAY_NAME, "") ?: "",
            themeMode = mode,
            lightPalette = lightPalette,
            darkPalette = darkPalette,
            missedModeActive = missedMode,
            missedResolvedDay = if (missedMode) resolvedMissed else null
        )
    }

    fun cycleNextItem(context: Context) {
        val snapshot = readSnapshot(context)
        if (snapshot.items.size <= 1) return
        val nextIndex = (snapshot.selectedIndex + 1) % snapshot.items.size
        val nextId = snapshot.items[nextIndex].id
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_ID, nextId)
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, false)
            .remove(KEY_MISSED_RESOLVED_JSON)
            .commit()
    }

    fun enterMissedMode(context: Context): Boolean {
        val snapshot = readSnapshot(context)
        val active = snapshot.activeItem ?: return false
        if (!active.hasMissedDays) return false
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, false)
            .remove(KEY_MISSED_RESOLVED_JSON)
            .commit()
        return true
    }

    fun clearMissedMode(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, true)
            .remove(KEY_MISSED_RESOLVED_JSON)
            .commit()
    }

    /**
     * Marks a missed day as completed and holds it on the green resolved screen (with Forward arrow)
     * instead of immediately jumping to the next missed day.
     */
    fun markMissedDayResolvedOptimistic(
        context: Context,
        itemId: String,
        missedDay: WidgetMissedDay
    ): WidgetMissedDay {
        val snapshot = readSnapshot(context)
        val resolvedCopy = missedDay.copy(
            completedCount = (missedDay.safeCompletedCount + 1).coerceAtMost(missedDay.safeTotalSlots)
        )
        val updated = snapshot.items.map { item ->
            if (item.id == itemId) {
                item.copy(missedDays = item.missedDays.filterNot { it.dateIso == missedDay.dateIso })
            } else {
                item
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS_JSON, serializeItems(updated).toString())
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, false)
            .putString(KEY_MISSED_RESOLVED_JSON, resolvedCopy.toJson().toString())
            .commit()
        return resolvedCopy
    }

    /**
     * Reverts a just-resolved missed day back to unread crimson state if the user taps the green ring.
     */
    fun unmarkMissedDayResolvedOptimistic(
        context: Context,
        itemId: String,
        resolvedDay: WidgetMissedDay
    ): WidgetMissedDay {
        val snapshot = readSnapshot(context)
        val restored = resolvedDay.copy(
            completedCount = (resolvedDay.safeCompletedCount - 1).coerceAtLeast(0)
        )
        val updated = snapshot.items.map { item ->
            if (item.id == itemId) {
                val merged = (listOf(restored) + item.missedDays.filterNot { it.dateIso == restored.dateIso })
                    .sortedBy { it.dateIso }
                item.copy(missedDays = merged)
            } else {
                item
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS_JSON, serializeItems(updated).toString())
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, false)
            .remove(KEY_MISSED_RESOLVED_JSON)
            .commit()
        return restored
    }

    /**
     * Called when the user taps the Forward arrow on a resolved green missed-day card:
     * - If another unread missed day exists, clears the resolved hold so the next missed day appears (returns true).
     * - If no unread missed days remain, exits missed mode back to today's card (returns false).
     */
    fun advanceFromResolvedMissedDay(context: Context): Boolean {
        val snapshot = readSnapshot(context)
        val hasMoreMissed = snapshot.activeItem?.hasMissedDays == true
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOWING_TODAY_OVERRIDE, false)
            .remove(KEY_MISSED_RESOLVED_JSON)
            .commit()
        return hasMoreMissed
    }

    fun markItemCompletedOptimistic(context: Context, itemId: String, dateIso: String) {
        val snapshot = readSnapshot(context)
        val updated = snapshot.items.map { item ->
            if (item.id == itemId && item.dateIso == dateIso && !item.isCompletedToday) {
                val nextCount = (item.effectiveCompletedCount + 1).coerceAtMost(item.safeTotalSlots)
                val updatedHeadline = if (item.safeTotalSlots > 1 && "okudu" in item.rangeHeadline) {
                    item.rangeHeadline.replace(
                        Regex("\\d+/\\d+ okudu"),
                        "$nextCount/${item.safeTotalSlots} okudu"
                    )
                } else {
                    item.rangeHeadline
                }
                item.copy(
                    isCompletedToday = true,
                    completedCount = nextCount,
                    rangeHeadline = updatedHeadline
                )
            } else {
                item
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS_JSON, serializeItems(updated).toString())
            .commit()
    }

    fun unmarkItemCompletedOptimistic(context: Context, itemId: String, dateIso: String) {
        val snapshot = readSnapshot(context)
        val updated = snapshot.items.map { item ->
            if (item.id == itemId && item.dateIso == dateIso && item.isCompletedToday) {
                val nextCount = (item.effectiveCompletedCount - 1).coerceAtLeast(0)
                val updatedHeadline = if (item.safeTotalSlots > 1 && "okudu" in item.rangeHeadline) {
                    item.rangeHeadline.replace(
                        Regex("\\d+/\\d+ okudu"),
                        "$nextCount/${item.safeTotalSlots} okudu"
                    )
                } else {
                    item.rangeHeadline
                }
                item.copy(
                    isCompletedToday = false,
                    completedCount = nextCount,
                    rangeHeadline = updatedHeadline
                )
            } else {
                item
            }
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS_JSON, serializeItems(updated).toString())
            .commit()
    }

    fun formatReadingCtaLabel(
        context: Context,
        item: WidgetReadingItem,
        missedDay: WidgetMissedDay? = null
    ): String {
        val actionPrefix = when (item.guideKind) {
            ReadingPresetKind.CEVSEN.name -> context.getString(R.string.action_read_cevsen)
            ReadingPresetKind.QURAN_JUZ.name,
            ReadingPresetKind.QURAN_HIZB.name -> context.getString(R.string.action_read_quran)
            else -> context.getString(R.string.widget_open_reading)
        }
        val detail = (missedDay?.rangeHeadline ?: item.guideHeadline.ifBlank { item.rawRangeText }).trim()
        return if (detail.isNotBlank()) "$actionPrefix · $detail" else actionPrefix
    }

    private fun serializeItems(items: List<WidgetReadingItem>): JSONArray {
        val array = JSONArray()
        items.forEach { item ->
            val missedArray = JSONArray()
            item.missedDays.forEach { missed ->
                missedArray.put(missed.toJson())
            }
            array.put(
                JSONObject().apply {
                    put("isGroup", item.isGroup)
                    put("id", item.id)
                    put("title", item.title)
                    put("rangeHeadline", item.rangeHeadline)
                    put("dateIso", item.dateIso)
                    put("isCompletedToday", item.isCompletedToday)
                    put("rawRangeText", item.rawRangeText)
                    put("completedCount", item.completedCount)
                    put("totalSlots", item.totalSlots)
                    put("badgeLabel", item.badgeLabel)
                    put("guideKind", item.guideKind)
                    put("guideHeadline", item.guideHeadline)
                    put("missedDays", missedArray)
                }
            )
        }
        return array
    }
}
