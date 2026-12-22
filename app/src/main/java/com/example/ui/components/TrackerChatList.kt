package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PauseCircleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import com.example.R
import com.example.data.GroupReadingPreset
import com.example.data.GroupTracker
import com.example.data.InviteLinkHelper
import com.example.data.PersonalReadingPreset
import com.example.data.PersonalTracker
import com.example.data.ReadingPresetCatalog
import com.example.data.ReadingPresetKind
import com.example.data.SimpleDate
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.LocalUiCustomization
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.util.OkudumHaptics

private sealed interface UnifiedRowEntry {
    val key: String
    data class Personal(val tracker: PersonalTracker) : UnifiedRowEntry {
        override val key: String = "personal_${tracker.id}"
    }
    data class Group(val group: GroupTracker) : UnifiedRowEntry {
        override val key: String = "group_${group.inviteCode.ifBlank { group.id }}"
    }
}

private fun buildOrderedUnifiedEntries(
    personalTrackers: List<PersonalTracker>,
    groups: List<GroupTracker>,
    savedOrder: List<String>
): List<UnifiedRowEntry> {
    // Default order: Personal ("Şahsi") on top, Group ("Toplu") below
    val defaultPersonal = personalTrackers.map { UnifiedRowEntry.Personal(it) }
    val defaultGroups = groups.map { UnifiedRowEntry.Group(it) }
    val defaultAll = defaultPersonal + defaultGroups
    if (savedOrder.isEmpty()) return defaultAll

    val entryByKey = defaultAll.associateBy { it.key }
    val ordered = mutableListOf<UnifiedRowEntry>()
    val placed = mutableSetOf<String>()

    savedOrder.forEach { key ->
        val entry = entryByKey[key]
        if (entry != null && placed.add(key)) {
            ordered.add(entry)
        }
    }

    // Any newly created Personal trackers not yet in savedOrder go right before the first group
    val newPersonals = defaultPersonal.filter { it.key !in placed }
    if (newPersonals.isNotEmpty()) {
        val firstGroupIdx = ordered.indexOfFirst { it is UnifiedRowEntry.Group }
        if (firstGroupIdx >= 0) {
            ordered.addAll(firstGroupIdx, newPersonals)
        } else {
            ordered.addAll(0, newPersonals)
        }
        newPersonals.forEach { placed.add(it.key) }
    }

    // Any newly created Group trackers append at the end
    defaultGroups.filter { it.key !in placed }.forEach { ordered.add(it) }
    return ordered
}

/**
 * Unified single-screen tracker list merging Tek Kişilik (personal — on top by default)
 * and Toplu Takip (groups — below by default) on top of the Toplu pill-card layout.
 * Any card can be long-pressed and dragged vertically to customize the order.
 */
