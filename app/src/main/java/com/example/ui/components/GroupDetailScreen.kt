package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import java.util.Locale
import com.example.R
import com.example.data.GroupDayStatus
import com.example.data.GroupTracker
import com.example.data.InviteLinkHelper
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
import kotlin.math.PI
import kotlin.math.sin

private val GroupMorphEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val GroupFlightArcEase = CubicBezierEasing(0.32f, 0.02f, 0.18f, 1f)

/**
 * Formats a concise, clutter-free assignment range label for above the calendar
 * (e.g. ("1-10", "bab Cevşen") -> "1-10 bab", ("1-4", "hizb Kur'an") -> "1-4 hizb").
 */
private fun formatMinimalGroupRange(range: String, itemName: String): String {
    val cleanRange = range.trim()
    val trLocale = Locale.forLanguageTag("tr")
    val words = itemName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val knownUnits = setOf("bab", "sayfa", "cüz", "hizb", "parça", "parca", "bölüm", "bolum", "adet")
    val firstWord = words.firstOrNull()?.lowercase(trLocale)
    return when {
        firstWord != null && firstWord in knownUnits -> "$cleanRange ${words.first()}"
        words.size == 1 && firstWord != null &&
            !firstWord.contains("cevşen") && !firstWord.contains("cevsen") &&
            !firstWord.contains("kur'an") && !firstWord.contains("kuran") &&
            !firstWord.contains("kitap") -> "$cleanRange ${words.first()}"
        else -> cleanRange
    }
}

private sealed interface GroupSlotItem {
    val key: String
    data class Member(val uid: String) : GroupSlotItem {
        override val key: String = "member_$uid"
    }
    data class Empty(val slotId: Int) : GroupSlotItem {
        override val key: String = "empty_$slotId"
    }
}

private fun buildOrderedSlots(
    group: GroupTracker,
    currentUserId: String,
    selectedDate: SimpleDate
): List<GroupSlotItem> {
    val uids = if (group.memberUids.isNotEmpty()) group.memberUids else listOf(currentUserId)
    val totalSlots = maxOf(group.effectiveTotalSlots(), uids.size).coerceAtLeast(1)
    val placed = arrayOfNulls<GroupSlotItem>(totalSlots)
    val overflow = mutableListOf<String>()

    uids.sortedWith(
        compareBy<String> { group.effectiveSlotForUser(selectedDate, it) }
            .thenByDescending { it == currentUserId }
    ).forEach { uid ->
        val desiredIdx = (group.effectiveSlotForUser(selectedDate, uid) - 1).coerceIn(0, totalSlots - 1)
        if (placed[desiredIdx] == null) {
            placed[desiredIdx] = GroupSlotItem.Member(uid)
        } else {
            overflow.add(uid)
        }
    }

    overflow.forEach { uid ->
        val freeIdx = placed.indexOfFirst { it == null }
        if (freeIdx >= 0) placed[freeIdx] = GroupSlotItem.Member(uid)
    }

    var emptyCounter = 1
    for (i in placed.indices) {
        if (placed[i] == null) {
            placed[i] = GroupSlotItem.Empty(emptyCounter++)
        }
    }
    return placed.filterNotNull()
}

/**
 * Full-screen detail view for a Shared Reading Group ("Toplu Takip"):
 * 1. Top bar with back arrow, bold group title, pill invite code chip, edit & overflow actions.
 * 2. Expandable Weekly-to-Monthly calendar inside its own rounded box with thick proportional green rings
 *    divided by configured participantCount (e.g. 1/10 = 10%) and semi-transparent empty base rings.
 * 3. Selected date summary card with pill "Okudum" button that contracts into a ring and flies along a
 *    curved Bezier arc onto the selected calendar cell (matching Personal mode choreography!), plus
 *    "Cevşen Oku" / "Kur'an Rehberi" quick button when applicable.
 * 4. Directly visible semicircular pill roster of all group members:
 *    - Solid theme-adaptive green box (NO border) for members who read.
 *    - Solid theme-adaptive red box (NO border) for members who did NOT read on past dates.
 */
