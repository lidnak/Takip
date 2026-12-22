package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.local.ThemeSettings
import com.example.data.local.UiCustomization
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlin.math.roundToInt

private enum class WidgetColorSlot {
    UNREAD,
    COMPLETED
}

private val LightUnreadPresets = listOf(
    0xFFF4F7FAL, // Frosted White
    0xFFFFF5F5L, // Soft Blush
    0xFFF3FBF7L, // Soft Mint Mist
    0xFFEEF4FFL, // Soft Sky
    0xFFFAF6EEL, // Warm Cream
    0xFFE2E8F0L, // Cool Slate
    0xFF18294AL, // OneUI Navy
    0xFF161920L  // Obsidian
)

private val LightCompletedPresets = listOf(
    0xFF2EAD66L, // Fresh Emerald
    0xFF1F9D55L, // Deep Emerald
    0xFF168A6FL, // Teal Emerald
    0xFF4ADE80L, // Bright Mint
    0xFFA3FBBDL, // Pastel Mint
    0xFF2563EBL, // Royal Blue
    0xFF1B365DL, // Deep Navy
    0xFF165239L  // Forest Green
)

private val DarkUnreadPresets = listOf(
    0xFF18294AL, // OneUI Weather Navy
    0xFF161A22L, // Carbon Dark
    0xFF102A28L, // Screen Time Deep Teal
    0xFF1F1D36L, // Midnight Indigo
    0xFF241B2FL, // Deep Plum
    0xFF1D2430L, // Slate Night
    0xFF0E1726L, // Abyss Blue
    0xFF262626L  // Neutral Dark
)

private val DarkCompletedPresets = listOf(
    0xFF165239L, // Lush Forest Green
    0xFF14532DL, // Deep Pine
    0xFF1B6E47L, // Emerald Night
    0xFF0F4C5CL, // Deep Teal
    0xFF228B54L, // Balanced Green
    0xFF2E7D32L, // Classic Leaf
    0xFF34A853L, // Vivid Green
    0xFF5CCC82L  // Bright Mint
)

private fun widgetColorToHsl(color: Color): FloatArray {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    return hsl
}

private fun widgetHslToColorLong(hue: Float, sat: Float, light: Float): Long {
    val argb = ColorUtils.HSLToColor(
        floatArrayOf(
            hue.coerceIn(0f, 360f),
            sat.coerceIn(0f, 1f),
            light.coerceIn(0f, 1f)
        )
    )
    return argb.toLong() and 0xFFFFFFFFL
}

