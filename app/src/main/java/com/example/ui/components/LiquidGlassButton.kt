package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics

/**
 * Ultra-minimalist monochrome pill button (used in the setup sheet for "Kaydet").
 * Solid Black with White text on light surfaces; Solid White with Black text on dark surfaces.
 */
@Composable
fun LiquidGlassActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isOnDarkBackground: Boolean = LocalOkudumColors.current.isDark,
    pillWidth: Dp = 204.dp,
    pillHeight: Dp = 60.dp
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val fillColor by animateColorAsState(
        targetValue = if (isOnDarkBackground) Color.White else Color.Black,
        animationSpec = tween(200),
        label = "minimal_pill_fill"
    )
    val labelColor by animateColorAsState(
        targetValue = if (isOnDarkBackground) Color.Black else Color.White,
        animationSpec = tween(200),
        label = "minimal_pill_label"
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 560f
        ),
        label = "pill_press_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.34f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pill_enabled_alpha"
    )

    Box(
        modifier = modifier
            .width(pillWidth)
            .height(pillHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cr = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(
                color = fillColor,
                cornerRadius = cr
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(percent = 50))
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = ripple(color = labelColor.copy(alpha = 0.22f)),
                    role = Role.Button
                ) {
                    OkudumHaptics.softTap(view)
                    onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = labelColor,
                style = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    letterSpacing = 0.4.sp
                )
            )
        }
    }
}

/**
 * Refined minimalist adaptive button that automatically inverts against the gradient behind it:
 * - Behind-button background is black/dark -> Pure White button with Pure Black text.
 * - Behind-button background is white/light -> Pure Black button with Pure White text.
 *
 * During completion ([morphProgress] 0f -> 1f):
 * - When [targetSweepAngleDeg] >= 359.5f (full circle): solid pill contracts and performs an
 *   iris-out hollowing into a crisp circular ring displaying today's day number inside.
 * - When [targetSweepAngleDeg] < 359.5f (group fractional slice): solid pill contracts, hollows
 *   into a ring, and seamlessly trims into the exact fractional arc ([targetStartAngleDeg],
 *   [targetSweepAngleDeg]) corresponding to the user's slice on the calendar ring!
 */
