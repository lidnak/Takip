package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.SimpleDate
import com.example.data.local.SecondarySurfaceTone
import com.example.data.local.ThemeMode
import com.example.data.local.ThemeSettings
import com.example.data.local.UiCustomization
import com.example.ui.components.GroupDetailScreen
import com.example.ui.components.GroupInlineSetup
import com.example.ui.components.GuidedTrackerWizard
import com.example.ui.components.JoinGroupDeepLinkScreen
import com.example.ui.components.PersonalDetailScreen
import com.example.ui.components.PersonalInlineSetup
import com.example.ui.components.SettingsSheet
import com.example.ui.components.UnifiedTrackerList
import com.example.ui.theme.LocalOkudumColors

private enum class PendingDeleteAction {
    DELETE_PERSONAL,
    LEAVE_GROUP,
    DELETE_GROUP
}

private data class PendingTrackerDelete(
    val action: PendingDeleteAction,
    val id: String,
    val label: String
)

private data class CanvasScreenMode(
    val tab: TrackerTab,
    val isDetailOpen: Boolean,
    val isWizardOpen: Boolean,
    val isJoinDeepLinkOpen: Boolean,
    val inSetup: Boolean,
    val loading: Boolean
)

@Composable
fun ReadingTrackerScreen(
    uiState: ReadingUiState,
    savedTrackerOrder: List<String>,
    autoOpenGuideToken: Pair<String, Long>? = null,
    onConsumeAutoOpenGuide: () -> Unit = {},
    isPendingInviteActive: Boolean = false,
    pendingInviteCode: String = "",
    pendingInviteToken: Long = 0L,
    onUpdatePendingInviteCode: (String) -> Unit = {},
    onDismissPendingInvite: () -> Unit = {},
    onLookupInviteGroup: (String) -> Unit = {},
    onSignInAndJoinInvite: (String) -> Unit = {},
    onConfirmJoinInvite: (String) -> Unit = {},
    onOpenExistingGroup: (String) -> Unit = {},
    onSaveTrackerOrder: (List<String>) -> Unit,
    onOpenCreationWizard: () -> Unit,
    onCloseCreationWizard: () -> Unit,
    onCloseDetail: () -> Unit,
    onSelectPersonalTracker: (String) -> Unit,
    onStartEditPersonal: (String) -> Unit,
    onCancelCreatePersonal: () -> Unit,
    onSavePersonalTracker: (targetAmount: Int, itemName: String) -> Unit,
    onTogglePersonalEnabled: (String) -> Unit,
    onDeletePersonalTracker: (String) -> Unit,
    onMarkPersonalTodayCompleted: () -> Unit,
    onMarkPersonalDateCompleted: (SimpleDate) -> Unit,
    onUndoPersonalTodayCompletion: () -> Unit,
    onSelectGroupTracker: (String) -> Unit,
    onSelectGroupDate: (SimpleDate) -> Unit,
    onStartEditGroup: (String) -> Unit,
    onCancelCreateGroup: () -> Unit,
    onCreateGroupTracker: (
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ) -> Unit,
    onUpdateGroupTracker: (
        groupId: String,
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ) -> Unit,
    onJoinGroupByCode: (inviteCode: String, userPosition: Int?) -> Unit,
    onReorderGroupMembers: (Map<String, Long>) -> Unit,
    onToggleGroupEnabled: (String) -> Unit,
    onLeaveGroupById: (String) -> Unit,
    onDeleteGroupById: (String) -> Unit,
    onToggleGroupMemberAdmin: (groupId: String, targetUid: String, makeAdmin: Boolean) -> Unit,
    onMarkGroupTodayCompleted: () -> Unit,
    onMarkGroupDateCompleted: (SimpleDate) -> Unit,
    onUndoGroupTodayCompletion: () -> Unit,
    onUndoGroupDateCompletion: (SimpleDate) -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToMonth: (SimpleDate) -> Unit = {},
    themeSettings: ThemeSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSecondaryTone: (SecondarySurfaceTone) -> Unit,
    onToggleGradient: (Boolean) -> Unit,
    onUpdateUiCustomization: (Boolean, UiCustomization) -> Unit,
    onResetModeUiCustomization: (Boolean) -> Unit,
    onResetAllUiCustomizations: () -> Unit,
    onRequestGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extendedColors = LocalOkudumColors.current
    val context = LocalContext.current

    fun shareCustomizationSettings() {
        val jsonPayload = themeSettings.toShareableJson()
        val subject = context.getString(R.string.share_customization_subject)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(subject, jsonPayload))
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, jsonPayload)
        }
        context.startActivity(Intent.createChooser(sendIntent, subject))
    }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showUiCustomizer by remember { mutableStateOf(false) }
    var showWidgetSettingsSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PendingTrackerDelete?>(null) }

    var rootOriginY by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }

    val requestDeletePersonal: (String) -> Unit = { trackerId ->
        val tracker = uiState.personalTrackers.firstOrNull { it.id == trackerId }
        if (tracker != null) {
            pendingDelete = PendingTrackerDelete(
                action = PendingDeleteAction.DELETE_PERSONAL,
                id = tracker.id,
                label = tracker.itemName
            )
        }
    }

    val requestLeaveGroup: (String) -> Unit = { groupId ->
        val group = uiState.groupTrackers.firstOrNull {
            (it.inviteCode.ifBlank { it.id }) == groupId
        }
        if (group != null) {
            pendingDelete = PendingTrackerDelete(
                action = PendingDeleteAction.LEAVE_GROUP,
                id = group.inviteCode.ifBlank { group.id },
                label = group.displayTitle()
            )
        }
    }

    val requestDeleteGroup: (String) -> Unit = { groupId ->
        val group = uiState.groupTrackers.firstOrNull {
            (it.inviteCode.ifBlank { it.id }) == groupId
        }
        if (group != null) {
            pendingDelete = PendingTrackerDelete(
                action = PendingDeleteAction.DELETE_GROUP,
                id = group.inviteCode.ifBlank { group.id },
                label = group.displayTitle()
            )
        }
    }

    @Composable
    fun RenderUnifiedList() {
        UnifiedTrackerList(
            groups = uiState.groupTrackers,
            personalTrackers = uiState.personalTrackers,
            today = uiState.today,
            currentUserId = uiState.currentUserId,
            isSignedIn = uiState.isSignedIn,
            groupCompletedTodayIds = uiState.groupCompletedTodayIds,
            personalCompletedTodayIds = uiState.personalCompletedTodayIds,
            pausedGroupIds = uiState.pausedGroupIds,
            savedTrackerOrder = savedTrackerOrder,
            onSaveTrackerOrder = onSaveTrackerOrder,
            onOpenGroup = onSelectGroupTracker,
            onOpenPersonal = onSelectPersonalTracker,
            onAddNew = onOpenCreationWizard,
            onToggleGroupEnabled = onToggleGroupEnabled,
            onEditGroup = onStartEditGroup,
            onDeleteOrLeaveGroup = requestLeaveGroup,
            onTogglePersonalEnabled = onTogglePersonalEnabled,
            onEditPersonal = onStartEditPersonal,
            onDeletePersonal = requestDeletePersonal,
            onRequestSignIn = onRequestGoogleSignIn,
            onOpenSettings = { showSettingsSheet = true }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extendedColors.canvasBrush)
            .onGloballyPositioned { coords ->
                rootOriginY = coords.positionInRoot().y
                rootHeightPx = coords.size.height.toFloat()
            }
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        val isInlineSetupActive = uiState.isCreatingPersonal || uiState.isCreatingGroup
        val effectiveDetailOpen = uiState.isDetailOpen && when (uiState.activeTab) {
            TrackerTab.PERSONAL -> uiState.activePersonalTracker != null
            TrackerTab.GROUP -> uiState.activeGroupTracker != null
        }

        AnimatedContent(
            targetState = CanvasScreenMode(
                tab = uiState.activeTab,
                isDetailOpen = effectiveDetailOpen,
                isWizardOpen = uiState.isWizardOpen,
                isJoinDeepLinkOpen = isPendingInviteActive,
                inSetup = isInlineSetupActive,
                loading = uiState.isLoading && !isPendingInviteActive
            ),
            transitionSpec = {
                (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240)))
                    .togetherWith(
                        fadeOut(tween(170)) + scaleOut(targetScale = 0.98f, animationSpec = tween(170))
                    )
            },
            label = "unified_screen_transition",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            when {
                mode.isJoinDeepLinkOpen -> {
                    JoinGroupDeepLinkScreen(
                        initialCode = pendingInviteCode,
                        routeToken = pendingInviteToken,
                        isSignedIn = uiState.isSignedIn,
                        isSaving = uiState.isSaving,
                        lookupState = uiState.inviteLookupState,
                        actionError = uiState.actionError,
                        today = uiState.today,
                        onCodeChanged = onUpdatePendingInviteCode,
                        onLookupCode = onLookupInviteGroup,
                        onSignInAndJoin = onSignInAndJoinInvite,
                        onConfirmJoin = onConfirmJoinInvite,
                        onOpenExistingGroup = onOpenExistingGroup,
                        onDismiss = onDismissPendingInvite
                    )
                }

                mode.loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = extendedColors.primaryText,
                            strokeWidth = 2.5.dp
                        )
                    }
                }

                mode.isWizardOpen -> {
                    GuidedTrackerWizard(
                        isSaving = uiState.isSaving,
                        errorMessage = uiState.actionError,
                        isSignedIn = uiState.isSignedIn,
                        onCreateGroup = { title, unitName, totalParts, participantCount, dailyQuota, isFlexibleMode, targetDays ->
                            onCreateGroupTracker(
                                title,
                                unitName,
                                totalParts,
                                participantCount,
                                dailyQuota,
                                1,
                                isFlexibleMode,
                                targetDays
                            )
                        },
                        onJoinGroup = { inviteLinkOrCode ->
                            onJoinGroupByCode(inviteLinkOrCode, null)
                        },
                        onRequestSignIn = onRequestGoogleSignIn,
                        onCancel = onCloseCreationWizard
                    )
                }

                mode.inSetup && uiState.isCreatingPersonal -> {
                    PersonalInlineSetup(
                        isSaving = uiState.isSaving,
                        errorMessage = uiState.actionError,
                        onSave = onSavePersonalTracker,
                        onCancel = onCancelCreatePersonal,
                        editingTracker = uiState.editingPersonalTracker,
                        initialPreset = uiState.pendingPersonalPreset
                    )
                }

                mode.inSetup && uiState.isCreatingGroup -> {
                    val editingGroup = uiState.editingGroupTracker
                    val editingGroupId = editingGroup?.let { it.inviteCode.ifBlank { it.id } }
                    GroupInlineSetup(
                        isSaving = uiState.isSaving,
                        errorMessage = uiState.actionError,
                        onCreateGroup = onCreateGroupTracker,
                        onCancel = onCancelCreateGroup,
                        editingGroup = editingGroup,
                        initialPreset = uiState.pendingGroupPreset,
                        currentUserId = uiState.currentUserId,
                        isSignedIn = uiState.isSignedIn,
                        onUpdateGroup = onUpdateGroupTracker,
                        onToggleMemberAdmin = editingGroupId?.let { gid ->
                            { targetUid, makeAdmin ->
                                onToggleGroupMemberAdmin(gid, targetUid, makeAdmin)
                            }
                        },
                        onRequestDeleteGroup = editingGroupId?.let { gid ->
                            { requestDeleteGroup(gid) }
                        }
                    )
                }

                mode.isDetailOpen && mode.tab == TrackerTab.PERSONAL -> {
                    val activePersonal = uiState.activePersonalTracker
                    if (activePersonal != null) {
                        PersonalDetailScreen(
                            tracker = activePersonal,
                            today = uiState.today,
                            displayedMonth = uiState.displayedMonth,
                            completedDates = uiState.personalCompletedDates,
                            isCompletedToday = uiState.isPersonalCompletedToday,
                            monthlyCompletedCount = uiState.personalMonthlyCompletedCount,
                            rootOriginY = rootOriginY,
                            rootHeightPx = rootHeightPx,
                            onBack = onCloseDetail,
                            onEdit = { onStartEditPersonal(activePersonal.id) },
                            onToggleEnabled = { onTogglePersonalEnabled(activePersonal.id) },
                            onDelete = { requestDeletePersonal(activePersonal.id) },
                            onMarkTodayCompleted = onMarkPersonalTodayCompleted,
                            onMarkPastDateCompleted = onMarkPersonalDateCompleted,
                            onUndoTodayCompletion = onUndoPersonalTodayCompletion,
                            onPreviousMonth = onPreviousMonth,
                            onNextMonth = onNextMonth,
                            onJumpToDate = onJumpToMonth,
                            autoOpenGuideToken = autoOpenGuideToken,
                            onConsumeAutoOpenGuide = onConsumeAutoOpenGuide
                        )
                    } else {
                        RenderUnifiedList()
                    }
                }

                mode.isDetailOpen && mode.tab == TrackerTab.GROUP -> {
                    val activeGroup = uiState.activeGroupTracker
                    if (activeGroup != null) {
                        val groupId = activeGroup.inviteCode.ifBlank { activeGroup.id }
                        GroupDetailScreen(
                            group = activeGroup,
                            groupToday = uiState.groupToday,
                            selectedDate = uiState.selectedGroupDate,
                            displayedMonth = uiState.displayedMonth,
                            progressByDate = uiState.activeGroupProgressByDate,
                            selectedDayCompletedUids = uiState.completedUidsForGroupDate(
                                uiState.selectedGroupDate
                            ),
                            selectedDayStatus = uiState.dayStatusForGroupDate(
                                uiState.selectedGroupDate
                            ),
                            myCompletedDates = uiState.allGroupCompletedDates[groupId].orEmpty(),
                            currentUserId = uiState.currentUserId,
                            isSignedIn = uiState.isSignedIn,
                            isTrackingEnabled = uiState.isActiveGroupEnabled,
                            rootOriginY = rootOriginY,
                            rootHeightPx = rootHeightPx,
                            onBack = onCloseDetail,
                            onSelectDate = onSelectGroupDate,
                            onPreviousMonth = onPreviousMonth,
                            onNextMonth = onNextMonth,
                            onMarkDateCompleted = { date ->
                                if (date == uiState.groupToday) {
                                    onMarkGroupTodayCompleted()
                                } else {
                                    onMarkGroupDateCompleted(date)
                                }
                            },
                            onUndoDateCompleted = { date ->
                                if (date == uiState.groupToday) {
                                    onUndoGroupTodayCompletion()
                                } else {
                                    onUndoGroupDateCompletion(date)
                                }
                            },
                            onToggleEnabled = { onToggleGroupEnabled(groupId) },
                            onEditGroup = { onStartEditGroup(groupId) },
                            onRequestLeaveGroup = { requestLeaveGroup(groupId) },
                            onReorderMemberPositions = onReorderGroupMembers,
                            onRequestSignIn = onRequestGoogleSignIn,
                            autoOpenGuideToken = autoOpenGuideToken,
                            onConsumeAutoOpenGuide = onConsumeAutoOpenGuide
                        )
                    } else {
                        RenderUnifiedList()
                    }
                }

                else -> {
                    RenderUnifiedList()
                }
            }
        }

        // Non-intrusive stream error notice if Firestore reports an issue
        val errorText = uiState.streamError ?: uiState.actionError
        if (errorText != null && !isInlineSetupActive && !uiState.isWizardOpen && !isPendingInviteActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .zIndex(9f)
            ) {
                Text(
                    text = errorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showSettingsSheet) {
        SettingsSheet(
            themeSettings = themeSettings,
            isSignedIn = uiState.isSignedIn,
            userDisplayName = uiState.userDisplayName,
            onSelectThemeMode = onSelectThemeMode,
            onSelectSecondaryTone = onSelectSecondaryTone,
            onToggleGradient = onToggleGradient,
            onOpenUiCustomizer = {},
            onOpenWidgetSettings = {},
            onShareCustomization = {},
            onResetUiCustomization = onResetAllUiCustomizations,
            onRequestGoogleSignIn = onRequestGoogleSignIn,
            onSignOut = onSignOut,
            onDismiss = { showSettingsSheet = false }
        )
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        val titleRes = when (deleteTarget.action) {
            PendingDeleteAction.DELETE_PERSONAL -> R.string.delete_tracker_title
            PendingDeleteAction.DELETE_GROUP -> R.string.delete_group_title
            PendingDeleteAction.LEAVE_GROUP -> R.string.leave_group_title
        }
        val messageRes = when (deleteTarget.action) {
            PendingDeleteAction.DELETE_PERSONAL -> R.string.delete_tracker_message
            PendingDeleteAction.DELETE_GROUP -> R.string.delete_group_everyone_message
            PendingDeleteAction.LEAVE_GROUP -> R.string.leave_group_self_only_message
        }
        val confirmRes = when (deleteTarget.action) {
            PendingDeleteAction.DELETE_PERSONAL -> R.string.action_delete
            PendingDeleteAction.DELETE_GROUP -> R.string.action_delete_group
            PendingDeleteAction.LEAVE_GROUP -> R.string.action_leave_group
        }

        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = extendedColors.sheetContainer,
            title = {
                Text(
                    text = stringResource(titleRes),
                    color = extendedColors.primaryText
                )
            },
            text = {
                Text(
                    text = stringResource(messageRes, deleteTarget.label),
                    color = extendedColors.mutedText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        when (deleteTarget.action) {
                            PendingDeleteAction.DELETE_PERSONAL -> onDeletePersonalTracker(deleteTarget.id)
                            PendingDeleteAction.LEAVE_GROUP -> {
                                onCancelCreateGroup()
                                onLeaveGroupById(deleteTarget.id)
                            }
                            PendingDeleteAction.DELETE_GROUP -> {
                                onCancelCreateGroup()
                                onDeleteGroupById(deleteTarget.id)
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_tracker_button")
                ) {
                    Text(
                        text = stringResource(confirmRes),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = extendedColors.mutedText
                    )
                }
            }
        )
    }
}