private fun widgetColorLongToHex(argbLong: Long): String {
    val rgb = (argbLong and 0x00FFFFFFL).toInt()
    return String.format("#%06X", rgb)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetSettingsSheet(
    themeSettings: ThemeSettings,
    initialDarkMode: Boolean,
    onUpdateUiCustomization: (Boolean, UiCustomization) -> Unit,
    onDismiss: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extendedColors.sheetContainer,
        scrimColor = extendedColors.switcherBackdrop,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(extendedColors.primaryText.copy(alpha = 0.18f))
            )
        }
    ) {
        WidgetSettingsContent(
            themeSettings = themeSettings,
            initialDarkMode = initialDarkMode,
            onUpdateUiCustomization = onUpdateUiCustomization,
            onDone = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

/**
 * Shared Widget Color Customization UI used both inside the app (Settings -> Widget Ayarları)
 * and natively from the Android home screen widget long-press "Ayarlar" menu.
 */
@Composable
fun WidgetSettingsContent(
    themeSettings: ThemeSettings,
    initialDarkMode: Boolean,
    onUpdateUiCustomization: (Boolean, UiCustomization) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    var editingDark by remember { mutableStateOf(initialDarkMode) }
    var selectedSlot by remember { mutableStateOf(WidgetColorSlot.UNREAD) }

    val activeProfile = themeSettings.customizationFor(editingDark)
    val defaultUnreadLong = UiCustomization.defaultWidgetUnreadColor(editingDark)
    val defaultCompletedLong = UiCustomization.defaultWidgetCompletedColor(editingDark)

    val unreadColorLong = activeProfile.widgetUnreadBgColor ?: defaultUnreadLong
    val completedColorLong = activeProfile.widgetCompletedBgColor ?: defaultCompletedLong

    val unreadColor = Color(unreadColorLong.toInt())
    val completedColor = Color(completedColorLong.toInt())

    val activeColorLong = if (selectedSlot == WidgetColorSlot.UNREAD) unreadColorLong else completedColorLong
    val activeDefaultLong = if (selectedSlot == WidgetColorSlot.UNREAD) defaultUnreadLong else defaultCompletedLong
    val activeColor = Color(activeColorLong.toInt())
    val activeDefaultColor = Color(activeDefaultLong.toInt())

    val initialHsl = remember { widgetColorToHsl(activeColor) }
    var hue by remember { mutableFloatStateOf(initialHsl[0]) }
    var sat by remember { mutableFloatStateOf(initialHsl[1]) }
    var light by remember { mutableFloatStateOf(initialHsl[2]) }

    LaunchedEffect(editingDark, selectedSlot, activeColorLong) {
        val hsl = widgetColorToHsl(Color(activeColorLong.toInt()))
        hue = hsl[0]
        sat = hsl[1]
        light = hsl[2]
    }

    fun applyColor(newColorLong: Long?) {
        val updated = if (selectedSlot == WidgetColorSlot.UNREAD) {
            activeProfile.copy(widgetUnreadBgColor = newColorLong)
        } else {
            activeProfile.copy(widgetCompletedBgColor = newColorLong)
        }
        onUpdateUiCustomization(editingDark, updated)
    }

    val panelSurface = extendedColors.cardSurface
    val panelInk = extendedColors.primaryText
    val panelMuted = extendedColors.mutedText
    val chipActiveBg = extendedColors.buttonAccent
    val chipActiveInk = extendedColors.onButtonAccent

    Column(
        modifier = modifier.testTag("widget_settings_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.widget_settings_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = panelInk
                )
                Text(
                    text = stringResource(R.string.widget_settings_hint),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily
                    ),
                    color = panelMuted
                )
            }
        }

        // Light / Dark Mode Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(percent = 50))
                .background(panelSurface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WidgetModeTab(
                label = stringResource(R.string.customizer_mode_light),
                icon = Icons.Outlined.LightMode,
                selected = !editingDark,
                activeBg = chipActiveBg,
                activeInk = chipActiveInk,
                inactiveInk = panelMuted,
                onClick = {
                    if (editingDark) {
                        OkudumHaptics.wheelTick(view)
                        editingDark = false
                    }
                },
                testTag = "widget_settings_mode_light",
                modifier = Modifier.weight(1f)
            )
            WidgetModeTab(
                label = stringResource(R.string.customizer_mode_dark),
                icon = Icons.Outlined.DarkMode,
                selected = editingDark,
                activeBg = chipActiveBg,
                activeInk = chipActiveInk,
                inactiveInk = panelMuted,
                onClick = {
                    if (!editingDark) {
                        OkudumHaptics.wheelTick(view)
                        editingDark = true
                    }
                },
                testTag = "widget_settings_mode_dark",
                modifier = Modifier.weight(1f)
            )
        }

        // Live OneUI Pill Previews (tap either card to edit its color!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        if (editingDark) listOf(Color(0xFF1F4E5F), Color(0xFF1A3A4A))
                        else listOf(Color(0xFF63B8A8), Color(0xFF4CA29B))
                    )
                )
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WidgetPillLivePreview(
                bgColor = unreadColor,
                isCompleted = false,
                selected = selectedSlot == WidgetColorSlot.UNREAD,
                onClick = {
                    OkudumHaptics.wheelTick(view)
                    selectedSlot = WidgetColorSlot.UNREAD
                },
                testTag = "widget_preview_unread"
            )
            WidgetPillLivePreview(
                bgColor = completedColor,
                isCompleted = true,
                selected = selectedSlot == WidgetColorSlot.COMPLETED,
                onClick = {
                    OkudumHaptics.wheelTick(view)
                    selectedSlot = WidgetColorSlot.COMPLETED
                },
                testTag = "widget_preview_completed"
            )
        }

        // Unread vs Completed Target Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WidgetSlotCard(
                label = stringResource(R.string.widget_color_unread),
                hex = widgetColorLongToHex(unreadColorLong),
                swatchColor = unreadColor,
                selected = selectedSlot == WidgetColorSlot.UNREAD,
                activeBg = chipActiveBg,
                activeInk = chipActiveInk,
                inactiveBg = panelSurface,
                inactiveInk = panelInk,
                onClick = {
                    OkudumHaptics.wheelTick(view)
                    selectedSlot = WidgetColorSlot.UNREAD
                },
                testTag = "widget_slot_unread",
                modifier = Modifier.weight(1f)
            )
            WidgetSlotCard(
                label = stringResource(R.string.widget_color_completed),
                hex = widgetColorLongToHex(completedColorLong),
                swatchColor = completedColor,
                selected = selectedSlot == WidgetColorSlot.COMPLETED,
                activeBg = chipActiveBg,
                activeInk = chipActiveInk,
                inactiveBg = panelSurface,
                inactiveInk = panelInk,
                onClick = {
                    OkudumHaptics.wheelTick(view)
                    selectedSlot = WidgetColorSlot.COMPLETED
                },
                testTag = "widget_slot_completed",
                modifier = Modifier.weight(1f)
            )
        }

        // Curated Quick Swatches
        val presets = when {
            !editingDark && selectedSlot == WidgetColorSlot.UNREAD -> LightUnreadPresets
            !editingDark && selectedSlot == WidgetColorSlot.COMPLETED -> LightCompletedPresets
            editingDark && selectedSlot == WidgetColorSlot.UNREAD -> DarkUnreadPresets
            else -> DarkCompletedPresets
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.widget_presets_label),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = panelMuted
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                presets.forEachIndexed { idx, presetLong ->
                    val swatch = Color(presetLong.toInt())
                    val isSelected = (activeColorLong and 0x00FFFFFFL) == (presetLong and 0x00FFFFFFL)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) panelInk else panelInk.copy(alpha = 0.22f),
                                shape = CircleShape
                            )
                            .clickable(role = Role.RadioButton) {
                                OkudumHaptics.softTap(view)
                                applyColor(presetLong)
                            }
                            .testTag("widget_preset_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = if (swatch.luminance() < 0.45f) Color.White else Color(0xFF141923),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // HSL Spectrum Sliders with individual reset buttons
        val defaultHsl = remember(activeDefaultColor) { widgetColorToHsl(activeDefaultColor) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(panelSurface)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val hueBrush = remember {
                Brush.horizontalGradient(
                    listOf(
                        Color(0xFFFF3B30),
                        Color(0xFFFFCC00),
                        Color(0xFF34C759),
                        Color(0xFF32ADE6),
                        Color(0xFF007AFF),
                        Color(0xFFAF52DE),
                        Color(0xFFFF2D55),
                        Color(0xFFFF3B30)
                    )
                )
            }
            val satBrush = remember(hue, light) {
                Brush.horizontalGradient(
                    listOf(
                        Color(widgetHslToColorLong(hue, 0f, light).toInt()),
                        Color(widgetHslToColorLong(hue, 1f, light).toInt())
                    )
                )
            }
            val lightBrush = remember(hue, sat) {
                Brush.horizontalGradient(
                    listOf(
                        Color(widgetHslToColorLong(hue, sat, 0.05f).toInt()),
                        Color(widgetHslToColorLong(hue, sat, 0.50f).toInt()),
                        Color(widgetHslToColorLong(hue, sat, 0.96f).toInt())
                    )
                )
            }

            WidgetHslSliderRow(
                label = stringResource(R.string.customizer_slider_hue),
                valueText = "${hue.roundToInt()}°",
                fraction = (hue / 360f).coerceIn(0f, 1f),
                brush = hueBrush,
                thumbColor = activeColor,
                inkColor = panelInk,
                mutedColor = panelMuted,
                onFractionChanged = { f ->
                    hue = f * 360f
                    applyColor(widgetHslToColorLong(hue, sat, light))
                },
                onResetSlider = {
                    OkudumHaptics.softTap(view)
                    hue = defaultHsl[0]
                    applyColor(widgetHslToColorLong(hue, sat, light))
                },
                testTag = "widget_hue_slider"
            )
            WidgetHslSliderRow(
                label = stringResource(R.string.customizer_slider_saturation),
                valueText = "${(sat * 100f).roundToInt()}%",
                fraction = sat.coerceIn(0f, 1f),
                brush = satBrush,
                thumbColor = activeColor,
                inkColor = panelInk,
                mutedColor = panelMuted,
                onFractionChanged = { f ->
                    sat = f
                    applyColor(widgetHslToColorLong(hue, sat, light))
                },
                onResetSlider = {
                    OkudumHaptics.softTap(view)
                    sat = defaultHsl[1]
                    applyColor(widgetHslToColorLong(hue, sat, light))
                },
                testTag = "widget_sat_slider"
            )
            WidgetHslSliderRow(
                label = stringResource(R.string.customizer_slider_lightness),
                valueText = "${(light * 100f).roundToInt()}%",
                fraction = ((light - 0.05f) / 0.91f).coerceIn(0f, 1f),
                brush = lightBrush,
                thumbColor = activeColor,
                inkColor = panelInk,
                mutedColor = panelMuted,
                onFractionChanged = { f ->
                    light = 0.05f + f * 0.91f
                    applyColor(widgetHslToColorLong(hue, sat, light))
                },
                onResetSlider = {
                    OkudumHaptics.softTap(view)
                    light = defaultHsl[2]
                    applyColor(widgetHslToColorLong(hue, sat, light))
                },
                testTag = "widget_light_slider"
            )
        }

        // Bottom Action Row: Reset Active Mode + Save/Apply
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(panelSurface)
                    .clickable(role = Role.Button) {
                        OkudumHaptics.softTap(view)
                        onUpdateUiCustomization(
                            editingDark,
                            activeProfile.copy(
                                widgetUnreadBgColor = null,
                                widgetCompletedBgColor = null
                            )
                        )
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("widget_settings_reset_mode"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = panelMuted,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.widget_reset_mode_colors),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = panelMuted
                )
            }

            Button(
                onClick = {
                    OkudumHaptics.calendarArrivalLock(view)
                    onDone()
                },
                shape = RoundedCornerShape(percent = 50),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = chipActiveBg,
                    contentColor = chipActiveInk
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("widget_settings_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.widget_save_action),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun WidgetPillLivePreview(
    bgColor: Color,
    isCompleted: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val isDarkBg = if (isCompleted) bgColor.luminance() < 0.48f else bgColor.luminance() < 0.42f
    val primaryInk = when {
        !isCompleted -> if (isDarkBg) Color.White else Color(0xFF141923)
        isDarkBg -> Color.White
        else -> lerp(bgColor, Color(0xFF0A2918), 0.78f)
    }
    val mutedInk = when {
        !isCompleted -> if (isDarkBg) Color.White.copy(alpha = 0.74f) else Color(0xFF475569)
        else -> primaryInk.copy(alpha = 0.80f)
    }
    val ringArcColor = when {
        !isCompleted -> if (isDarkBg) Color(0xFF4ADE80) else Color(0xFF22C55E)
        isDarkBg -> Color.White
        else -> lerp(bgColor, Color(0xFF0B6B38), 0.72f)
    }
    val ringTrackColor = primaryInk.copy(alpha = if (isDarkBg) 0.24f else 0.15f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bgColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else if (isDarkBg) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f),
                shape = RoundedCornerShape(percent = 50)
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = 6.dp, bottom = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Large thick progress ring
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(64.dp)) {
                val stroke = size.minDimension * 0.118f
                val inset = stroke * 0.62f
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                drawArc(
                    color = ringTrackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringArcColor,
                    startAngle = -90f,
                    sweepAngle = if (isCompleted) 108f else 72f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Text(
                text = if (isCompleted) "3/10" else "👍",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompleted) 13.sp else 20.sp
                ),
                color = primaryInk
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Big bold title + clean reading range only
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Cevşen",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 19.sp
                ),
                color = primaryInk,
                maxLines = 1
            )
            Text(
                text = "51–60. Bâb",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp
                ),
                color = mutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Big centered open-book icon + clean ">" to its right
        Canvas(modifier = Modifier.size(width = 46.dp, height = 34.dp)) {
            val cx = size.width / 2f
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val bookInk = primaryInk.copy(alpha = 0.88f)
            val left = Path().apply {
                moveTo(cx, size.height * 0.28f)
                quadraticTo(cx - size.width * 0.18f, size.height * 0.12f, size.width * 0.10f, size.height * 0.22f)
                lineTo(size.width * 0.10f, size.height * 0.80f)
                quadraticTo(cx - size.width * 0.18f, size.height * 0.72f, cx, size.height * 0.86f)
                close()
            }
            val right = Path().apply {
                moveTo(cx, size.height * 0.28f)
                quadraticTo(cx + size.width * 0.18f, size.height * 0.12f, size.width * 0.90f, size.height * 0.22f)
                lineTo(size.width * 0.90f, size.height * 0.80f)
                quadraticTo(cx + size.width * 0.18f, size.height * 0.72f, cx, size.height * 0.86f)
                close()
            }
            drawPath(left, color = bookInk, style = stroke)
            drawPath(right, color = bookInk, style = stroke)
        }

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = "›",
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
            ),
            color = primaryInk
        )
    }
}

