package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.data.local.SecondarySurfaceTone
import com.example.data.local.UiCustomization

@Immutable
data class OkudumExtendedColors(
    val isDark: Boolean,
    val secondaryTone: SecondarySurfaceTone,
    val gradientEnabled: Boolean,
    val canvasBackground: Color,
    val canvasBrush: Brush,
    val cardSurface: Color,
    val primaryText: Color,
    val mutedText: Color,
    val onCardPrimaryText: Color,
    val onCardMutedText: Color,
    val onCardRingStroke: Color,
    val onCardFutureRing: Color,
    val onCardChipSurface: Color,
    val buttonAccent: Color,
    val onButtonAccent: Color,
    val completedRingStroke: Color,
    val completedRingText: Color,
    val missedCrossRed: Color,
    val calendarFutureRing: Color,
    val fabBackground: Color,
    val fabGlyph: Color,
    val switcherSurface: Color,
    val switcherBackdrop: Color,
    val switcherActiveText: Color,
    val switcherDivider: Color,
    val fieldUnderline: Color,
    val segmentTrack: Color,
    val segmentSelected: Color,
    val segmentSelectedText: Color,
    val sheetContainer: Color,
    val completedGreen: Color,
    val completedGreenContainer: Color,
    val completedGreenText: Color,
    val missedRedContainer: Color,
    val missedRedText: Color
)

private fun resolveLightExtended(tone: SecondarySurfaceTone): OkudumExtendedColors {
    val isInvertedMono = tone == SecondarySurfaceTone.NONE
    val (card, track, sheet) = when (tone) {
        SecondarySurfaceTone.NONE -> Triple(SecondaryMonochromeLight, SecondaryMonochromeTrackLight, SecondaryMonochromeSheetLight)
        SecondarySurfaceTone.ROSE -> Triple(SecondaryRoseLight, SecondaryRoseTrackLight, SecondaryRoseSheetLight)
        SecondarySurfaceTone.MINT -> Triple(SecondaryMintLight, SecondaryMintTrackLight, SecondaryMintSheetLight)
        SecondarySurfaceTone.SKY -> Triple(SecondarySkyLight, SecondarySkyTrackLight, SecondarySkySheetLight)
    }
    val onCardPrimary = if (isInvertedMono) OnMonochromeCardPrimaryLight else PrimaryInkLight
    val onCardMuted = if (isInvertedMono) OnMonochromeCardMutedLight else MutedInkLight
    val onCardRing = if (isInvertedMono) Color(0xFFFFFFFF) else CompletedRingStrokeLight
    val onCardFuture = if (isInvertedMono) Color(0x4DFFFFFF) else CalendarFutureRingLight
    val onCardChip = if (isInvertedMono) Color(0xFF242424) else PureWhiteBackground

    return OkudumExtendedColors(
        isDark = false,
        secondaryTone = tone,
        gradientEnabled = false,
        canvasBackground = PureWhiteBackground,
        canvasBrush = SolidColor(PureWhiteBackground),
        cardSurface = card,
        primaryText = PrimaryInkLight,
        mutedText = MutedInkLight,
        onCardPrimaryText = onCardPrimary,
        onCardMutedText = onCardMuted,
        onCardRingStroke = onCardRing,
        onCardFutureRing = onCardFuture,
        onCardChipSurface = onCardChip,
        buttonAccent = MonochromeAccentLight,
        onButtonAccent = OnMonochromeAccentLight,
        completedRingStroke = CompletedRingStrokeLight,
        completedRingText = CompletedRingTextLight,
        missedCrossRed = MissedCrossRedLight,
        calendarFutureRing = CalendarFutureRingLight,
        fabBackground = FabBgLight,
        fabGlyph = FabGlyphLight,
        switcherSurface = SwitcherSurfaceLight,
        switcherBackdrop = SwitcherBackdropLight,
        switcherActiveText = SwitcherActiveTextLight,
        switcherDivider = Color(0x16000000),
        fieldUnderline = Color(0x33000000),
        segmentTrack = track,
        segmentSelected = if (isInvertedMono) OnMonochromeCardPrimaryLight else MonochromeAccentLight,
        segmentSelectedText = if (isInvertedMono) SecondaryMonochromeLight else OnMonochromeAccentLight,
        sheetContainer = sheet,
        completedGreen = ReadingGreenLight,
        completedGreenContainer = ReadingGreenContainerLight,
        completedGreenText = ReadingGreenTextLight,
        missedRedContainer = ReadingMissedContainerLight,
        missedRedText = ReadingMissedTextLight
    )
}

