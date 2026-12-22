package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.local.ElementBoxStyle
import com.example.data.local.ElementTextLayerStyle
import com.example.data.local.SecondarySurfaceTone
import com.example.data.local.UiCustomization
import com.example.data.local.UiElementKey
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.resolveBaseExtendedColors
import com.example.ui.util.OkudumHaptics
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Applies slider-driven size, continuous weight (200..900), and smooth-to-serif level (0..100)
 * onto any base TextStyle. Uses variable-capable system SansSerif/Serif when weight is customized
 * so every drag along the weight slider renders visibly in real time.
 */
fun ElementTextLayerStyle.applyTo(base: TextStyle): TextStyle {
    if (isDefault) return base

    val scaledSize = if (base.fontSize.isSpecified) {
        (base.fontSize.value * scaleFactor).sp
    } else {
        base.fontSize
    }
    val scaledLineHeight = if (base.lineHeight.isSpecified) {
        (base.lineHeight.value * scaleFactor).sp
    } else {
        base.lineHeight
    }

    val resolvedWeight = if (hasCustomWeight) {
        FontWeight(safeWeight)
    } else {
        base.fontWeight
    }

    val sr = safeSerifSmoothness
    val customSerifOrSmooth = abs(sr - 50f) > 1.5f
    val resolvedFamily = when {
        sr >= 64f -> FontFamily.Serif
        hasCustomWeight -> FontFamily.SansSerif
        sr <= 26f -> OutfitFontFamily
        sr < 64f && customSerifOrSmooth -> PlusJakartaFontFamily
        else -> base.fontFamily
    }

    // Progressive optical tracking & smoothness feel across the 0..100 slider:
    // 0 (most smooth/airy) -> subtle positive rounding spacing; 50 -> base; 100 (most classic serif) -> refined editorial spacing
    val baseTracking = if (base.letterSpacing.isSpecified) base.letterSpacing.value else 0f
    val deltaTracking = when {
        !customSerifOrSmooth -> 0f
        sr < 50f -> ((50f - sr) / 50f) * 0.45f
        else -> ((sr - 50f) / 50f) * 0.85f
    }
    val resolvedTracking = (baseTracking + deltaTracking).sp

    return base.copy(
        fontSize = scaledSize,
        lineHeight = scaledLineHeight,
        fontWeight = resolvedWeight,
        fontFamily = resolvedFamily,
        fontStyle = FontStyle.Normal,
        letterSpacing = resolvedTracking
    )
}

fun ElementBoxStyle.applyPrimaryTypography(base: TextStyle): TextStyle = primaryText.applyTo(base)

fun ElementBoxStyle.applySecondaryTypography(base: TextStyle): TextStyle = secondaryText.applyTo(base)

fun Modifier.applyTextLayerOffset(layer: ElementTextLayerStyle): Modifier =
    if (layer.safeOffsetX == 0f && layer.safeOffsetY == 0f) {
        this
    } else {
        this.offset(x = layer.safeOffsetX.dp, y = layer.safeOffsetY.dp)
    }

fun Modifier.primaryTextOffset(style: ElementBoxStyle): Modifier =
    applyTextLayerOffset(style.primaryText)

fun Modifier.secondaryTextOffset(style: ElementBoxStyle): Modifier =
    applyTextLayerOffset(style.secondaryText)

private enum class CustomizerTab {
    COLORS,
    BOXES,
    TEXT,
    POSITIONS,
    BLUR
}

private enum class TextLayerTarget {
    PRIMARY,
    SECONDARY
}

private enum class ColorEditScope {
    GLOBAL,
    PER_BOX
}

private enum class GlobalColorSlot {
    PRIMARY_BG,
    SECONDARY_BG,
    TERTIARY_BG,
    PRIMARY_TEXT,
    SECONDARY_TEXT,
    COMPLETED_RING,
    COMPLETED_BOX
}

private enum class BoxColorProperty {
    BACKGROUND,
    TEXT
}

// Color-customizable boxes exclude ACTION so Okudum & + FAB remain crisp monochrome black/white
private val ColorCustomizableElements: List<UiElementKey> = listOf(
    UiElementKey.HEADER,
    UiElementKey.INFO,
    UiElementKey.CALENDAR,
    UiElementKey.GROUP_CARDS,
    UiElementKey.MEMBER_CARDS
)

private fun colorToHsl(color: Color): FloatArray {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    return hsl
}

private fun hslToColorLong(hue: Float, sat: Float, light: Float): Long {
    val argb = ColorUtils.HSLToColor(
        floatArrayOf(
            hue.coerceIn(0f, 360f),
            sat.coerceIn(0f, 1f),
            light.coerceIn(0f, 1f)
        )
    )
    return argb.toLong() and 0xFFFFFFFFL
}

private fun colorLongToHex(argbLong: Long): String {
    val rgb = (argbLong and 0x00FFFFFFL).toInt()
    return String.format("#%06X", rgb)
}

@Composable
private fun elementLabel(key: UiElementKey): String = stringResource(
    when (key) {
        UiElementKey.HEADER -> R.string.customizer_pos_header
        UiElementKey.INFO -> R.string.customizer_pos_info
        UiElementKey.CALENDAR -> R.string.customizer_pos_calendar
        UiElementKey.GROUP_CARDS -> R.string.customizer_el_group_cards
        UiElementKey.MEMBER_CARDS -> R.string.customizer_el_member_cards
        UiElementKey.ACTION -> R.string.customizer_pos_action
    }
)

@Composable
private fun globalColorLabel(slot: GlobalColorSlot): String = stringResource(
    when (slot) {
        GlobalColorSlot.PRIMARY_BG -> R.string.customizer_color_primary_bg
        GlobalColorSlot.SECONDARY_BG -> R.string.customizer_color_secondary_bg
        GlobalColorSlot.TERTIARY_BG -> R.string.customizer_color_tertiary_bg
        GlobalColorSlot.PRIMARY_TEXT -> R.string.customizer_color_primary_text
        GlobalColorSlot.SECONDARY_TEXT -> R.string.customizer_color_secondary_text
        GlobalColorSlot.COMPLETED_RING -> R.string.customizer_color_completed_green
        GlobalColorSlot.COMPLETED_BOX -> R.string.customizer_color_completed_box
    }
)

/**
 * Floating live UI customization panel docked at the bottom so the user sees the real app
 * update on every pixel drag. Supports independent Light & Dark mode editing, split
 * Gruplar & Kişiler styling, >100% width/height, inter-box spacing, and customizable
 * Completed Box ("Okundu Kutusu") color.
 */
