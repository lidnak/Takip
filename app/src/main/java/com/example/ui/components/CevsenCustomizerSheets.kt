package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.example.R
import com.example.data.local.CevsenBackgroundStyle
import com.example.data.local.CevsenReaderSettings
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlin.math.roundToInt

/**
 * Compact sheet opened from the Arabic "ب" button in the Cevşen top bar.
 * Keeps Arapça, Okunuş (transkript), and Meal neatly tucked out of the reading canvas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CevsenTextModesSheet(
    settings: CevsenReaderSettings,
    onUpdate: (CevsenReaderSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extendedColors.sheetContainer,
        scrimColor = extendedColors.switcherBackdrop,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .testTag("cevsen_text_modes_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.cevsen_text_modes_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = extendedColors.primaryText
                )
                Text(
                    text = stringResource(R.string.cevsen_text_modes_subtitle),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily
                    ),
                    color = extendedColors.mutedText
                )
            }

            CevsenModeToggleRow(
                title = stringResource(R.string.guide_mode_arabic),
                subtitle = stringResource(R.string.cevsen_mode_arabic_desc),
                checked = settings.showArabic,
                onCheckedChange = { next ->
                    if (next || settings.showTranslit || settings.showMeaning) {
                        OkudumHaptics.wheelTick(view)
                        onUpdate(settings.copy(showArabic = next))
                    }
                },
                testTag = "guide_toggle_arabic"
            )

            CevsenModeToggleRow(
                title = stringResource(R.string.guide_mode_translit),
                subtitle = stringResource(R.string.cevsen_mode_translit_desc),
                checked = settings.showTranslit,
                onCheckedChange = { next ->
                    if (next || settings.showArabic || settings.showMeaning) {
                        OkudumHaptics.wheelTick(view)
                        onUpdate(settings.copy(showTranslit = next))
                    }
                },
                testTag = "guide_toggle_translit"
            )

            CevsenModeToggleRow(
                title = stringResource(R.string.guide_mode_meaning),
                subtitle = stringResource(R.string.cevsen_mode_meaning_desc),
                checked = settings.showMeaning,
                onCheckedChange = { next ->
                    if (next || settings.showArabic || settings.showTranslit) {
                        OkudumHaptics.wheelTick(view)
                        onUpdate(settings.copy(showMeaning = next))
                    }
                },
                testTag = "guide_toggle_meaning"
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CevsenModeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val extendedColors = LocalOkudumColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(extendedColors.cardSurface)
            .clickable(role = Role.Switch) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.onCardPrimaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily
                ),
                color = extendedColors.onCardMutedText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = extendedColors.cardSurface,
                checkedTrackColor = extendedColors.onCardPrimaryText,
                uncheckedThumbColor = extendedColors.onCardMutedText,
                uncheckedTrackColor = extendedColors.onCardChipSurface
            )
        )
    }
}

/**
 * Minimalist Cevşen appearance customizer sheet: font size slider, authentic paper textures,
 * solid backgrounds, and custom HSL background color picker.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CevsenCustomizerSheet(
    settings: CevsenReaderSettings,
    appIsDark: Boolean,
    onUpdate: (CevsenReaderSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val panelSurface = extendedColors.cardSurface
    val panelInk = extendedColors.primaryText
    val panelMuted = extendedColors.mutedText
    val activeBg = extendedColors.buttonAccent

    val customColor = Color(settings.customBgColor.toInt())
    val initialHsl = remember {
        FloatArray(3).also { ColorUtils.colorToHSL(customColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsl[0]) }
    var sat by remember { mutableFloatStateOf(initialHsl[1]) }
    var light by remember { mutableFloatStateOf(initialHsl[2]) }

    LaunchedEffect(settings.customBgColor) {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(Color(settings.customBgColor.toInt()).toArgb(), hsl)
        hue = hsl[0]
        sat = hsl[1]
        light = hsl[2]
    }

    fun hslToLong(h: Float, s: Float, l: Float): Long {
        val argb = ColorUtils.HSLToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), l.coerceIn(0f, 1f)))
        return argb.toLong() and 0xFFFFFFFFL
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extendedColors.sheetContainer,
        scrimColor = extendedColors.switcherBackdrop,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .testTag("cevsen_customizer_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.cevsen_customizer_title),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = panelInk
                )
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(panelSurface)
                        .clickable(role = Role.Button) {
                            OkudumHaptics.softTap(view)
                            onUpdate(
                                CevsenReaderSettings(
                                    backgroundStyle = if (appIsDark) {
                                        CevsenBackgroundStyle.SOLID_PURE_BLACK
                                    } else {
                                        CevsenBackgroundStyle.SOLID_WHITE
                                    },
                                    customBgColor = if (appIsDark) 0xFF000000L else 0xFFFFFFFFL,
                                    fontScale = 1.20f,
                                    showArabic = settings.showArabic,
                                    showTranslit = settings.showTranslit,
                                    showMeaning = settings.showMeaning
                                )
                            )
                        }
                        .padding(horizontal = 12.dp)
                        .testTag("cevsen_reset_button"),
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
                        text = stringResource(R.string.cevsen_reset_reader),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = panelMuted
                    )
                }
            }

            // ================= 1. FONT SIZE =================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(panelSurface)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.cevsen_section_font_size),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = panelMuted
                    )
                    Text(
                        text = "%${(settings.fontScale * 100).roundToInt()}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = panelInk
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "A−",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = panelMuted
                    )
                    Slider(
                        value = settings.fontScale,
                        onValueChange = { onUpdate(settings.copy(fontScale = it)) },
                        valueRange = 0.78f..1.65f,
                        colors = SliderDefaults.colors(
                            thumbColor = activeBg,
                            activeTrackColor = activeBg,
                            inactiveTrackColor = panelMuted.copy(alpha = 0.24f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cevsen_font_scale_slider")
                    )
                    Text(
                        text = "A+",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = panelInk
                    )
                }
            }

            // ================= 2. PAPER TEXTURE BACKGROUNDS =================
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.cevsen_section_textures),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = panelMuted
                )

                val textures = remember { CevsenBackgroundStyle.entries.filter { it.isTexture } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    textures.forEach { bgStyle ->
                        val selected = settings.backgroundStyle == bgStyle
                        val baseCol = Color(bgStyle.baseColorHex.toInt())
                        val isDarkTex = baseCol.luminance() < 0.42f
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clickable(role = Role.RadioButton) {
                                    OkudumHaptics.wheelTick(view)
                                    onUpdate(settings.copy(backgroundStyle = bgStyle))
                                }
                                .testTag("cevsen_bg_${bgStyle.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 84.dp, height = 64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) panelInk else panelInk.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(18.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bgStyle.drawableRes != null) {
                                    Image(
                                        painter = painterResource(id = bgStyle.drawableRes),
                                        contentDescription = bgStyle.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(if (isDarkTex) Color.White else Color(0xFF15120F)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = if (isDarkTex) Color.Black else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = bgStyle.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (selected) panelInk else panelMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // ================= 3. SOLID & CUSTOM BACKGROUNDS =================
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.cevsen_section_solid_bg),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = panelMuted
                )

                val solids = remember { CevsenBackgroundStyle.entries.filter { !it.isTexture } }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    solids.forEach { bgStyle ->
                        val selected = settings.backgroundStyle == bgStyle
                        val swatchColor = if (bgStyle == CevsenBackgroundStyle.CUSTOM_COLOR) {
                            customColor
                        } else {
                            Color(bgStyle.baseColorHex.toInt())
                        }
                        val swatchIsDark = swatchColor.luminance() < 0.44f
                        Column(
                            modifier = Modifier
                                .clickable(role = Role.RadioButton) {
                                    OkudumHaptics.wheelTick(view)
                                    onUpdate(settings.copy(backgroundStyle = bgStyle))
                                }
                                .testTag("cevsen_bg_${bgStyle.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) panelInk else panelInk.copy(alpha = 0.22f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bgStyle == CevsenBackgroundStyle.CUSTOM_COLOR && !selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = if (swatchIsDark) Color.White else Color(0xFF15120F),
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = if (swatchIsDark) Color.White else Color(0xFF15120F),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = bgStyle.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 10.5.sp
                                ),
                                color = if (selected) panelInk else panelMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Inline HSL Custom Color Spectrum whenever "Özel Renk" is selected
                if (settings.backgroundStyle == CevsenBackgroundStyle.CUSTOM_COLOR) {
                    val hueBrush = remember {
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759),
                                Color(0xFF32ADE6), Color(0xFF007AFF), Color(0xFFAF52DE),
                                Color(0xFFFF2D55), Color(0xFFFF3B30)
                            )
                        )
                    }
                    val satBrush = remember(hue, light) {
                        Brush.horizontalGradient(
                            listOf(
                                Color(hslToLong(hue, 0f, light).toInt()),
                                Color(hslToLong(hue, 1f, light).toInt())
                            )
                        )
                    }
                    val lightBrush = remember(hue, sat) {
                        Brush.horizontalGradient(
                            listOf(
                                Color(hslToLong(hue, sat, 0.06f).toInt()),
                                Color(hslToLong(hue, sat, 0.50f).toInt()),
                                Color(hslToLong(hue, sat, 0.96f).toInt())
                            )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(panelSurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CevsenColorBar(
                            label = stringResource(R.string.customizer_slider_hue),
                            fraction = (hue / 360f).coerceIn(0f, 1f),
                            brush = hueBrush,
                            thumbColor = customColor,
                            mutedColor = panelMuted,
                            onChange = { f ->
                                hue = f * 360f
                                onUpdate(settings.copy(customBgColor = hslToLong(hue, sat, light)))
                            }
                        )
                        CevsenColorBar(
                            label = stringResource(R.string.customizer_slider_saturation),
                            fraction = sat.coerceIn(0f, 1f),
                            brush = satBrush,
                            thumbColor = customColor,
                            mutedColor = panelMuted,
                            onChange = { f ->
                                sat = f
                                onUpdate(settings.copy(customBgColor = hslToLong(hue, sat, light)))
                            }
                        )
                        CevsenColorBar(
                            label = stringResource(R.string.customizer_slider_lightness),
                            fraction = ((light - 0.06f) / 0.90f).coerceIn(0f, 1f),
                            brush = lightBrush,
                            thumbColor = customColor,
                            mutedColor = panelMuted,
                            onChange = { f ->
                                light = 0.06f + f * 0.90f
                                onUpdate(settings.copy(customBgColor = hslToLong(hue, sat, light)))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CevsenColorBar(
    label: String,
    fraction: Float,
    brush: Brush,
    thumbColor: Color,
    mutedColor: Color,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = mutedColor
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .pointerInput(brush) {
                    detectTapGestures { offset ->
                        onChange((offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(brush) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        onChange((change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val trackH = 12.dp.toPx()
                val top = (size.height - trackH) / 2f
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(0f, top),
                    size = Size(size.width, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                )
                val thumbR = 9.dp.toPx()
                val cx = fraction.coerceIn(0f, 1f) * (size.width - thumbR * 2f) + thumbR
                drawCircle(color = Color.White, radius = thumbR + 2.dp.toPx(), center = Offset(cx, size.height / 2f))
                drawCircle(
                    color = Color(0x33000000),
                    radius = thumbR + 2.dp.toPx(),
                    center = Offset(cx, size.height / 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(color = thumbColor, radius = thumbR - 1.dp.toPx(), center = Offset(cx, size.height / 2f))
            }
        }
    }
}