@Composable
private fun WidgetModeTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    activeBg: Color,
    activeInk: Color,
    inactiveInk: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) activeBg else Color.Transparent,
        animationSpec = tween(160),
        label = "widget_mode_bg_$testTag"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) activeInk else inactiveInk,
        animationSpec = tween(160),
        label = "widget_mode_ink_$testTag"
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = ink,
            maxLines = 1
        )
    }
}

@Composable
private fun WidgetSlotCard(
    label: String,
    hex: String,
    swatchColor: Color,
    selected: Boolean,
    activeBg: Color,
    activeInk: Color,
    inactiveBg: Color,
    inactiveInk: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) activeBg else inactiveBg,
        animationSpec = tween(160),
        label = "widget_slot_bg_$testTag"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) activeInk else inactiveInk,
        animationSpec = tween(160),
        label = "widget_slot_ink_$testTag"
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .border(
                    width = 1.5.dp,
                    color = if (swatchColor.luminance() > 0.72f) Color(0x44000000) else Color(0x66FFFFFF),
                    shape = CircleShape
                )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = hex,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 10.5.sp
                ),
                color = ink.copy(alpha = 0.72f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetHslSliderRow(
    label: String,
    valueText: String,
    fraction: Float,
    brush: Brush,
    thumbColor: Color,
    inkColor: Color,
    mutedColor: Color,
    onFractionChanged: (Float) -> Unit,
    onResetSlider: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = mutedColor
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = inkColor
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .pointerInput(brush) {
                        detectTapGestures { offset ->
                            val next = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            onFractionChanged(next)
                        }
                    }
                    .pointerInput(brush) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val next = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                            onFractionChanged(next)
                        }
                    }
                    .testTag(testTag),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                ) {
                    val trackHeight = 14.dp.toPx()
                    val trackTop = (size.height - trackHeight) / 2f
                    val radius = trackHeight / 2f
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(0f, trackTop),
                        size = Size(size.width, trackHeight),
                        cornerRadius = CornerRadius(radius, radius)
                    )
                    val thumbRadius = 10.dp.toPx()
                    val thumbX = (fraction.coerceIn(0f, 1f) * (size.width - thumbRadius * 2f)) + thumbRadius
                    val thumbCenter = Offset(thumbX, size.height / 2f)
                    drawCircle(
                        color = Color.White,
                        radius = thumbRadius + 2.dp.toPx(),
                        center = thumbCenter
                    )
                    drawCircle(
                        color = Color(0x33000000),
                        radius = thumbRadius + 2.dp.toPx(),
                        center = thumbCenter,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = thumbColor,
                        radius = thumbRadius - 1.dp.toPx(),
                        center = thumbCenter
                    )
                }
            }
            IconButton(
                onClick = onResetSlider,
                modifier = Modifier.testTag("${testTag}_reset")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.cd_reset_slider),
                    tint = mutedColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