@Composable
fun UiCustomizerPanel(
    isDark: Boolean,
    secondaryTone: SecondarySurfaceTone,
    customization: UiCustomization,
    onSwitchPreviewMode: (Boolean) -> Unit,
    onUpdate: (UiCustomization) -> Unit,
    onResetActiveMode: () -> Unit,
    onShareCustomization: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val editingDarkMode = isDark
    val onToggleEditingMode = onSwitchPreviewMode
    val onUpdateCustomization = onUpdate
    val onResetAll = onResetActiveMode
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    var activeTab by remember { mutableStateOf(CustomizerTab.COLORS) }
    var isCollapsed by remember { mutableStateOf(false) }

    // Colors tab state: clean 2-scope toggle (Genel Tema vs Kutu Bazlı)
    var colorScope by remember { mutableStateOf(ColorEditScope.GLOBAL) }
    var selectedGlobalColor by remember { mutableStateOf(GlobalColorSlot.SECONDARY_BG) }
    var selectedColorBoxes by remember { mutableStateOf(setOf(UiElementKey.GROUP_CARDS)) }
    var selectedBoxColorProp by remember { mutableStateOf(BoxColorProperty.BACKGROUND) }

    // Boxes tab state
    var selectedGeometryBoxes by remember { mutableStateOf(setOf(UiElementKey.GROUP_CARDS)) }

    // Typography tab state (starts with all boxes selected & Primary text layer active)
    var selectedTextBoxes by remember { mutableStateOf(UiElementKey.entries.toSet()) }
    var selectedTextLayer by remember { mutableStateOf(TextLayerTarget.PRIMARY) }

    // Positions & Spacing tab state
    var selectedPositionBoxes by remember { mutableStateOf(setOf(UiElementKey.GROUP_CARDS)) }

    val baseColors = remember(editingDarkMode, secondaryTone) {
        resolveBaseExtendedColors(editingDarkMode, secondaryTone)
    }
    val modeDefaultProfile = remember(editingDarkMode) {
        UiCustomization.defaultFor(editingDarkMode)
    }

    fun defaultColorLongForGlobal(slot: GlobalColorSlot): Long? = when (slot) {
        GlobalColorSlot.PRIMARY_BG -> modeDefaultProfile.primaryBgColor
        GlobalColorSlot.SECONDARY_BG -> modeDefaultProfile.secondaryBgColor
        GlobalColorSlot.TERTIARY_BG -> modeDefaultProfile.tertiaryBgColor
        GlobalColorSlot.PRIMARY_TEXT -> modeDefaultProfile.primaryTextColor
        GlobalColorSlot.SECONDARY_TEXT -> modeDefaultProfile.secondaryTextColor
        GlobalColorSlot.COMPLETED_RING -> modeDefaultProfile.completedAccentColor
        GlobalColorSlot.COMPLETED_BOX -> modeDefaultProfile.completedBoxColor
    }

    fun defaultColorForGlobal(slot: GlobalColorSlot): Color = when (slot) {
        GlobalColorSlot.PRIMARY_BG -> modeDefaultProfile.primaryBgColor?.let { Color(it.toInt()) } ?: baseColors.canvasBackground
        GlobalColorSlot.SECONDARY_BG -> modeDefaultProfile.secondaryBgColor?.let { Color(it.toInt()) } ?: baseColors.cardSurface
        GlobalColorSlot.TERTIARY_BG -> modeDefaultProfile.tertiaryBgColor?.let { Color(it.toInt()) } ?: baseColors.onCardChipSurface
        GlobalColorSlot.PRIMARY_TEXT -> modeDefaultProfile.primaryTextColor?.let { Color(it.toInt()) } ?: baseColors.primaryText
        GlobalColorSlot.SECONDARY_TEXT -> modeDefaultProfile.secondaryTextColor?.let { Color(it.toInt()) } ?: baseColors.mutedText
        GlobalColorSlot.COMPLETED_RING -> modeDefaultProfile.completedAccentColor?.let { Color(it.toInt()) } ?: baseColors.completedGreen
        GlobalColorSlot.COMPLETED_BOX -> modeDefaultProfile.completedBoxColor?.let { Color(it.toInt()) } ?: baseColors.completedGreenContainer
    }

    fun defaultColorForBox(key: UiElementKey, prop: BoxColorProperty): Color {
        val defBox = modeDefaultProfile.styleFor(key)
        return when (prop) {
            BoxColorProperty.BACKGROUND -> defBox.bgColor?.let { Color(it.toInt()) } ?: when (key) {
                UiElementKey.HEADER -> baseColors.canvasBackground
                else -> customization.secondaryBgColor?.let { Color(it.toInt()) } ?: baseColors.cardSurface
            }
            BoxColorProperty.TEXT -> defBox.textColor?.let { Color(it.toInt()) } ?: when (key) {
                UiElementKey.HEADER -> customization.primaryTextColor?.let { Color(it.toInt()) } ?: baseColors.primaryText
                else -> customization.primaryTextColor?.let { Color(it.toInt()) } ?: baseColors.onCardPrimaryText
            }
        }
    }

    fun resolvedGlobalColor(slot: GlobalColorSlot): Color = when (slot) {
        GlobalColorSlot.PRIMARY_BG -> customization.primaryBgColor?.let { Color(it.toInt()) } ?: baseColors.canvasBackground
        GlobalColorSlot.SECONDARY_BG -> customization.secondaryBgColor?.let { Color(it.toInt()) } ?: baseColors.cardSurface
        GlobalColorSlot.TERTIARY_BG -> customization.tertiaryBgColor?.let { Color(it.toInt()) } ?: baseColors.onCardChipSurface
        GlobalColorSlot.PRIMARY_TEXT -> customization.primaryTextColor?.let { Color(it.toInt()) } ?: baseColors.primaryText
        GlobalColorSlot.SECONDARY_TEXT -> customization.secondaryTextColor?.let { Color(it.toInt()) } ?: baseColors.mutedText
        GlobalColorSlot.COMPLETED_RING -> customization.completedAccentColor?.let { Color(it.toInt()) } ?: baseColors.completedGreen
        GlobalColorSlot.COMPLETED_BOX -> customization.completedBoxColor?.let { Color(it.toInt()) } ?: baseColors.completedGreenContainer
    }

    fun resolvedActiveColor(): Color = if (colorScope == ColorEditScope.GLOBAL) {
        resolvedGlobalColor(selectedGlobalColor)
    } else {
        val anchorKey = selectedColorBoxes.firstOrNull() ?: UiElementKey.GROUP_CARDS
        val style = customization.styleFor(anchorKey)
        val override = if (selectedBoxColorProp == BoxColorProperty.BACKGROUND) style.bgColor else style.textColor
        override?.let { Color(it.toInt()) } ?: defaultColorForBox(anchorKey, selectedBoxColorProp)
    }

    fun defaultActiveColor(): Color = if (colorScope == ColorEditScope.GLOBAL) {
        defaultColorForGlobal(selectedGlobalColor)
    } else {
        val anchorKey = selectedColorBoxes.firstOrNull() ?: UiElementKey.GROUP_CARDS
        defaultColorForBox(anchorKey, selectedBoxColorProp)
    }

    fun isActiveColorCustom(): Boolean = if (colorScope == ColorEditScope.GLOBAL) {
        when (selectedGlobalColor) {
            GlobalColorSlot.PRIMARY_BG -> customization.primaryBgColor != modeDefaultProfile.primaryBgColor
            GlobalColorSlot.SECONDARY_BG -> customization.secondaryBgColor != modeDefaultProfile.secondaryBgColor
            GlobalColorSlot.TERTIARY_BG -> customization.tertiaryBgColor != modeDefaultProfile.tertiaryBgColor
            GlobalColorSlot.PRIMARY_TEXT -> customization.primaryTextColor != modeDefaultProfile.primaryTextColor
            GlobalColorSlot.SECONDARY_TEXT -> customization.secondaryTextColor != modeDefaultProfile.secondaryTextColor
            GlobalColorSlot.COMPLETED_RING -> customization.completedAccentColor != modeDefaultProfile.completedAccentColor
            GlobalColorSlot.COMPLETED_BOX -> customization.completedBoxColor != modeDefaultProfile.completedBoxColor
        }
    } else {
        selectedColorBoxes.any { key ->
            val st = customization.styleFor(key)
            val defSt = modeDefaultProfile.styleFor(key)
            if (selectedBoxColorProp == BoxColorProperty.BACKGROUND) st.bgColor != defSt.bgColor
            else st.textColor != defSt.textColor
        }
    }

    fun resetActiveColorToDefault() {
        val updated = if (colorScope == ColorEditScope.GLOBAL) {
            val defLong = defaultColorLongForGlobal(selectedGlobalColor)
            when (selectedGlobalColor) {
                GlobalColorSlot.PRIMARY_BG -> customization.copy(primaryBgColor = defLong)
                GlobalColorSlot.SECONDARY_BG -> customization.copy(secondaryBgColor = defLong)
                GlobalColorSlot.TERTIARY_BG -> customization.copy(tertiaryBgColor = defLong)
                GlobalColorSlot.PRIMARY_TEXT -> customization.copy(primaryTextColor = defLong)
                GlobalColorSlot.SECONDARY_TEXT -> customization.copy(secondaryTextColor = defLong)
                GlobalColorSlot.COMPLETED_RING -> customization.copy(completedAccentColor = defLong)
                GlobalColorSlot.COMPLETED_BOX -> customization.copy(completedBoxColor = defLong)
            }
        } else {
            val targets = selectedColorBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
            var next = customization
            targets.forEach { key ->
                val defBox = modeDefaultProfile.styleFor(key)
                next = next.updateElement(key) { style ->
                    if (selectedBoxColorProp == BoxColorProperty.BACKGROUND) {
                        style.copy(bgColor = defBox.bgColor)
                    } else {
                        style.copy(textColor = defBox.textColor)
                    }
                }
            }
            next
        }
        onUpdateCustomization(updated)
    }

    val initialHsl = remember { colorToHsl(resolvedActiveColor()) }
    var hue by remember { mutableFloatStateOf(initialHsl[0]) }
    var sat by remember { mutableFloatStateOf(initialHsl[1]) }
    var light by remember { mutableFloatStateOf(initialHsl[2]) }

    fun syncSlidersToColor(target: Color) {
        val hsl = colorToHsl(target)
        hue = hsl[0]
        sat = hsl[1]
        light = hsl[2]
    }

    LaunchedEffect(
        colorScope,
        selectedGlobalColor,
        selectedColorBoxes,
        selectedBoxColorProp,
        editingDarkMode,
        secondaryTone,
        customization
    ) {
        syncSlidersToColor(resolvedActiveColor())
    }

    fun applyColorToActiveTarget(colorLong: Long?) {
        val updated = if (colorScope == ColorEditScope.GLOBAL) {
            when (selectedGlobalColor) {
                GlobalColorSlot.PRIMARY_BG -> customization.copy(primaryBgColor = colorLong)
                GlobalColorSlot.SECONDARY_BG -> customization.copy(secondaryBgColor = colorLong)
                GlobalColorSlot.TERTIARY_BG -> customization.copy(tertiaryBgColor = colorLong)
                GlobalColorSlot.PRIMARY_TEXT -> customization.copy(primaryTextColor = colorLong)
                GlobalColorSlot.SECONDARY_TEXT -> customization.copy(secondaryTextColor = colorLong)
                GlobalColorSlot.COMPLETED_RING -> customization.copy(completedAccentColor = colorLong)
                GlobalColorSlot.COMPLETED_BOX -> customization.copy(completedBoxColor = colorLong)
            }
        } else {
            val targets = selectedColorBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
            customization.updateElements(targets) { style ->
                if (selectedBoxColorProp == BoxColorProperty.BACKGROUND) {
                    style.copy(bgColor = colorLong)
                } else {
                    style.copy(textColor = colorLong)
                }
            }
        }
        onUpdateCustomization(updated)
    }

    val panelBg = if (extendedColors.isDark) Color(0xF6131518) else Color(0xF8FFFFFF)
    val panelSurface = if (extendedColors.isDark) Color(0xFF21242A) else Color(0xFFF2F3F6)
    val panelInk = if (extendedColors.isDark) Color(0xFFF6F7F9) else Color(0xFF141518)
    val panelMuted = if (extendedColors.isDark) Color(0xFFA2A8B3) else Color(0xFF5F646F)
    val chipActiveBg = if (extendedColors.isDark) Color(0xFFF6F7F9) else Color(0xFF141518)
    val chipActiveInk = if (extendedColors.isDark) Color(0xFF141518) else Color(0xFFFFFFFF)

    // Summary label of what the user is currently editing
    val allLabel = stringResource(R.string.customizer_pos_all)
    val activeSummaryText = when (activeTab) {
        CustomizerTab.COLORS -> {
            if (colorScope == ColorEditScope.GLOBAL) {
                val hex = colorLongToHex(resolvedActiveColor().toArgb().toLong() and 0xFFFFFFFFL)
                "${globalColorLabel(selectedGlobalColor)} · $hex"
            } else {
                val targets = selectedColorBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
                val names = if (targets.size == ColorCustomizableElements.size) {
                    allLabel
                } else {
                    targets.map { elementLabel(it) }.joinToString(", ")
                }
                val propName = stringResource(
                    if (selectedBoxColorProp == BoxColorProperty.BACKGROUND) R.string.customizer_box_prop_bg
                    else R.string.customizer_box_prop_text
                )
                "$names · $propName"
            }
        }
        CustomizerTab.BOXES -> {
            val targets = selectedGeometryBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
            if (targets.size == UiElementKey.entries.size) allLabel
            else targets.map { elementLabel(it) }.joinToString(", ")
        }
        CustomizerTab.TEXT -> {
            val targets = selectedTextBoxes.ifEmpty { UiElementKey.entries.toSet() }
            val boxNames = if (targets.size == UiElementKey.entries.size) allLabel
            else targets.map { elementLabel(it) }.joinToString(", ")
            val layerName = stringResource(
                if (selectedTextLayer == TextLayerTarget.PRIMARY) R.string.customizer_text_layer_primary
                else R.string.customizer_text_layer_secondary
            )
            "$boxNames · $layerName"
        }
        CustomizerTab.POSITIONS -> {
            val targets = selectedPositionBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
            if (targets.size == UiElementKey.entries.size) allLabel
            else targets.map { elementLabel(it) }.joinToString(", ")
        }
        CustomizerTab.BLUR -> stringResource(R.string.customizer_blur_summary)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("ui_customizer_panel"),
        shape = RoundedCornerShape(30.dp),
        color = panelBg,
        shadowElevation = 18.dp,
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = panelInk.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // ================= TOP HEADER BAR =================
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            OkudumHaptics.softTap(view)
                            isCollapsed = !isCollapsed
                        },
                        modifier = Modifier.testTag("customizer_collapse_button")
                    ) {
                        Icon(
                            imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(
                                if (isCollapsed) R.string.cd_expand_customizer else R.string.cd_collapse_customizer
                            ),
                            tint = panelInk
                        )
                    }
                    Text(
                        text = stringResource(R.string.customizer_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        ),
                        color = panelInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = {
                            OkudumHaptics.softTap(view)
                            onShareCustomization()
                        },
                        modifier = Modifier.testTag("customizer_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share_customization),
                            tint = panelInk,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(panelSurface)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                onResetAll()
                                syncSlidersToColor(defaultActiveColor())
                            }
                            .padding(horizontal = 10.dp)
                            .testTag("customizer_reset_all_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = panelMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.customizer_reset_all),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = panelMuted
                        )
                    }

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(36.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(chipActiveBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.calendarArrivalLock(view)
                                onClose()
                            }
                            .padding(horizontal = 14.dp)
                            .testTag("customizer_done_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = chipActiveInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.customizer_done),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = chipActiveInk
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !isCollapsed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 410.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // ================= LIGHT / DARK MODE PROFILE SWITCHER =================
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(percent = 50))
                            .background(panelSurface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModeProfilePill(
                            label = stringResource(R.string.customizer_mode_light),
                            icon = Icons.Outlined.LightMode,
                            selected = !editingDarkMode,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                if (editingDarkMode) {
                                    OkudumHaptics.wheelTick(view)
                                    onToggleEditingMode(false)
                                }
                            },
                            testTag = "customizer_mode_light",
                            modifier = Modifier.weight(1f)
                        )
                        ModeProfilePill(
                            label = stringResource(R.string.customizer_mode_dark),
                            icon = Icons.Outlined.DarkMode,
                            selected = editingDarkMode,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                if (!editingDarkMode) {
                                    OkudumHaptics.wheelTick(view)
                                    onToggleEditingMode(true)
                                }
                            },
                            testTag = "customizer_mode_dark",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // ================= 5-TAB SEGMENT SWITCHER =================
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(percent = 50))
                            .background(panelSurface)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        CustomizerTabPill(
                            label = stringResource(R.string.customizer_tab_colors),
                            selected = activeTab == CustomizerTab.COLORS,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                OkudumHaptics.wheelTick(view)
                                activeTab = CustomizerTab.COLORS
                            },
                            testTag = "customizer_tab_colors",
                            modifier = Modifier.weight(1f)
                        )
                        CustomizerTabPill(
                            label = stringResource(R.string.customizer_tab_boxes),
                            selected = activeTab == CustomizerTab.BOXES,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                OkudumHaptics.wheelTick(view)
                                activeTab = CustomizerTab.BOXES
                            },
                            testTag = "customizer_tab_boxes",
                            modifier = Modifier.weight(1f)
                        )
                        CustomizerTabPill(
                            label = stringResource(R.string.customizer_tab_text),
                            selected = activeTab == CustomizerTab.TEXT,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                OkudumHaptics.wheelTick(view)
                                activeTab = CustomizerTab.TEXT
                            },
                            testTag = "customizer_tab_text",
                            modifier = Modifier.weight(1f)
                        )
                        CustomizerTabPill(
                            label = stringResource(R.string.customizer_tab_positions),
                            selected = activeTab == CustomizerTab.POSITIONS,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                OkudumHaptics.wheelTick(view)
                                activeTab = CustomizerTab.POSITIONS
                            },
                            testTag = "customizer_tab_positions",
                            modifier = Modifier.weight(1f)
                        )
                        CustomizerTabPill(
                            label = stringResource(R.string.customizer_tab_blur),
                            selected = activeTab == CustomizerTab.BLUR,
                            activeBg = chipActiveBg,
                            activeInk = chipActiveInk,
                            inactiveInk = panelMuted,
                            onClick = {
                                OkudumHaptics.wheelTick(view)
                                activeTab = CustomizerTab.BLUR
                            },
                            testTag = "customizer_tab_blur",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // ================= ACTIVE SELECTION SUMMARY BANNER =================
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(panelSurface)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeTab == CustomizerTab.COLORS) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(resolvedActiveColor())
                                    .border(1.dp, panelInk.copy(alpha = 0.25f), CircleShape)
                            )
                        }
                        Text(
                            text = stringResource(R.string.customizer_active_editing, activeSummaryText),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = panelInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // ================= TAB CONTENT =================
                    when (activeTab) {
                        CustomizerTab.COLORS -> {
                            // Clean 2-Scope Toggle: Genel Tema vs Kutu Bazlı
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(panelSurface)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CustomizerTabPill(
                                    label = stringResource(R.string.customizer_scope_global),
                                    selected = colorScope == ColorEditScope.GLOBAL,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveInk = panelMuted,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        colorScope = ColorEditScope.GLOBAL
                                    },
                                    testTag = "customizer_scope_global",
                                    modifier = Modifier.weight(1f)
                                )
                                CustomizerTabPill(
                                    label = stringResource(R.string.customizer_scope_per_box),
                                    selected = colorScope == ColorEditScope.PER_BOX,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveInk = panelMuted,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        colorScope = ColorEditScope.PER_BOX
                                    },
                                    testTag = "customizer_scope_per_box",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Text(
                                text = stringResource(
                                    if (colorScope == ColorEditScope.GLOBAL) R.string.customizer_colors_guide_global
                                    else R.string.customizer_colors_guide_box
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = panelMuted,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )

                            if (colorScope == ColorEditScope.GLOBAL) {
                                // Clean 2-column grid of all 7 Global Theme Color Slots
                                val globalSlots = GlobalColorSlot.entries
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    globalSlots.chunked(2).forEach { pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            pair.forEach { slot ->
                                                ColorTargetChip(
                                                    label = globalColorLabel(slot),
                                                    swatchColor = resolvedGlobalColor(slot),
                                                    selected = selectedGlobalColor == slot,
                                                    activeBg = chipActiveBg,
                                                    activeInk = chipActiveInk,
                                                    inactiveBg = panelSurface,
                                                    inactiveInk = panelInk,
                                                    onClick = {
                                                        OkudumHaptics.wheelTick(view)
                                                        selectedGlobalColor = slot
                                                    },
                                                    testTag = "customizer_global_${slot.name.lowercase()}",
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Per-box color selection chips (Tümü + 5 boxes, excluding monochrome Okudum)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val allColorBoxesSelected =
                                        selectedColorBoxes.size == ColorCustomizableElements.size
                                    ElementTargetChip(
                                        label = allLabel,
                                        selected = allColorBoxesSelected,
                                        activeBg = chipActiveBg,
                                        activeInk = chipActiveInk,
                                        inactiveBg = panelSurface,
                                        inactiveInk = panelInk,
                                        onClick = {
                                            OkudumHaptics.wheelTick(view)
                                            selectedColorBoxes = if (allColorBoxesSelected) {
                                                setOf(UiElementKey.GROUP_CARDS)
                                            } else {
                                                ColorCustomizableElements.toSet()
                                            }
                                        },
                                        testTag = "customizer_color_box_all"
                                    )
                                    ColorCustomizableElements.forEach { key ->
                                        val isSelected = key in selectedColorBoxes
                                        ElementTargetChip(
                                            label = elementLabel(key),
                                            selected = isSelected,
                                            activeBg = chipActiveBg,
                                            activeInk = chipActiveInk,
                                            inactiveBg = panelSurface,
                                            inactiveInk = panelInk,
                                            onClick = {
                                                OkudumHaptics.wheelTick(view)
                                                selectedColorBoxes = if (isSelected && selectedColorBoxes.size > 1) {
                                                    selectedColorBoxes - key
                                                } else if (isSelected) {
                                                    selectedColorBoxes
                                                } else {
                                                    selectedColorBoxes + key
                                                }
                                            },
                                            testTag = "customizer_color_box_${key.name.lowercase()}"
                                        )
                                    }
                                }

                                // Background vs Text property switcher
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CustomizerTabPill(
                                        label = stringResource(R.string.customizer_box_prop_bg),
                                        selected = selectedBoxColorProp == BoxColorProperty.BACKGROUND,
                                        activeBg = chipActiveBg,
                                        activeInk = chipActiveInk,
                                        inactiveInk = panelMuted,
                                        onClick = {
                                            OkudumHaptics.wheelTick(view)
                                            selectedBoxColorProp = BoxColorProperty.BACKGROUND
                                        },
                                        testTag = "customizer_box_prop_bg",
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(panelSurface)
                                    )
                                    CustomizerTabPill(
                                        label = stringResource(R.string.customizer_box_prop_text),
                                        selected = selectedBoxColorProp == BoxColorProperty.TEXT,
                                        activeBg = chipActiveBg,
                                        activeInk = chipActiveInk,
                                        inactiveInk = panelMuted,
                                        onClick = {
                                            OkudumHaptics.wheelTick(view)
                                            selectedBoxColorProp = BoxColorProperty.TEXT
                                        },
                                        testTag = "customizer_box_prop_text",
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(percent = 50))
                                            .background(panelSurface)
                                    )
                                }
                            }

                            // HSL Color Spectrum Controls Card
                            val activeColor = resolvedActiveColor()
                            val activeDefaultColor = defaultActiveColor()
                            val defaultHsl = remember(activeDefaultColor) { colorToHsl(activeDefaultColor) }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(panelSurface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Current Color Preview + Reset Color Pill
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(activeColor)
                                                .border(1.dp, panelInk.copy(alpha = 0.22f), CircleShape)
                                        )
                                        Text(
                                            text = colorLongToHex(activeColor.toArgb().toLong() and 0xFFFFFFFFL),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = panelInk
                                        )
                                    }

                                    if (isActiveColorCustom()) {
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(percent = 50))
                                                .background(panelBg)
                                                .clickable(role = Role.Button) {
                                                    OkudumHaptics.softTap(view)
                                                    resetActiveColorToDefault()
                                                    syncSlidersToColor(activeDefaultColor)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                                .testTag("customizer_reset_color_button"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = stringResource(R.string.customizer_reset_color),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = panelMuted
                                            )
                                        }
                                    }
                                }

                                // 1. Hue Spectrum Bar (0..360°)
                                SpectrumSliderRow(
                                    label = stringResource(R.string.customizer_slider_hue),
                                    valueText = "${hue.roundToInt()}°",
                                    fraction = (hue / 360f).coerceIn(0f, 1f),
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFFF0000),
                                            Color(0xFFFFFF00),
                                            Color(0xFF00FF00),
                                            Color(0xFF00FFFF),
                                            Color(0xFF0000FF),
                                            Color(0xFFFF00FF),
                                            Color(0xFFFF0000)
                                        )
                                    ),
                                    thumbColor = Color(hslToColorLong(hue, 1f, 0.5f).toInt()),
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    onFractionChanged = { f ->
                                        hue = (f * 360f).coerceIn(0f, 360f)
                                        applyColorToActiveTarget(hslToColorLong(hue, sat, light))
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        hue = defaultHsl[0]
                                        val defSatDiff = kotlin.math.abs(sat - defaultHsl[1])
                                        val defLightDiff = kotlin.math.abs(light - defaultHsl[2])
                                        if (defSatDiff < 0.02f && defLightDiff < 0.02f) {
                                            resetActiveColorToDefault()
                                        } else {
                                            applyColorToActiveTarget(hslToColorLong(hue, sat, light))
                                        }
                                    },
                                    testTag = "customizer_hue_slider"
                                )

                                // 2. Saturation Spectrum Bar (0..100%)
                                SpectrumSliderRow(
                                    label = stringResource(R.string.customizer_slider_saturation),
                                    valueText = "%${(sat * 100f).roundToInt()}",
                                    fraction = sat.coerceIn(0f, 1f),
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color(hslToColorLong(hue, 0f, light).toInt()),
                                            Color(hslToColorLong(hue, 1f, light).toInt())
                                        )
                                    ),
                                    thumbColor = Color(hslToColorLong(hue, sat, light).toInt()),
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    onFractionChanged = { f ->
                                        sat = f.coerceIn(0f, 1f)
                                        applyColorToActiveTarget(hslToColorLong(hue, sat, light))
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        sat = defaultHsl[1]
                                        val defHueDiff = kotlin.math.abs(hue - defaultHsl[0])
                                        val defLightDiff = kotlin.math.abs(light - defaultHsl[2])
                                        if (defHueDiff < 2f && defLightDiff < 0.02f) {
                                            resetActiveColorToDefault()
                                        } else {
                                            applyColorToActiveTarget(hslToColorLong(hue, sat, light))
                                        }
                                    },
                                    testTag = "customizer_sat_slider"
                                )

                                // 3. Lightness Spectrum Bar (0..100%)
                                SpectrumSliderRow(
                                    label = stringResource(R.string.customizer_slider_lightness),
                                    valueText = "%${(light * 100f).roundToInt()}",
                                    fraction = light.coerceIn(0f, 1f),
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF000000),
                                            Color(hslToColorLong(hue, sat, 0.5f).toInt()),
                                            Color(0xFFFFFFFF)
                                        )
                                    ),
                                    thumbColor = Color(hslToColorLong(hue, sat, light).toInt()),
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    onFractionChanged = { f ->
                                        light = f.coerceIn(0f, 1f)
                                        applyColorToActiveTarget(hslToColorLong(hue, sat, light))
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        light = defaultHsl[2]
                                        val defHueDiff = kotlin.math.abs(hue - defaultHsl[0])
                                        val defSatDiff = kotlin.math.abs(sat - defaultHsl[1])
                                        if (defHueDiff < 2f && defSatDiff < 0.02f) {
                                            resetActiveColorToDefault()
                                        } else {
                                            applyColorToActiveTarget(hslToColorLong(hue, sat, light))
                                        }
                                    },
                                    testTag = "customizer_light_slider"
                                )
                            }
                        }

                        CustomizerTab.BOXES -> {
                            val activeTargets = selectedGeometryBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
                            val allGeomSelected = activeTargets.size == UiElementKey.entries.size
                            val anchorStyle = customization.styleFor(activeTargets.first())

                            Text(
                                text = stringResource(R.string.customizer_boxes_guide),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = panelMuted,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )

                            // Multi-select Box Chips (Tümü, Başlık, Bilgi, Takvim, Gruplar, Kişiler, Okudum)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ElementTargetChip(
                                    label = allLabel,
                                    selected = allGeomSelected,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveBg = panelSurface,
                                    inactiveInk = panelInk,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        selectedGeometryBoxes = if (allGeomSelected) {
                                            setOf(UiElementKey.GROUP_CARDS)
                                        } else {
                                            UiElementKey.entries.toSet()
                                        }
                                    },
                                    testTag = "customizer_geom_all"
                                )
                                UiElementKey.entries.forEach { key ->
                                    val isSelected = key in activeTargets
                                    ElementTargetChip(
                                        label = elementLabel(key),
                                        selected = isSelected,
                                        activeBg = chipActiveBg,
                                        activeInk = chipActiveInk,
                                        inactiveBg = panelSurface,
                                        inactiveInk = panelInk,
                                        onClick = {
                                            OkudumHaptics.wheelTick(view)
                                            selectedGeometryBoxes = if (isSelected && activeTargets.size > 1) {
                                                activeTargets - key
                                            } else if (isSelected) {
                                                activeTargets
                                            } else {
                                                activeTargets + key
                                            }
                                        },
                                        testTag = "customizer_geom_${key.name.lowercase()}"
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(panelSurface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Width: 50% .. 130% (allows >100%!)
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_box_width),
                                    valueText = "%${anchorStyle.widthPercent.roundToInt()}",
                                    value = anchorStyle.widthPercent.coerceIn(50f, 130f),
                                    valueRange = 50f..130f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.updateElements(activeTargets) {
                                                it.copy(widthPercent = v.roundToInt().toFloat())
                                            }
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        var next = customization
                                        activeTargets.forEach { key ->
                                            val defW = modeDefaultProfile.styleFor(key).widthPercent
                                            next = next.updateElement(key) { it.copy(widthPercent = defW) }
                                        }
                                        onUpdateCustomization(next)
                                    },
                                    testTag = "customizer_width_slider"
                                )

                                // Height: 60% .. 180% (allows >100%!)
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_box_height),
                                    valueText = "%${anchorStyle.heightScale.roundToInt()}",
                                    value = anchorStyle.heightScale.coerceIn(60f, 180f),
                                    valueRange = 60f..180f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.updateElements(activeTargets) {
                                                it.copy(heightScale = v.roundToInt().toFloat())
                                            }
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        var next = customization
                                        activeTargets.forEach { key ->
                                            val defH = modeDefaultProfile.styleFor(key).heightScale
                                            next = next.updateElement(key) { it.copy(heightScale = defH) }
                                        }
                                        onUpdateCustomization(next)
                                    },
                                    testTag = "customizer_height_slider"
                                )

                                // Corner Radius: 0 dp .. 48 dp
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_corner_radius),
                                    valueText = "${anchorStyle.cornerRadiusDp.roundToInt()} dp",
                                    value = anchorStyle.cornerRadiusDp.coerceIn(0f, 48f),
                                    valueRange = 0f..48f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.updateElements(activeTargets) {
                                                it.copy(cornerRadiusDp = v.roundToInt().toFloat())
                                            }
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        var next = customization
                                        activeTargets.forEach { key ->
                                            val defR = modeDefaultProfile.styleFor(key).cornerRadiusDp
                                            next = next.updateElement(key) { it.copy(cornerRadiusDp = defR) }
                                        }
                                        onUpdateCustomization(next)
                                    },
                                    testTag = "customizer_corner_slider"
                                )

                                // Calendar Ring Size: 70% .. 140%
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_calendar_ring),
                                    valueText = "%${customization.safeCalendarRingScale.roundToInt()}",
                                    value = customization.safeCalendarRingScale,
                                    valueRange = 70f..140f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.copy(calendarRingScale = v.roundToInt().toFloat())
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        onUpdateCustomization(
                                            customization.copy(
                                                calendarRingScale = modeDefaultProfile.calendarRingScale
                                            )
                                        )
                                    },
                                    testTag = "customizer_calendar_ring_slider"
                                )

                                // Calendar Weekday Letter-to-Date Gap: -2 dp .. 26 dp (default 15 dp; letters move, numbers stay fixed)
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_calendar_weekday_gap),
                                    valueText = "${customization.safeCalendarWeekdayGapDp.roundToInt()} dp",
                                    value = customization.safeCalendarWeekdayGapDp,
                                    valueRange = -2f..26f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.copy(calendarWeekdayGapDp = v.roundToInt().toFloat())
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        onUpdateCustomization(
                                            customization.copy(
                                                calendarWeekdayGapDp = modeDefaultProfile.calendarWeekdayGapDp
                                            )
                                        )
                                    },
                                    testTag = "customizer_calendar_weekday_gap_slider"
                                )
                            }
                        }

                        CustomizerTab.TEXT -> {
                            val activeTargets = selectedTextBoxes.ifEmpty { UiElementKey.entries.toSet() }
                            val allTextSelected = activeTargets.size == UiElementKey.entries.size
                            val anchorStyle = customization.styleFor(activeTargets.first())
                            val anchorLayer = if (selectedTextLayer == TextLayerTarget.PRIMARY) {
                                anchorStyle.primaryText
                            } else {
                                anchorStyle.secondaryText
                            }

                            fun updateActiveLayer(transform: (ElementTextLayerStyle) -> ElementTextLayerStyle) {
                                onUpdateCustomization(
                                    customization.updateElements(activeTargets) { box ->
                                        if (selectedTextLayer == TextLayerTarget.PRIMARY) {
                                            box.copy(primaryText = transform(box.primaryText))
                                        } else {
                                            box.copy(secondaryText = transform(box.secondaryText))
                                        }
                                    }
                                )
                            }

                            Text(
                                text = stringResource(R.string.customizer_text_guide),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = panelMuted,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )

                            // Box target multi-select row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ElementTargetChip(
                                    label = allLabel,
                                    selected = allTextSelected,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveBg = panelSurface,
                                    inactiveInk = panelInk,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        selectedTextBoxes = if (allTextSelected) {
                                            setOf(UiElementKey.GROUP_CARDS)
                                        } else {
                                            UiElementKey.entries.toSet()
                                        }
                                    },
                                    testTag = "customizer_text_all"
                                )
                                UiElementKey.entries.forEach { key ->
                                    val isSelected = key in activeTargets
                                    ElementTargetChip(
                                        label = elementLabel(key),
                                        selected = isSelected,
                                        activeBg = chipActiveBg,
                                        activeInk = chipActiveInk,
                                        inactiveBg = panelSurface,
                                        inactiveInk = panelInk,
                                        onClick = {
                                            OkudumHaptics.wheelTick(view)
                                            selectedTextBoxes = if (isSelected && activeTargets.size > 1) {
                                                activeTargets - key
                                            } else if (isSelected) {
                                                activeTargets
                                            } else {
                                                activeTargets + key
                                            }
                                        },
                                        testTag = "customizer_text_${key.name.lowercase()}"
                                    )
                                }
                            }

                            // Primary vs Secondary text layer switcher
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(panelSurface)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                CustomizerTabPill(
                                    label = stringResource(R.string.customizer_text_layer_primary),
                                    selected = selectedTextLayer == TextLayerTarget.PRIMARY,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveInk = panelMuted,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        selectedTextLayer = TextLayerTarget.PRIMARY
                                    },
                                    testTag = "customizer_text_layer_primary",
                                    modifier = Modifier.weight(1f)
                                )
                                CustomizerTabPill(
                                    label = stringResource(R.string.customizer_text_layer_secondary),
                                    selected = selectedTextLayer == TextLayerTarget.SECONDARY,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveInk = panelMuted,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        selectedTextLayer = TextLayerTarget.SECONDARY
                                    },
                                    testTag = "customizer_text_layer_secondary",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(panelSurface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // 1. Text Size: 70% .. 145%
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_text_size),
                                    valueText = "%${anchorLayer.sizeScale.roundToInt()}",
                                    value = anchorLayer.sizeScale.coerceIn(70f, 145f),
                                    valueRange = 70f..145f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        updateActiveLayer { it.copy(sizeScale = v.roundToInt().toFloat()) }
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        updateActiveLayer { it.copy(sizeScale = 100f) }
                                    },
                                    testTag = "customizer_text_size_slider"
                                )

                                // 2. Font Weight: 200 .. 900
                                val displayWeight = if (anchorLayer.hasCustomWeight) {
                                    anchorLayer.safeWeight.toFloat()
                                } else {
                                    if (selectedTextLayer == TextLayerTarget.PRIMARY) 700f else 500f
                                }
                                val weightValueText = if (!anchorLayer.hasCustomWeight) {
                                    stringResource(R.string.customizer_weight_default)
                                } else {
                                    "${anchorLayer.safeWeight}"
                                }
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_text_weight),
                                    valueText = weightValueText,
                                    value = displayWeight.coerceIn(200f, 900f),
                                    valueRange = 200f..900f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        val snapped = (v / 25f).roundToInt() * 25f
                                        updateActiveLayer { it.copy(weight = snapped.coerceIn(200f, 900f)) }
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        updateActiveLayer { it.copy(weight = 0f) }
                                    },
                                    testTag = "customizer_text_weight_slider"
                                )

                                // 3. Smoothness / Serif Level: 0 (Pürüzsüz) .. 50 (Dengeli) .. 100 (Tırnaklı)
                                val srVal = anchorLayer.safeSerifSmoothness.roundToInt()
                                val serifLabel = when {
                                    srVal <= 30 -> "${stringResource(R.string.customizer_serif_smooth)} · $srVal"
                                    srVal >= 64 -> "${stringResource(R.string.customizer_serif_classic)} · $srVal"
                                    else -> "${stringResource(R.string.customizer_serif_balanced)} · $srVal"
                                }
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_text_serif),
                                    valueText = serifLabel,
                                    value = anchorLayer.safeSerifSmoothness,
                                    valueRange = 0f..100f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        updateActiveLayer { it.copy(serifSmoothness = v.roundToInt().toFloat()) }
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        updateActiveLayer { it.copy(serifSmoothness = 50f) }
                                    },
                                    testTag = "customizer_text_serif_slider"
                                )

                                // 4. Horizontal Position (Left / Right): -40 dp .. +40 dp
                                val signedX = anchorLayer.safeOffsetX.roundToInt()
                                val xText = if (signedX > 0) "+$signedX dp" else "$signedX dp"
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_text_offset_x),
                                    valueText = xText,
                                    value = anchorLayer.safeOffsetX,
                                    valueRange = -40f..40f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        updateActiveLayer { it.copy(offsetX = v.roundToInt().toFloat()) }
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        updateActiveLayer { it.copy(offsetX = 0f) }
                                    },
                                    testTag = "customizer_text_offset_x_slider"
                                )

                                // 5. Vertical Position (Up / Down): -24 dp .. +24 dp
                                val signedY = anchorLayer.safeOffsetY.roundToInt()
                                val yText = if (signedY > 0) "+$signedY dp" else "$signedY dp"
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_text_offset_y),
                                    valueText = yText,
                                    value = anchorLayer.safeOffsetY,
                                    valueRange = -24f..24f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        updateActiveLayer { it.copy(offsetY = v.roundToInt().toFloat()) }
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        updateActiveLayer { it.copy(offsetY = 0f) }
                                    },
                                    testTag = "customizer_text_offset_y_slider"
                                )
                            }
                        }

                        CustomizerTab.POSITIONS -> {
                            val activeTargets = selectedPositionBoxes.ifEmpty { setOf(UiElementKey.GROUP_CARDS) }
                            val allSelected = activeTargets.size == UiElementKey.entries.size
                            val anchorStyle = customization.styleFor(activeTargets.first())

                            Text(
                                text = stringResource(R.string.customizer_positions_guide),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = panelMuted,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )

                            // Multi-select Element Chips (Tümü, Başlık, Bilgi, Takvim, Gruplar, Kişiler, Okudum)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ElementTargetChip(
                                    label = allLabel,
                                    selected = allSelected,
                                    activeBg = chipActiveBg,
                                    activeInk = chipActiveInk,
                                    inactiveBg = panelSurface,
                                    inactiveInk = panelInk,
                                    onClick = {
                                        OkudumHaptics.wheelTick(view)
                                        selectedPositionBoxes = if (allSelected) {
                                            setOf(UiElementKey.GROUP_CARDS)
                                        } else {
                                            UiElementKey.entries.toSet()
                                        }
                                    },
                                    testTag = "customizer_pos_all"
                                )
                                UiElementKey.entries.forEach { key ->
                                    val isSelected = key in activeTargets
                                    ElementTargetChip(
                                        label = elementLabel(key),
                                        selected = isSelected,
                                        activeBg = chipActiveBg,
                                        activeInk = chipActiveInk,
                                        inactiveBg = panelSurface,
                                        inactiveInk = panelInk,
                                        onClick = {
                                            OkudumHaptics.wheelTick(view)
                                            selectedPositionBoxes = if (isSelected && activeTargets.size > 1) {
                                                activeTargets - key
                                            } else if (isSelected) {
                                                activeTargets
                                            } else {
                                                activeTargets + key
                                            }
                                        },
                                        testTag = "customizer_pos_${key.name.lowercase()}"
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(panelSurface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val signedY = anchorStyle.offsetY.roundToInt()
                                val yText = if (signedY > 0) "+$signedY dp" else "$signedY dp"
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_pos_slider_label),
                                    valueText = yText,
                                    value = anchorStyle.offsetY.coerceIn(-120f, 120f),
                                    valueRange = -120f..120f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.updateElements(activeTargets) {
                                                it.copy(offsetY = v.roundToInt().toFloat())
                                            }
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        var next = customization
                                        activeTargets.forEach { key ->
                                            val defY = modeDefaultProfile.styleFor(key).offsetY
                                            next = next.updateElement(key) { it.copy(offsetY = defY) }
                                        }
                                        onUpdateCustomization(next)
                                    },
                                    testTag = "customizer_pos_y_slider"
                                )

                                // Inter-box spacing (0 dp .. 36 dp)
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_spacing),
                                    valueText = "${anchorStyle.spacingDp.roundToInt()} dp",
                                    value = anchorStyle.spacingDp.coerceIn(0f, 36f),
                                    valueRange = 0f..36f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.updateElements(activeTargets) {
                                                it.copy(spacingDp = v.roundToInt().toFloat())
                                            }
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        var next = customization
                                        activeTargets.forEach { key ->
                                            val defSp = modeDefaultProfile.styleFor(key).spacingDp
                                            next = next.updateElement(key) { it.copy(spacingDp = defSp) }
                                        }
                                        onUpdateCustomization(next)
                                    },
                                    testTag = "customizer_spacing_slider"
                                )
                            }
                        }

                        CustomizerTab.BLUR -> {
                            Text(
                                text = stringResource(R.string.customizer_blur_guide),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = panelMuted,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(panelSurface)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Blur Length: 0 dp .. 60 dp (default 6 dp)
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_blur_length),
                                    valueText = "${customization.safeScrollBlurLengthDp.roundToInt()} dp",
                                    value = customization.safeScrollBlurLengthDp,
                                    valueRange = 0f..60f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.copy(scrollBlurLengthDp = v.roundToInt().toFloat())
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        onUpdateCustomization(
                                            customization.copy(
                                                scrollBlurLengthDp = modeDefaultProfile.scrollBlurLengthDp
                                            )
                                        )
                                    },
                                    testTag = "customizer_blur_length_slider"
                                )

                                // Blur Strength: 0 dp .. 28 dp (default 5 dp)
                                NumericSliderRow(
                                    label = stringResource(R.string.customizer_slider_blur_strength),
                                    valueText = "${customization.safeScrollBlurStrengthDp.roundToInt()} dp",
                                    value = customization.safeScrollBlurStrengthDp,
                                    valueRange = 0f..28f,
                                    inkColor = panelInk,
                                    mutedColor = panelMuted,
                                    accentColor = chipActiveBg,
                                    onValueChange = { v ->
                                        onUpdateCustomization(
                                            customization.copy(scrollBlurStrengthDp = v.roundToInt().toFloat())
                                        )
                                    },
                                    onResetSlider = {
                                        OkudumHaptics.softTap(view)
                                        onUpdateCustomization(
                                            customization.copy(
                                                scrollBlurStrengthDp = modeDefaultProfile.scrollBlurStrengthDp
                                            )
                                        )
                                    },
                                    testTag = "customizer_blur_strength_slider"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeProfilePill(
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
        label = "mode_pill_bg_$testTag"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) activeInk else inactiveInk,
        animationSpec = tween(160),
        label = "mode_pill_ink_$testTag"
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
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
private fun CustomizerTabPill(
    label: String,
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
        label = "tab_pill_bg_$testTag"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) activeInk else inactiveInk,
        animationSpec = tween(160),
        label = "tab_pill_ink_$testTag"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(34.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp
            ),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ColorTargetChip(
    label: String,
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
        animationSpec = tween(150),
        label = "color_chip_bg_$testTag"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) activeInk else inactiveInk,
        animationSpec = tween(150),
        label = "color_chip_ink_$testTag"
    )
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .border(
                    width = 1.dp,
                    color = if (swatchColor.luminance() > 0.72f) Color(0x44000000) else Color(0x44FFFFFF),
                    shape = CircleShape
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp
            ),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ElementTargetChip(
    label: String,
    selected: Boolean,
    activeBg: Color,
    activeInk: Color,
    inactiveBg: Color,
    inactiveInk: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bg by animateColorAsState(
        targetValue = if (selected) activeBg else inactiveBg,
        animationSpec = tween(150),
        label = "el_chip_bg_$testTag"
    )
    val ink by animateColorAsState(
        targetValue = if (selected) activeInk else inactiveInk,
        animationSpec = tween(150),
        label = "el_chip_ink_$testTag"
    )
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bg)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            ),
            color = ink,
            maxLines = 1
        )
    }
}

@Composable
private fun PerSliderResetButton(
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Rounded.RestartAlt,
            contentDescription = stringResource(R.string.cd_reset_slider),
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SpectrumSliderRow(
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
                        size = androidx.compose.ui.geometry.Size(size.width, trackHeight),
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
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = thumbColor,
                        radius = thumbRadius - 1.dp.toPx(),
                        center = thumbCenter
                    )
                }
            }

            PerSliderResetButton(
                tint = mutedColor,
                onClick = onResetSlider,
                testTag = "${testTag}_reset"
            )
        }
    }
}

@Composable
private fun NumericSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    inkColor: Color,
    mutedColor: Color,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    onResetSlider: () -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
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
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = mutedColor.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag(testTag)
            )
            PerSliderResetButton(
                tint = mutedColor,
                onClick = onResetSlider,
                testTag = "${testTag}_reset"
            )
        }
    }
}
