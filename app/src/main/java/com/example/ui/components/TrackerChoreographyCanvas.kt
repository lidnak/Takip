package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.SimpleDate
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private enum class CompletionPhase {
    IDLE,
    MORPHING_TO_RING,
    FLYING_TO_CALENDAR,
    COMPLETED
}

private val RefinedEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val RefinedFluidArc = CubicBezierEasing(0.32f, 0.02f, 0.18f, 1f)

/**
 * Shared 50/50 vertical choreography canvas used by both "Şahsi Takip" and "Toplu Takip":
 * - Upper 1/2: Giant bold target number/range with exact-width fitted item label underneath,
 *   OR the minimalist circular calendar grid when today is marked completed.
 * - Lower 1/2: Large pill "Okudum" button that contracts into a hollow date ring (haptic #1),
 *   glides along a Bezier arc into today's calendar slot (haptic #2), while the upper number
 *   and item name descend gracefully into "Bugün [sayı] [okunacak şey] okudunuz".
 */
@Composable
fun TrackerChoreographyCanvas(
    trackerKey: String,
    targetDisplayText: String,
    itemName: String,
    today: SimpleDate,
    displayedMonth: SimpleDate,
    completedDates: Set<String>,
    activationStartDate: SimpleDate?,
    isTrackingEnabled: Boolean,
    isCompletedToday: Boolean,
    monthlyCompletedCount: Int,
    isRollerOpen: Boolean,
    rootOriginY: Float,
    rootHeightPx: Float,
    onMarkTodayCompleted: () -> Unit,
    onMarkPastDateCompleted: (SimpleDate) -> Unit,
    onUndoTodayCompletion: () -> Unit,
    onActivateTracker: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
    lowerSupplementaryContent: (@Composable (isDarkBehindLower: Boolean) -> Unit)? = null
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val extendedColors = LocalOkudumColors.current

    var phase by remember(trackerKey) {
        mutableStateOf(
            if (isCompletedToday) CompletionPhase.COMPLETED else CompletionPhase.IDLE
        )
    }
    var animationRunId by remember { mutableIntStateOf(0) }
    var animatingKey by remember { mutableStateOf("") }

    val morphProgress = remember { Animatable(if (isCompletedToday) 1f else 0f) }
    val flightProgress = remember { Animatable(if (isCompletedToday) 1f else 0f) }
    val counterExitProgress = remember { Animatable(if (isCompletedToday) 1f else 0f) }
    val confirmationRevealProgress = remember { Animatable(if (isCompletedToday) 1f else 0f) }
    val calendarRevealProgress = remember { Animatable(if (isCompletedToday) 1f else 0f) }
    val arrivalPulseProgress = remember { Animatable(0f) }

    // Missed-day turf-war collision state & animatables
    var activeStrike by remember(trackerKey) { mutableStateOf<ActiveMissedStrike?>(null) }
    var strikeRunId by remember { mutableIntStateOf(0) }
    val strikeShrinkProgress = remember { Animatable(0f) }
    val strikeFlightProgress = remember { Animatable(0f) }
    val strikeScuffleProgress = remember { Animatable(0f) }
    val strikeCrossEjectProgress = remember { Animatable(0f) }
    val strikeImpactPulseProgress = remember { Animatable(0f) }

    var canvasOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var upperCounterCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var lowerActionCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var todayNodeCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var calendarNodeDiameter by remember { mutableStateOf(36.dp) }
    var isCalendarExpanded by remember(trackerKey) { mutableStateOf(false) }
    val dayNodeCenters = remember(trackerKey, displayedMonth.year, displayedMonth.month, isCalendarExpanded) {
        androidx.compose.runtime.mutableStateMapOf<String, Offset>()
    }

    LaunchedEffect(trackerKey, isCompletedToday) {
        val isMidAnimationForSame = animatingKey == trackerKey &&
            (phase == CompletionPhase.MORPHING_TO_RING || phase == CompletionPhase.FLYING_TO_CALENDAR)

        if (!isMidAnimationForSame) {
            if (isCompletedToday) {
                phase = CompletionPhase.COMPLETED
                morphProgress.snapTo(1f)
                flightProgress.snapTo(1f)
                counterExitProgress.snapTo(1f)
                confirmationRevealProgress.snapTo(1f)
                calendarRevealProgress.snapTo(1f)
                arrivalPulseProgress.snapTo(0f)
            } else {
                phase = CompletionPhase.IDLE
                morphProgress.snapTo(0f)
                flightProgress.snapTo(0f)
                counterExitProgress.snapTo(0f)
                confirmationRevealProgress.snapTo(0f)
                calendarRevealProgress.snapTo(0f)
                arrivalPulseProgress.snapTo(0f)
            }
        }
    }

    LaunchedEffect(animationRunId) {
        if (animationRunId == 0) return@LaunchedEffect

        animatingKey = trackerKey
        phase = CompletionPhase.MORPHING_TO_RING
        morphProgress.snapTo(0f)
        flightProgress.snapTo(0f)
        counterExitProgress.snapTo(0f)
        confirmationRevealProgress.snapTo(0f)
        calendarRevealProgress.snapTo(0f)
        arrivalPulseProgress.snapTo(0f)

        // 1. Upper counter glides softly down and fades away while the pill morphs
        launch {
            counterExitProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 300, easing = RefinedEaseOut)
            )
        }

        // 2. Minimalist circular calendar grid fades into the upper half
        launch {
            delay(110L)
            calendarRevealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 440, easing = RefinedEaseOut)
            )
        }

        // 3. Pill contracts into a hollow date ring in the lower half (zero text overlap!)
        val morphJob = launch {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 310, easing = RefinedEaseOut)
            )
        }

        delay(275L)
        OkudumHaptics.morphToCircleComplete(view)

        // 4. Hollow date ring lifts and glides along a clean arc into today's calendar slot.
        //    Only as the circle approaches and settles into its calendar slot does the lower
        //    confirmation sentence begin fading in smoothly!
        phase = CompletionPhase.FLYING_TO_CALENDAR
        val confirmJob = launch {
            delay(310L)
            confirmationRevealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = RefinedEaseOut)
            )
        }

        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 490, easing = RefinedFluidArc)
        )
        morphJob.join()

        OkudumHaptics.calendarArrivalLock(view)
        phase = CompletionPhase.COMPLETED
        animatingKey = ""

        arrivalPulseProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = RefinedEaseOut)
        )
        arrivalPulseProgress.snapTo(0f)
        confirmJob.join()
    }

    // Missed-day turf-war choreography: shrink tick -> charge -> living scuffle over the spot -> knockout fling into oblivion!
    LaunchedEffect(strikeRunId) {
        val currentStrike = activeStrike ?: return@LaunchedEffect
        if (strikeRunId == 0) return@LaunchedEffect

        strikeShrinkProgress.snapTo(0f)
        strikeFlightProgress.snapTo(0f)
        strikeScuffleProgress.snapTo(0f)
        strikeCrossEjectProgress.snapTo(0f)
        strikeImpactPulseProgress.snapTo(0f)

        // Phase A: Shrink & morph tapped tick into hollow day ring
        strikeShrinkProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = RefinedEaseOut)
        )
        OkudumHaptics.morphToCircleComplete(view)

        // Phase B: Charge up along curved arc to the clash edge beside the red X
        strikeFlightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 330, easing = StrikeLaunchEasing)
        )

        // Phase C: Living turf-war ("yer kavgası") right on the calendar cell with tactile shove haptics!
        activeStrike = currentStrike.copy(stage = StrikeStage.SCUFFLING)
        val scuffleHapticsJob = launch {
            OkudumHaptics.wheelTick(view)
            delay(130L)
            OkudumHaptics.softTap(view)
            delay(125L)
            OkudumHaptics.wheelTick(view)
            delay(115L)
            OkudumHaptics.wheelTick(view)
        }
        strikeScuffleProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 680, easing = LinearEasing)
        )
        scuffleHapticsJob.join()

        // Phase D: KNOCKOUT! Lock hollow ring with elastic victory bounce, fire heavy haptic, fling red X into oblivion!
        OkudumHaptics.calendarArrivalLock(view)
        activeStrike = currentStrike.copy(stage = StrikeStage.EJECTING)

        val ejectJob = launch {
            strikeCrossEjectProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 580, easing = CrossEjectEasing)
            )
        }
        val pulseJob = launch {
            strikeImpactPulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 540, easing = RefinedEaseOut)
            )
        }
        ejectJob.join()
        pulseJob.join()

        strikeImpactPulseProgress.snapTo(0f)
        strikeCrossEjectProgress.snapTo(0f)
        strikeScuffleProgress.snapTo(0f)
        activeStrike = null
    }

    val backdropScale by animateFloatAsState(
        targetValue = if (isRollerOpen) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 340f
        ),
        label = "roller_backdrop_scale"
    )

    val inFlightStrikeIso = activeStrike?.takeIf { it.stage != StrikeStage.EJECTING }?.dateIso
    val missedDaysInMonth = remember(
        displayedMonth.year,
        displayedMonth.month,
        today,
        completedDates,
        activationStartDate,
        isTrackingEnabled,
        inFlightStrikeIso
    ) {
        if (!isTrackingEnabled || activationStartDate == null) {
            emptyList()
        } else {
            val totalDays = displayedMonth.daysInMonth()
            buildList {
                for (day in totalDays downTo 1) {
                    val d = displayedMonth.withDay(day)
                    val iso = d.toIsoString()
                    if (d < today &&
                        d >= activationStartDate &&
                        (iso !in completedDates || iso == inFlightStrikeIso)
                    ) {
                        add(d)
                    }
                }
            }
        }
    }

    val counterExit = counterExitProgress.value.coerceIn(0f, 1f)
    val confirmationReveal = confirmationRevealProgress.value.coerceIn(0f, 1f)
    val reveal = calendarRevealProgress.value.coerceIn(0f, 1f)
    val flight = flightProgress.value.coerceIn(0f, 1f)

    val hasValidFlightTarget = todayNodeCenterInRoot != Offset.Zero &&
        lowerActionCenterInRoot != Offset.Zero

    val arcCurveOffsetX = sin(flight * PI).toFloat() * with(density) { 14.dp.toPx() }
    val flightDeltaX = if (hasValidFlightTarget) {
        (todayNodeCenterInRoot.x - lowerActionCenterInRoot.x) * flight + arcCurveOffsetX
    } else {
        0f
    }
    val flightDeltaY = if (hasValidFlightTarget) {
        (todayNodeCenterInRoot.y - lowerActionCenterInRoot.y) * flight
    } else {
        0f
    }
    val flightLiftScale = 1f + sin(flight * PI).toFloat() * 0.10f

    val exitDeltaY = with(density) { 42.dp.toPx() } * counterExit

    val isDarkSurface = extendedColors.isDark
    val isDarkBehindActionControl = isDarkSurface
    val isDarkBehindLowerText = isDarkSurface
    val isDarkBehindCounter = isDarkSurface

    val counterInkColor = extendedColors.primaryText
    val lowerPrimaryTextColor = extendedColors.primaryText
    val lowerMutedTextColor = extendedColors.mutedText

    val confirmationText = stringResource(
        R.string.completion_message,
        targetDisplayText,
        itemName
    )

    val showMissedList = phase == CompletionPhase.COMPLETED && missedDaysInMonth.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                canvasOriginInRoot = coords.positionInRoot()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = backdropScale
                    scaleY = backdropScale
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ================= UPPER HALF (50% CANVAS) =================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (phase != CompletionPhase.IDLE) {
                    val calScale = 0.93f + 0.07f * reveal
                    MinimalistCalendarGrid(
                        displayedMonth = displayedMonth,
                        today = today,
                        completedDates = completedDates,
                        activationStartDate = activationStartDate,
                        isTrackingEnabled = isTrackingEnabled,
                        hideTodayFilledForFlight = phase != CompletionPhase.COMPLETED,
                        arrivalPulseProgress = arrivalPulseProgress.value,
                        rootOriginY = rootOriginY,
                        rootHeightPx = rootHeightPx,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onTodayLongPressUndo = onUndoTodayCompletion,
                        onTodayNodeMeasured = { center, diameter ->
                            todayNodeCenterInRoot = center
                            calendarNodeDiameter = diameter
                        },
                        inFlightStrikeDateIso = activeStrike?.takeIf { it.stage != StrikeStage.EJECTING }?.dateIso,
                        hiddenCrossDateIso = activeStrike?.takeIf { it.stage == StrikeStage.SCUFFLING }?.dateIso,
                        impactedStrikeDateIso = activeStrike?.takeIf { it.stage == StrikeStage.EJECTING }?.dateIso,
                        impactPulseProgress = strikeImpactPulseProgress.value,
                        onDayNodeMeasured = { dateIso, center, diameter ->
                            dayNodeCenters[dateIso] = center
                            calendarNodeDiameter = diameter
                        },
                        isExpandedMonthly = isCalendarExpanded,
                        onExpandedMonthlyChanged = { isCalendarExpanded = it },
                        modifier = Modifier.graphicsLayer {
                            alpha = reveal
                            scaleX = calScale
                            scaleY = calScale
                        }
                    )
                }

                val counterAlpha = (1f - counterExit).coerceIn(0f, 1f) * if (isTrackingEnabled) 1f else 0.34f
                if (counterAlpha > 0.01f && phase != CompletionPhase.COMPLETED) {
                    val counterScale = 1f - counterExit * 0.16f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                if (phase == CompletionPhase.IDLE) {
                                    val pos = coords.positionInRoot()
                                    upperCounterCenterInRoot = Offset(
                                        x = pos.x + coords.size.width / 2f,
                                        y = pos.y + coords.size.height / 2f
                                    )
                                }
                            }
                            .graphicsLayer {
                                translationY = exitDeltaY
                                scaleX = counterScale
                                scaleY = counterScale
                                alpha = counterAlpha
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = trackerKey to (targetDisplayText to itemName),
                            transitionSpec = {
                                (fadeIn(tween(260, easing = RefinedEaseOut)) +
                                    scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = RefinedEaseOut)))
                                    .togetherWith(
                                        fadeOut(tween(150)) +
                                            scaleOut(targetScale = 0.98f, animationSpec = tween(150))
                                    )
                            },
                            label = "counter_tracker_crossfade"
                        ) { (_, pair) ->
                            FittedCounterDisplay(
                                targetDisplayText = pair.first,
                                itemName = pair.second,
                                textColor = counterInkColor
                            )
                        }
                    }
                }
            }

            // ================= LOWER HALF (50% CANVAS) =================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        lowerActionCenterInRoot = Offset(
                            x = pos.x + coords.size.width / 2f,
                            y = pos.y + coords.size.height / 2f
                        )
                    },
                contentAlignment = if (showMissedList) Alignment.TopCenter else Alignment.Center
            ) {
                if (confirmationReveal > 0.01f) {
                    val settleOffsetY = (1f - confirmationReveal) * with(density) { 14.dp.toPx() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = if (showMissedList) Arrangement.Top else Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = confirmationReveal
                                translationY = settleOffsetY
                                val s = 0.96f + 0.04f * confirmationReveal
                                scaleX = s
                                scaleY = s
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .widthIn(max = 360.dp)
                                .padding(
                                    start = 32.dp,
                                    end = 32.dp,
                                    top = if (showMissedList) 8.dp else 0.dp
                                )
                        ) {
                            Text(
                                text = confirmationText,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (showMissedList) 19.sp else 23.sp,
                                    lineHeight = if (showMissedList) 26.sp else 32.sp,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = lowerPrimaryTextColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("completion_confirmation_text")
                            )

                            if (monthlyCompletedCount > 0) {
                                Spacer(modifier = Modifier.height(if (showMissedList) 4.dp else 12.dp))
                                Text(
                                    text = stringResource(R.string.monthly_count_summary, monthlyCompletedCount),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = lowerMutedTextColor,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("monthly_summary_text")
                                )
                            }
                        }

                        if (showMissedList) {
                            Spacer(modifier = Modifier.height(14.dp))
                            MissedDaysList(
                                missedDays = missedDaysInMonth,
                                launchingDateIso = activeStrike?.dateIso,
                                isBusy = activeStrike != null || isRollerOpen,
                                bottomExtraPadding = if (lowerSupplementaryContent != null) 76.dp else 16.dp,
                                onTickMissedDay = { missedDate, tickOrigin ->
                                    val iso = missedDate.toIsoString()
                                    val targetCenter = dayNodeCenters[iso]
                                    OkudumHaptics.softTap(view)
                                    onMarkPastDateCompleted(missedDate)
                                    if (tickOrigin != Offset.Zero && targetCenter != null) {
                                        activeStrike = ActiveMissedStrike(
                                            date = missedDate,
                                            dateIso = iso,
                                            originInRoot = tickOrigin,
                                            targetInRoot = targetCenter,
                                            stage = StrikeStage.APPROACHING
                                        )
                                        strikeRunId += 1
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (phase != CompletionPhase.COMPLETED) {
                    if (!isTrackingEnabled && phase == CompletionPhase.IDLE) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 32.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.tracker_paused_label),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    letterSpacing = 0.4.sp
                                ),
                                color = lowerMutedTextColor,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("tracker_paused_notice")
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            LiquidGlassActionPill(
                                label = stringResource(R.string.action_activate_tracker),
                                onClick = onActivateTracker,
                                isOnDarkBackground = isDarkBehindActionControl,
                                pillWidth = 192.dp,
                                pillHeight = 52.dp,
                                modifier = Modifier.testTag("activate_tracker_button")
                            )
                        }
                    } else {
                        MorphingLiquidGlassPillToCircle(
                            pillLabel = stringResource(R.string.action_okudum),
                            dayNumber = today.day,
                            morphProgress = morphProgress.value,
                            targetCircleDiameter = calendarNodeDiameter,
                            isOnDarkBackground = isDarkBehindActionControl,
                            ringStrokeWidth = 4.2.dp,
                            interactive = phase == CompletionPhase.IDLE && !isRollerOpen,
                            onClick = {
                                if (phase == CompletionPhase.IDLE) {
                                    OkudumHaptics.softTap(view)
                                    animatingKey = trackerKey
                                    phase = CompletionPhase.MORPHING_TO_RING
                                    onMarkTodayCompleted()
                                    animationRunId += 1
                                }
                            },
                            modifier = Modifier
                                .zIndex(5f)
                                .graphicsLayer {
                                    translationX = flightDeltaX
                                    translationY = flightDeltaY
                                    scaleX = flightLiftScale
                                    scaleY = flightLiftScale
                                }
                                .testTag("okudum_action_button")
                        )
                    }
                }

                // Optional compact bottom slot (used by Toplu Takip for live shared group progress pill)
                if (lowerSupplementaryContent != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp, start = 20.dp, end = 20.dp)
                    ) {
                        lowerSupplementaryContent(isDarkBehindLowerText)
                    }
                }
            }
        }

        // Full-canvas overlay for missed-day turf-war collision & red X ejection into oblivion
        val currentStrike = activeStrike
        if (currentStrike != null) {
            MissedDayCollisionOverlay(
                strike = currentStrike,
                canvasOriginInRoot = canvasOriginInRoot,
                targetNodeDiameter = calendarNodeDiameter,
                shrinkProgress = strikeShrinkProgress.value,
                flightProgress = strikeFlightProgress.value,
                scuffleProgress = strikeScuffleProgress.value,
                crossEjectProgress = strikeCrossEjectProgress.value
            )
        }
    }
}
