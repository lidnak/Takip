package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SecondarySurfaceTone
import com.example.data.local.ThemeMode
import com.example.data.local.ThemeSettings
import com.example.ui.theme.GradientDarkCenter
import com.example.ui.theme.GradientDarkEdgeBottom
import com.example.ui.theme.GradientDarkEdgeTop
import com.example.ui.theme.GradientLightCenter
import com.example.ui.theme.GradientLightEdgeBottom
import com.example.ui.theme.GradientLightEdgeTop
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OnMonochromeCardPrimaryDark
import com.example.ui.theme.OnMonochromeCardPrimaryLight
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.PrimaryInkDark
import com.example.ui.theme.PrimaryInkLight
import com.example.ui.theme.SecondaryMintDark
import com.example.ui.theme.SecondaryMintLight
import com.example.ui.theme.SecondaryMonochromeDark
import com.example.ui.theme.SecondaryMonochromeLight
import com.example.ui.theme.SecondaryRoseDark
import com.example.ui.theme.SecondaryRoseLight
import com.example.ui.theme.SecondarySkyDark
import com.example.ui.theme.SecondarySkyLight
import com.example.ui.util.OkudumHaptics

/**
 * Minimalist Material 3 Settings bottom sheet with Appearance controls (Theme Mode: System/Light/Dark,
 * Secondary Surface Color picker: Off/Inverted Monochrome, Rose, Mint, Sky & dark equivalents) and Account actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    themeSettings: ThemeSettings,
    isSignedIn: Boolean,
    userDisplayName: String,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSecondaryTone: (SecondarySurfaceTone) -> Unit,
    onToggleGradient: (Boolean) -> Unit,
    onOpenUiCustomizer: () -> Unit,
    onOpenWidgetSettings: () -> Unit,
    onShareCustomization: () -> Unit,
    onResetUiCustomization: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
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
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(extendedColors.primaryText.copy(alpha = 0.18f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .testTag("settings_sheet")
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.primaryText
            )

            Spacer(modifier = Modifier.height(22.dp))

            // ================= APPEARANCE SECTION =================
            Text(
                text = stringResource(R.string.settings_appearance_section),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = extendedColors.mutedText,
                letterSpacing = 0.9.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.settings_theme_mode_label),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.primaryText
            )

            Spacer(modifier = Modifier.height(10.dp))

            ThemeModeSegmentedToggle(
                selectedMode = themeSettings.themeMode,
                onSelectMode = { mode ->
                    if (mode != themeSettings.themeMode) {
                        OkudumHaptics.wheelTick(view)
                        onSelectThemeMode(mode)
                    }
                }
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.settings_secondary_color_label),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.primaryText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.settings_secondary_color_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = extendedColors.mutedText
            )

            Spacer(modifier = Modifier.height(12.dp))

            SecondaryColorPickerRow(
                selectedTone = themeSettings.secondaryTone,
                isDark = extendedColors.isDark,
                onSelectTone = { tone ->
                    if (tone != themeSettings.secondaryTone) {
                        OkudumHaptics.wheelTick(view)
                        onSelectSecondaryTone(tone)
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            GradientBackgroundToggleRow(
                enabled = themeSettings.gradientEnabled,
                isDark = extendedColors.isDark,
                onToggle = { next ->
                    OkudumHaptics.wheelTick(view)
                    onToggleGradient(next)
                }
            )

            Spacer(modifier = Modifier.height(22.dp))
            HorizontalDivider(color = extendedColors.switcherDivider)
            Spacer(modifier = Modifier.height(18.dp))

            // ================= ACCOUNT SECTION =================
            Text(
                text = stringResource(R.string.settings_account_section),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = extendedColors.mutedText,
                letterSpacing = 0.9.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            if (isSignedIn) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(percent = 50))
                        .background(extendedColors.cardSurface)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = userDisplayName.ifBlank { stringResource(R.string.default_member_name) },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = extendedColors.onCardPrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable(role = Role.Button) {
                            OkudumHaptics.softTap(view)
                            onDismiss()
                            onSignOut()
                        }
                        .testTag("confirm_sign_out_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.action_sign_out),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.guest_mode_label),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = extendedColors.primaryText
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.guest_account_description),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        lineHeight = 18.sp
                    ),
                    color = extendedColors.mutedText
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        onDismiss()
                        onRequestGoogleSignIn()
                    },
                    shape = RoundedCornerShape(percent = 50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extendedColors.buttonAccent,
                        contentColor = extendedColors.onButtonAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("account_sign_in_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_sign_in_google),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SecondaryColorPickerRow(
    selectedTone: SecondarySurfaceTone,
    isDark: Boolean,
    onSelectTone: (SecondarySurfaceTone) -> Unit
) {
    val defaultInk = if (isDark) PrimaryInkDark else PrimaryInkLight
    val monoInk = if (isDark) OnMonochromeCardPrimaryDark else OnMonochromeCardPrimaryLight
    val monoBg = if (isDark) SecondaryMonochromeDark else SecondaryMonochromeLight

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("secondary_color_picker_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SecondaryColorOptionPill(
            label = stringResource(R.string.tone_off_label),
            swatchColor = monoBg,
            swatchTextColor = monoInk,
            accentDotColor = monoInk,
            selected = selectedTone == SecondarySurfaceTone.NONE,
            onClick = { onSelectTone(SecondarySurfaceTone.NONE) },
            testTag = "secondary_tone_off",
            modifier = Modifier.weight(1f)
        )
        SecondaryColorOptionPill(
            label = stringResource(R.string.tone_rose_label),
            swatchColor = if (isDark) SecondaryRoseDark else SecondaryRoseLight,
            swatchTextColor = defaultInk,
            accentDotColor = SecondaryRoseLight,
            selected = selectedTone == SecondarySurfaceTone.ROSE,
            onClick = { onSelectTone(SecondarySurfaceTone.ROSE) },
            testTag = "secondary_tone_rose",
            modifier = Modifier.weight(1f)
        )
        SecondaryColorOptionPill(
            label = stringResource(R.string.tone_mint_label),
            swatchColor = if (isDark) SecondaryMintDark else SecondaryMintLight,
            swatchTextColor = defaultInk,
            accentDotColor = SecondaryMintLight,
            selected = selectedTone == SecondarySurfaceTone.MINT,
            onClick = { onSelectTone(SecondarySurfaceTone.MINT) },
            testTag = "secondary_tone_mint",
            modifier = Modifier.weight(1f)
        )
        SecondaryColorOptionPill(
            label = stringResource(R.string.tone_sky_label),
            swatchColor = if (isDark) SecondarySkyDark else SecondarySkyLight,
            swatchTextColor = defaultInk,
            accentDotColor = SecondarySkyLight,
            selected = selectedTone == SecondarySurfaceTone.SKY,
            onClick = { onSelectTone(SecondarySurfaceTone.SKY) },
            testTag = "secondary_tone_sky",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SecondaryColorOptionPill(
    label: String,
    swatchColor: Color,
    swatchTextColor: Color,
    accentDotColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val borderColor by animateColorAsState(
        targetValue = if (selected) extendedColors.primaryText else extendedColors.primaryText.copy(alpha = 0.16f),
        animationSpec = spring(stiffness = 420f),
        label = "tone_border_$testTag"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(swatchColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 11.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                    if (selected) swatchTextColor else accentDotColor
                )
                .border(
                    width = 1.dp,
                    color = swatchTextColor.copy(alpha = if (selected) 0f else 0.28f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = swatchColor,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            color = swatchTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThemeModeSegmentedToggle(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    val extendedColors = LocalOkudumColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(extendedColors.cardSurface)
            .padding(4.dp)
            .testTag("theme_mode_segmented_toggle"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ThemeModeSegment(
            label = stringResource(R.string.theme_mode_system),
            selected = selectedMode == ThemeMode.SYSTEM,
            onClick = { onSelectMode(ThemeMode.SYSTEM) },
            testTag = "theme_mode_system",
            modifier = Modifier.weight(1f)
        )
        ThemeModeSegment(
            label = stringResource(R.string.theme_mode_light),
            selected = selectedMode == ThemeMode.LIGHT,
            onClick = { onSelectMode(ThemeMode.LIGHT) },
            testTag = "theme_mode_light",
            modifier = Modifier.weight(1f)
        )
        ThemeModeSegment(
            label = stringResource(R.string.theme_mode_dark),
            selected = selectedMode == ThemeMode.DARK,
            onClick = { onSelectMode(ThemeMode.DARK) },
            testTag = "theme_mode_dark",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ThemeModeSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) extendedColors.segmentSelected else Color.Transparent,
        animationSpec = spring(stiffness = 440f),
        label = "theme_segment_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) extendedColors.segmentSelectedText else extendedColors.onCardMutedText,
        animationSpec = spring(stiffness = 440f),
        label = "theme_segment_text"
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
private fun GradientBackgroundToggleRow(
    enabled: Boolean,
    isDark: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val previewBrush = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                0.0f to GradientDarkEdgeTop,
                0.5f to GradientDarkCenter,
                1.0f to GradientDarkEdgeBottom
            )
        } else {
            Brush.verticalGradient(
                0.0f to GradientLightEdgeTop,
                0.5f to GradientLightCenter,
                1.0f to GradientLightEdgeBottom
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(extendedColors.cardSurface)
            .clickable(role = Role.Switch) { onToggle(!enabled) }
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 10.dp)
            .testTag("settings_gradient_toggle_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(previewBrush)
                .border(
                    width = 1.5.dp,
                    color = extendedColors.onCardPrimaryText.copy(alpha = 0.25f),
                    shape = CircleShape
                )
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_gradient_label),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.onCardPrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.settings_gradient_subtitle),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium
                ),
                color = extendedColors.onCardMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = extendedColors.cardSurface,
                checkedTrackColor = extendedColors.onCardPrimaryText,
                uncheckedThumbColor = extendedColors.onCardMutedText,
                uncheckedTrackColor = extendedColors.onCardChipSurface,
                uncheckedBorderColor = extendedColors.onCardPrimaryText.copy(alpha = 0.25f)
            ),
            modifier = Modifier.testTag("settings_gradient_switch")
        )
    }
}
