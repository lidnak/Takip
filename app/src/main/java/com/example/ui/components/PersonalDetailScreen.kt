package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.PersonalTracker
import com.example.data.ReadingPresetCatalog
import com.example.data.ReadingPresetKind
import com.example.data.SimpleDate
import com.example.ui.findMissedPastDates
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.LocalUiCustomization
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private val DetailMorphEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val DetailFlightArcEase = CubicBezierEasing(0.32f, 0.02f, 0.18f, 1f)

/**
 * Formats a tracker's itemName into a clean, modern Turkish detail header title
 * (e.g., "Cevşen" / "bab Cevşen" -> "Cevşen Takibi", "hizb Kur'an" -> "Kur'an Takibi",
 * "sayfa Kitap" -> "Kitap Takibi").
 */
internal fun formatTrackerDetailTitle(itemName: String, titleTemplate: String): String {
    val trimmed = itemName.trim()
    if (trimmed.isEmpty()) return titleTemplate.format("Okuma")
    val trLocale = Locale.forLanguageTag("tr")
    val lower = trimmed.lowercase(trLocale)
    if (lower.endsWith("takibi") || lower.endsWith("takip")) {
        return trimmed.replaceFirstChar { it.titlecase(trLocale) }
    }
    val cleanedBase = when {
        lower.contains("cevşen") || lower.contains("cevsen") -> "Cevşen"
        lower.contains("kur'an") || lower.contains("kuran") || lower.contains("cüz") || lower.contains("hizb") -> "Kur'an"
        lower.contains("kitap") -> "Kitap"
        lower.contains("risale") -> "Risale"
        else -> {
            // Strip common Turkish unit prefixes like "sayfa ", "bab ", "parça " if followed by a subject
            val parts = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
            val unitWords = setOf("sayfa", "bab", "cüz", "hizb", "parça", "parca", "adet", "bölüm", "bolum")
            val subject = if (parts.size > 1 && parts.first().lowercase(trLocale) in unitWords) {
                parts.drop(1).joinToString(" ")
            } else {
                trimmed
            }
            subject.replaceFirstChar { it.titlecase(trLocale) }
        }
    }
    return titleTemplate.format(cleanedBase)
}

/**
 * Crisp monochrome open-book icon (hardcover frame with rounded spine dip, dual arched solid pages,
 * and hanging notched bookmark ribbon) matching the user's reference silhouette.
 */
