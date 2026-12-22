package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.SimpleDate
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal enum class StrikeStage {
    APPROACHING,
    SCUFFLING,
    EJECTING
}

internal data class ActiveMissedStrike(
    val date: SimpleDate,
    val dateIso: String,
    val originInRoot: Offset,
    val targetInRoot: Offset,
    val stage: StrikeStage = StrikeStage.APPROACHING
)

internal val StrikeLaunchEasing = CubicBezierEasing(0.34f, 0.04f, 0.18f, 1f)
internal val CrossEjectEasing = CubicBezierEasing(0.14f, 0.88f, 0.22f, 1f)

/**
 * Minimalist scrollable list of unread/missed past days (red X dates) shown beneath the calendar.
 * Each row carries a crisp circular tick button whose exact screen center is passed back on tap
 * so the shrinking tick ring launches directly from that button into the matching calendar X cell.
 */
@Composable
fun MissedDaysList(
    missedDays: List<SimpleDate>,
    launchingDateIso: String?,
    isBusy: Boolean,
    bottomExtraPadding: Dp,
    onTickMissedDay: (date: SimpleDate, tickCenterInRoot: Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val isDark = extendedColors.isDark
    val primaryInk = extendedColors.primaryText
    val mutedInk = extendedColors.mutedText
    val dividerColor = primaryInk.copy(alpha = if (isDark) 0.12f else 0.10f)
    val crossRed = extendedColors.missedCrossRed

    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.missed_days_header).uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                letterSpacing = 1.3.sp
            ),
            color = mutedInk,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(start = 4.dp, bottom = 6.dp)
                .testTag("missed_days_header")
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("missed_days_list"),
            contentPadding = PaddingValues(bottom = bottomExtraPadding)
        ) {
            items(
                items = missedDays,
                key = { it.toIsoString() }
            ) { date ->
                val dateIso = date.toIsoString()
                val isLaunchingThis = dateIso == launchingDateIso
                var tickCenterInRoot by remember(dateIso) { mutableStateOf(Offset.Zero) }
                val dateLabel = remember(date) { date.dayMonthLabelTurkish() }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .testTag("missed_day_row_$dateIso")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .padding(start = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Canvas(modifier = Modifier.size(11.dp)) {
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val arm = 4.2.dp.toPx()
                                val sw = 2.dp.toPx()
                                drawLine(
                                    color = crossRed,
                                    start = Offset(c.x - arm, c.y - arm),
                                    end = Offset(c.x + arm, c.y + arm),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = crossRed,
                                    start = Offset(c.x + arm, c.y - arm),
                                    end = Offset(c.x - arm, c.y + arm),
                                    strokeWidth = sw,
                                    cap = StrokeCap.Round
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.sp
                                ),
                                color = primaryInk.copy(alpha = if (isLaunchingThis) 0.35f else 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Minimal circular tick button (48dp touch target, 32dp crisp inner circle)
                        IconButton(
                            onClick = {
                                if (!isBusy) {
                                    onTickMissedDay(date, tickCenterInRoot)
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    tickCenterInRoot = Offset(
                                        x = pos.x + coords.size.width / 2f,
                                        y = pos.y + coords.size.height / 2f
                                    )
                                }
                                .testTag("missed_day_tick_$dateIso")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .graphicsLayer {
                                        alpha = if (isLaunchingThis) 0f else 1f
                                    }
                                    .clip(CircleShape)
                                    .border(
                                        width = 1.5.dp,
                                        color = primaryInk.copy(alpha = 0.72f),
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(
                                        R.string.cd_mark_missed_day_done,
                                        dateLabel
                                    ),
                                    tint = primaryInk,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(
                        thickness = 0.75.dp,
                        color = dividerColor
                    )
                }
            }
        }
    }
}

private data class ScuffleFrame(
    val ringOffsetX: Float,
    val ringOffsetY: Float,
    val ringScaleX: Float,
    val ringScaleY: Float,
    val ringRotation: Float,
    val crossOffsetX: Float,
    val crossOffsetY: Float,
    val crossScaleX: Float,
    val crossScaleY: Float,
    val crossRotation: Float,
    val clashSparkStrength: Float,
    val clashPointX: Float
)

/**
 * Full-canvas overlay rendering the lively turf-war ("yer kavgası") between the hollow date ring
 * and the red X:
 * 1. APPROACHING: The tapped tick shrinks into an energetic hollow date ring and charges up to the X.
 * 2. SCUFFLING: Both circle and red X come alive and fight over the spot — ramming, shoving back,
 *    nose-to-nose jostling with clash sparks, coiled boxer wind-up, and decisive knockout slam!
 * 3. EJECTING: The victorious ring locks into the calendar cell while the defeated red X tumbles
 *    spinning wildly off into oblivion with crisp impact starburst rays.
 */
@Composable
internal fun MissedDayCollisionOverlay(
    strike: ActiveMissedStrike,
    canvasOriginInRoot: Offset,
    targetNodeDiameter: Dp,
    shrinkProgress: Float,
    flightProgress: Float,
    scuffleProgress: Float,
    crossEjectProgress: Float,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val density = LocalDensity.current
    val ringInk = extendedColors.completedRingStroke
    val onInk = extendedColors.onButtonAccent
    val crossRed = extendedColors.missedCrossRed

    val originLocal = strike.originInRoot - canvasOriginInRoot
    val targetLocal = strike.targetInRoot - canvasOriginInRoot
    // Attack direction: +1 if charging left->right, -1 if charging right->left
    val attackDir = if (targetLocal.x - originLocal.x >= 0f) 1f else -1f
    val ringStrokePx = with(density) { 3.dp.toPx() }
    val dpPx = with(density) { 1.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(12f)
    ) {
        when (strike.stage) {
            StrikeStage.APPROACHING -> {
                val s = shrinkProgress.coerceIn(0f, 1f)
                val f = flightProgress.coerceIn(0f, 1f)

                // Land just at the edge of the red X so the turf-war clash starts seamlessly
                val clashEdgeX = targetLocal.x - attackDir * 10f * dpPx
                val dx = clashEdgeX - originLocal.x
                val arcSign = -attackDir
                val curveOffsetX = sin(f * PI).toFloat() * 20f * dpPx * arcSign
                val currentX = originLocal.x + dx * f + curveOffsetX
                val currentY = originLocal.y + (targetLocal.y - originLocal.y) * f

                // Energetic squash during morph, forward velocity stretch during charge
                val scaleXVal: Float
                val scaleYVal: Float
                val leanDeg: Float
                if (f <= 0.001f) {
                    val squash = sin(s * PI).toFloat()
                    scaleXVal = (1f - 0.24f * s) + 0.08f * squash
                    scaleYVal = (1f - 0.24f * s) - 0.08f * squash
                    leanDeg = 0f
                } else {
                    val stretch = sin(f * PI).toFloat()
                    scaleXVal = (0.76f + 0.26f * f) * (1f - 0.10f * stretch)
                    scaleYVal = (0.76f + 0.26f * f) * (1f + 0.14f * stretch)
                    leanDeg = attackDir * 12f * stretch
                }

                val startDiameter = 34.dp
                val diameterDp = startDiameter + (targetNodeDiameter - startDiameter) * f
                val diameterPx = with(density) { diameterDp.toPx() }

                val checkAlpha = (1f - s * 2.2f).coerceIn(0f, 1f)
                val dayNumAlpha = ((s - 0.35f) / 0.55f).coerceIn(0f, 1f)

                Box(
                    modifier = Modifier
                        .size(diameterDp)
                        .graphicsLayer {
                            translationX = currentX - diameterPx / 2f
                            translationY = currentY - diameterPx / 2f
                            scaleX = scaleXVal
                            scaleY = scaleYVal
                            rotationZ = leanDeg
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f
                        val hollowT = ((s - 0.1f) / 0.85f).coerceIn(0f, 1f)
                        val easedHollow = 1f - (1f - hollowT) * (1f - hollowT)
                        if (easedHollow <= 0.02f) {
                            drawCircle(color = ringInk, radius = radius, center = center)
                        } else {
                            val currentStroke = radius + (ringStrokePx - radius) * easedHollow
                            drawCircle(
                                color = ringInk,
                                radius = (radius - currentStroke / 2f).coerceAtLeast(0f),
                                center = center,
                                style = Stroke(width = currentStroke)
                            )
                        }
                    }

                    if (checkAlpha > 0.01f) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = onInk,
                            modifier = Modifier
                                .size(17.dp)
                                .graphicsLayer {
                                    alpha = checkAlpha
                                    scaleX = 1f - s * 0.4f
                                    scaleY = 1f - s * 0.4f
                                }
                        )
                    }

                    if (dayNumAlpha > 0.01f) {
                        Text(
                            text = strike.date.day.toString(),
                            style = TextStyle(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = ringInk,
                            maxLines = 1,
                            modifier = Modifier.graphicsLayer { alpha = dayNumAlpha }
                        )
                    }
                }
            }

            StrikeStage.SCUFFLING -> {
                val frame = computeTurfWarFrame(
                    u = scuffleProgress.coerceIn(0f, 1f),
                    dir = attackDir,
                    dpPx = dpPx
                )
                val diameterPx = with(density) { targetNodeDiameter.toPx() }
                val xBoxSize = 28.dp
                val xBoxPx = with(density) { xBoxSize.toPx() }

                // Alive Red X fighting back inside the cell
                Canvas(
                    modifier = Modifier
                        .size(xBoxSize)
                        .graphicsLayer {
                            translationX = targetLocal.x - xBoxPx / 2f + frame.crossOffsetX
                            translationY = targetLocal.y - xBoxPx / 2f + frame.crossOffsetY
                            scaleX = frame.crossScaleX
                            scaleY = frame.crossScaleY
                            rotationZ = frame.crossRotation
                        }
                ) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val halfArm = 5.6.dp.toPx()
                    val strokePx = 2.7.dp.toPx()
                    drawLine(
                        color = crossRed,
                        start = Offset(c.x - halfArm, c.y - halfArm),
                        end = Offset(c.x + halfArm, c.y + halfArm),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = crossRed,
                        start = Offset(c.x + halfArm, c.y - halfArm),
                        end = Offset(c.x - halfArm, c.y + halfArm),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round
                    )
                }

                // Alive Hollow Ring battling for the spot
                Box(
                    modifier = Modifier
                        .size(targetNodeDiameter)
                        .graphicsLayer {
                            translationX = targetLocal.x - diameterPx / 2f + frame.ringOffsetX
                            translationY = targetLocal.y - diameterPx / 2f + frame.ringOffsetY
                            scaleX = frame.ringScaleX
                            scaleY = frame.ringScaleY
                            rotationZ = frame.ringRotation
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f
                        drawCircle(
                            color = ringInk,
                            radius = (radius - ringStrokePx / 2f).coerceAtLeast(0f),
                            center = center,
                            style = Stroke(width = ringStrokePx)
                        )
                    }

                    Text(
                        text = strike.date.day.toString(),
                        style = TextStyle(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = ringInk,
                        maxLines = 1
                    )
                }

                // Crisp minimalist clash sparks flickering at contact point during shoves
                if (frame.clashSparkStrength > 0.05f) {
                    val strength = frame.clashSparkStrength.coerceIn(0f, 1f)
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = targetLocal.x + frame.clashPointX
                        val cy = targetLocal.y
                        val angles = listOf(-65.0, -115.0, 65.0, 115.0)
                        val innerR = (7.dp + 5.dp * (1f - strength)).toPx()
                        val outerR = (12.dp + 7.dp * strength).toPx()
                        angles.forEachIndexed { idx, deg ->
                            val rad = deg * PI / 180.0
                            val sparkColor = if (idx % 2 == 0) crossRed else ringInk
                            drawLine(
                                color = sparkColor.copy(alpha = strength * 0.85f),
                                start = Offset(cx + (cos(rad) * innerR).toFloat(), cy + (sin(rad) * innerR).toFloat()),
                                end = Offset(cx + (cos(rad) * outerR).toFloat(), cy + (sin(rad) * outerR).toFloat()),
                                strokeWidth = 1.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            StrikeStage.EJECTING -> {
                if (crossEjectProgress in 0.001f..0.999f) {
                    val t = crossEjectProgress.coerceIn(0f, 1f)
                    val ejectDistX = 160f * dpPx * attackDir * t
                    val ejectDistY = -235f * dpPx * t + 58f * dpPx * t * t
                    val spinDegrees = 840f * attackDir * t

                    // Dramatic knockout pop & flailing squash before shrinking into oblivion
                    val baseScale = if (t < 0.12f) {
                        1f + (t / 0.12f) * 0.30f
                    } else {
                        (1.30f * (1f - ((t - 0.12f) / 0.88f))).coerceAtLeast(0f)
                    }
                    val flailWobble = sin(t * 14f * PI).toFloat() * 0.14f * (1f - t)
                    val crossScaleX = (baseScale * (1f + flailWobble)).coerceAtLeast(0f)
                    val crossScaleY = (baseScale * (1f - flailWobble)).coerceAtLeast(0f)
                    val crossAlpha = (1f - ((t - 0.25f) / 0.75f).coerceIn(0f, 1f))

                    val xBoxSize = 28.dp
                    val xBoxPx = with(density) { xBoxSize.toPx() }

                    if (crossAlpha > 0.01f && baseScale > 0.01f) {
                        Canvas(
                            modifier = Modifier
                                .size(xBoxSize)
                                .graphicsLayer {
                                    translationX = targetLocal.x - xBoxPx / 2f + ejectDistX
                                    translationY = targetLocal.y - xBoxPx / 2f + ejectDistY
                                    rotationZ = spinDegrees
                                    scaleX = crossScaleX
                                    scaleY = crossScaleY
                                    alpha = crossAlpha
                                }
                        ) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val halfArm = 5.8.dp.toPx()
                            val strokePx = 2.7.dp.toPx()
                            drawLine(
                                color = crossRed,
                                start = Offset(c.x - halfArm, c.y - halfArm),
                                end = Offset(c.x + halfArm, c.y + halfArm),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = crossRed,
                                start = Offset(c.x + halfArm, c.y - halfArm),
                                end = Offset(c.x - halfArm, c.y + halfArm),
                                strokeWidth = strokePx,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Knockout starburst impact rays radiating cleanly from the battle spot
                    val sparkT = (t / 0.44f).coerceIn(0f, 1f)
                    if (sparkT < 0.99f) {
                        val sparkAlpha = (1f - sparkT) * (1f - sparkT) * 0.85f
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val innerR = (14.dp + 18.dp * sparkT).toPx()
                            val outerR = (20.dp + 28.dp * sparkT).toPx()
                            val angles = listOf(-30.0, -90.0, -150.0, 30.0, 90.0, 150.0)
                            angles.forEachIndexed { idx, deg ->
                                val rad = deg * PI / 180.0
                                val rayColor = if (idx % 2 == 0) crossRed else ringInk
                                drawLine(
                                    color = rayColor.copy(alpha = sparkAlpha),
                                    start = Offset(
                                        targetLocal.x + (cos(rad) * innerR).toFloat(),
                                        targetLocal.y + (sin(rad) * innerR).toFloat()
                                    ),
                                    end = Offset(
                                        targetLocal.x + (cos(rad) * outerR).toFloat(),
                                        targetLocal.y + (sin(rad) * outerR).toFloat()
                                    ),
                                    strokeWidth = 1.8.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun computeTurfWarFrame(
    u: Float,
    dir: Float,
    dpPx: Float
): ScuffleFrame {
    return when {
        // Exchange 1 (0.00..0.28): Ring rams X -> X gets indignant and shoves Ring back!
        u < 0.28f -> {
            val p = u / 0.28f
            if (p < 0.44f) {
                val q = p / 0.44f
                val bump = sin(q * PI).toFloat()
                ScuffleFrame(
                    ringOffsetX = (-10f + 9f * q) * dpPx * dir,
                    ringOffsetY = -1.5f * bump * dpPx,
                    ringScaleX = 1f - 0.18f * bump,
                    ringScaleY = 1f + 0.18f * bump,
                    ringRotation = 13f * dir * bump,
                    crossOffsetX = (11f * q) * dpPx * dir,
                    crossOffsetY = -2.2f * bump * dpPx,
                    crossScaleX = 1f - 0.16f * bump,
                    crossScaleY = 1f + 0.20f * bump,
                    crossRotation = 24f * dir * q,
                    clashSparkStrength = bump,
                    clashPointX = 1f * dpPx * dir
                )
            } else {
                // X puffs up and shoves Ring backward!
                val q = (p - 0.44f) / 0.56f
                val shove = sin(q * PI).toFloat()
                val easeQ = 1f - (1f - q) * (1f - q)
                ScuffleFrame(
                    ringOffsetX = (-1f - 12f * easeQ) * dpPx * dir,
                    ringOffsetY = -2.5f * shove * dpPx,
                    ringScaleX = 1f - 0.15f * shove,
                    ringScaleY = 1f + 0.16f * shove,
                    ringRotation = -16f * dir * easeQ,
                    crossOffsetX = (11f - 12f * easeQ) * dpPx * dir,
                    crossOffsetY = -1.8f * shove * dpPx,
                    crossScaleX = 1f + 0.20f * shove,
                    crossScaleY = 1f + 0.14f * shove,
                    crossRotation = (24f - 42f * easeQ) * dir,
                    clashSparkStrength = shove * 0.9f,
                    clashPointX = -4f * dpPx * dir
                )
            }
        }

        // Exchange 2 (0.28..0.68): Nose-to-nose rapid shoving tug-of-war!
        u < 0.68f -> {
            val p = (u - 0.28f) / 0.40f
            val wave = sin(p * 3.5f * PI).toFloat()
            val clashHit = abs(sin(p * 3.5f * PI + PI / 2.0)).toFloat()
            val ringPush = (-9f + 7f * ((wave + 1f) * 0.5f)) * dpPx * dir
            val crossPush = (2f + 7f * ((wave + 1f) * 0.5f)) * dpPx * dir
            val microHop = sin(p * 11f * PI).toFloat() * 1.8f * dpPx
            ScuffleFrame(
                ringOffsetX = ringPush,
                ringOffsetY = microHop,
                ringScaleX = 1f - 0.14f * clashHit,
                ringScaleY = 1f + 0.15f * clashHit,
                ringRotation = (8f + 10f * wave) * dir,
                crossOffsetX = crossPush,
                crossOffsetY = -microHop,
                crossScaleX = 1.04f + 0.12f * (1f - clashHit),
                crossScaleY = 1.04f + 0.12f * clashHit,
                crossRotation = (-12f + 22f * wave) * dir,
                clashSparkStrength = (clashHit * clashHit) * 0.85f,
                clashPointX = (ringPush + crossPush) * 0.5f
            )
        }

        // Exchange 3A (0.68..0.86): Ring coils back dramatically like a boxer winding up; X trembles!
        u < 0.86f -> {
            val q = (u - 0.68f) / 0.18f
            val easeOut = 1f - (1f - q) * (1f - q)
            val xTremble = sin(q * 16f * PI).toFloat() * 1.8f * dpPx * q
            ScuffleFrame(
                ringOffsetX = (-7f - 12f * easeOut) * dpPx * dir,
                ringOffsetY = 2.5f * easeOut * dpPx,
                ringScaleX = 1f - 0.24f * easeOut,
                ringScaleY = 1f + 0.26f * easeOut,
                ringRotation = -20f * dir * easeOut,
                crossOffsetX = (4f * (1f - easeOut)) * dpPx * dir + xTremble,
                crossOffsetY = -abs(xTremble) * 0.5f,
                crossScaleX = 1.12f - 0.08f * easeOut,
                crossScaleY = 1.12f + 0.06f * easeOut,
                crossRotation = sin(q * 14f * PI).toFloat() * 10f,
                clashSparkStrength = 0f,
                clashPointX = 0f
            )
        }

        // Exchange 3B (0.86..1.00): DECISIVE KNOCKOUT BODY-SLAM straight into dead center!
        else -> {
            val q = (u - 0.86f) / 0.14f
            val slam = q * q
            val crumple = ((q - 0.55f) / 0.45f).coerceIn(0f, 1f)
            ScuffleFrame(
                ringOffsetX = (-19f * (1f - slam)) * dpPx * dir,
                ringOffsetY = 2.5f * (1f - slam) * dpPx,
                ringScaleX = 0.76f + 0.50f * slam,
                ringScaleY = 1.26f - 0.44f * slam,
                ringRotation = (-20f + 34f * slam) * dir,
                crossOffsetX = 4f * crumple * dpPx * dir,
                crossOffsetY = -2f * crumple * dpPx,
                crossScaleX = 1.04f - 0.34f * crumple,
                crossScaleY = 1.16f + 0.22f * crumple,
                crossRotation = 26f * dir * crumple,
                clashSparkStrength = crumple,
                clashPointX = 2f * dpPx * dir
            )
        }
    }
}