private fun resolveDarkExtended(tone: SecondarySurfaceTone): OkudumExtendedColors {
    val isInvertedMono = tone == SecondarySurfaceTone.NONE
    val (card, track, sheet) = when (tone) {
        SecondarySurfaceTone.NONE -> Triple(SecondaryMonochromeDark, SecondaryMonochromeTrackDark, SecondaryMonochromeSheetDark)
        SecondarySurfaceTone.ROSE -> Triple(SecondaryRoseDark, SecondaryRoseTrackDark, SecondaryRoseSheetDark)
        SecondarySurfaceTone.MINT -> Triple(SecondaryMintDark, SecondaryMintTrackDark, SecondaryMintSheetDark)
        SecondarySurfaceTone.SKY -> Triple(SecondarySkyDark, SecondarySkyTrackDark, SecondarySkySheetDark)
    }
    val onCardPrimary = if (isInvertedMono) OnMonochromeCardPrimaryDark else PrimaryInkDark
    val onCardMuted = if (isInvertedMono) OnMonochromeCardMutedDark else MutedInkDark
    val onCardRing = if (isInvertedMono) Color(0xFF101211) else CompletedRingStrokeDark
    val onCardFuture = if (isInvertedMono) Color(0x42000000) else CalendarFutureRingDark
    val onCardChip = if (isInvertedMono) Color(0xFFEBEFED) else DeepDarkBackground

    return OkudumExtendedColors(
        isDark = true,
        secondaryTone = tone,
        gradientEnabled = false,
        canvasBackground = DeepDarkBackground,
        canvasBrush = SolidColor(DeepDarkBackground),
        cardSurface = card,
        primaryText = PrimaryInkDark,
        mutedText = MutedInkDark,
        onCardPrimaryText = onCardPrimary,
        onCardMutedText = onCardMuted,
        onCardRingStroke = onCardRing,
        onCardFutureRing = onCardFuture,
        onCardChipSurface = onCardChip,
        buttonAccent = MonochromeAccentDark,
        onButtonAccent = OnMonochromeAccentDark,
        completedRingStroke = CompletedRingStrokeDark,
        completedRingText = CompletedRingTextDark,
        missedCrossRed = MissedCrossRedDark,
        calendarFutureRing = CalendarFutureRingDark,
        fabBackground = FabBgDark,
        fabGlyph = FabGlyphDark,
        switcherSurface = SwitcherSurfaceDark,
        switcherBackdrop = SwitcherBackdropDark,
        switcherActiveText = SwitcherActiveTextDark,
        switcherDivider = Color(0x1EFFFFFF),
        fieldUnderline = Color(0x3DFFFFFF),
        segmentTrack = track,
        segmentSelected = if (isInvertedMono) OnMonochromeCardPrimaryDark else MonochromeAccentDark,
        segmentSelectedText = if (isInvertedMono) SecondaryMonochromeDark else OnMonochromeAccentDark,
        sheetContainer = sheet,
        completedGreen = ReadingGreenDark,
        completedGreenContainer = ReadingGreenContainerDark,
        completedGreenText = ReadingGreenTextDark,
        missedRedContainer = ReadingMissedContainerDark,
        missedRedText = ReadingMissedTextDark
    )
}

fun resolveBaseExtendedColors(
    darkTheme: Boolean,
    secondaryTone: SecondarySurfaceTone
): OkudumExtendedColors = if (darkTheme) {
    resolveDarkExtended(secondaryTone)
} else {
    resolveLightExtended(secondaryTone)
}

val LocalOkudumColors = staticCompositionLocalOf { resolveLightExtended(SecondarySurfaceTone.MINT) }
val LocalUiCustomization = staticCompositionLocalOf { UiCustomization.DefaultLight }