@Composable
fun GroupDetailScreen(
    group: GroupTracker,
    groupToday: SimpleDate,
    selectedDate: SimpleDate,
    displayedMonth: SimpleDate,
    progressByDate: Map<String, Float>,
    selectedDayCompletedUids: Set<String>,
    selectedDayStatus: GroupDayStatus?,
    myCompletedDates: Set<String> = emptySet(),
    currentUserId: String,
    isSignedIn: Boolean,
    isTrackingEnabled: Boolean,
    rootOriginY: Float,
    rootHeightPx: Float,
    onBack: () -> Unit,
    onSelectDate: (SimpleDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMarkDateCompleted: (SimpleDate) -> Unit,
    onUndoDateCompleted: (SimpleDate) -> Unit,
    onToggleEnabled: () -> Unit,
    onEditGroup: () -> Unit,
    onRequestLeaveGroup: () -> Unit,
    onReorderMemberPositions: (Map<String, Long>) -> Unit,
    onRequestSignIn: () -> Unit,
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
    val context = LocalContext.current
    val view = LocalView.current
    val density = LocalDensity.current

    BackHandler { onBack() }

    var isCalendarExpanded by remember(group.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showReadingGuide by remember { mutableStateOf(false) }

    // Flying Okudum button choreography state (contracts into exact fractional arc slice & lands on ring)
    var rootBoxOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var actionButtonCenterInRoot by remember { mutableStateOf(Offset.Zero) }
    var calendarNodeDiameter by remember { mutableStateOf(38.dp) }
    val dayNodeCenters = remember(group.id, displayedMonth.year, displayedMonth.month, isCalendarExpanded) {
        mutableStateMapOf<String, Offset>()
    }
    var isFlyingOkudum by remember(group.id) { mutableStateOf(false) }
    var flightRunId by remember { mutableIntStateOf(0) }
    var flightOriginSnapshot by remember { mutableStateOf(Offset.Zero) }
    var flightTargetSnapshot by remember { mutableStateOf(Offset.Zero) }
    var flightDayNumber by remember { mutableIntStateOf(selectedDate.day) }
    var flightTargetDateIso by remember(group.id) { mutableStateOf<String?>(null) }
    var flightPrevProgress by remember(group.id) { mutableFloatStateOf(0f) }
    var flightStartAngleDeg by remember(group.id) { mutableFloatStateOf(-90f) }
    var flightSweepAngleDeg by remember(group.id) { mutableFloatStateOf(360f) }

    val morphProgress = remember { Animatable(0f) }
    val flightProgress = remember { Animatable(0f) }
    val arrivalPulseProgress = remember { Animatable(0f) }

    LaunchedEffect(flightRunId) {
        if (flightRunId == 0) return@LaunchedEffect
        isFlyingOkudum = true
        morphProgress.snapTo(0f)
        flightProgress.snapTo(0f)
        arrivalPulseProgress.snapTo(0f)

        val morphJob = launch {
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 290, easing = GroupMorphEase)
            )
        }
        delay(255L)
        OkudumHaptics.morphToCircleComplete(view)

        flightProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 460, easing = GroupFlightArcEase)
        )
        morphJob.join()

        OkudumHaptics.calendarArrivalLock(view)
        isFlyingOkudum = false

        arrivalPulseProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 480, easing = GroupMorphEase)
        )
        arrivalPulseProgress.snapTo(0f)
    }

    val isOwner = !isSignedIn || group.ownerId == currentUserId
    val totalSlots = group.effectiveTotalSlots()
    val completedCount = selectedDayCompletedUids.size
    val isMeDoneForSelected = currentUserId in selectedDayCompletedUids
    val isSelectedToday = selectedDate == groupToday
    val isSelectedYesterday = selectedDate == groupToday.plusDays(-1)
    val isSelectedPast = selectedDate < groupToday

    // Live drag-and-drop slot list (1..N) — rotates daily across calendar dates!
    val slots = remember(group.id) {
        mutableStateListOf<GroupSlotItem>().apply {
            addAll(buildOrderedSlots(group, currentUserId, selectedDate))
        }
    }
    val rosterListState = rememberLazyListState()
    var draggingKey by remember(group.id) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(group.id) { mutableFloatStateOf(0f) }
    var measuredRowHeightPx by remember(group.id) { mutableFloatStateOf(0f) }
    var listViewportTopInRoot by remember(group.id) { mutableFloatStateOf(0f) }
    var listViewportBottomInRoot by remember(group.id) { mutableFloatStateOf(0f) }
    var activeDragPointerRootY by remember(group.id) { mutableFloatStateOf(0f) }
    val rowTopInRootMap = remember(group.id) { mutableStateMapOf<String, Float>() }
    val memberSpacingDp = membersStyle.safeSpacingDp.dp
    val rowSpacingPx = with(density) { memberSpacingDp.toPx() }

    fun performSwapIfNeeded(slotKey: String) {
        val stepPx = (if (measuredRowHeightPx > 10f) measuredRowHeightPx else 160f) + rowSpacingPx
        val threshold = stepPx * 0.55f
        while (true) {
            val currentIdx = slots.indexOfFirst { it.key == slotKey }
            if (currentIdx < 0) break
            if (dragOffsetY > threshold && currentIdx < slots.lastIndex) {
                val tmp = slots[currentIdx + 1]
                slots[currentIdx + 1] = slots[currentIdx]
                slots[currentIdx] = tmp
                dragOffsetY -= stepPx
                OkudumHaptics.wheelTick(view)
            } else if (dragOffsetY < -threshold && currentIdx > 0) {
                val tmp = slots[currentIdx - 1]
                slots[currentIdx - 1] = slots[currentIdx]
                slots[currentIdx] = tmp
                dragOffsetY += stepPx
                OkudumHaptics.wheelTick(view)
            } else {
                break
            }
        }
    }

    // Smooth edge auto-scroll when dragging a member near the top or bottom of the roster viewport
    val autoScrollZonePx = with(density) { 88.dp.toPx() }
    val maxAutoScrollStepPx = with(density) { 18.dp.toPx() }
    LaunchedEffect(draggingKey) {
        val activeKey = draggingKey ?: return@LaunchedEffect
        while (draggingKey == activeKey) {
            val topBound = listViewportTopInRoot
            val bottomBound = listViewportBottomInRoot
            val pointerY = activeDragPointerRootY
            if (bottomBound > topBound) {
                val scrollDelta = when {
                    pointerY < topBound + autoScrollZonePx -> {
                        val ratio = ((topBound + autoScrollZonePx - pointerY) / autoScrollZonePx)
                            .coerceIn(0.15f, 1.4f)
                        -maxAutoScrollStepPx * ratio
                    }
                    pointerY > bottomBound - autoScrollZonePx -> {
                        val ratio = ((pointerY - (bottomBound - autoScrollZonePx)) / autoScrollZonePx)
                            .coerceIn(0.15f, 1.4f)
                        maxAutoScrollStepPx * ratio
                    }
                    else -> 0f
                }
                if (scrollDelta != 0f) {
                    val consumed = rosterListState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        dragOffsetY += consumed
                        performSwapIfNeeded(activeKey)
                    }
                }
            }
            delay(16L)
        }
    }

    LaunchedEffect(
        group.id,
        group.memberUids,
        group.memberPositions,
        group.participantCount,
        group.startDateIso,
        selectedDate,
        draggingKey
    ) {
        if (draggingKey == null) {
            val fresh = buildOrderedSlots(group, currentUserId, selectedDate)
            val needsSync = fresh.size != slots.size ||
                fresh.indices.any { i -> fresh[i].key != slots[i].key }
            if (needsSync) {
                slots.clear()
                slots.addAll(fresh)
            }
        }
    }

    val liveMySlotPosition = slots.indexOfFirst { it is GroupSlotItem.Member && it.uid == currentUserId }
        .let { idx -> if (idx >= 0) idx + 1 else group.effectiveSlotForUser(selectedDate, currentUserId) }

    val myAssignment = group.targetTextForSlot(selectedDate, liveMySlotPosition)
    val unitLabel = group.displayUnitName()
    val minimalRangeLabel = remember(myAssignment, unitLabel) {
        if (unitLabel.isNotBlank()) "$myAssignment $unitLabel" else myAssignment
    }
    val readingGuide = remember(group, selectedDate, currentUserId, liveMySlotPosition) {
        ReadingPresetCatalog.buildGuideForGroup(
            group = group,
            date = selectedDate,
            userId = currentUserId,
            slotPositionOverride = liveMySlotPosition
        )
    }

    val resolvedGroupId = group.inviteCode.ifBlank { group.id }
    LaunchedEffect(autoOpenGuideToken, resolvedGroupId, readingGuide) {
        val pending = autoOpenGuideToken ?: return@LaunchedEffect
        if (pending.first == resolvedGroupId || pending.first == group.id) {
            if (readingGuide != null) {
                showReadingGuide = true
            }
            onConsumeAutoOpenGuide()
        }
    }

    val detailTitle = group.displayTitle()
    val isSinglePerson = group.isSinglePersonMode()
    val inviteShareUrl = remember(group.inviteCode) {
        InviteLinkHelper.buildShareUrl(group.inviteCode)
    }

    fun shareInviteLink() {
        val shareText = context.getString(
            R.string.share_invite_link_message,
            detailTitle,
            inviteShareUrl,
            group.inviteCode
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    val defaultMemberName = stringResource(R.string.default_member_name)

    val activationStart = remember(group.startDateIso, groupToday) {
        SimpleDate.fromIsoString(group.startDateIso) ?: groupToday
    }
    val earliestMissedDate = remember(activationStart, groupToday, myCompletedDates, isTrackingEnabled) {
        if (!isTrackingEnabled) null
        else findMissedPastDates(activationStart, groupToday, myCompletedDates).firstOrNull()
    }

    fun triggerOkudumWithFlight() {
        val targetIso = selectedDate.toIsoString()
        val targetCenter = dayNodeCenters[targetIso]
        val prevCount = selectedDayCompletedUids.size
        val safeSlots = totalSlots.coerceAtLeast(1)
        val prevProgress = (prevCount.toFloat() / safeSlots.toFloat()).coerceIn(0f, 1f)
        val startDeg = -90f + 360f * prevProgress
        val sweepDeg = if (safeSlots <= 1) 360f else (360f / safeSlots.toFloat()).coerceIn(14f, 360f)

        OkudumHaptics.softTap(view)
        if (actionButtonCenterInRoot != Offset.Zero && targetCenter != null) {
            flightOriginSnapshot = actionButtonCenterInRoot
            flightTargetSnapshot = targetCenter
            flightDayNumber = selectedDate.day
            flightTargetDateIso = targetIso
            flightPrevProgress = prevProgress
            flightStartAngleDeg = startDeg
            flightSweepAngleDeg = sweepDeg
            flightRunId += 1
        }
        onMarkDateCompleted(selectedDate)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootBoxOriginInRoot = coords.positionInRoot()
            }
            .testTag("group_detail_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ================= ZONE 1: SPACIOUS MODERN HEADER (NO BOX, DIRECTLY ON BACKGROUND) =================
            val headerInk = headerStyle.textColor?.let { Color(it.toInt()) } ?: extendedColors.primaryText
            Row(
                modifier = Modifier
                    .fillMaxWidth(headerStyle.widthFraction)
                    .graphicsLayer {
                        translationY = with(density) { headerStyle.offsetY.dp.toPx() }
                        scaleX = headerStyle.extraWidthScaleX
                    }
                    .padding(horizontal = 6.dp, vertical = (4f * headerStyle.heightFactor).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        OkudumHaptics.softTap(view)
                        onBack()
                    },
                    modifier = Modifier.testTag("group_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_to_list),
                        tint = headerInk
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 6.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = detailTitle,
                        style = headerStyle.applyPrimaryTypography(
                            MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                letterSpacing = (-0.4).sp
                            )
                        ),
                        color = headerInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .primaryTextOffset(headerStyle)
                            .testTag("group_detail_title")
                    )

                    if (!isSignedIn) {
                        Text(
                            text = stringResource(R.string.group_guest_pill),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = extendedColors.onCardPrimaryText,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(percent = 50))
                                .background(extendedColors.cardSurface)
                                .clickable(role = Role.Button) {
                                    OkudumHaptics.softTap(view)
                                    onRequestSignIn()
                                }
                                .padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSignedIn && group.inviteCode.isNotBlank()) {
                        IconButton(
                            onClick = {
                                OkudumHaptics.softTap(view)
                                shareInviteLink()
                            },
                            modifier = Modifier.testTag("group_detail_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share_invite_link),
                                tint = headerInk.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            OkudumHaptics.softTap(view)
                            onEditGroup()
                        },
                        modifier = Modifier.testTag("group_detail_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = headerInk.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box {
                        IconButton(
                            onClick = {
                                OkudumHaptics.softTap(view)
                                menuExpanded = true
                            },
                            modifier = Modifier.testTag("group_detail_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = headerInk.copy(alpha = 0.85f),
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
                                        text = stringResource(R.string.action_leave_group),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    OkudumHaptics.softTap(view)
                                    onRequestLeaveGroup()
                                },
                                modifier = Modifier.testTag("group_detail_leave_menu_item")
                            )
                        }
                    }
                }
            }

            // ================= MINIMAL ASSIGNMENT STRIP (ABOVE CALENDAR) =================
            val customInfoBg = infoStyle.bgColor?.let { Color(it.toInt()) }
            val customInfoInk = infoStyle.textColor?.let { Color(it.toInt()) }
            val infoPillShape = RoundedCornerShape(infoStyle.cornerDp.dp)
            val infoPillHeight = (40f * infoStyle.heightFactor).coerceIn(32f, 72f).dp
            val infoSidePad = infoStyle.horizontalPaddingDp(16f).dp
            val infoSpacingDp = (infoStyle.safeSpacingDp * 0.6f).dp

            Spacer(modifier = Modifier.height((headerStyle.safeSpacingDp * 0.35f).dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth(infoStyle.widthFraction)
                    .graphicsLayer {
                        translationY = with(density) { infoStyle.offsetY.dp.toPx() }
                        scaleX = infoStyle.extraWidthScaleX
                    }
                    .padding(horizontal = infoSidePad, vertical = 4.dp)
                    .testTag("group_selected_day_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                val rangePillBg by animateColorAsState(
                    targetValue = if (isMeDoneForSelected) {
                        extendedColors.completedGreenContainer
                    } else {
                        customInfoBg ?: extendedColors.cardSurface
                    },
                    animationSpec = tween(240),
                    label = "group_range_pill_bg"
                )
                val rangePillInk = if (isMeDoneForSelected) {
                    extendedColors.completedGreenText
                } else {
                    customInfoInk ?: extendedColors.onCardPrimaryText
                }

                Row(
                    modifier = Modifier
                        .height(infoPillHeight)
                        .clip(infoPillShape)
                        .background(rangePillBg)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = minimalRangeLabel,
                        style = infoStyle.applyPrimaryTypography(
                            MaterialTheme.typography.titleMedium.copy(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        ),
                        color = rangePillInk,
                        maxLines = 1,
                        modifier = Modifier.primaryTextOffset(infoStyle)
                    )
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = rangePillInk.copy(alpha = 0.45f)
                    )
                    Text(
                        text = "$completedCount/$totalSlots",
                        style = infoStyle.applySecondaryTypography(
                            MaterialTheme.typography.labelLarge.copy(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        ),
                        color = if (completedCount > 0 && !isMeDoneForSelected) {
                            extendedColors.completedGreen
                        } else {
                            rangePillInk.copy(alpha = 0.78f)
                        },
                        maxLines = 1,
                        modifier = Modifier.secondaryTextOffset(infoStyle)
                    )
                }

                if (readingGuide != null) {
                    val guideBg = customInfoBg ?: extendedColors.cardSurface
                    val guideInk = customInfoInk ?: extendedColors.onCardPrimaryText
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(infoPillHeight)
                            .clip(infoPillShape)
                            .background(guideBg)
                            .clickable(role = Role.Button) {
                                OkudumHaptics.softTap(view)
                                showReadingGuide = true
                            }
                            .padding(horizontal = 14.dp)
                            .testTag("group_open_reading_guide_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonochromeOpenBookIcon(
                            tint = guideInk,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = stringResource(
                                if (readingGuide.kind == ReadingPresetKind.CEVSEN) {
                                    R.string.action_read_cevsen
                                } else {
                                    R.string.action_read_quran
                                }
                            ),
                            style = infoStyle.applySecondaryTypography(
                                MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            ),
                            color = guideInk,
                            maxLines = 1,
                            modifier = Modifier.secondaryTextOffset(infoStyle)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(infoSpacingDp))

            // ================= ZONES 2 & 3: PINNED FROSTED CALENDAR OVER PROGRESSIVELY BLURRED ROSTER =================
            val calendarBg = calendarStyle.bgColor?.let { Color(it.toInt()) } ?: extendedColors.cardSurface
            val calendarTextOverride = calendarStyle.textColor?.let { Color(it.toInt()) }
            val calendarSidePad = calendarStyle.horizontalPaddingDp(16f).dp
            val calendarShape = RoundedCornerShape(calendarStyle.cornerDp.dp)
            val calendarOffsetYPx = with(density) { calendarStyle.offsetY.dp.toPx() }
            val frostedCalendarBg = calendarBg.copy(
                alpha = if (extendedColors.isDark) 0.87f else 0.89f
            )
            val calendarBorderColor = if (extendedColors.isDark) {
                Color.White.copy(alpha = 0.11f)
            } else {
                Color.Black.copy(alpha = 0.06f)
            }
            val calendarShadowAmbient = Color.Black.copy(
                alpha = if (extendedColors.isDark) 0.24f else 0.08f
            )
            val calendarShadowSpot = Color.Black.copy(
                alpha = if (extendedColors.isDark) 0.30f else 0.11f
            )
            val calendarExtendedColors = if (calendarTextOverride != null) {
                extendedColors.copy(
                    onCardPrimaryText = calendarTextOverride,
                    onCardMutedText = calendarTextOverride.copy(alpha = 0.72f),
                    onCardRingStroke = calendarTextOverride
                )
            } else {
                extendedColors
            }

            val membersBgOverride = membersStyle.bgColor?.let { Color(it.toInt()) }
            val membersInkOverride = membersStyle.textColor?.let { Color(it.toInt()) }
            val membersSidePad = membersStyle.horizontalPaddingDp(16f).dp
            val calendarBottomGap = calendarStyle.safeSpacingDp.dp
            val calendarBottomGapPx = with(density) { calendarBottomGap.toPx() }
            val blurLengthDp = custom.safeScrollBlurLengthDp
            val blurStrengthDp = custom.safeScrollBlurStrengthDp
            val blurEngageDistancePx = with(density) { 18.dp.toPx() }
            val maxProgressiveBlurPx = with(density) { blurStrengthDp.dp.toPx() }
            val extraFadeApproachPx = with(density) { blurLengthDp.dp.toPx() }
            val maxBlurApproachPx = with(density) { (blurLengthDp * 1.15f).dp.toPx() }

            var calendarHeightPx by remember(group.id) { mutableIntStateOf(0) }
            var calendarBottomInRoot by remember(group.id) { mutableFloatStateOf(0f) }
            val calendarHeightDp = if (calendarHeightPx > 0) {
                with(density) { calendarHeightPx.toDp() }
            } else {
                112.dp
            }
            var listTopInRoot by remember(group.id) { mutableFloatStateOf(0f) }
            var actionZoneHeightPx by remember(group.id) { mutableIntStateOf(0) }
            var actionButtonTopInRoot by remember(group.id) { mutableFloatStateOf(0f) }
            var actionButtonHeightPx by remember(group.id) { mutableIntStateOf(0) }
            val actionZoneHeightDp = if (actionZoneHeightPx > 0) {
                with(density) { actionZoneHeightPx.toDp() }
            } else {
                92.dp
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (isSinglePerson) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = calendarHeightDp + calendarBottomGap,
                                bottom = actionZoneHeightDp + 12.dp
                            )
                            .fillMaxWidth(membersStyle.widthFraction)
                            .align(Alignment.Center)
                            .graphicsLayer {
                                translationY = with(density) { membersStyle.offsetY.dp.toPx() }
                                scaleX = membersStyle.extraWidthScaleX
                            }
                            .padding(horizontal = 24.dp)
                            .testTag("group_single_person_center"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        MinimalOpenBookIllustration(
                            isCompletedToday = isMeDoneForSelected,
                            modifier = Modifier.alpha(if (isTrackingEnabled) 1f else 0.42f)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = minimalRangeLabel,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            ),
                            color = membersInkOverride ?: extendedColors.primaryText,
                            textAlign = TextAlign.Center
                        )
                        if (group.isEffectivelyFlexible()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.group_flexible_badge, group.resolvedTargetDays()),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = membersInkOverride?.copy(alpha = 0.75f) ?: extendedColors.mutedText,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height((44f * membersStyle.heightFactor).coerceIn(38f, 72f).dp)
                                .clip(RoundedCornerShape(membersStyle.cornerDp.dp))
                                .background(membersBgOverride ?: extendedColors.cardSurface)
                                .clickable(role = Role.Button) {
                                    OkudumHaptics.softTap(view)
                                    if (isSignedIn && group.inviteCode.isNotBlank()) {
                                        shareInviteLink()
                                    } else {
                                        onRequestSignIn()
                                    }
                                }
                                .padding(horizontal = 18.dp)
                                .testTag("group_single_share_invite_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = membersInkOverride ?: extendedColors.onCardPrimaryText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.group_single_invite_cta),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = membersInkOverride ?: extendedColors.onCardPrimaryText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = rosterListState,
                        userScrollEnabled = draggingKey == null,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                val top = coords.positionInRoot().y
                                listTopInRoot = top
                                listViewportTopInRoot = top + calendarHeightPx
                                listViewportBottomInRoot = top + coords.size.height - actionZoneHeightPx
                            }
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                                translationY = with(density) { membersStyle.offsetY.dp.toPx() }
                            }
                            .drawWithContent {
                                drawContent()
                                if (draggingKey == null && size.height > 1f) {
                                    val hasFadeZone = blurLengthDp > 0.5f || blurStrengthDp > 0.5f
                                    if (calendarHeightPx > 0) {
                                        val scrollPx = if (rosterListState.firstVisibleItemIndex > 0) {
                                            1000f
                                        } else {
                                            rosterListState.firstVisibleItemScrollOffset.toFloat()
                                        }
                                        val scrollEngagement = (scrollPx / blurEngageDistancePx).coerceIn(0f, 1f)
                                        val calBottom = (calendarHeightPx.toFloat() + calendarOffsetYPx).coerceAtLeast(0f)
                                        val fadeLeadPx = (calendarBottomGapPx.coerceAtMost(extraFadeApproachPx + calendarBottomGapPx * 0.45f)) +
                                            (extraFadeApproachPx * scrollEngagement)
                                        val maskEndY = (calBottom + fadeLeadPx).coerceAtMost(size.height)
                                        if (maskEndY > 1f) {
                                            val s0 = ((calBottom * 0.25f) / size.height).coerceIn(0f, 1f)
                                            val s1 = ((calBottom * 0.68f) / size.height).coerceIn(s0, 1f)
                                            val s2 = ((calBottom * 0.96f) / size.height).coerceIn(s1, 1f)
                                            val s3 = ((calBottom + fadeLeadPx * 0.42f) / size.height).coerceIn(s2, 1f)
                                            val s4 = ((calBottom + fadeLeadPx * 0.78f) / size.height).coerceIn(s3, 1f)
                                            val s5 = (maskEndY / size.height).coerceIn(s4, 1f)
                                            val fadeFactor = if (hasFadeZone) scrollEngagement else 0f
                                            val alphaAtCalEdge = if (hasFadeZone) 0.48f else 0.92f
                                            val alphaAtLeadMid = 1f - (0.26f * fadeFactor)
                                            val alphaAtLeadOuter = 1f - (0.08f * fadeFactor)
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    0f to Color.Transparent,
                                                    s0 to Color.Transparent,
                                                    s1 to Color.Black.copy(alpha = 0.16f),
                                                    s2 to Color.Black.copy(alpha = alphaAtCalEdge),
                                                    s3 to Color.Black.copy(alpha = alphaAtLeadMid),
                                                    s4 to Color.Black.copy(alpha = alphaAtLeadOuter),
                                                    s5 to Color.Black,
                                                    1f to Color.Black
                                                ),
                                                blendMode = BlendMode.DstIn
                                            )
                                        }
                                    }

                                    // Soft progressive fade strictly from where the Okudum button starts downward
                                    if (actionButtonTopInRoot > 0f && listTopInRoot > 0f) {
                                        val layoutInfo = rosterListState.layoutInfo
                                        val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                                        val remainingBottomPx = if (lastVisible == null) {
                                            0f
                                        } else if (lastVisible.index < layoutInfo.totalItemsCount - 1) {
                                            1000f
                                        } else {
                                            val contentBottom = lastVisible.offset + lastVisible.size + layoutInfo.afterContentPadding
                                            (contentBottom - layoutInfo.viewportEndOffset).toFloat().coerceAtLeast(0f)
                                        }
                                        val bottomEngagement = (remainingBottomPx / blurEngageDistancePx).coerceIn(0f, 1f)
                                        val buttonTopY = (actionButtonTopInRoot - listTopInRoot).coerceIn(0f, size.height)
                                        val belowButtonSpan = (size.height - buttonTopY).coerceAtLeast(1f)
                                        if (buttonTopY < size.height - 1f && bottomEngagement > 0.001f) {
                                            val b0 = (buttonTopY / size.height).coerceIn(0f, 1f)
                                            val b1 = ((buttonTopY + belowButtonSpan * 0.18f) / size.height).coerceIn(b0, 1f)
                                            val b2 = ((buttonTopY + belowButtonSpan * 0.44f) / size.height).coerceIn(b1, 1f)
                                            val b3 = ((buttonTopY + belowButtonSpan * 0.72f) / size.height).coerceIn(b2, 1f)
                                            val b4 = ((buttonTopY + belowButtonSpan * 0.92f) / size.height).coerceIn(b3, 1f)
                                            val fadeScale = if (hasFadeZone) bottomEngagement else bottomEngagement * 0.45f
                                            val alpha1 = 1f - (0.20f * fadeScale)
                                            val alpha2 = 1f - (0.52f * fadeScale)
                                            val alpha3 = 1f - (0.84f * fadeScale)
                                            val alpha4 = 1f - fadeScale
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    0f to Color.Black,
                                                    b0 to Color.Black,
                                                    b1 to Color.Black.copy(alpha = alpha1),
                                                    b2 to Color.Black.copy(alpha = alpha2),
                                                    b3 to Color.Black.copy(alpha = alpha3),
                                                    b4 to Color.Black.copy(alpha = alpha4),
                                                    1f to Color.Black.copy(alpha = alpha4)
                                                ),
                                                blendMode = BlendMode.DstIn
                                            )
                                        }
                                    }
                                }
                            }
                            .testTag("group_detail_scroll"),
                        contentPadding = PaddingValues(
                            start = membersSidePad,
                            end = membersSidePad,
                            top = calendarHeightDp + calendarBottomGap,
                            bottom = actionZoneHeightDp + 6.dp
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(memberSpacingDp)
                    ) {

                        // Draggable Slot Roster (1..N): Long-press any member & drag up/down with edge auto-scroll!
                        item(key = "draggable_slot_roster") {
                            fun commitCurrentOrder() {
                                val updatedPositions = buildMap<String, Long> {
                                    slots.forEachIndexed { idx, slot ->
                                        if (slot is GroupSlotItem.Member) {
                                            val basePos = group.basePositionFromEffectiveSlot(idx + 1, selectedDate)
                                            put(slot.uid, basePos.toLong())
                                        }
                                    }
                                }
                                if (updatedPositions.isNotEmpty()) {
                                    onReorderMemberPositions(updatedPositions)
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(membersStyle.widthFraction)
                                    .graphicsLayer { scaleX = membersStyle.extraWidthScaleX }
                                    .testTag("group_draggable_roster"),
                                verticalArrangement = Arrangement.spacedBy(memberSpacingDp)
                            ) {
                                slots.forEachIndexed { index, slot ->
                                    val slotPosition = index + 1
                                    val slotRange = group.targetTextForSlot(selectedDate, slotPosition)
                                    val isDraggingThis = draggingKey == slot.key

                                    key(slot.key) {
                                        val rowModifier = Modifier
                                            .fillMaxWidth()
                                            .zIndex(if (isDraggingThis) 10f else 0f)
                                            .onGloballyPositioned { coords ->
                                                if (!isDraggingThis) {
                                                    rowTopInRootMap[slot.key] = coords.positionInRoot().y
                                                }
                                            }
                                            .onSizeChanged { size ->
                                                if (size.height > 0) {
                                                    measuredRowHeightPx = size.height.toFloat()
                                                }
                                            }
                                            .graphicsLayer {
                                                if (isDraggingThis) {
                                                    translationY = dragOffsetY
                                                    scaleX = 1.03f
                                                    scaleY = 1.03f
                                                    shape = RoundedCornerShape(membersStyle.cornerDp.dp)
                                                    clip = false
                                                    shadowElevation = 18f
                                                    ambientShadowColor = Color.Black.copy(alpha = 0.22f)
                                                    spotShadowColor = Color.Black.copy(alpha = 0.28f)
                                                    alpha = 1f
                                                    renderEffect = null
                                                } else {
                                                    val scrollPx = if (rosterListState.firstVisibleItemIndex > 0) {
                                                        1000f
                                                    } else {
                                                        rosterListState.firstVisibleItemScrollOffset.toFloat()
                                                    }
                                                    val topEngagement = (scrollPx / blurEngageDistancePx).coerceIn(0f, 1f)
                                                    val layoutInfo = rosterListState.layoutInfo
                                                    val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                                                    val remainingBottomPx = if (lastVisible == null) {
                                                        0f
                                                    } else if (lastVisible.index < layoutInfo.totalItemsCount - 1) {
                                                        1000f
                                                    } else {
                                                        val contentBottom = lastVisible.offset + lastVisible.size + layoutInfo.afterContentPadding
                                                        (contentBottom - layoutInfo.viewportEndOffset).toFloat().coerceAtLeast(0f)
                                                    }
                                                    val bottomEngagement = (remainingBottomPx / blurEngageDistancePx).coerceIn(0f, 1f)
                                                    val rowTopY = rowTopInRootMap[slot.key]
                                                    val hasBlur = blurLengthDp > 0.5f || blurStrengthDp > 0.5f

                                                    var combinedBlurFactor = 0f
                                                    if (rowTopY != null && hasBlur) {
                                                        if (topEngagement > 0.001f && calendarBottomInRoot > 0f) {
                                                            val blurLeadPx = maxBlurApproachPx * topEngagement
                                                            val calDepthPx = calendarHeightPx.toFloat()
                                                                .coerceAtLeast(with(density) { 80.dp.toPx() }) * 0.42f
                                                            val startY = calendarBottomInRoot + blurLeadPx
                                                            val endY = calendarBottomInRoot - calDepthPx
                                                            val rawT = ((startY - rowTopY) / (startY - endY).coerceAtLeast(1f))
                                                                .coerceIn(0f, 1f)
                                                            val smoothT = rawT * rawT * (3f - 2f * rawT)
                                                            combinedBlurFactor = maxOf(combinedBlurFactor, smoothT * topEngagement)
                                                        }
                                                        if (bottomEngagement > 0.001f && actionButtonTopInRoot > 0f) {
                                                            val rowBottomY = rowTopY + measuredRowHeightPx
                                                            val buttonDepthPx = actionButtonHeightPx.toFloat()
                                                                .coerceAtLeast(with(density) { 56.dp.toPx() }) * 0.85f
                                                            val startY = actionButtonTopInRoot
                                                            val endY = actionButtonTopInRoot + buttonDepthPx
                                                            val rawT = ((rowBottomY - startY) / (endY - startY).coerceAtLeast(1f))
                                                                .coerceIn(0f, 1f)
                                                            val smoothT = rawT * rawT * (3f - 2f * rawT)
                                                            combinedBlurFactor = maxOf(combinedBlurFactor, smoothT * bottomEngagement)
                                                        }
                                                    }

                                                    if (combinedBlurFactor > 0.001f) {
                                                        val blurPx = combinedBlurFactor * maxProgressiveBlurPx
                                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx >= 0.5f) {
                                                            renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
                                                        } else {
                                                            renderEffect = null
                                                        }
                                                        alpha = 1f - (combinedBlurFactor * 0.28f)
                                                        val recessScale = 1f - (combinedBlurFactor * 0.016f)
                                                        scaleX = recessScale
                                                        scaleY = recessScale
                                                    } else {
                                                        renderEffect = null
                                                        alpha = 1f
                                                        scaleX = 1f
                                                        scaleY = 1f
                                                    }
                                                }
                                            }

                                        when (slot) {
                                            is GroupSlotItem.Member -> {
                                                val uid = slot.uid
                                                val isRead = uid in selectedDayCompletedUids
                                                val isMissedPast = !isRead && isSelectedPast
                                                val isMe = uid == currentUserId
                                                val rawName = group.memberNames[uid]
                                                    ?.takeIf { it.isNotBlank() }
                                                    ?: selectedDayStatus?.completedNames?.get(uid)?.takeIf { it.isNotBlank() }
                                                    ?: defaultMemberName
                                                val displayName = if (isMe) {
                                                    "$rawName (${stringResource(R.string.member_you_suffix)})"
                                                } else {
                                                    rawName
                                                }

                                                val dragModifier = rowModifier.pointerInput(slot.key, selectedDate) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = { startOffset ->
                                                            OkudumHaptics.morphToCircleComplete(view)
                                                            val rowTop = rowTopInRootMap[slot.key] ?: listViewportTopInRoot
                                                            activeDragPointerRootY = rowTop + startOffset.y
                                                            draggingKey = slot.key
                                                            dragOffsetY = 0f
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            activeDragPointerRootY += dragAmount.y
                                                            dragOffsetY += dragAmount.y
                                                            performSwapIfNeeded(slot.key)
                                                        },
                                                        onDragEnd = {
                                                            draggingKey = null
                                                            dragOffsetY = 0f
                                                            OkudumHaptics.calendarArrivalLock(view)
                                                            commitCurrentOrder()
                                                        },
                                                        onDragCancel = {
                                                            draggingKey = null
                                                            dragOffsetY = 0f
                                                        }
                                                    )
                                                }

                                                GroupMemberRosterRow(
                                                    uid = uid,
                                                    displayName = displayName,
                                                    slotPosition = slotPosition,
                                                    assignmentRange = slotRange,
                                                    itemName = unitLabel,
                                                    isRead = isRead,
                                                    isMissedPast = isMissedPast,
                                                    isDragging = isDraggingThis,
                                                    modifier = dragModifier
                                                )
                                            }

                                            is GroupSlotItem.Empty -> {
                                                GroupEmptySlotRow(
                                                    slotPosition = slotPosition,
                                                    assignmentRange = slotRange,
                                                    itemName = unitLabel,
                                                    modifier = rowModifier
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Guest sign-in nudge card if browsing offline
                        if (!isSignedIn) {
                            item(key = "guest_sync_hint") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth(membersStyle.widthFraction)
                                        .graphicsLayer { scaleX = membersStyle.extraWidthScaleX }
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(membersStyle.cornerDp.dp))
                                        .background(membersBgOverride ?: extendedColors.cardSurface)
                                        .clickable(role = Role.Button) {
                                            OkudumHaptics.softTap(view)
                                            onRequestSignIn()
                                        }
                                        .padding(horizontal = 20.dp, vertical = (14f * membersStyle.heightFactor).dp)
                                        .testTag("group_detail_guest_sign_in"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Groups,
                                        contentDescription = null,
                                        tint = membersInkOverride ?: extendedColors.onCardPrimaryText,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.group_auth_subtitle),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = membersInkOverride?.copy(alpha = 0.78f) ?: extendedColors.onCardMutedText,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Pinned frosted calendar card floating gracefully above the scrolling roster
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .zIndex(5f)
                        .fillMaxWidth(calendarStyle.widthFraction)
                        .graphicsLayer {
                            translationY = calendarOffsetYPx
                            scaleX = calendarStyle.extraWidthScaleX
                        }
                        .padding(horizontal = calendarSidePad)
                        .onGloballyPositioned { coords ->
                            calendarHeightPx = coords.size.height
                            calendarBottomInRoot = coords.positionInRoot().y + calendarOffsetYPx + coords.size.height
                        }
                        .shadow(
                            elevation = 8.dp,
                            shape = calendarShape,
                            clip = false,
                            ambientColor = calendarShadowAmbient,
                            spotColor = calendarShadowSpot
                        )
                        .clip(calendarShape)
                        .background(frostedCalendarBg)
                        .border(
                            width = 1.dp,
                            color = calendarBorderColor,
                            shape = calendarShape
                        )
                        .padding(
                            top = (2f * calendarStyle.heightFactor).dp,
                            bottom = (2f * (calendarStyle.heightFactor - 0.8f).coerceAtLeast(0f)).dp
                        )
                ) {
                    CompositionLocalProvider(LocalOkudumColors provides calendarExtendedColors) {
                        MinimalistCalendarGrid(
                            displayedMonth = displayedMonth,
                            today = groupToday,
                            completedDates = emptySet(),
                            activationStartDate = activationStart,
                            isTrackingEnabled = isTrackingEnabled,
                            hideTodayFilledForFlight = false,
                            arrivalPulseProgress = arrivalPulseProgress.value,
                            rootOriginY = rootOriginY,
                            rootHeightPx = rootHeightPx,
                            onPreviousMonth = onPreviousMonth,
                            onNextMonth = onNextMonth,
                            onTodayLongPressUndo = {
                                if (isSelectedToday && isMeDoneForSelected) {
                                    onUndoDateCompleted(selectedDate)
                                }
                            },
                            onTodayNodeMeasured = { _, diameter ->
                                calendarNodeDiameter = diameter
                            },
                            onDayNodeMeasured = { dateIso, center, diameter ->
                                dayNodeCenters[dateIso] = center
                                calendarNodeDiameter = diameter
                            },
                            selectedDate = selectedDate,
                            onSelectDate = onSelectDate,
                            dayProgressMap = progressByDate,
                            isExpandedMonthly = isCalendarExpanded,
                            onExpandedMonthlyChanged = { isCalendarExpanded = it },
                            flightHoldDateIso = if (isFlyingOkudum) flightTargetDateIso else null,
                            flightHoldProgress = if (isFlyingOkudum) flightPrevProgress else null
                        )
                    }
                }
                // ================= ZONE 4: FLOATING FROSTED BOTTOM OKUDUM ACTION OVER PROGRESSIVELY BLURRED ROSTER =================
                // Uncompleted Okudum button stays strictly monochrome (Light: Black bg + White text; Dark: White bg + Black text).
                // Completed state uses the "Okundu Kutusu" color (completedGreenContainer / completedGreenText).
                val monoActionBg = if (extendedColors.isDark) Color.White else Color.Black
                val monoActionInk = if (extendedColors.isDark) Color.Black else Color.White
                val actionShape = RoundedCornerShape(actionStyle.cornerDp.dp)
                val actionHeight = (56f * actionStyle.heightFactor).coerceIn(48f, 102f).dp
                val actionWidth = (224f * actionStyle.widthScale).coerceIn(132f, 360f).dp
                val btnBg by animateColorAsState(
                    targetValue = if (isMeDoneForSelected) {
                        extendedColors.completedGreenContainer
                    } else {
                        monoActionBg
                    },
                    animationSpec = tween(240),
                    label = "group_bottom_okudum_bg"
                )
                val frostedActionBg = btnBg.copy(
                    alpha = if (extendedColors.isDark) 0.90f else 0.92f
                )
                val btnContentColor = if (isMeDoneForSelected) {
                    extendedColors.completedGreenText
                } else {
                    monoActionInk
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(5f)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = with(density) { actionStyle.offsetY.dp.toPx() }
                        }
                        .onGloballyPositioned { coords ->
                            actionZoneHeightPx = coords.size.height
                        }
                        .padding(start = 16.dp, end = 16.dp, top = actionStyle.safeSpacingDp.dp, bottom = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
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
                                    actionButtonTopInRoot = pos.y
                                    actionButtonHeightPx = coords.size.height
                                    actionButtonCenterInRoot = Offset(
                                        x = pos.x + coords.size.width / 2f,
                                        y = pos.y + coords.size.height / 2f
                                    )
                                }
                                .alpha(if (isFlyingOkudum) 0f else 1f)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = actionShape,
                                    clip = false,
                                    ambientColor = calendarShadowAmbient,
                                    spotColor = calendarShadowSpot
                                )
                                .clip(actionShape)
                                .background(frostedActionBg)
                                .border(
                                    width = 1.dp,
                                    color = calendarBorderColor,
                                    shape = actionShape
                                )
                                .clickable(
                                    enabled = !isFlyingOkudum,
                                    role = Role.Button
                                ) {
                                    if (isMeDoneForSelected) {
                                        OkudumHaptics.softTap(view)
                                        onUndoDateCompleted(selectedDate)
                                    } else {
                                        triggerOkudumWithFlight()
                                    }
                                }
                                .testTag("group_okudum_action_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isMeDoneForSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = btnContentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        if (isMeDoneForSelected) R.string.status_read_by_me
                                        else R.string.action_okudum
                                    ),
                                    style = actionStyle.applyPrimaryTypography(
                                        MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp
                                        )
                                    ),
                                    color = btnContentColor,
                                    modifier = Modifier.primaryTextOffset(actionStyle)
                                )
                            }
                        }

                        if (earliestMissedDate != null) {
                            val isViewingMissed = selectedDate == earliestMissedDate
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
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = CircleShape,
                                        clip = false,
                                        ambientColor = calendarShadowAmbient,
                                        spotColor = calendarShadowSpot
                                    )
                                    .clip(CircleShape)
                                    .background(clockBg.copy(alpha = 0.92f))
                                    .border(
                                        width = 1.dp,
                                        color = calendarBorderColor,
                                        shape = CircleShape
                                    )
                                    .clickable(role = Role.Button) {
                                        OkudumHaptics.softTap(view)
                                        onSelectDate(earliestMissedDate)
                                    }
                                    .testTag("group_earliest_missed_clock_button"),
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
                        ringStrokeWidth = 4.6.dp,
                        pillWidth = 216.dp,
                        pillHeight = 56.dp,
                        accentColorOverride = extendedColors.completedGreen,
                        onAccentColorOverride = extendedColors.completedGreenText,
                        targetStartAngleDeg = flightStartAngleDeg,
                        targetSweepAngleDeg = flightSweepAngleDeg,
                        interactive = false,
                        onClick = {}
                    )
                }
            }
        }
    }

    if (showReadingGuide && readingGuide != null) {
        ReadingGuideSheet(
            guide = readingGuide,
            isCompletedForDate = isMeDoneForSelected,
            onMarkCompleted = { triggerOkudumWithFlight() },
            onDismiss = { showReadingGuide = false }
        )
    }
}