@Composable
fun UnifiedTrackerList(
    groups: List<GroupTracker>,
    personalTrackers: List<PersonalTracker>,
    savedTrackerOrder: List<String>,
    today: SimpleDate,
    currentUserId: String,
    isSignedIn: Boolean,
    groupCompletedTodayIds: Set<String>,
    personalCompletedTodayIds: Set<String>,
    pausedGroupIds: Set<String>,
    onOpenGroup: (String) -> Unit,
    onOpenPersonal: (String) -> Unit,
    onAddNew: () -> Unit,
    onSaveTrackerOrder: (List<String>) -> Unit,
    onToggleGroupEnabled: (String) -> Unit,
    onEditGroup: (String) -> Unit,
    onDeleteOrLeaveGroup: (String) -> Unit,
    onTogglePersonalEnabled: (String) -> Unit,
    onEditPersonal: (String) -> Unit,
    onDeletePersonal: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val custom = LocalUiCustomization.current
    val groupStyle = custom.groupCards
    val boxWidthFraction = groupStyle.widthFraction
    val cardSpacingDp = groupStyle.safeSpacingDp.dp
    val sidePadDp = groupStyle.horizontalPaddingDp(16f).dp
    val view = LocalView.current
    val density = LocalDensity.current

    val orderedEntries = remember { mutableStateListOf<UnifiedRowEntry>() }
    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var measuredCardHeightPx by remember { mutableFloatStateOf(0f) }
    val cardSpacingPx = with(density) { cardSpacingDp.toPx() }

    LaunchedEffect(personalTrackers, groups, savedTrackerOrder, draggingKey) {
        if (draggingKey == null) {
            val fresh = buildOrderedUnifiedEntries(personalTrackers, groups, savedTrackerOrder)
            orderedEntries.clear()
            orderedEntries.addAll(fresh)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ChatListHeader(
                title = stringResource(R.string.app_name),
                onOpenSettings = onOpenSettings
            )

            LazyColumn(
                userScrollEnabled = draggingKey == null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = with(density) { groupStyle.offsetY.dp.toPx() }
                    }
                    .testTag("unified_tracker_list"),
                contentPadding = PaddingValues(
                    start = sidePadDp,
                    end = sidePadDp,
                    top = 6.dp,
                    bottom = 104.dp
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(cardSpacingDp)
            ) {
                if (!isSignedIn) {
                    item(key = "unified_guest_banner") {
                        val bannerBg = groupStyle.bgColor?.let { Color(it.toInt()) } ?: extendedColors.cardSurface
                        val bannerInk = groupStyle.textColor?.let { Color(it.toInt()) } ?: extendedColors.onCardPrimaryText
                        Row(
                            modifier = Modifier
                                .fillMaxWidth(boxWidthFraction)
                                .graphicsLayer { scaleX = groupStyle.extraWidthScaleX }
                                .clip(RoundedCornerShape(groupStyle.cornerDp.dp))
                                .background(bannerBg)
                                .clickable(role = Role.Button) {
                                    OkudumHaptics.softTap(view)
                                    onRequestSignIn()
                                }
                                .padding(horizontal = 20.dp, vertical = (14f * groupStyle.heightFactor).dp)
                                .testTag("unified_guest_sign_in_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = bannerInk,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.group_guest_pill),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = bannerInk,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (orderedEntries.isEmpty() && groups.isEmpty() && personalTrackers.isEmpty()) {
                    item(key = "unified_empty") {
                        ChatListEmptyState(
                            title = stringResource(R.string.unified_empty_title),
                            subtitle = stringResource(R.string.unified_empty_subtitle),
                            actionLabel = stringResource(R.string.cd_add_new_tracker),
                            onAction = onAddNew
                        )
                    }
                } else {
                    item(key = "unified_draggable_trackers") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(boxWidthFraction)
                                .graphicsLayer { scaleX = groupStyle.extraWidthScaleX },
                            verticalArrangement = Arrangement.spacedBy(cardSpacingDp)
                        ) {
                            orderedEntries.forEach { entry ->
                                val isDraggingThis = draggingKey == entry.key
                                key(entry.key) {
                                    val dragCardModifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDraggingThis) 10f else 0f)
                                        .onSizeChanged { size ->
                                            if (size.height > 0) {
                                                measuredCardHeightPx = size.height.toFloat()
                                            }
                                        }
                                        .graphicsLayer {
                                            if (isDraggingThis) {
                                                translationY = dragOffsetY
                                                scaleX = 1.03f
                                                scaleY = 1.03f
                                                shape = RoundedCornerShape(groupStyle.cornerDp.dp)
                                                clip = false
                                                shadowElevation = 18f
                                                ambientShadowColor = Color.Black.copy(alpha = 0.22f)
                                                spotShadowColor = Color.Black.copy(alpha = 0.28f)
                                            }
                                        }
                                        .pointerInput(entry.key) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    OkudumHaptics.morphToCircleComplete(view)
                                                    draggingKey = entry.key
                                                    dragOffsetY = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    val stepPx = (if (measuredCardHeightPx > 10f) measuredCardHeightPx else 200f) + cardSpacingPx
                                                    val threshold = stepPx * 0.55f
                                                    val currentIdx = orderedEntries.indexOfFirst { it.key == entry.key }
                                                    if (currentIdx >= 0) {
                                                        if (dragOffsetY > threshold && currentIdx < orderedEntries.lastIndex) {
                                                            val tmp = orderedEntries[currentIdx + 1]
                                                            orderedEntries[currentIdx + 1] = orderedEntries[currentIdx]
                                                            orderedEntries[currentIdx] = tmp
                                                            dragOffsetY -= stepPx
                                                            OkudumHaptics.wheelTick(view)
                                                        } else if (dragOffsetY < -threshold && currentIdx > 0) {
                                                            val tmp = orderedEntries[currentIdx - 1]
                                                            orderedEntries[currentIdx - 1] = orderedEntries[currentIdx]
                                                            orderedEntries[currentIdx] = tmp
                                                            dragOffsetY += stepPx
                                                            OkudumHaptics.wheelTick(view)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                    OkudumHaptics.calendarArrivalLock(view)
                                                    onSaveTrackerOrder(orderedEntries.map { it.key })
                                                },
                                                onDragCancel = {
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                }
                                            )
                                        }

                                    when (entry) {
                                        is UnifiedRowEntry.Personal -> {
                                            val tracker = entry.tracker
                                            PersonalChatRowCard(
                                                tracker = tracker,
                                                isCompletedToday = tracker.id in personalCompletedTodayIds,
                                                onClick = {
                                                    OkudumHaptics.softTap(view)
                                                    onOpenPersonal(tracker.id)
                                                },
                                                onToggleEnabled = { onTogglePersonalEnabled(tracker.id) },
                                                onEdit = { onEditPersonal(tracker.id) },
                                                onDelete = { onDeletePersonal(tracker.id) },
                                                modifier = dragCardModifier
                                            )
                                        }

                                        is UnifiedRowEntry.Group -> {
                                            val group = entry.group
                                            val groupId = group.inviteCode.ifBlank { group.id }
                                            val groupToday = group.currentGroupDate(today)
                                            val groupTodayIso = groupToday.toIsoString()
                                            val isMeDoneToday = groupId in groupCompletedTodayIds
                                            val isPaused = groupId in pausedGroupIds
                                            val isOwner = !isSignedIn || group.ownerId == currentUserId

                                            val completedUidsToday = buildSet {
                                                addAll(
                                                    group.memberLastCompletedIso
                                                        .filterValues { it == groupTodayIso }
                                                        .keys
                                                )
                                                if (isMeDoneToday) add(currentUserId)
                                            }.let { set ->
                                                if (group.memberUids.isEmpty()) set else set.intersect(group.memberUids.toSet())
                                            }

                                            GroupChatRowCard(
                                                group = group,
                                                groupToday = groupToday,
                                                currentUserId = currentUserId,
                                                isSignedIn = isSignedIn,
                                                isPaused = isPaused,
                                                isMeDoneToday = isMeDoneToday,
                                                completedTodayCount = completedUidsToday.size,
                                                onClick = {
                                                    OkudumHaptics.softTap(view)
                                                    onOpenGroup(groupId)
                                                },
                                                onLeaveGroup = { onDeleteOrLeaveGroup(groupId) },
                                                onEdit = { onEditGroup(groupId) },
                                                modifier = dragCardModifier
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (orderedEntries.size > 1) {
                        item(key = "unified_reorder_hint") {
                            Text(
                                text = stringResource(R.string.tracker_list_reorder_hint),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = extendedColors.mutedText.copy(alpha = 0.72f),
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Non-customizable circular monochrome + FAB (Light: Black bg + White +; Dark: White bg + Black +)
        val monoFabBg = if (extendedColors.isDark) Color.White else Color.Black
        val monoFabGlyph = if (extendedColors.isDark) Color.Black else Color.White
        FloatingActionButton(
            onClick = {
                OkudumHaptics.softTap(view)
                onAddNew()
            },
            shape = CircleShape,
            containerColor = monoFabBg,
            contentColor = monoFabGlyph,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 3.dp,
                pressedElevation = 6.dp
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .size(56.dp)
                .testTag("add_tracker_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_new_tracker),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Chat-app-inspired pill-rounded list for Personal Trackers ("Şahsi Takip").
 * Every tracker sits inside its own distinct contrasting pill box with semicircular ends,
 * accompanied by ready-made Cevşen and Kur'an (Cüz / Hizb) quick-add templates.
 */
@Composable
fun PersonalChatList(
    trackers: List<PersonalTracker>,
    completedTodayIds: Set<String>,
    onOpenTracker: (String) -> Unit,
    onAddNew: () -> Unit,
    onSelectPreset: (PersonalReadingPreset) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onEditTracker: (String) -> Unit,
    onDeleteTracker: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            ChatListHeader(
                title = stringResource(R.string.tab_personal),
                onOpenSettings = onOpenSettings
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("personal_chat_list"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "personal_presets_section") {
                    PersonalPresetStrip(
                        presets = ReadingPresetCatalog.personalPresets,
                        onSelectPreset = onSelectPreset
                    )
                }

                if (trackers.isEmpty()) {
                    item(key = "personal_empty") {
                        ChatListEmptyState(
                            title = stringResource(R.string.personal_empty_header),
                            subtitle = stringResource(R.string.personal_empty_subtitle),
                            actionLabel = stringResource(R.string.cd_add_new_tracker),
                            onAction = onAddNew
                        )
                    }
                } else {
                    items(trackers, key = { it.id }) { tracker ->
                        PersonalChatRowCard(
                            tracker = tracker,
                            isCompletedToday = tracker.id in completedTodayIds,
                            onClick = {
                                OkudumHaptics.softTap(view)
                                onOpenTracker(tracker.id)
                            },
                            onToggleEnabled = { onToggleEnabled(tracker.id) },
                            onEdit = { onEditTracker(tracker.id) },
                            onDelete = { onDeleteTracker(tracker.id) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                OkudumHaptics.softTap(view)
                onAddNew()
            },
            shape = CircleShape,
            containerColor = extendedColors.fabBackground,
            contentColor = extendedColors.fabGlyph,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 3.dp,
                pressedElevation = 6.dp
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("add_personal_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_add_new_tracker),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Chat-app-inspired pill-rounded list for Shared Reading Groups ("Toplu Takip").
 * Each group sits in its own distinct semicircular pill box with thick proportional green ring
 * divided by configured participantCount and ready-made Cevşen / Kur'an group templates.
 */
@Composable
fun GroupChatList(
    groups: List<GroupTracker>,
    today: SimpleDate,
    currentUserId: String,
    isSignedIn: Boolean,
    completedTodayIds: Set<String>,
    pausedGroupIds: Set<String>,
    onOpenGroup: (String) -> Unit,
    onAddNew: () -> Unit,
    onSelectPreset: (GroupReadingPreset) -> Unit,
    onToggleEnabled: (String) -> Unit,
    onEditGroup: (String) -> Unit,
    onDeleteOrLeaveGroup: (String) -> Unit,
    onRequestSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            ChatListHeader(
                title = stringResource(R.string.tab_group),
                onOpenSettings = onOpenSettings
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("group_chat_list"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 6.dp,
                    bottom = 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!isSignedIn) {
                    item(key = "guest_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(percent = 50))
                                .background(extendedColors.cardSurface)
                                .clickable(role = Role.Button) {
                                    OkudumHaptics.softTap(view)
                                    onRequestSignIn()
                                }
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                                .testTag("group_list_guest_sign_in_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = extendedColors.onCardPrimaryText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.group_guest_pill),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = extendedColors.onCardPrimaryText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item(key = "group_presets_section") {
                    GroupPresetStrip(
                        presets = ReadingPresetCatalog.groupPresets,
                        onSelectPreset = onSelectPreset
                    )
                }

                if (groups.isEmpty()) {
                    item(key = "group_empty") {
                        ChatListEmptyState(
                            title = stringResource(R.string.group_empty_title),
                            subtitle = stringResource(
                                if (isSignedIn) R.string.group_list_empty_subtitle
                                else R.string.group_empty_guest_subtitle
                            ),
                            actionLabel = stringResource(
                                if (isSignedIn) R.string.action_start_group
                                else R.string.action_create_group
                            ),
                            onAction = onAddNew
                        )
                    }
                } else {
                    items(groups, key = { it.inviteCode.ifBlank { it.id } }) { group ->
                        val groupId = group.inviteCode.ifBlank { group.id }
                        val groupToday = group.currentGroupDate(today)
                        val groupTodayIso = groupToday.toIsoString()
                        val isMeDoneToday = groupId in completedTodayIds
                        val isPaused = groupId in pausedGroupIds
                        val isOwner = !isSignedIn || group.ownerId == currentUserId

                        val completedUidsToday = buildSet {
                            addAll(
                                group.memberLastCompletedIso
                                    .filterValues { it == groupTodayIso }
                                    .keys
                            )
                            if (isMeDoneToday) add(currentUserId)
                        }.let { set ->
                            if (group.memberUids.isEmpty()) set else set.intersect(group.memberUids.toSet())
                        }

                        GroupChatRowCard(
                            group = group,
                            groupToday = groupToday,
                            currentUserId = currentUserId,
                            isSignedIn = isSignedIn,
                            isPaused = isPaused,
                            isMeDoneToday = isMeDoneToday,
                            completedTodayCount = completedUidsToday.size,
                            onClick = {
                                OkudumHaptics.softTap(view)
                                onOpenGroup(groupId)
                            },
                            onLeaveGroup = { onDeleteOrLeaveGroup(groupId) },
                            onEdit = { onEditGroup(groupId) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                OkudumHaptics.softTap(view)
                onAddNew()
            },
            shape = CircleShape,
            containerColor = extendedColors.fabBackground,
            contentColor = extendedColors.fabGlyph,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 3.dp,
                pressedElevation = 6.dp
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
                .testTag("add_group_fab")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.action_create_group),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun PersonalPresetStrip(
    presets: List<PersonalReadingPreset>,
    onSelectPreset: (PersonalReadingPreset) -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.presets_section_header),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            ),
            color = extendedColors.mutedText,
            modifier = Modifier.padding(start = 6.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.testTag("personal_presets_row")
        ) {
            items(presets, key = { it.id }) { preset ->
                PresetPillChip(
                    kind = preset.kind,
                    title = preset.title,
                    subtitle = preset.subtitle,
                    onClick = {
                        OkudumHaptics.softTap(view)
                        onSelectPreset(preset)
                    },
                    testTag = preset.id
                )
            }
        }
    }
}

@Composable
private fun GroupPresetStrip(
    presets: List<GroupReadingPreset>,
    onSelectPreset: (GroupReadingPreset) -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val view = LocalView.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.presets_section_header),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            ),
            color = extendedColors.mutedText,
            modifier = Modifier.padding(start = 6.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.testTag("group_presets_row")
        ) {
            items(presets, key = { it.id }) { preset ->
                PresetPillChip(
                    kind = preset.kind,
                    title = preset.title,
                    subtitle = preset.subtitle,
                    onClick = {
                        OkudumHaptics.softTap(view)
                        onSelectPreset(preset)
                    },
                    testTag = preset.id
                )
            }
        }
    }
}

@Composable
private fun PresetPillChip(
    kind: ReadingPresetKind,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    val extendedColors = LocalOkudumColors.current

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(extendedColors.cardSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 16.dp, top = 11.dp, bottom = 11.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(extendedColors.onCardPrimaryText.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            MonochromeOpenBookIcon(
                tint = extendedColors.onCardPrimaryText,
                modifier = Modifier.size(19.dp)
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = extendedColors.onCardPrimaryText,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                ),
                color = extendedColors.onCardMutedText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChatListHeader(
    title: String,
    onOpenSettings: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current
    val headerStyle = LocalUiCustomization.current.header
    val density = LocalDensity.current
    val view = LocalView.current
    val headerInk = headerStyle.textColor?.let { Color(it.toInt()) } ?: extendedColors.primaryText
    val topPad = (12f * headerStyle.heightFactor).dp
    val bottomPad = (8f * headerStyle.heightFactor).dp

    Row(
        modifier = Modifier
            .fillMaxWidth(headerStyle.widthFraction)
            .graphicsLayer {
                translationY = with(density) { headerStyle.offsetY.dp.toPx() }
                scaleX = headerStyle.extraWidthScaleX
            }
            .padding(start = 22.dp, end = 8.dp, top = topPad, bottom = bottomPad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = headerStyle.applyPrimaryTypography(
                MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp,
                    letterSpacing = (-0.5).sp
                )
            ),
            color = headerInk,
            modifier = Modifier
                .weight(1f)
                .primaryTextOffset(headerStyle)
                .testTag("chat_list_header_title")
        )

        IconButton(
            onClick = {
                OkudumHaptics.softTap(view)
                onOpenSettings()
            },
            modifier = Modifier.testTag("settings_menu_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.cd_settings_menu),
                tint = headerInk.copy(alpha = 0.78f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun PersonalChatRowCard(
    tracker: PersonalTracker,
    isCompletedToday: Boolean,
    onClick: () -> Unit,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val cardsStyle = LocalUiCustomization.current.groupCards
    val view = LocalView.current
    var menuExpanded by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(cardsStyle.cornerDp.dp)
    val verticalPad = (12f * cardsStyle.heightFactor).dp
    val customCardBg = cardsStyle.bgColor?.let { Color(it.toInt()) }
    val customCardText = cardsStyle.textColor?.let { Color(it.toInt()) }
    val cardBg by animateColorAsState(
        targetValue = if (isCompletedToday) {
            extendedColors.completedGreenContainer
        } else {
            customCardBg ?: extendedColors.cardSurface
        },
        animationSpec = tween(240),
        label = "personal_card_bg"
    )
    val titleColor = if (isCompletedToday) extendedColors.completedGreenText else (customCardText ?: extendedColors.onCardPrimaryText)
    val subColor = if (isCompletedToday) extendedColors.completedGreenText.copy(alpha = 0.82f) else (customCardText?.copy(alpha = 0.76f) ?: extendedColors.onCardMutedText)

    val ringProgress by animateFloatAsState(
        targetValue = if (isCompletedToday) 1f else 0f,
        animationSpec = spring(stiffness = 280f),
        label = "personal_ring_progress"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (tracker.enabled) 1f else 0.56f)
            .clip(cardShape)
            .background(cardBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = verticalPad, bottom = verticalPad)
            .testTag("personal_chat_card_${tracker.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Circular avatar with thick semi-transparent ring & green fill when done
        Box(
            modifier = Modifier.size(54.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 4.5.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawCircle(
                    color = if (isCompletedToday) {
                        extendedColors.completedGreenText.copy(alpha = 0.22f)
                    } else {
                        extendedColors.onCardPrimaryText.copy(alpha = 0.24f)
                    },
                    radius = (size.minDimension - stroke) / 2f,
                    style = Stroke(width = stroke)
                )
                if (ringProgress > 0.01f) {
                    drawArc(
                        color = if (isCompletedToday) extendedColors.completedGreenText else extendedColors.completedGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * ringProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
            if (isCompletedToday) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.status_read_done),
                    tint = extendedColors.completedGreenText,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = tracker.targetText(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = extendedColors.onCardPrimaryText,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tracker.itemName,
                    style = cardsStyle.applyPrimaryTypography(
                        MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .primaryTextOffset(cardsStyle)
                )
                if (!tracker.enabled) {
                    Text(
                        text = stringResource(R.string.tracker_status_passive),
                        style = cardsStyle.applySecondaryTypography(
                            MaterialTheme.typography.labelSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        ),
                        color = subColor,
                        modifier = Modifier
                            .secondaryTextOffset(cardsStyle)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(extendedColors.onCardPrimaryText.copy(alpha = 0.10f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.unified_badge_personal),
                        style = cardsStyle.applySecondaryTypography(
                            MaterialTheme.typography.labelSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        ),
                        color = if (isCompletedToday) extendedColors.completedGreenText else extendedColors.onCardMutedText,
                        modifier = Modifier
                            .secondaryTextOffset(cardsStyle)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                if (isCompletedToday) extendedColors.completedGreenText.copy(alpha = 0.14f)
                                else extendedColors.onCardChipSurface
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = if (isCompletedToday) {
                    "${stringResource(R.string.status_read_by_me)} · ${stringResource(R.string.personal_list_subtitle_today, tracker.targetText(), tracker.itemName)}"
                } else {
                    stringResource(
                        R.string.personal_list_subtitle_today,
                        tracker.targetText(),
                        tracker.itemName
                    )
                },
                style = cardsStyle.applySecondaryTypography(
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                ),
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .secondaryTextOffset(cardsStyle)
            )
        }

        Box {
            IconButton(
                onClick = {
                    OkudumHaptics.softTap(view)
                    menuExpanded = true
                },
                modifier = Modifier.testTag("personal_card_menu_${tracker.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = titleColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp)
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
                            text = stringResource(R.string.action_edit),
                            fontWeight = FontWeight.Bold,
                            color = extendedColors.primaryText
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = extendedColors.primaryText.copy(alpha = 0.80f)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        OkudumHaptics.softTap(view)
                        onEdit()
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

@Composable
private fun GroupChatRowCard(
    group: GroupTracker,
    groupToday: SimpleDate,
    currentUserId: String,
    isSignedIn: Boolean,
    isPaused: Boolean,
    isMeDoneToday: Boolean,
    completedTodayCount: Int,
    onClick: () -> Unit,
    onLeaveGroup: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val cardsStyle = LocalUiCustomization.current.groupCards
    val context = LocalContext.current
    val view = LocalView.current
    var menuExpanded by remember { mutableStateOf(false) }

    val groupId = group.inviteCode.ifBlank { group.id }
    val totalSlots = group.effectiveTotalSlots()
    val targetFraction = (completedTodayCount.toFloat() / totalSlots.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = 260f),
        label = "group_card_ring_$groupId"
    )

    val allDone = completedTodayCount >= totalSlots && totalSlots > 0
    val cardIsGreen = isMeDoneToday || allDone
    val cardShape = RoundedCornerShape(cardsStyle.cornerDp.dp)
    val verticalPad = (12f * cardsStyle.heightFactor).dp
    val customCardBg = cardsStyle.bgColor?.let { Color(it.toInt()) }
    val customCardText = cardsStyle.textColor?.let { Color(it.toInt()) }
    val cardBg by animateColorAsState(
        targetValue = if (cardIsGreen) {
            extendedColors.completedGreenContainer
        } else {
            customCardBg ?: extendedColors.cardSurface
        },
        animationSpec = tween(240),
        label = "group_card_bg_$groupId"
    )
    val titleColor = if (cardIsGreen) extendedColors.completedGreenText else (customCardText ?: extendedColors.onCardPrimaryText)
    val subColor = if (cardIsGreen) extendedColors.completedGreenText.copy(alpha = 0.86f) else (customCardText?.copy(alpha = 0.78f) ?: extendedColors.onCardMutedText)

    val myTodayRange = group.targetTextForDate(groupToday, currentUserId)
    val displayTitle = group.displayTitle()
    val displayUnit = group.displayUnitName()
    val enrichedAssignment = ReadingPresetCatalog.enrichedAssignmentSubtitle(
        itemName = "$displayTitle $displayUnit ${group.itemName}",
        rangeText = myTodayRange,
        totalParts = group.totalParts.toInt()
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (!isPaused) 1f else 0.56f)
            .clip(cardShape)
            .background(cardBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 8.dp, top = verticalPad, bottom = verticalPad)
            .testTag("group_chat_card_$groupId"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Circular avatar with thick semi-transparent base ring & proportional green arc (divided by participantCount!)
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 4.6.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawCircle(
                    color = if (cardIsGreen) {
                        extendedColors.completedGreenText.copy(alpha = 0.24f)
                    } else {
                        extendedColors.onCardPrimaryText.copy(alpha = 0.24f)
                    },
                    radius = (size.minDimension - stroke) / 2f,
                    style = Stroke(width = stroke)
                )
                if (animatedProgress > 0.005f) {
                    drawArc(
                        color = if (cardIsGreen) extendedColors.completedGreenText else extendedColors.completedGreen,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }

            Text(
                text = "$completedTodayCount/$totalSlots",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                ),
                color = when {
                    cardIsGreen -> extendedColors.completedGreenText
                    completedTodayCount > 0 -> extendedColors.completedGreen
                    else -> extendedColors.onCardPrimaryText
                },
                maxLines = 1
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = displayTitle,
                    style = cardsStyle.applyPrimaryTypography(
                        MaterialTheme.typography.titleMedium.copy(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    ),
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .primaryTextOffset(cardsStyle)
                )

                if (isPaused) {
                    Text(
                        text = stringResource(R.string.tracker_status_passive),
                        style = cardsStyle.applySecondaryTypography(
                            MaterialTheme.typography.labelSmall.copy(
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        ),
                        color = subColor,
                        modifier = Modifier
                            .secondaryTextOffset(cardsStyle)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(extendedColors.onCardPrimaryText.copy(alpha = 0.10f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .secondaryTextOffset(cardsStyle)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(
                                if (cardIsGreen) extendedColors.completedGreenText.copy(alpha = 0.16f)
                                else extendedColors.onCardChipSurface
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = when {
                                isMeDoneToday -> stringResource(R.string.status_read_by_me)
                                group.isSinglePersonMode() -> stringResource(R.string.unified_badge_personal)
                                group.isEffectivelyFlexible() -> stringResource(
                                    R.string.group_flexible_badge,
                                    group.resolvedTargetDays()
                                )
                                else -> stringResource(R.string.unified_badge_group, totalSlots)
                            },
                            style = cardsStyle.applySecondaryTypography(
                                MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            ),
                            color = if (cardIsGreen) extendedColors.completedGreenText else extendedColors.onCardMutedText
                        )
                    }
                }
            }

            Text(
                text = enrichedAssignment ?: if (isSignedIn && group.inviteCode.isNotBlank()) {
                    stringResource(
                        R.string.group_list_subtitle_today,
                        myTodayRange,
                        displayUnit,
                        completedTodayCount,
                        totalSlots
                    )
                } else {
                    stringResource(
                        R.string.group_list_subtitle_local,
                        group.positionForUser(currentUserId),
                        myTodayRange,
                        displayUnit
                    )
                },
                style = cardsStyle.applySecondaryTypography(
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                ),
                color = subColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .secondaryTextOffset(cardsStyle)
            )
        }

        Box {
            IconButton(
                onClick = {
                    OkudumHaptics.softTap(view)
                    menuExpanded = true
                },
                modifier = Modifier.testTag("group_card_menu_$groupId")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.cd_more_options),
                    tint = titleColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = extendedColors.sheetContainer
            ) {
                if (isSignedIn && group.inviteCode.isNotBlank()) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_share_invite_link),
                                fontWeight = FontWeight.Bold,
                                color = extendedColors.primaryText
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = extendedColors.primaryText.copy(alpha = 0.80f)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            OkudumHaptics.softTap(view)
                            val shareText = context.getString(
                                R.string.share_invite_link_message,
                                displayTitle,
                                InviteLinkHelper.buildShareUrl(group.inviteCode),
                                group.inviteCode
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                        }
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.group_settings_header),
                            fontWeight = FontWeight.Bold,
                            color = extendedColors.primaryText
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = extendedColors.primaryText.copy(alpha = 0.80f)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        OkudumHaptics.softTap(view)
                        onEdit()
                    }
                )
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
                        onLeaveGroup()
                    },
                    modifier = Modifier.testTag("group_card_leave_menu_item_$groupId")
                )
            }
        }
    }
}

@Composable
private fun ChatListEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val extendedColors = LocalOkudumColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 32.dp)
            .clip(RoundedCornerShape(36.dp))
            .background(extendedColors.cardSurface)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = extendedColors.onCardPrimaryText,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = extendedColors.onCardMutedText,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp)
        )
        Spacer(modifier = Modifier.height(22.dp))
        LiquidGlassActionPill(
            label = actionLabel,
            onClick = onAction,
            isOnDarkBackground = extendedColors.isDark != (extendedColors.secondaryTone == com.example.data.local.SecondarySurfaceTone.NONE),
            pillWidth = 236.dp,
            modifier = Modifier.testTag("empty_state_action_button")
        )
    }
}