@Composable
fun OkudumTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    secondaryTone: SecondarySurfaceTone = SecondarySurfaceTone.MINT,
    gradientEnabled: Boolean = true,
    uiCustomization: UiCustomization = UiCustomization.defaultFor(darkTheme),
    content: @Composable () -> Unit
) {
    val baseExtended = resolveBaseExtendedColors(darkTheme, secondaryTone)

    val customPrimaryBg = uiCustomization.primaryBgColor?.let { Color(it.toInt()) }
    val customSecondaryBg = uiCustomization.secondaryBgColor?.let { Color(it.toInt()) }
    val customTertiaryBg = uiCustomization.tertiaryBgColor?.let { Color(it.toInt()) }
    val customPrimaryText = uiCustomization.primaryTextColor?.let { Color(it.toInt()) }
    val customSecondaryText = uiCustomization.secondaryTextColor?.let { Color(it.toInt()) }
    val customCompletedAccent = uiCustomization.completedAccentColor?.let { Color(it.toInt()) }
    val customCompletedBox = uiCustomization.completedBoxColor?.let { Color(it.toInt()) }

    val resolvedCanvas = customPrimaryBg ?: baseExtended.canvasBackground
    val resolvedCard = customSecondaryBg ?: baseExtended.cardSurface
    val resolvedTertiaryChip = customTertiaryBg ?: baseExtended.onCardChipSurface
    val resolvedSheet = customTertiaryBg ?: customSecondaryBg ?: baseExtended.sheetContainer
    val resolvedMutedText = customSecondaryText ?: baseExtended.mutedText
    val resolvedOnCardMuted = customSecondaryText ?: baseExtended.onCardMutedText

    // Empty rings strictly synchronize with Secondary Text color
    val resolvedEmptyRing = resolvedOnCardMuted.copy(alpha = 0.42f)
    val resolvedCalendarFutureRing = resolvedMutedText.copy(alpha = 0.42f)

    // Completed ring stroke & completed box container (button, member card, group card)
    val resolvedCompletedGreen = customCompletedAccent ?: baseExtended.completedGreen
    val resolvedCompletedContainer = when {
        customCompletedBox != null -> customCompletedBox
        customCompletedAccent != null -> lerp(
            start = resolvedCanvas,
            stop = customCompletedAccent,
            fraction = if (darkTheme) 0.34f else 0.24f
        )
        else -> baseExtended.completedGreenContainer
    }
    val resolvedCompletedText = when {
        customCompletedBox != null -> {
            if (customCompletedBox.luminance() < 0.44f) {
                lerp(customCompletedBox, Color.White, 0.88f)
            } else {
                lerp(customCompletedBox, Color.Black, 0.72f)
            }
        }
        customCompletedAccent != null -> {
            if (resolvedCompletedContainer.luminance() < 0.42f) {
                lerp(customCompletedAccent, Color.White, 0.72f)
            } else {
                lerp(customCompletedAccent, Color.Black, 0.56f)
            }
        }
        else -> baseExtended.completedGreenText
    }

    val targetExtended = baseExtended.copy(
        gradientEnabled = gradientEnabled && customPrimaryBg == null,
        canvasBackground = resolvedCanvas,
        cardSurface = resolvedCard,
        sheetContainer = resolvedSheet,
        onCardChipSurface = resolvedTertiaryChip,
        segmentTrack = customSecondaryBg ?: baseExtended.segmentTrack,
        primaryText = customPrimaryText ?: baseExtended.primaryText,
        onCardPrimaryText = customPrimaryText ?: baseExtended.onCardPrimaryText,
        mutedText = resolvedMutedText,
        onCardMutedText = resolvedOnCardMuted,
        onCardFutureRing = resolvedEmptyRing,
        calendarFutureRing = resolvedCalendarFutureRing,
        completedGreen = resolvedCompletedGreen,
        completedGreenContainer = resolvedCompletedContainer,
        completedGreenText = resolvedCompletedText,
        completedRingStroke = customCompletedAccent ?: baseExtended.completedRingStroke,
        completedRingText = customCompletedAccent ?: baseExtended.completedRingText
    )

    val baseScheme = if (darkTheme) {
        darkColorScheme(
            primary = MonochromeAccentDark,
            onPrimary = OnMonochromeAccentDark,
            secondary = targetExtended.primaryText,
            onSecondary = targetExtended.canvasBackground,
            background = targetExtended.canvasBackground,
            onBackground = targetExtended.primaryText,
            surface = targetExtended.cardSurface,
            onSurface = targetExtended.onCardPrimaryText,
            surfaceVariant = targetExtended.segmentTrack,
            onSurfaceVariant = targetExtended.onCardMutedText,
            outline = targetExtended.calendarFutureRing
        )
    } else {
        lightColorScheme(
            primary = MonochromeAccentLight,
            onPrimary = OnMonochromeAccentLight,
            secondary = targetExtended.primaryText,
            onSecondary = targetExtended.canvasBackground,
            background = targetExtended.canvasBackground,
            onBackground = targetExtended.primaryText,
            surface = targetExtended.cardSurface,
            onSurface = targetExtended.onCardPrimaryText,
            surfaceVariant = targetExtended.segmentTrack,
            onSurfaceVariant = targetExtended.onCardMutedText,
            outline = targetExtended.calendarFutureRing
        )
    }

    // Short animation when dragging spectrum sliders so changes feel instant and silky
    val isLiveCustomColor = uiCustomization != UiCustomization.defaultFor(darkTheme)
    val animSpec = tween<Color>(durationMillis = if (isLiveCustomColor) 45 else 220)

    val animatedCanvas by animateColorAsState(targetExtended.canvasBackground, animSpec, label = "canvas_bg")
    val animatedCard by animateColorAsState(targetExtended.cardSurface, animSpec, label = "card_bg")
    val animatedSheet by animateColorAsState(targetExtended.sheetContainer, animSpec, label = "sheet_bg")
    val animatedSwitcher by animateColorAsState(targetExtended.switcherSurface, animSpec, label = "switcher_bg")
    val animatedTrack by animateColorAsState(targetExtended.segmentTrack, animSpec, label = "segment_track")
    val animatedPrimaryText by animateColorAsState(targetExtended.primaryText, animSpec, label = "primary_text")
    val animatedMutedText by animateColorAsState(targetExtended.mutedText, animSpec, label = "muted_text")
    val animatedOnCardPrimary by animateColorAsState(targetExtended.onCardPrimaryText, animSpec, label = "on_card_primary")
    val animatedOnCardMuted by animateColorAsState(targetExtended.onCardMutedText, animSpec, label = "on_card_muted")
    val animatedOnCardRing by animateColorAsState(targetExtended.onCardRingStroke, animSpec, label = "on_card_ring")
    val animatedOnCardFuture by animateColorAsState(targetExtended.onCardFutureRing, animSpec, label = "on_card_future")
    val animatedOnCardChip by animateColorAsState(targetExtended.onCardChipSurface, animSpec, label = "on_card_chip")
    val animatedCompletedGreen by animateColorAsState(targetExtended.completedGreen, animSpec, label = "completed_green")
    val animatedCompletedContainer by animateColorAsState(targetExtended.completedGreenContainer, animSpec, label = "completed_green_container")
    val animatedCompletedText by animateColorAsState(targetExtended.completedGreenText, animSpec, label = "completed_green_text")

    val useGradient = targetExtended.gradientEnabled
    val targetGrad0 = when {
        !useGradient -> targetExtended.canvasBackground
        darkTheme -> GradientDarkEdgeTop
        else -> GradientLightEdgeTop
    }
    val targetGrad1 = when {
        !useGradient -> targetExtended.canvasBackground
        darkTheme -> GradientDarkUpperMid
        else -> GradientLightUpperMid
    }
    val targetGrad2 = when {
        !useGradient -> targetExtended.canvasBackground
        darkTheme -> GradientDarkCenter
        else -> GradientLightCenter
    }
    val targetGrad3 = when {
        !useGradient -> targetExtended.canvasBackground
        darkTheme -> GradientDarkLowerMid
        else -> GradientLightLowerMid
    }
    val targetGrad4 = when {
        !useGradient -> targetExtended.canvasBackground
        darkTheme -> GradientDarkEdgeBottom
        else -> GradientLightEdgeBottom
    }

    val animatedGrad0 by animateColorAsState(targetGrad0, animSpec, label = "grad_stop_0")
    val animatedGrad1 by animateColorAsState(targetGrad1, animSpec, label = "grad_stop_1")
    val animatedGrad2 by animateColorAsState(targetGrad2, animSpec, label = "grad_stop_2")
    val animatedGrad3 by animateColorAsState(targetGrad3, animSpec, label = "grad_stop_3")
    val animatedGrad4 by animateColorAsState(targetGrad4, animSpec, label = "grad_stop_4")

    val animatedCanvasBrush = if (useGradient) {
        Brush.verticalGradient(
            0.00f to animatedGrad0,
            0.24f to animatedGrad1,
            0.51f to animatedGrad2,
            0.77f to animatedGrad3,
            1.00f to animatedGrad4
        )
    } else {
        SolidColor(animatedCanvas)
    }

    val resolvedExtended = targetExtended.copy(
        canvasBackground = animatedCanvas,
        canvasBrush = animatedCanvasBrush,
        cardSurface = animatedCard,
        sheetContainer = animatedSheet,
        switcherSurface = animatedSwitcher,
        segmentTrack = animatedTrack,
        primaryText = animatedPrimaryText,
        mutedText = animatedMutedText,
        onCardPrimaryText = animatedOnCardPrimary,
        onCardMutedText = animatedOnCardMuted,
        onCardRingStroke = animatedOnCardRing,
        onCardFutureRing = animatedOnCardFuture,
        onCardChipSurface = animatedOnCardChip,
        completedGreen = animatedCompletedGreen,
        completedGreenContainer = animatedCompletedContainer,
        completedGreenText = animatedCompletedText
    )

    CompositionLocalProvider(
        LocalOkudumColors provides resolvedExtended,
        LocalUiCustomization provides uiCustomization
    ) {
        MaterialTheme(
            colorScheme = baseScheme.copy(
                background = animatedCanvas,
                surface = animatedCard,
                onSurface = animatedOnCardPrimary
            ),
            typography = OkudumTypography,
            content = content
        )
    }
}