@Composable
fun MonochromeOpenBookIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val coverColor = tint.copy(alpha = 0.36f)
        val pageColor = tint.copy(alpha = 0.96f)
        val ribbonColor = tint.copy(alpha = 0.66f)

        // Outer hardcover U-frame with rounded center bottom spine dip
        val coverPath = Path().apply {
            moveTo(2.8f * sx, 5.3f * sy)
            lineTo(3.9f * sx, 5.3f * sy)
            lineTo(3.9f * sx, 15.5f * sy)
            cubicTo(3.9f * sx, 16.5f * sy, 4.5f * sx, 17.0f * sy, 5.5f * sx, 17.0f * sy)
            cubicTo(7.9f * sx, 17.0f * sy, 10.4f * sx, 17.1f * sy, 12.0f * sx, 18.4f * sy)
            cubicTo(13.6f * sx, 17.1f * sy, 16.1f * sx, 17.0f * sy, 18.5f * sx, 17.0f * sy)
            cubicTo(19.5f * sx, 17.0f * sy, 20.1f * sx, 16.5f * sy, 20.1f * sx, 15.5f * sy)
            lineTo(20.1f * sx, 5.3f * sy)
            lineTo(21.2f * sx, 5.3f * sy)
            cubicTo(21.8f * sx, 5.3f * sy, 22.2f * sx, 5.7f * sy, 22.2f * sx, 6.3f * sy)
            lineTo(22.2f * sx, 17.4f * sy)
            cubicTo(22.2f * sx, 18.0f * sy, 21.8f * sx, 18.5f * sy, 21.1f * sx, 18.5f * sy)
            lineTo(14.8f * sx, 18.5f * sy)
            cubicTo(13.8f * sx, 19.9f * sy, 10.2f * sx, 19.9f * sy, 9.2f * sx, 18.5f * sy)
            lineTo(2.9f * sx, 18.5f * sy)
            cubicTo(2.2f * sx, 18.5f * sy, 1.8f * sx, 18.0f * sy, 1.8f * sx, 17.4f * sy)
            lineTo(1.8f * sx, 6.3f * sy)
            cubicTo(1.8f * sx, 5.7f * sy, 2.2f * sx, 5.3f * sy, 2.8f * sx, 5.3f * sy)
            close()
        }

        // Left arched solid page
        val leftPagePath = Path().apply {
            moveTo(5.9f * sx, 3.2f * sy)
            cubicTo(8.7f * sx, 3.3f * sy, 11.45f * sx, 4.7f * sy, 11.45f * sx, 7.1f * sy)
            lineTo(11.45f * sx, 16.9f * sy)
            cubicTo(10.1f * sx, 15.8f * sy, 7.8f * sx, 15.6f * sy, 5.9f * sx, 15.6f * sy)
            cubicTo(5.2f * sx, 15.6f * sy, 4.9f * sx, 15.2f * sy, 4.9f * sx, 14.5f * sy)
            lineTo(4.9f * sx, 4.2f * sy)
            cubicTo(4.9f * sx, 3.5f * sy, 5.3f * sx, 3.2f * sy, 5.9f * sx, 3.2f * sy)
            close()
        }

        // Right arched solid page
        val rightPagePath = Path().apply {
            moveTo(18.1f * sx, 3.2f * sy)
            cubicTo(15.3f * sx, 3.3f * sy, 12.55f * sx, 4.7f * sy, 12.55f * sx, 7.1f * sy)
            lineTo(12.55f * sx, 16.9f * sy)
            cubicTo(13.9f * sx, 15.8f * sy, 16.2f * sx, 15.6f * sy, 18.1f * sx, 15.6f * sy)
            cubicTo(18.8f * sx, 15.6f * sy, 19.1f * sx, 15.2f * sy, 19.1f * sx, 14.5f * sy)
            lineTo(19.1f * sx, 4.2f * sy)
            cubicTo(19.1f * sx, 3.5f * sy, 18.7f * sx, 3.2f * sy, 18.1f * sx, 3.2f * sy)
            close()
        }

        // Hanging notched bookmark ribbon on lower right
        val ribbonPath = Path().apply {
            moveTo(14.7f * sx, 15.8f * sy)
            lineTo(16.1f * sx, 15.8f * sy)
            lineTo(16.1f * sx, 22.2f * sy)
            lineTo(15.4f * sx, 21.45f * sy)
            lineTo(14.7f * sx, 22.2f * sy)
            close()
        }

        drawPath(path = coverPath, color = coverColor)
        drawPath(path = leftPagePath, color = pageColor)
        drawPath(path = rightPagePath, color = pageColor)
        drawPath(path = ribbonPath, color = ribbonColor)
    }
}

/**
 * Large monochrome open-book centerpiece emblem matching the user's reference icon silhouette.
 */
