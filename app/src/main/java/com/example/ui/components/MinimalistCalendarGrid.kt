package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.SimpleDate
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.LocalUiCustomization
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlin.math.PI
import kotlin.math.sin

/**
 * Minimalist calendar that defaults to a compact Weekly strip and smoothly expands
 * into a full Monthly grid when dragged downward (or when the handle pill is tapped).
 *
 * Supports two visual modes:
 * - Personal Mode ([dayProgressMap] == null): thick hollow rings for completed days and crisp red X for missed active days.
 * - Group Mode ([dayProgressMap] != null): proportional green progress arcs that fill smoothly as more members read,
 *   plus tap-to-inspect any past or current day via [selectedDate] / [onSelectDate].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinimalistCalendarGrid(
    displayedMonth: SimpleDate,
    today: SimpleDate,
    completedDates: Set<String>,
    activationStartDate: SimpleDate?,
    isTrackingEnabled: Boolean,
    hideTodayFilledForFlight: Boolean,
    arrivalPulseProgress: Float,
    rootOriginY: Float,
    rootHeightPx: Float,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onTodayLongPressUndo: () -> Unit,
    onTodayNodeMeasured: (centerInRoot: Offset, diameterDp: Dp) -> Unit,
    modifier: Modifier = Modifier,
    inFlightStrikeDateIso: String? = null,
    hiddenCrossDateIso: String? = null,
    impactedStrikeDateIso: String? = null,
    impactPulseProgress: Float = 0f,
    onDayNodeMeasured: ((dateIso: String, centerInRoot: Offset, diameterDp: Dp) -> Unit)? = null,
    selectedDate: SimpleDate? = null,
    onSelectDate: ((SimpleDate) -> Unit)? = null,
    dayProgressMap: Map<String, Float>? = null,
    isExpandedMonthly: Boolean? = null,
    onExpandedMonthlyChanged: ((Boolean) -> Unit)? = null,
    flightHoldDateIso: String? = null,
    flightHoldProgress: Float? = null
) {
    val extendedColors = LocalOkudumColors.current
    val uiCustom = LocalUiCustomization.current
    val calendarStyle = uiCustom.calendar
    val ringScaleFactor = (uiCustom.safeCalendarRingScale / 100f).coerceIn(0.70f, 1.40f)
    val view = LocalView.current
    val density = LocalDensity.current

    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = isExpandedMonthly ?: internalExpanded
    fun setExpanded(newExpanded: Boolean) {
        if (newExpanded != expanded) {
            OkudumHaptics.wheelTick(view)
            internalExpanded = newExpanded
            onExpandedMonthlyChanged?.invoke(newExpanded)
        }
    }

    // Track weekly anchor date independently when in Weekly mode
    var weekAnchorDate by remember(today) { mutableStateOf(selectedDate ?: today) }
    LaunchedEffect(selectedDate) {
        if (selectedDate != null) {
            weekAnchorDate = selectedDate
        }
    }

    val currentWeekDates = remember(weekAnchorDate) {
        weekAnchorDate.weekDatesMondayFirst()
    }

    val daysInMonth = remember(displayedMonth.year, displayedMonth.month) {
        displayedMonth.daysInMonth()
    }
    val leadingBlanks = remember(displayedMonth.year, displayedMonth.month) {
        displayedMonth.firstDayOfMonthMondayBased()
    }
    val totalCells = leadingBlanks + daysInMonth
    val weekRowCount = remember(totalCells) { (totalCells + 6) / 7 }

    val dragThresholdPx = with(density) { 28.dp.toPx() }
    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }

    val headerLabel = if (expanded) {
        displayedMonth.monthYearLabelTurkish()
    } else {
        weekAnchorDate.monthYearLabelTurkish()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .pointerInput(expanded, dragThresholdPx) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccumulatedPx = 0f },
                    onDragEnd = { dragAccumulatedPx = 0f },
                    onDragCancel = { dragAccumulatedPx = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragAccumulatedPx += dragAmount
                        if (!expanded && dragAccumulatedPx > dragThresholdPx) {
                            setExpanded(true)
                            dragAccumulatedPx = 0f
                        } else if (expanded && dragAccumulatedPx < -dragThresholdPx) {
                            setExpanded(false)
                            dragAccumulatedPx = 0f
                        }
                    }
                )
            }
            .testTag("minimalist_calendar_grid"),
        contentAlignment = Alignment.Center
    ) {
        val constrainedWidth = maxWidth.coerceAtMost(396.dp)
        val maxSlotWidth = ((constrainedWidth - 12.dp) / 7f) - 2.dp
        val widthBasedNode = ((constrainedWidth - 16.dp) / 7f) - 4.dp
        val heightBasedNode = if (expanded && maxHeight > 0.dp && maxHeight != Dp.Infinity) {
            ((maxHeight - 96.dp) / weekRowCount.coerceAtLeast(5)) - 5.dp
        } else {
            36.dp
        }
        val baseNodeDiameter = minOf(widthBasedNode, heightBasedNode).coerceIn(30.dp, 38.dp)
        val nodeDiameter = (baseNodeDiameter * ringScaleFactor)
            .coerceIn(22.dp, maxSlotWidth.coerceIn(36.dp, 48.dp))
        val rowSpacing = if (weekRowCount >= 6) 4.dp else 6.dp

        Column(
            modifier = Modifier
                .widthIn(max = 396.dp)
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist Month / Week header with prev & next arrows (48dp IconButtons)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        if (expanded) {
                            onPreviousMonth()
                        } else {
                            val prev = weekAnchorDate.plusDays(-7)
                            weekAnchorDate = prev
                            onSelectDate?.invoke(prev)
                        }
                    },
                    modifier = Modifier.testTag("calendar_prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(
                            if (expanded) R.string.cd_previous_month else R.string.cd_previous_week
                        ),
                        tint = extendedColors.onCardMutedText,
                        modifier = Modifier.size(19.dp)
                    )
                }

                val toggleHeaderCd = stringResource(
                    if (expanded) R.string.cd_collapse_calendar else R.string.cd_expand_calendar
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClickLabel = toggleHeaderCd
                        ) {
                            setExpanded(!expanded)
                        }
                        .semantics { contentDescription = toggleHeaderCd }
                        .testTag("calendar_expand_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = headerLabel,
                        style = calendarStyle.applyPrimaryTypography(
                            MaterialTheme.typography.labelLarge.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                letterSpacing = 0.2.sp
                            )
                        ),
                        color = calendarStyle.textColor?.let { Color(it.toInt()) } ?: extendedColors.onCardPrimaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .primaryTextOffset(calendarStyle)
                            .testTag("calendar_month_label")
                    )
                }

                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        if (expanded) {
                            onNextMonth()
                        } else {
                            val next = weekAnchorDate.plusDays(7)
                            weekAnchorDate = next
                            onSelectDate?.invoke(next)
                        }
                    },
                    modifier = Modifier.testTag("calendar_next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(
                            if (expanded) R.string.cd_next_month else R.string.cd_next_week
                        ),
                        tint = extendedColors.onCardMutedText,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Fixed-height track above the date numbers so numbers STAY ANCHORED in place while
            // ONLY the weekday letters glide closer to or farther from the numbers.
            val weekdayGapDp = uiCustom.safeCalendarWeekdayGapDp
            val fixedWeekdayTrackHeightDp = 42.dp // 16dp letters + 26dp max gap (default 15dp centered nicely)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fixedWeekdayTrackHeightDp),
                contentAlignment = Alignment.BottomCenter
            ) {
                // Weekday initials (Turkish Monday-first: P S Ç P C C P — weekend C & P in holiday red)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .offset(y = (-weekdayGapDp).dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    SimpleDate.TURKISH_WEEKDAY_INITIALS.forEachIndexed { dayIndex, initial ->
                        val isWeekendHeader = dayIndex == 5 || dayIndex == 6
                        Box(
                            modifier = Modifier.size(width = nodeDiameter, height = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                style = calendarStyle.applySecondaryTypography(
                                    MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp
                                    )
                                ),
                                color = if (isWeekendHeader) {
                                    extendedColors.missedCrossRed
                                } else {
                                    extendedColors.onCardMutedText.copy(alpha = 0.78f)
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.secondaryTextOffset(calendarStyle)
                            )
                        }
                    }
                }
            }

            if (!expanded) {
                // ================= WEEKLY STRIP (DEFAULT) =================
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .testTag("calendar_weekly_strip"),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    currentWeekDates.forEach { cellDate ->
                        CalendarDayCell(
                            cellDate = cellDate,
                            today = today,
                            nodeDiameter = nodeDiameter,
                            completedDates = completedDates,
                            activationStartDate = activationStartDate,
                            isTrackingEnabled = isTrackingEnabled,
                            hideTodayFilledForFlight = hideTodayFilledForFlight,
                            arrivalPulseProgress = arrivalPulseProgress,
                            inFlightStrikeDateIso = inFlightStrikeDateIso,
                            hiddenCrossDateIso = hiddenCrossDateIso,
                            impactedStrikeDateIso = impactedStrikeDateIso,
                            impactPulseProgress = impactPulseProgress,
                            selectedDate = selectedDate,
                            dayProgressMap = dayProgressMap,
                            onSelectDate = onSelectDate,
                            onTodayLongPressUndo = onTodayLongPressUndo,
                            onTodayNodeMeasured = onTodayNodeMeasured,
                            onDayNodeMeasured = onDayNodeMeasured,
                            flightHoldDateIso = flightHoldDateIso,
                            flightHoldProgress = flightHoldProgress
                        )
                    }
                }
            } else {
                // ================= MONTHLY GRID (PULLED DOWN) =================
                Column(
                    verticalArrangement = Arrangement.spacedBy(rowSpacing),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .testTag("calendar_monthly_grid")
                ) {
                    for (week in 0 until weekRowCount) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (dayOfWeek in 0 until 7) {
                                val cellIndex = week * 7 + dayOfWeek
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum in 1..daysInMonth) {
                                    val cellDate = displayedMonth.withDay(dayNum)
                                    CalendarDayCell(
                                        cellDate = cellDate,
                                        today = today,
                                        nodeDiameter = nodeDiameter,
                                        completedDates = completedDates,
                                        activationStartDate = activationStartDate,
                                        isTrackingEnabled = isTrackingEnabled,
                                        hideTodayFilledForFlight = hideTodayFilledForFlight,
                                        arrivalPulseProgress = arrivalPulseProgress,
                                        inFlightStrikeDateIso = inFlightStrikeDateIso,
                                        hiddenCrossDateIso = hiddenCrossDateIso,
                                        impactedStrikeDateIso = impactedStrikeDateIso,
                                        impactPulseProgress = impactPulseProgress,
                                        selectedDate = selectedDate,
                                        dayProgressMap = dayProgressMap,
                                        onSelectDate = onSelectDate,
                                        onTodayLongPressUndo = onTodayLongPressUndo,
                                        onTodayNodeMeasured = onTodayNodeMeasured,
                                        onDayNodeMeasured = onDayNodeMeasured,
                                        flightHoldDateIso = flightHoldDateIso,
                                        flightHoldProgress = flightHoldProgress
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(nodeDiameter))
                                }
                            }
                        }
                    }
                }
            }

            // Compact visual drag pill at the bottom (no extra dead empty padding)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 7.dp, bottom = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(34.dp)
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(extendedColors.onCardPrimaryText.copy(alpha = 0.24f))
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarDayCell(
    cellDate: SimpleDate,
    today: SimpleDate,
    nodeDiameter: Dp,
    completedDates: Set<String>,
    activationStartDate: SimpleDate?,
    isTrackingEnabled: Boolean,
    hideTodayFilledForFlight: Boolean,
    arrivalPulseProgress: Float,
    inFlightStrikeDateIso: String?,
    hiddenCrossDateIso: String?,
    impactedStrikeDateIso: String?,
    impactPulseProgress: Float,
    selectedDate: SimpleDate?,
    dayProgressMap: Map<String, Float>?,
    onSelectDate: ((SimpleDate) -> Unit)?,
    onTodayLongPressUndo: () -> Unit,
    onTodayNodeMeasured: (centerInRoot: Offset, diameterDp: Dp) -> Unit,
    onDayNodeMeasured: ((dateIso: String, centerInRoot: Offset, diameterDp: Dp) -> Unit)?,
    flightHoldDateIso: String? = null,
    flightHoldProgress: Float? = null
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    val cellDateIso = cellDate.toIsoString()
    val dayNum = cellDate.day
    val isToday = cellDate == today
    val isPast = cellDate < today
    val isFuture = cellDate > today
    val isSelected = selectedDate != null && cellDate == selectedDate

    val isGroupProgressMode = dayProgressMap != null
    val isHoldingForFlight = isGroupProgressMode &&
        flightHoldDateIso != null &&
        cellDateIso == flightHoldDateIso &&
        flightHoldProgress != null
    val rawProgress = when {
        !isGroupProgressMode || isFuture -> 0f
        isHoldingForFlight -> flightHoldProgress ?: 0f
        else -> dayProgressMap?.get(cellDateIso) ?: 0f
    }
    val animatedGroupProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 280f
        ),
        label = "day_ring_progress_$cellDateIso"
    )
    val displayedGroupProgress = when {
        isHoldingForFlight -> rawProgress.coerceIn(0f, 1f)
        isGroupProgressMode && isSelected && arrivalPulseProgress > 0.001f -> rawProgress.coerceIn(0f, 1f)
        else -> animatedGroupProgress
    }

    val isInFlightStrike = cellDateIso == inFlightStrikeDateIso
    val isHiddenCross = cellDateIso == hiddenCrossDateIso
    val isImpactedStrike = cellDateIso == impactedStrikeDateIso
    val isPersistedCompleted = !isFuture && completedDates.contains(cellDateIso) && !isInFlightStrike
    val showAsCompletedRing = !isGroupProgressMode &&
        !isFuture &&
        (isPersistedCompleted || isImpactedStrike) &&
        !(isToday && hideTodayFilledForFlight)
    val isMissedPastDay = !isGroupProgressMode &&
        isPast &&
        !isPersistedCompleted &&
        !isImpactedStrike &&
        isTrackingEnabled &&
        activationStartDate != null &&
        cellDate >= activationStartDate

    val nodeCd = when {
        isToday -> stringResource(R.string.cd_today_day, dayNum)
        showAsCompletedRing || animatedGroupProgress >= 0.99f -> stringResource(R.string.cd_completed_day, dayNum)
        isMissedPastDay -> stringResource(R.string.cd_missed_day, dayNum)
        else -> stringResource(R.string.cd_uncompleted_day, dayNum)
    }

    val cellPulse = when {
        isGroupProgressMode && isSelected && arrivalPulseProgress > 0.001f -> arrivalPulseProgress
        isToday && showAsCompletedRing -> arrivalPulseProgress
        isImpactedStrike && showAsCompletedRing -> impactPulseProgress
        else -> 0f
    }

    val lockSettleScale = if (cellPulse in 0.001f..0.999f) {
        if (isImpactedStrike) {
            val damping = (1f - cellPulse) * (1f - cellPulse)
            1f + sin(cellPulse * 2.5 * PI).toFloat() * 0.22f * damping
        } else {
            1f + sin(cellPulse * PI).toFloat() * 0.08f
        }
    } else {
        1f
    }

    val rowRingColor = extendedColors.onCardRingStroke
    val rowFutureRingColor = extendedColors.onCardFutureRing
    val rowMutedTextColor = extendedColors.onCardMutedText
    val rowPrimaryTextColor = extendedColors.onCardPrimaryText
    val rowMissedRed = extendedColors.missedCrossRed
    val greenColor = extendedColors.completedGreen

    val selectedLift by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "day_selected_lift_$cellDateIso"
    )
    // Bright tactile circular FAB surface matching the reference Samsung One UI search button
    val elevatedButtonFill = if (extendedColors.isDark) {
        Color(0xFF283058)
    } else {
        Color(0xFFFFFFFF)
    }
    val elevatedButtonRim = if (extendedColors.isDark) {
        Color.White.copy(alpha = 0.16f * selectedLift)
    } else {
        Color.Black.copy(alpha = 0.045f * selectedLift)
    }

    val clickModifier = when {
        onSelectDate != null -> {
            Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    OkudumHaptics.softTap(view)
                    onSelectDate(cellDate)
                },
                onLongClick = if (isToday && (showAsCompletedRing || isPersistedCompleted)) {
                    {
                        OkudumHaptics.plusSlotPulse(view)
                        onTodayLongPressUndo()
                    }
                } else {
                    null
                }
            )
        }
        isToday && showAsCompletedRing -> {
            Modifier.combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                    OkudumHaptics.plusSlotPulse(view)
                    onTodayLongPressUndo()
                }
            )
        }
        else -> Modifier
    }

    val combinedScale = lockSettleScale * (1f + 0.04f * selectedLift)

    Box(
        modifier = Modifier
            .zIndex(if (isSelected) 2f else 0f)
            .size(nodeDiameter)
            .graphicsLayer {
                scaleX = combinedScale
                scaleY = combinedScale
            }
            .then(
                if (selectedLift > 0.01f) {
                    Modifier.shadow(
                        elevation = (7.5f * selectedLift).dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = if (extendedColors.isDark) 0.55f else 0.14f),
                        spotColor = Color.Black.copy(alpha = if (extendedColors.isDark) 0.70f else 0.22f)
                    )
                } else {
                    Modifier
                }
            )
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                val center = Offset(
                    x = pos.x + coords.size.width / 2f,
                    y = pos.y + coords.size.height / 2f
                )
                if (isToday) {
                    onTodayNodeMeasured(center, nodeDiameter)
                }
                onDayNodeMeasured?.invoke(cellDateIso, center, nodeDiameter)
            }
            .clip(CircleShape)
            .then(
                if (selectedLift > 0.01f) {
                    Modifier
                        .background(elevatedButtonFill.copy(alpha = selectedLift))
                        .border(width = 0.75.dp, color = elevatedButtonRim, shape = CircleShape)
                } else {
                    Modifier
                }
            )
            .then(clickModifier)
            .semantics { contentDescription = nodeCd }
            .testTag(
                when {
                    isToday -> "calendar_today_node"
                    isMissedPastDay -> "calendar_missed_day_$dayNum"
                    else -> "calendar_day_$dayNum"
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        val uiCustomCell = LocalUiCustomization.current
        val cellRingScale = (uiCustomCell.safeCalendarRingScale / 100f).coerceIn(0.70f, 1.40f)
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val fullRadius = size.minDimension / 2f

            if (isGroupProgressMode) {
                val strokePx = (4.6f * cellRingScale.coerceIn(0.78f, 1.25f)).dp.toPx()
                val inset = strokePx / 2f
                val arcSize = Size(
                    width = (size.width - strokePx).coerceAtLeast(0f),
                    height = (size.height - strokePx).coerceAtLeast(0f)
                )

                // Thick semi-transparent empty base ring synced to Secondary Text color (no darkening on selection)
                val isActiveDay = activationStartDate == null || cellDate >= activationStartDate
                if (isToday || isSelected || (!isFuture && isActiveDay) || displayedGroupProgress > 0.01f) {
                    val emptyRingAlpha = when {
                        isSelected -> 0.24f
                        isFuture -> 0.22f
                        else -> 0.36f
                    }
                    drawCircle(
                        color = rowMutedTextColor.copy(alpha = emptyRingAlpha),
                        radius = (fullRadius - strokePx / 2f).coerceAtLeast(0f),
                        center = center,
                        style = Stroke(width = strokePx)
                    )
                }

                // Thick proportional green arc (e.g. 1/10 members = 10% = 36°)
                if (!isFuture && displayedGroupProgress > 0.005f) {
                    drawArc(
                        color = greenColor,
                        startAngle = -90f,
                        sweepAngle = 360f * displayedGroupProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // Arrival pulse ripple when user's Okudum ring lands on this group date
                if (cellPulse in 0.01f..0.99f) {
                    val rippleAlpha = (1f - cellPulse) * (1f - cellPulse) * 0.55f
                    drawCircle(
                        color = greenColor.copy(alpha = rippleAlpha),
                        radius = fullRadius * (1f + cellPulse * 0.28f),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            } else {
                when {
                    showAsCompletedRing -> {
                        val strokePx = (4.2f * cellRingScale.coerceIn(0.78f, 1.25f)).dp.toPx()
                        drawCircle(
                            color = rowRingColor,
                            radius = (fullRadius - strokePx / 2f).coerceAtLeast(0f),
                            center = center,
                            style = Stroke(width = strokePx)
                        )

                        if (cellPulse in 0.01f..0.99f) {
                            val rippleAlpha = (1f - cellPulse) * (1f - cellPulse) * if (isImpactedStrike) 0.56f else 0.42f
                            val expandFactor = if (isImpactedStrike) 0.45f else 0.30f
                            drawCircle(
                                color = rowRingColor.copy(alpha = rippleAlpha),
                                radius = fullRadius * (1f + cellPulse * expandFactor),
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }
                    }

                    isMissedPastDay && !isHiddenCross -> {
                        val halfArm = 5.4.dp.toPx()
                        val crossStrokePx = 3.dp.toPx()
                        drawLine(
                            color = rowMissedRed,
                            start = Offset(center.x - halfArm, center.y - halfArm),
                            end = Offset(center.x + halfArm, center.y + halfArm),
                            strokeWidth = crossStrokePx,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = rowMissedRed,
                            start = Offset(center.x + halfArm, center.y - halfArm),
                            end = Offset(center.x - halfArm, center.y + halfArm),
                            strokeWidth = crossStrokePx,
                            cap = StrokeCap.Round
                        )
                    }

                    isToday -> {
                        val strokePx = (4.2f * cellRingScale.coerceIn(0.78f, 1.25f)).dp.toPx()
                        drawCircle(
                            color = rowFutureRingColor,
                            radius = (fullRadius - strokePx / 2f).coerceAtLeast(0f),
                            center = center,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
            }
        }

        val showDayNumber = isGroupProgressMode || (!isMissedPastDay && !(isToday && hideTodayFilledForFlight))
        if (showDayNumber) {
            val selectedDayTextColor = if (extendedColors.isDark) Color.White else Color(0xFF141923)
            val numberColor = when {
                isSelected && !(isGroupProgressMode && animatedGroupProgress >= 0.99f) -> selectedDayTextColor
                isFuture -> rowMutedTextColor.copy(alpha = 0.52f)
                isGroupProgressMode && animatedGroupProgress >= 0.99f -> greenColor
                isGroupProgressMode && isToday -> rowPrimaryTextColor
                isGroupProgressMode && animatedGroupProgress > 0.01f -> rowPrimaryTextColor
                showAsCompletedRing || isToday -> rowRingColor
                else -> rowMutedTextColor
            }
            val dayStyle = uiCustomCell.calendar
            val scaledDaySp = (13f * cellRingScale.coerceIn(0.82f, 1.24f)).sp
            Text(
                text = dayNum.toString(),
                style = dayStyle.applyPrimaryTypography(
                    TextStyle(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = scaledDaySp
                    )
                ),
                color = numberColor,
                maxLines = 1,
                modifier = Modifier.primaryTextOffset(dayStyle)
            )
        }
    }
}