@Composable
fun MorphingLiquidGlassPillToCircle(
    pillLabel: String,
    dayNumber: Int,
    morphProgress: Float,
    targetCircleDiameter: Dp,
    isOnDarkBackground: Boolean,
    ringStrokeWidth: Dp = 3.dp,
    onClick: () -> Unit,
    interactive: Boolean,
    modifier: Modifier = Modifier,
    pillWidth: Dp = 204.dp,
    pillHeight: Dp = 60.dp,
    accentColorOverride: Color? = null,
    onAccentColorOverride: Color? = null,
    targetStartAngleDeg: Float = -90f,
    targetSweepAngleDeg: Float = 360f
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && interactive) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 560f
        ),
        label = "morph_pill_press_scale"
    )

    val adaptiveInkColor by animateColorAsState(
        targetValue = accentColorOverride ?: if (isOnDarkBackground) Color.White else Color.Black,
        animationSpec = tween(durationMillis = 120),
        label = "adaptive_ink_color"
    )
    val adaptiveOnInkColor by animateColorAsState(
        targetValue = onAccentColorOverride ?: if (isOnDarkBackground) Color.Black else Color.White,
        animationSpec = tween(durationMillis = 120),
        label = "adaptive_on_ink_color"
    )

    val clampedMorph = morphProgress.coerceIn(0f, 1f)
    val isArcSlice = targetSweepAngleDeg < 359.5f
    val currentWidth = lerp(pillWidth, targetCircleDiameter, clampedMorph)
    val currentHeight = lerp(pillHeight, targetCircleDiameter, clampedMorph)

    val pillLabelAlpha = (1f - clampedMorph * 2.8f).coerceIn(0f, 1f)
    // In fractional group arc mode, the day number stays visible on the calendar cell itself
    val dayNumberAlpha = if (isArcSlice) 0f else ((clampedMorph - 0.42f) / 0.48f).coerceIn(0f, 1f)
    val dayNumberScale = 0.76f + 0.24f * dayNumberAlpha

    Box(
        modifier = modifier
            .width(currentWidth)
            .height(currentHeight)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radiusPx = size.height / 2f
            val finalStrokePx = ringStrokeWidth.toPx()

            if (!isArcSlice) {
                val solidToHollowT = ((clampedMorph - 0.08f) / 0.86f).coerceIn(0f, 1f)
                val easedHollow = 1f - (1f - solidToHollowT) * (1f - solidToHollowT) * (1f - solidToHollowT)

                if (easedHollow <= 0.01f) {
                    drawRoundRect(
                        color = adaptiveInkColor,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                } else {
                    val maxHalfThickness = (size.minDimension / 2f).coerceAtLeast(finalStrokePx)
                    val currentStrokePx = maxHalfThickness + (finalStrokePx - maxHalfThickness) * easedHollow
                    val inset = currentStrokePx / 2f
                    drawRoundRect(
                        color = adaptiveInkColor,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            (size.width - currentStrokePx).coerceAtLeast(0f),
                            (size.height - currentStrokePx).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(
                            (radiusPx - inset).coerceAtLeast(0f),
                            (radiusPx - inset).coerceAtLeast(0f)
                        ),
                        style = Stroke(width = currentStrokePx)
                    )
                }
            } else {
                // Phase 1 (0.04..0.46): solid pill contracts & hollows into a crisp circular ring
                val hollowT = ((clampedMorph - 0.04f) / 0.42f).coerceIn(0f, 1f)
                val easedHollow = 1f - (1f - hollowT) * (1f - hollowT) * (1f - hollowT)

                // Phase 2 (0.38..1.00): ring smoothly trims down to the exact fractional arc slice
                val trimT = ((clampedMorph - 0.38f) / 0.62f).coerceIn(0f, 1f)
                val easedTrim = trimT * trimT * (3f - 2f * trimT)

                if (easedHollow <= 0.01f) {
                    drawRoundRect(
                        color = adaptiveInkColor,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                } else if (easedTrim <= 0.01f) {
                    val maxHalfThickness = (size.minDimension / 2f).coerceAtLeast(finalStrokePx)
                    val currentStrokePx = maxHalfThickness + (finalStrokePx - maxHalfThickness) * easedHollow
                    val inset = currentStrokePx / 2f
                    drawRoundRect(
                        color = adaptiveInkColor,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            (size.width - currentStrokePx).coerceAtLeast(0f),
                            (size.height - currentStrokePx).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(
                            (radiusPx - inset).coerceAtLeast(0f),
                            (radiusPx - inset).coerceAtLeast(0f)
                        ),
                        style = Stroke(width = currentStrokePx)
                    )
                } else {
                    val maxHalfThickness = (size.minDimension / 2f).coerceAtLeast(finalStrokePx)
                    val currentStrokePx = maxHalfThickness + (finalStrokePx - maxHalfThickness) * easedHollow
                    val inset = currentStrokePx / 2f
                    val arcWidth = (size.width - currentStrokePx).coerceAtLeast(0f)
                    val arcHeight = (size.height - currentStrokePx).coerceAtLeast(0f)
                    val currentSweep = (360f + (targetSweepAngleDeg - 360f) * easedTrim)
                        .coerceIn(targetSweepAngleDeg, 360f)
                    val currentStart = targetStartAngleDeg - (currentSweep - targetSweepAngleDeg) * 0.5f
                    drawArc(
                        color = adaptiveInkColor,
                        startAngle = currentStart,
                        sweepAngle = currentSweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(arcWidth, arcHeight),
                        style = Stroke(width = currentStrokePx, cap = StrokeCap.Round)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(percent = 50))
                .then(
                    if (interactive) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = ripple(color = adaptiveOnInkColor.copy(alpha = 0.24f)),
                            role = Role.Button,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (pillLabelAlpha > 0.01f) {
                Text(
                    text = pillLabel,
                    color = adaptiveOnInkColor,
                    style = TextStyle(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 0.4.sp
                    ),
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = pillLabelAlpha
                        scaleX = 1f - clampedMorph * 0.2f
                        scaleY = 1f - clampedMorph * 0.2f
                    }
                )
            }

            if (dayNumberAlpha > 0.01f) {
                Text(
                    text = dayNumber.toString(),
                    color = adaptiveInkColor,
                    style = TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = dayNumberAlpha
                        scaleX = dayNumberScale
                        scaleY = dayNumberScale
                    }
                )
            }
        }
    }
}