@Composable
fun MinimalOpenBookIllustration(
    isCompletedToday: Boolean,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val bookCd = stringResource(R.string.cd_open_book_illustration)

    val monoInk by animateColorAsState(
        targetValue = if (extendedColors.isDark) Color.White else Color(0xFF171717),
        animationSpec = tween(260),
        label = "open_book_mono_ink"
    )

    Box(
        modifier = modifier
            .size(136.dp)
            .semantics { contentDescription = bookCd }
            .testTag("personal_open_book_icon"),
        contentAlignment = Alignment.Center
    ) {
        MonochromeOpenBookIcon(
            tint = monoInk.copy(alpha = if (isCompletedToday) 0.92f else 1f),
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * Unified 4-zone Detail Screen for Personal Trackers ("Şahsi Takip"), matching GroupDetailScreen:
 * 1. Top Header: Back button, bold modern title (e.g., "Cevşen Takibi"), Edit & Overflow menu.
 * 2. Elevated Minimalist Calendar: Weekly strip by default, drags down into Monthly grid.
 * 3. Middle Centerpiece: Large minimalist open-book emblem + daily target/completion info +
 *    optional reading guide pill + missed past days list (with living turf-war collision!).
 * 4. Bottom Pinned Action: Centered pill "Okudum" button with morph-to-ring + Bezier flight arc
 *    onto today's calendar cell + arrival ripple pulse & haptics.
 */
@Composable
fun PersonalDetailScreen(
    tracker: PersonalTracker,
    today: SimpleDate,
    displayedMonth: SimpleDate,
    completedDates: Set<String>,
    isCompletedToday: Boolean,
    monthlyCompletedCount: Int,
    rootOriginY: Float,
    rootHeightPx: Float,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit,
    onMarkTodayCompleted: () -> Unit,
    onMarkPastDateCompleted: (SimpleDate) -> Unit,
    onUndoTodayCompletion: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToDate: (SimpleDate) -> Unit = {},
    autoOpenGuideToken: Pair<String, Long>? = null,
    onConsumeAutoOpenGuide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val custom = LocalUiCustomization.current
    val headerStyle = custom.header
    val infoStyle = custom.info
    val calendarStyle = custom.calendar
    val membersStyle = custom.memberCards
    val actionStyle = custom.action
    val view = LocalView.current
    val density = LocalDensity.current

    BackHandler { onBack() }

    var menuExpanded by remember { mutableStateOf(false) }
    var showReadingGuide by remember { mutableStateOf(false) }
    var isCalendarExpanded by remember(tracker.id) { mutableStateOf(false) }
    var focusedDate by remember(tracker.id, today) { mutableStateOf<SimpleDate?>(null) }

    // Flying Okudum button choreography state
    var rootBoxOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var actionButtonCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var todayNodeCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var calendarNodeDiameter by remember { mutableStateOf(36.dp) }
    val dayNodeCenters = remember(tracker.id, displayedMonth.year, displayedMonth.month, isCalendarExpanded) {
        mutableStateMapOf<String, Offset>()
    }

    var isFlyingOkudum by remember(tracker.id) { mutableStateOf(false) }
    var flightRunId by remember { mutableIntStateOf(0) }
    var flightOriginSnapshot by remember { mutableStateOf(Offset.Zero) }
    var flightTargetSnapshot by remember { mutableStateOf(Offset.Zero) }
    var flightDayNumber by remember { mutableIntStateOf(today.day) }

    val morphProgress = remember { Animatable(0f) }
    val flightProgress = remember { Animatable(0f) }
    val arrivalPulseProgress = remember { Animatable(0f) }

    // Missed-day turf-war collision choreography state
    var activeStrike by remember(tracker.id) { mutableStateOf<ActiveMissedStrike?>(null) }
    var strikeRunId by remember { mutableIntStateOf(0) }
    val strikeShrinkProgress = remember { Animatable(0f) }
    val strikeFlightProgress = remember { Animatable(0f) }
    val strikeScuffleProgress = remember { Animatable(0f) }
    val strikeCrossEjectProgress = remember { Animatable(0f) }
    val strikeImpactPulseProgress = remember { Animatable(0f) }

    LaunchedEffect(flightRunId) {
        if (flightRunId == 0) return@LaunchedEffect
        isFlyingOkudum = true
        morphProgress.snapTo(0f)
        flightProgress.snapTo(0f)
        arrivalPulseProgress.snapTo(0f)

        val morphJob = launch {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 290, easing = DetailMorphEase)
            )
        }
        delay(255L)
        OkudumHaptics.morphToCircleComplete(view)

        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 470, easing = DetailFlightArcEase)
        )
        morphJob.join()

        OkudumHaptics.calendarArrivalLock(view)
        isFlyingOkudum = false

        arrivalPulseProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = DetailMorphEase)
        )
        arrivalPulseProgress.snapTo(0f)
    }

    // Missed-day living turf-war choreography (shrink -> charge -> scuffle -> knockout fling)
    LaunchedEffect(strikeRunId) {
        val currentStrike = activeStrike ?: return@LaunchedEffect
        if (strikeRunId == 0) return@LaunchedEffect

        strikeShrinkProgress.snapTo(0f)
        strikeFlightProgress.snapTo(0f)
        strikeScuffleProgress.snapTo(0f)
        strikeCrossEjectProgress.snapTo(0f)
        strikeImpactPulseProgress.snapTo(0f)

        strikeShrinkProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = DetailMorphEase)
        )
        OkudumHaptics.morphToCircleComplete(view)

        strikeFlightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 330, easing = StrikeLaunchEasing)
        )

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
                animationSpec = tween(durationMillis = 540, easing = DetailMorphEase)
            )
        }
        ejectJob.join()
        pulseJob.join()

        strikeImpactPulseProgress.snapTo(0f)
        strikeCrossEjectProgress.snapTo(0f)
        strikeScuffleProgress.snapTo(0f)
        activeStrike = null
    }

    val titleTemplate = stringResource(R.string.tracker_detail_title_suffix)
    val detailTitle = remember(tracker.itemName, titleTemplate) {
        formatTrackerDetailTitle(tracker.itemName, titleTemplate)
    }

    val personalGuide = remember(tracker, completedDates.size, isCompletedToday) {
        val offsetDays = if (isCompletedToday) (completedDates.size - 1).coerceAtLeast(0) else completedDates.size
        ReadingPresetCatalog.buildGuideForPersonal(tracker, offsetDays)
    }

    LaunchedEffect(autoOpenGuideToken, tracker.id, personalGuide) {
        val pending = autoOpenGuideToken ?: return@LaunchedEffect
        if (pending.first == tracker.id) {
            if (personalGuide != null) {
                showReadingGuide = true
            }
            onConsumeAutoOpenGuide()
        }
    }

    val activationStart = remember(tracker.startDateIso, tracker.createdAt) {
        tracker.resolvedStartDate()
    }
    val earliestMissedDate = remember(activationStart, today, completedDates, tracker.enabled) {
        if (!tracker.enabled) null
        else findMissedPastDates(activationStart, today, completedDates).firstOrNull()
    }

    val inFlightStrikeIso = activeStrike?.takeIf { it.stage != StrikeStage.EJECTING }?.dateIso
    val missedDaysInMonth = remember(
        displayedMonth.year,
        displayedMonth.month,
        today,
        completedDates,
        activationStart,
        tracker.enabled,
        inFlightStrikeIso
    ) {
        if (!tracker.enabled || activationStart == null) {
            emptyList()
        } else {
            val totalDays = displayedMonth.daysInMonth()
            buildList {
                for (day in totalDays downTo 1) {
                    val d = displayedMonth.withDay(day)
                    val iso = d.toIsoString()
                    if (d < today &&
                        d >= activationStart &&
                        (iso !in completedDates || iso == inFlightStrikeIso)
                    ) {
                        add(d)
                    }
                }
            }
        }
    }

    fun triggerOkudumWithFlight() {
        val targetCenter = dayNodeCenters[today.toIsoString()] ?: todayNodeCenterInRoot
        OkudumHaptics.softTap(view)
        onMarkTodayCompleted()
        if (actionButtonCenterInRoot != Offset.Zero && targetCenter != Offset.Zero) {
            flightOriginSnapshot = actionButtonCenterInRoot
            flightTargetSnapshot = targetCenter
            flightDayNumber = today.day
            flightRunId += 1
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootBoxOriginInRoot = coords.positionInRoot()
            }
            .testTag("personal_detail_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ================= ZONE 1: CENTERED BOLD MODERN HEADER (NO BOX, DIRECTLY ON BACKGROUND) =================
            val headerInk = headerStyle.textColor?.let { Color(it.toInt()) } ?: extendedColors.primaryText
            Box(
                modifier = Modifier
                    .fillMaxWidth(headerStyle.widthFraction)
                    .graphicsLayer {
                        translationY = with(density) { headerStyle.offsetY.dp.toPx() }
                        scaleX = headerStyle.extraWidthScaleX
                    }
                    .padding(horizontal = 6.dp, vertical = (4f * headerStyle.heightFactor).dp)
            ) {
                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        onBack()
                    },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .testTag("personal_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_list),
                        tint = headerInk
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 92.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = detailTitle,
                        style = headerStyle.applyPrimaryTypography(
                            MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                letterSpacing = (-0.4).sp
                            )
                        ),
                        color = headerInk,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .primaryTextOffset(headerStyle)
                            .testTag("personal_detail_title")
                    )
                    if (!tracker.enabled) {
                        Text(
                            text = stringResource(R.string.tracker_paused_label),
                            style = headerStyle.applySecondaryTypography(
                                MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            ),
                            color = extendedColors.mutedText,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .secondaryTextOffset(headerStyle)
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            OkudumHaptics.softTap(view)
                            onEdit()
                        },
                        modifier = Modifier.testTag("personal_detail_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = extendedColors.primaryText.copy(alpha = 0.80f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = {
                                OkudumHaptics.softTap(view)
                                menuExpanded = true
                            },
                            modifier = Modifier.testTag("personal_detail_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = extendedColors.primaryText.copy(alpha = 0.80f),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = extendedColors.sheetContainer
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(
                                            if (tracker.enabled) R.string.cd_deactivate_tracker
                                            else R.string.cd_activate_tracker
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = extendedColors.primaryText
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (tracker.enabled) Icons.Outlined.PauseCircleOutline else Icons.Outlined.PlayCircleOutline,
                                        contentDescription = null,
                                        tint = extendedColors.primaryText.copy(alpha = 0.80f)
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    OkudumHaptics.softTap(view)
                                    onToggleEnabled()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    OkudumHaptics.softTap(view)
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ================= ZONE 2: ELEVATED MINIMALIST CALENDAR (SECONDARY SURFACE) =================
            val calendarBg = calendarStyle.bgColor?.let { Color(it.toInt()) } ?: extendedColors.cardSurface
            val calendarTextOverride = calendarStyle.textColor?.let { Color(it.toInt()) }
            val calendarExtendedColors = if (calendarTextOverride != null) {
                extendedColors.copy(
                    onCardPrimaryText = calendarTextOverride,
                    onCardMutedText = calendarTextOverride.copy(alpha = 0.72f),
                    onCardRingStroke = calendarTextOverride
                )
            } else {
                extendedColors
            }
            val calendarSidePad = calendarStyle.horizontalPaddingDp(16f).dp
            Box(
                modifier = Modifier
                    .fillMaxWidth(calendarStyle.widthFraction)
                    .graphicsLayer {
                        translationY = with(density) { calendarStyle.offsetY.dp.toPx() }
                        scaleX = calendarStyle.extraWidthScaleX
                    }
                    .padding(horizontal = calendarSidePad)
                    .clip(RoundedCornerShape(calendarStyle.cornerDp.dp))
                    .background(calendarBg)
                    .padding(
                        top = (2f * calendarStyle.heightFactor).dp,
                        bottom = (2f * (calendarStyle.heightFactor - 0.8f).coerceAtLeast(0f)).dp
                    )
            ) {
                CompositionLocalProvider(LocalOkudumColors provides calendarExtendedColors) {
                    MinimalistCalendarGrid(
                        displayedMonth = displayedMonth,
                        today = today,
                        completedDates = completedDates,
                        activationStartDate = activationStart,
                        isTrackingEnabled = tracker.enabled,
                        hideTodayFilledForFlight = isFlyingOkudum,
                        arrivalPulseProgress = arrivalPulseProgress.value,
                        rootOriginY = rootOriginY,
                        rootHeightPx = rootHeightPx,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onTodayLongPressUndo = {
                            if (isCompletedToday) onUndoTodayCompletion()
                        },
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
                        selectedDate = focusedDate,
                        onSelectDate = { d ->
                            focusedDate = d
                            onJumpToDate(d)
                        },
                        isExpandedMonthly = isCalendarExpanded,
                        onExpandedMonthlyChanged = { isCalendarExpanded = it }
                    )
                }
            }

            // ================= ZONE 3: MINIMAL LARGE OPEN-BOOK CENTERPIECE =================
            val showMissedList = missedDaysInMonth.isNotEmpty()
            Spacer(modifier = Modifier.height(calendarStyle.safeSpacingDp.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(membersStyle.widthFraction)
                    .graphicsLayer {
                        translationY = with(density) { membersStyle.offsetY.dp.toPx() }
                        scaleX = membersStyle.extraWidthScaleX
                    }
                    .padding(horizontal = membersStyle.horizontalPaddingDp(24f).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (showMissedList) Arrangement.Top else Arrangement.Center
            ) {
                MinimalOpenBookIllustration(
                    isCompletedToday = isCompletedToday,
                    modifier = Modifier
                        .alpha(if (tracker.enabled) 1f else 0.42f)
                        .padding(top = if (showMissedList) 4.dp else 0.dp)
                )

                Spacer(modifier = Modifier.height(if (showMissedList) 10.dp else 18.dp))

                if (isCompletedToday) {
                    Text(
                        text = stringResource(
                            R.string.completion_message,
                            tracker.targetText(),
                            tracker.itemName
                        ),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (showMissedList) 18.sp else 21.sp,
                            lineHeight = if (showMissedList) 24.sp else 28.sp
                        ),
                        color = extendedColors.primaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("completion_confirmation_text")
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tracker.targetText(),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                lineHeight = 38.sp,
                                letterSpacing = (-0.8).sp
                            ),
                            color = extendedColors.primaryText.copy(alpha = if (tracker.enabled) 1f else 0.45f)
                        )
                        Text(
                            text = tracker.itemName,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            ),
                            color = extendedColors.primaryText.copy(alpha = if (tracker.enabled) 0.90f else 0.45f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                }

                if (monthlyCompletedCount > 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.monthly_count_summary, monthlyCompletedCount),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp
                        ),
                        color = extendedColors.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("monthly_summary_text")
                    )
                }

                if (personalGuide != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    val infoBg = infoStyle.bgColor?.let { Color(it.toInt()) } ?: extendedColors.cardSurface
                    val infoInk = infoStyle.textColor?.let { Color(it.toInt()) } ?: extendedColors.onCardPrimaryText
                    Row(
                        modifier = Modifier
                            .graphicsLayer {
                                translationY = with(density) { infoStyle.offsetY.dp.toPx() }
                            }
                            .height((48f * infoStyle.heightFactor).coerceIn(40f, 72f).dp)
                            .clip(RoundedCornerShape(infoStyle.cornerDp.dp))
                            .background(infoBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                showReadingGuide = true
                            }
                            .padding(horizontal = 20.dp)
                            .testTag("personal_open_reading_guide_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MonochromeOpenBookIcon(
                            tint = infoInk,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "${
                                stringResource(
                                    if (personalGuide.kind == ReadingPresetKind.CEVSEN) {
                                        R.string.action_read_cevsen
                                    } else {
                                        R.string.action_read_quran
                                    }
                                )
                            } · ${personalGuide.assignmentHeadline}",
                            style = infoStyle.applyPrimaryTypography(
                                MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            ),
                            color = infoInk,
                            modifier = Modifier.primaryTextOffset(infoStyle)
                        )
                    }
                }

                if (showMissedList) {
                    Spacer(modifier = Modifier.height(12.dp))
                    MissedDaysList(
                        missedDays = missedDaysInMonth,
                        launchingDateIso = activeStrike?.dateIso,
                        isBusy = activeStrike != null,
                        bottomExtraPadding = 8.dp,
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

            // ================= ZONE 4: PINNED BOTTOM OKUDUM ACTION =================
            // Uncompleted Okudum button stays strictly monochrome (Light: Black bg + White text; Dark: White bg + Black text).
            // Completed state uses the customizable "Okundu Kutusu" color.
            val monoActionBg = if (extendedColors.isDark) Color.White else Color.Black
            val monoActionInk = if (extendedColors.isDark) Color.Black else Color.White
            val actionShape = RoundedCornerShape(actionStyle.cornerDp.dp)
            val actionHeight = (56f * actionStyle.heightFactor).coerceIn(48f, 102f).dp
            val actionWidth = (224f * actionStyle.widthScale).coerceIn(132f, 360f).dp

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = with(density) { actionStyle.offsetY.dp.toPx() }
                    }
                    .padding(start = 16.dp, end = 16.dp, top = actionStyle.safeSpacingDp.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!tracker.enabled) {
                    Box(
                        modifier = Modifier
                            .width(actionWidth)
                            .height(actionHeight)
                            .clip(actionShape)
                            .background(monoActionBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                onToggleEnabled()
                            }
                            .testTag("activate_tracker_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.action_activate_tracker),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = monoActionInk
                        )
                    }
                } else {
                    val btnBg by animateColorAsState(
                        targetValue = if (isCompletedToday) {
                            extendedColors.completedGreenContainer
                        } else {
                            monoActionBg
                        },
                        animationSpec = tween(240),
                        label = "personal_bottom_okudum_bg"
                    )
                    val btnTextColor = if (isCompletedToday) {
                        extendedColors.completedGreenText
                    } else {
                        monoActionInk
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(actionWidth)
                                .height(actionHeight)
                                .onGloballyPositioned { coords ->
                                    val pos = coords.positionInRoot()
                                    actionButtonCenterInRoot = Offset(
                                        x = pos.x + coords.size.width / 2f,
                                        y = pos.y + coords.size.height / 2f
                                    )
                                }
                                .alpha(if (isFlyingOkudum) 0f else 1f)
                                .clip(actionShape)
                                .background(btnBg)
                                .clickable(
                                    enabled = !isFlyingOkudum,
                                    role = Role.Button
                                ) {
                                    if (isCompletedToday) {
                                        OkudumHaptics.softTap(view)
                                        onUndoTodayCompletion()
                                    } else {
                                        triggerOkudumWithFlight()
                                    }
                                }
                                .testTag("okudum_action_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isCompletedToday) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = btnTextColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (isCompletedToday) R.string.status_read_by_me
                                        else R.string.action_okudum
                                    ),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    ),
                                    color = btnTextColor
                                )
                            }
                        }

                        if (earliestMissedDate != null) {
                            val isViewingMissed = focusedDate == earliestMissedDate
                            val clockBg = if (isViewingMissed) {
                                extendedColors.missedCrossRed
                            } else {
                                extendedColors.missedRedContainer
                            }
                            val clockInk = if (isViewingMissed) {
                                Color.White
                            } else {
                                extendedColors.missedRedText
                            }
                            val clockSize = actionHeight.coerceIn(48.dp, 58.dp)
                            Box(
                                modifier = Modifier
                                    .size(clockSize)
                                    .clip(CircleShape)
                                    .background(clockBg)
                                    .clickable(role = Role.Button) {
                                        OkudumHaptics.softTap(view)
                                        focusedDate = earliestMissedDate
                                        onJumpToDate(earliestMissedDate)
                                    }
                                    .testTag("personal_earliest_missed_clock_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = stringResource(R.string.cd_jump_earliest_missed),
                                    tint = clockInk,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ================= FLYING OKUDUM RING OVERLAY =================
        if (isFlyingOkudum && flightOriginSnapshot != Offset.Zero && flightTargetSnapshot != Offset.Zero) {
            val flight = flightProgress.value.coerceIn(0f, 1f)
            val startLocal = flightOriginSnapshot - rootBoxOriginInRoot
            val endLocal = flightTargetSnapshot - rootBoxOriginInRoot
            val arcX = sin(flight * PI).toFloat() * with(density) { 18.dp.toPx() }
            val currentX = startLocal.x + (endLocal.x - startLocal.x) * flight + arcX
            val currentY = startLocal.y + (endLocal.y - startLocal.y) * flight
            val liftScale = 1f + sin(flight * PI).toFloat() * 0.12f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(20f),
                contentAlignment = Alignment.TopStart
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = currentX - size.width / 2f
                            translationY = currentY - size.height / 2f
                            scaleX = liftScale
                            scaleY = liftScale
                        }
                ) {
                    MorphingLiquidGlassPillToCircle(
                        pillLabel = stringResource(R.string.action_okudum),
                        dayNumber = flightDayNumber,
                        morphProgress = morphProgress.value,
                        targetCircleDiameter = calendarNodeDiameter,
                        isOnDarkBackground = extendedColors.isDark,
                        ringStrokeWidth = 4.2.dp,
                        pillWidth = 216.dp,
                        pillHeight = 56.dp,
                        interactive = false,
                        onClick = {}
                    )
                }
            }
        }

        // ================= MISSED-DAY TURF-WAR COLLISION OVERLAY =================
        val currentStrike = activeStrike
        if (currentStrike != null) {
            MissedDayCollisionOverlay(
                strike = currentStrike,
                canvasOriginInRoot = rootBoxOriginInRoot,
                targetNodeDiameter = calendarNodeDiameter,
                shrinkProgress = strikeShrinkProgress.value,
                flightProgress = strikeFlightProgress.value,
                scuffleProgress = strikeScuffleProgress.value,
                crossEjectProgress = strikeCrossEjectProgress.value
            )
        }
    }

    if (showReadingGuide && personalGuide != null) {
        ReadingGuideSheet(
            guide = personalGuide,
            isCompletedForDate = isCompletedToday,
            onMarkCompleted = { triggerOkudumWithFlight() },
            onDismiss = { showReadingGuide = false }
        )
    }
}