@Composable
private fun GroupMemberRosterRow(
    uid: String,
    displayName: String,
    slotPosition: Int,
    assignmentRange: String,
    itemName: String,
    isRead: Boolean,
    isMissedPast: Boolean,
    isDragging: Boolean,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val cardsStyle = LocalUiCustomization.current.memberCards
    val rowShape = RoundedCornerShape(cardsStyle.cornerDp.dp)
    val verticalPad = (13f * cardsStyle.heightFactor).dp
    val customBg = cardsStyle.bgColor?.let { Color(it.toInt()) }
    val customInk = cardsStyle.textColor?.let { Color(it.toInt()) }

    val rowBg by animateColorAsState(
        targetValue = when {
            isRead -> extendedColors.completedGreenContainer
            isMissedPast -> extendedColors.missedRedContainer
            else -> customBg ?: extendedColors.cardSurface
        },
        animationSpec = tween(260),
        label = "member_row_bg_$uid"
    )

    val primaryTextColor = when {
        isRead -> extendedColors.completedGreenText
        isMissedPast -> extendedColors.missedRedText
        else -> customInk ?: extendedColors.onCardPrimaryText
    }
    val secondaryTextColor = when {
        isRead -> extendedColors.completedGreenText.copy(alpha = 0.84f)
        isMissedPast -> extendedColors.missedRedText.copy(alpha = 0.84f)
        else -> customInk?.copy(alpha = 0.78f) ?: extendedColors.onCardMutedText
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowBg)
            .padding(start = 14.dp, end = 14.dp, top = verticalPad, bottom = verticalPad)
            .testTag("group_member_row_$uid"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Semicircular status avatar badge (no harsh borders)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isRead -> primaryTextColor.copy(alpha = 0.16f)
                        isMissedPast -> primaryTextColor.copy(alpha = 0.16f)
                        else -> extendedColors.onCardChipSurface
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                isRead -> {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.status_read_done),
                        tint = primaryTextColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                isMissedPast -> {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.status_not_read_past),
                        tint = primaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                else -> {
                    Text(
                        text = slotPosition.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = extendedColors.onCardPrimaryText
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = displayName,
                style = cardsStyle.applyPrimaryTypography(
                    MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                ),
                color = primaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .primaryTextOffset(cardsStyle)
            )
            Text(
                text = stringResource(
                    R.string.member_slot_date_assignment_line,
                    slotPosition,
                    assignmentRange,
                    itemName
                ),
                style = cardsStyle.applySecondaryTypography(
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                ),
                color = secondaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .secondaryTextOffset(cardsStyle)
            )
        }

        // Bold status pill
        Box(
            modifier = Modifier
                .secondaryTextOffset(cardsStyle)
                .clip(RoundedCornerShape(percent = 50))
                .background(
                    when {
                        isRead || isMissedPast -> primaryTextColor.copy(alpha = 0.14f)
                        else -> extendedColors.onCardChipSurface
                    }
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = when {
                    isRead -> stringResource(R.string.status_read_done)
                    isMissedPast -> stringResource(R.string.status_not_read_past)
                    else -> stringResource(R.string.status_waiting)
                },
                style = cardsStyle.applySecondaryTypography(
                    MaterialTheme.typography.labelSmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                ),
                color = when {
                    isRead -> primaryTextColor
                    isMissedPast -> primaryTextColor
                    else -> extendedColors.onCardMutedText
                }
            )
        }

        Icon(
            imageVector = Icons.Rounded.DragHandle,
            contentDescription = stringResource(R.string.cd_drag_to_reorder),
            tint = if (isDragging) primaryTextColor else secondaryTextColor.copy(alpha = 0.72f),
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun GroupEmptySlotRow(
    slotPosition: Int,
    assignmentRange: String,
    itemName: String,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val cardsStyle = LocalUiCustomization.current.memberCards
    val verticalPad = (12f * cardsStyle.heightFactor).dp
    val customBg = cardsStyle.bgColor?.let { Color(it.toInt()) } ?: extendedColors.cardSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(0.68f)
            .clip(RoundedCornerShape(cardsStyle.cornerDp.dp))
            .background(customBg)
            .padding(start = 14.dp, end = 16.dp, top = verticalPad, bottom = verticalPad)
            .testTag("group_empty_slot_$slotPosition"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(extendedColors.onCardChipSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = slotPosition.toString(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = extendedColors.onCardMutedText
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.group_empty_slot_name, slotPosition),
                style = cardsStyle.applyPrimaryTypography(
                    MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                ),
                color = extendedColors.onCardMutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .primaryTextOffset(cardsStyle)
            )
            Text(
                text = stringResource(
                    R.string.member_slot_date_assignment_line,
                    slotPosition,
                    assignmentRange,
                    itemName
                ),
                style = cardsStyle.applySecondaryTypography(
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                ),
                color = extendedColors.onCardMutedText.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .secondaryTextOffset(cardsStyle)
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(extendedColors.onCardChipSurface)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = stringResource(R.string.group_empty_slot_status),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = extendedColors.onCardMutedText
            )
        }
    }
}
