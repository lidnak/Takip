package com.example.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily

private data class FittedTypographyMetrics(
    val primaryFontSize: TextUnit,
    val primaryLetterSpacing: TextUnit,
    val subtitleFontSize: TextUnit,
    val subtitleLetterSpacing: TextUnit,
    val subtitleScaleX: Float
)

/**
 * Displays today's reading target — either a single number (e.g., "25") or a range (e.g., "61-70") —
 * in a very large, bold font, and dynamically scales/letter-spaces the subtitle directly underneath
 * so its horizontal width matches the exact horizontal width of the number/range above it.
 */
@Composable
fun FittedCounterDisplay(
    targetDisplayText: String,
    itemName: String,
    modifier: Modifier = Modifier,
    textColor: Color = LocalOkudumColors.current.primaryText
) {
    val displayValue = targetDisplayText.trim().ifEmpty { "25" }
    val subtitleText = itemName.trim().ifEmpty { "sayfa kitap" }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        val maxAvailableWidthPx = with(density) { (maxWidth - 48.dp).coerceAtLeast(120.dp).toPx() }

        val metrics = remember(displayValue, subtitleText, maxAvailableWidthPx, density.fontScale) {
            computeFittedMetrics(
                textMeasurer = textMeasurer,
                displayValue = displayValue,
                subtitleText = subtitleText,
                maxAvailableWidthPx = maxAvailableWidthPx,
                densityPxPerSp = with(density) { 1.sp.toPx() }
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.testTag("fitted_counter_display")
        ) {
            Text(
                text = displayValue,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = metrics.primaryFontSize,
                    lineHeight = metrics.primaryFontSize * 0.96f,
                    letterSpacing = metrics.primaryLetterSpacing,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                modifier = Modifier.testTag("counter_number_text")
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitleText,
                color = textColor.copy(alpha = 0.88f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                style = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = metrics.subtitleFontSize,
                    lineHeight = metrics.subtitleFontSize * 1.15f,
                    letterSpacing = metrics.subtitleLetterSpacing,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = metrics.subtitleScaleX
                    }
                    .testTag("counter_subtitle_text")
            )
        }
    }
}

private fun computeFittedMetrics(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    displayValue: String,
    subtitleText: String,
    maxAvailableWidthPx: Float,
    densityPxPerSp: Float
): FittedTypographyMetrics {
    // 1. Choose a monumental display size scaled gracefully for single numbers and ranges (e.g. "61-70").
    val idealPrimarySp = when {
        displayValue.length <= 1 -> 136f
        displayValue.length == 2 -> 128f
        displayValue.length == 3 -> 112f
        displayValue.length <= 5 -> 96f
        displayValue.length <= 7 -> 78f
        else -> 58f
    }
    val primaryTrackingSp = if (displayValue.length <= 5) (-2.5).sp else (-1.5).sp

    var primarySp = idealPrimarySp
    var primaryWidthPx = measureSingleLineWidth(
        textMeasurer = textMeasurer,
        text = displayValue,
        style = TextStyle(
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = primarySp.sp,
            letterSpacing = primaryTrackingSp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    )

    if (primaryWidthPx > maxAvailableWidthPx && primaryWidthPx > 0f) {
        primarySp = (primarySp * (maxAvailableWidthPx / primaryWidthPx)).coerceIn(38f, idealPrimarySp)
        primaryWidthPx = measureSingleLineWidth(
            textMeasurer = textMeasurer,
            text = displayValue,
            style = TextStyle(
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = primarySp.sp,
                letterSpacing = primaryTrackingSp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
    }

    val targetWidthPx = primaryWidthPx.coerceAtLeast(1f)

    // 2. Binary search the subtitle font size so its natural width approaches targetWidthPx.
    var lowSp = 9f
    var highSp = 38f
    var bestSp = 18f

    repeat(10) {
        val midSp = (lowSp + highSp) / 2f
        val w = measureSingleLineWidth(
            textMeasurer = textMeasurer,
            text = subtitleText,
            style = TextStyle(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = midSp.sp,
                letterSpacing = 0.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
            )
        )
        bestSp = midSp
        if (w < targetWidthPx) {
            lowSp = midSp
        } else {
            highSp = midSp
        }
    }

    val baseWidthPx = measureSingleLineWidth(
        textMeasurer = textMeasurer,
        text = subtitleText,
        style = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = bestSp.sp,
            letterSpacing = 0.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    )

    // 3. Distribute remaining width via letter-spacing (keeps short subtitles like "parça"
    // elegantly aligned beneath wide ranges like "61-70").
    var letterSpacingSp = 0f
    val gapCount = (subtitleText.length - 1).coerceAtLeast(1)
    if (subtitleText.length > 1 && densityPxPerSp > 0f) {
        val diffPx = targetWidthPx - baseWidthPx
        val perCharSp = (diffPx / gapCount) / densityPxPerSp
        letterSpacingSp = perCharSp.coerceIn(-0.6f, 16f)
    }

    val finalWidthPx = measureSingleLineWidth(
        textMeasurer = textMeasurer,
        text = subtitleText,
        style = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = bestSp.sp,
            letterSpacing = letterSpacingSp.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false)
        )
    )

    val scaleX = if (finalWidthPx > 0f) {
        (targetWidthPx / finalWidthPx).coerceIn(0.92f, 1.08f)
    } else {
        1f
    }

    return FittedTypographyMetrics(
        primaryFontSize = primarySp.sp,
        primaryLetterSpacing = primaryTrackingSp,
        subtitleFontSize = bestSp.sp,
        subtitleLetterSpacing = letterSpacingSp.sp,
        subtitleScaleX = scaleX
    )
}

private fun measureSingleLineWidth(
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    style: TextStyle
): Float {
    val result = textMeasurer.measure(
        text = text,
        style = style,
        maxLines = 1,
        softWrap = false,
        constraints = Constraints(maxWidth = Constraints.Infinity)
    )
    if (result.lineCount == 0) return result.size.width.toFloat()
    val lineWidth = result.getLineRight(0) - result.getLineLeft(0)
    return if (lineWidth > 0f) lineWidth else result.size.width.toFloat()
}
