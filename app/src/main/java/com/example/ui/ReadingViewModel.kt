package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GroupDayStatus
import com.example.data.GroupReadingPreset
import com.example.data.GroupTracker
import com.example.data.InviteLinkHelper
import com.example.data.OkudumRepository
import com.example.data.PersonalCompletion
import com.example.data.PersonalReadingPreset
import com.example.data.PersonalTracker
import com.example.data.RollerTrackerItem
import com.example.data.SimpleDate
import com.example.data.UserGroupLog
import com.example.data.UserPreferences
import com.example.data.local.GUEST_USER_ID
import com.example.data.local.LocalOkudumRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TrackerTab {
    PERSONAL,
    GROUP
}

private sealed interface StreamData<out T> {
    data object Loading : StreamData<Nothing>
    data class Ready<T>(val value: T) : StreamData<T>
    data class Failure(val message: String) : StreamData<Nothing>
}

data class ReadingUiState(
    val isSignedIn: Boolean = false,
    val hasDismissedGroupAuthPrompt: Boolean = false,
    val currentUserId: String = GUEST_USER_ID,
    val userDisplayName: String = "",
    val activeTab: TrackerTab = TrackerTab.GROUP,
    val isDetailOpen: Boolean = false,
    val isWizardOpen: Boolean = false,
    val isLoading: Boolean = true,
    val streamError: String? = null,
    val actionError: String? = null,
    val isSaving: Boolean = false,
    val today: SimpleDate = SimpleDate.today(),
    val displayedMonth: SimpleDate = SimpleDate.today(),
    // Personal Trackers ("Tek Kişilik")
    val personalTrackers: List<PersonalTracker> = emptyList(),
    val activePersonalTracker: PersonalTracker? = null,
    val personalCompletedDates: Set<String> = emptySet(),
    val personalCompletedTodayIds: Set<String> = emptySet(),
    val allPersonalCompletedDates: Map<String, Set<String>> = emptyMap(),
    val isCreatingPersonal: Boolean = false,
    val editingPersonalTracker: PersonalTracker? = null,
    val pendingPersonalPreset: PersonalReadingPreset? = null,
    // Group Trackers ("Toplu Takip")
    val groupTrackers: List<GroupTracker> = emptyList(),
    val activeGroupTracker: GroupTracker? = null,
    val groupToday: SimpleDate = today,
    val selectedGroupDate: SimpleDate = today,
    val groupCompletedDates: Set<String> = emptySet(),
    val groupCompletedTodayIds: Set<String> = emptySet(),
    val allGroupCompletedDates: Map<String, Set<String>> = emptyMap(),
    val allGroupDayCompletedCounts: Map<String, Map<String, Int>> = emptyMap(),
    val activeGroupDayStatus: GroupDayStatus? = null,
    val activeGroupDaysMap: Map<String, GroupDayStatus> = emptyMap(),
    val activeGroupCompletedUids: Set<String> = emptySet(),
    val activeGroupProgressByDate: Map<String, Float> = emptyMap(),
    val pausedGroupIds: Set<String> = emptySet(),
    val isCreatingGroup: Boolean = false,
    val editingGroupTracker: GroupTracker? = null,
    val pendingGroupPreset: GroupReadingPreset? = null,
    val inviteLookupState: InviteLookupState = InviteLookupState.Idle
) {
    val shouldShowGroupAuthPrompt: Boolean
        get() = false

    val isPersonalCompletedToday: Boolean
        get() = personalCompletedDates.contains(today.toIsoString())

    val isGroupCompletedToday: Boolean
        get() = groupCompletedDates.contains(groupToday.toIsoString()) ||
            activeGroupCompletedUids.contains(currentUserId)

    val isActiveGroupEnabled: Boolean
        get() = true

    fun completedUidsForGroupDate(date: SimpleDate): Set<String> {
        val group = activeGroupTracker ?: return emptySet()
        val dateIso = date.toIsoString()
        val fromCloud = group.completedUidsForDate(dateIso, activeGroupDaysMap[dateIso])
        return if (!isSignedIn && dateIso in groupCompletedDates) {
            fromCloud + currentUserId
        } else {
            fromCloud
        }
    }

    fun dayStatusForGroupDate(date: SimpleDate): GroupDayStatus? =
        activeGroupDaysMap[date.toIsoString()]

    val personalMonthlyCompletedCount: Int
        get() {
            val prefix = String.format("%04d-%02d-", displayedMonth.year, displayedMonth.month)
            return personalCompletedDates.count { it.startsWith(prefix) }
        }

    val groupMonthlyCompletedCount: Int
        get() {
            val prefix = String.format("%04d-%02d-", displayedMonth.year, displayedMonth.month)
            return groupCompletedDates.count { it.startsWith(prefix) }
        }

    val personalRollerItems: List<RollerTrackerItem>
        get() = personalTrackers.map { tracker ->
            RollerTrackerItem(
                id = tracker.id,
                itemName = tracker.itemName,
                targetBadge = tracker.targetText(),
                disambiguatedLabel = tracker.disambiguatedTitle(),
                enabled = tracker.enabled,
                canEdit = true
            )
        }

    val groupRollerItems: List<RollerTrackerItem>
        get() = groupTrackers.map { group ->
            val groupId = group.inviteCode.ifBlank { group.id }
            val canonicalDate = group.currentGroupDate(today)
            RollerTrackerItem(
                id = groupId,
                itemName = group.displayTitle(),
                targetBadge = group.targetTextForDate(canonicalDate, currentUserId),
                disambiguatedLabel = group.disambiguatedTitle(canonicalDate, currentUserId),
                enabled = groupId !in pausedGroupIds,
                canEdit = true
            )
        }
}

/**
 * Computes all chronologically sorted past dates strictly before [today] (from [startDate],
 * bounded to [maxLookbackDays] days back) that are missing from [completedDates].
 */
fun findMissedPastDates(
    startDate: SimpleDate?,
    today: SimpleDate,
    completedDates: Set<String>,
    maxLookbackDays: Int = 90
): List<SimpleDate> {
    if (startDate == null) return emptyList()
    val floor = today.plusDays(-maxLookbackDays)
    val effectiveStart = if (startDate > floor) startDate else floor
    if (effectiveStart >= today) return emptyList()
    return buildList {
        var cursor = effectiveStart
        while (cursor < today) {
            if (cursor.toIsoString() !in completedDates) {
                add(cursor)
            }
            cursor = cursor.plusDays(1)
        }
    }
}

sealed interface InviteLookupState {
    data object Idle : InviteLookupState
    data class Loading(val code: String) : InviteLookupState
    data class Found(
        val code: String,
        val group: GroupTracker,
        val isAlreadyMember: Boolean
    ) : InviteLookupState
    data class NotFound(val code: String, val message: String) : InviteLookupState
}

private data class LocalControlState(
    val activeTab: TrackerTab = TrackerTab.GROUP,
    val isDetailOpen: Boolean = false,
    val isWizardOpen: Boolean = false,
    val hasDismissedGroupAuthPrompt: Boolean = false,
    val today: SimpleDate = SimpleDate.today(),
    val displayedMonth: SimpleDate = SimpleDate.today(),
    val selectedGroupDate: SimpleDate? = null,
    val preferredGroupId: String? = null,
    val inviteLookupState: InviteLookupState = InviteLookupState.Idle,
    val isCreatingPersonal: Boolean = false,
    val editingPersonalTrackerId: String? = null,
    val pendingPersonalPreset: PersonalReadingPreset? = null,
    val isCreatingGroup: Boolean = false,
    val editingGroupId: String? = null,
    val pendingGroupPreset: GroupReadingPreset? = null,
    val isSaving: Boolean = false,
    val actionError: String? = null
)

class ReadingViewModel(
    private val cloudRepository: OkudumRepository?,
    private val localRepository: LocalOkudumRepository,
    private val signedInUserId: String?,
    private val userDisplayName: String,
    initialTab: TrackerTab = TrackerTab.GROUP,
    defaultItemName: String = "sayfa kitap",
    private val shouldSeedDefaultGroups: () -> Boolean = { true },
    private val onDefaultGroupsSeeded: () -> Unit = {}
) : ViewModel() {

    private val isSignedIn: Boolean = !signedInUserId.isNullOrBlank() && cloudRepository != null
    private val effectiveUserId: String = signedInUserId ?: GUEST_USER_ID

    private val localControl = MutableStateFlow(
        LocalControlState(activeTab = initialTab)
    )

    init {
        viewModelScope.launch {
            val needSeed = shouldSeedDefaultGroups()
            if (isSignedIn) {
                cloudRepository!!.ensureInitialUserData(
                    userId = signedInUserId!!,
                    displayName = userDisplayName,
                    defaultItemName = defaultItemName,
                    seedDefaultGroups = needSeed,
                    onDefaultGroupsSeeded = onDefaultGroupsSeeded
                )
            } else {
                localRepository.ensureInitialData(
                    defaultItemName = defaultItemName,
                    seedDefaultGroups = needSeed,
                    onDefaultGroupsSeeded = onDefaultGroupsSeeded
                )
            }
        }
    }

    private fun <T> Flow<T>.toStreamData(label: String): Flow<StreamData<T>> =
        this.map<T, StreamData<T>> { StreamData.Ready(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error ($label)", rootError)
                emit(StreamData.Failure(rootError.localizedMessage ?: "Veriler alınamadı."))
            }

    private val preferencesStream: Flow<StreamData<UserPreferences?>> =
        (if (isSignedIn) {
            cloudRepository!!.observeUserPreferences(signedInUserId!!).toStreamData("preferences")
        } else {
            combine(
                localRepository.observeActiveLocalGroupId(),
                localRepository.observePausedLocalGroupIds()
            ) { activeLocalGroupId, pausedIds ->
                UserPreferences(
                    id = GUEST_USER_ID,
                    userId = GUEST_USER_ID,
                    displayName = userDisplayName,
                    activeGroupId = activeLocalGroupId,
                    pausedGroupIds = pausedIds.toList()
                )
            }.toStreamData("localPreferences")
        }).shareIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            replay = 1
        )

    private val personalTrackersStream: Flow<StreamData<List<PersonalTracker>>> =
        if (isSignedIn) {
            cloudRepository!!.observePersonalTrackers(signedInUserId!!).toStreamData("personalTrackers")
        } else {
            localRepository.observePersonalTrackers().toStreamData("localPersonalTrackers")
        }

    private val personalCompletionsStream: Flow<StreamData<List<PersonalCompletion>>> =
        if (isSignedIn) {
            cloudRepository!!.observePersonalCompletions(signedInUserId!!).toStreamData("personalCompletions")
        } else {
            localRepository.observePersonalCompletions().toStreamData("localPersonalCompletions")
        }

    private val groupTrackersStream: Flow<StreamData<List<GroupTracker>>> =
        (if (isSignedIn) {
            cloudRepository!!.observeGroupTrackers(signedInUserId!!).toStreamData("groupTrackers")
        } else {
            localRepository.observeGroupTrackers().toStreamData("localGroupTrackers")
        }).shareIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            replay = 1
        )

    private val userGroupLogsStream: Flow<StreamData<List<UserGroupLog>>> =
        if (isSignedIn) {
            cloudRepository!!.observeUserGroupLogs(signedInUserId!!).toStreamData("groupLogs")
        } else {
            localRepository.observeUserGroupLogs().toStreamData("localGroupLogs")
        }

    private val allGroupIdsFlow: Flow<List<String>> = groupTrackersStream
        .map { groupsData ->
            (groupsData as? StreamData.Ready)?.value
                .orEmpty()
                .map { it.inviteCode.ifBlank { it.id } }
                .filter { it.isNotBlank() }
                .distinct()
        }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val allGroupDaysStream: Flow<StreamData<Map<String, Map<String, GroupDayStatus>>>> =
        if (!isSignedIn) {
            flowOf(StreamData.Ready(emptyMap()))
        } else {
            allGroupIdsFlow.flatMapLatest { groupIds ->
                if (groupIds.isEmpty()) {
                    flowOf(StreamData.Ready(emptyMap()))
                } else {
                    val flows = groupIds.map { gid ->
                        cloudRepository!!.observeGroupDays(gid, signedInUserId!!)
                            .retryWhen { cause, attempt ->
                                if (cause is CancellationException || attempt >= 3) {
                                    false
                                } else {
                                    delay(1200L * (attempt + 1))
                                    true
                                }
                            }
                            .catch { emit(emptyMap()) }
                            .map { dayMap -> gid to dayMap }
                    }
                    combine(flows) { entries ->
                        StreamData.Ready(entries.toMap()) as StreamData<Map<String, Map<String, GroupDayStatus>>>
                    }
                }
            }
        }

    private data class PersonalBundle(
        val trackers: StreamData<List<PersonalTracker>>,
        val completions: StreamData<List<PersonalCompletion>>,
        val prefs: StreamData<UserPreferences?>
    )

    private data class GroupBundle(
        val groups: StreamData<List<GroupTracker>>,
        val logs: StreamData<List<UserGroupLog>>,
        val allDaysMap: StreamData<Map<String, Map<String, GroupDayStatus>>>
    )

    private val personalBundleFlow = combine(
        personalTrackersStream,
        personalCompletionsStream,
        preferencesStream
    ) { t, c, p -> PersonalBundle(t, c, p) }

    private val groupBundleFlow = combine(
        groupTrackersStream,
        userGroupLogsStream,
        allGroupDaysStream
    ) { g, l, d -> GroupBundle(g, l, d) }

    val uiState: StateFlow<ReadingUiState> = combine(
        personalBundleFlow,
        groupBundleFlow,
        localControl
    ) { personal, group, ctrl ->
        val streamErr = listOf(
            personal.trackers,
            personal.completions,
            personal.prefs,
            group.groups,
            group.logs,
            group.allDaysMap
        ).filterIsInstance<StreamData.Failure>().firstOrNull()?.message

        val prefs = (personal.prefs as? StreamData.Ready)?.value
        val personalList = (personal.trackers as? StreamData.Ready)?.value.orEmpty()
        val personalLogs = (personal.completions as? StreamData.Ready)?.value.orEmpty()
        val activePersonal = personalList.firstOrNull { it.id == prefs?.activePersonalTrackerId }
            ?: personalList.firstOrNull { it.active }
            ?: personalList.firstOrNull()

        val activePersonalDates = if (activePersonal != null) {
            personalLogs.filter { it.trackerId == activePersonal.id }.map { it.dateIso }.toSet()
        } else {
            emptySet()
        }
        val todayIso = ctrl.today.toIsoString()
        val personalCompletedTodayIds = personalLogs
            .filter { it.dateIso == todayIso }
            .map { it.trackerId }
            .toSet()

        val groupList = (group.groups as? StreamData.Ready)?.value.orEmpty()
        val groupLogs = (group.logs as? StreamData.Ready)?.value.orEmpty()
        val targetGroupId = ctrl.preferredGroupId ?: prefs?.activeGroupId
        val activeGroup = groupList.firstOrNull { (it.inviteCode.ifBlank { it.id }) == targetGroupId }
            ?: groupList.firstOrNull { (it.inviteCode.ifBlank { it.id }) == prefs?.activeGroupId }
            ?: groupList.firstOrNull()
        val activeGroupId = activeGroup?.let { it.inviteCode.ifBlank { it.id } }
        val groupToday = activeGroup?.currentGroupDate(ctrl.today) ?: ctrl.today
        val selectedGroupDate = ctrl.selectedGroupDate ?: groupToday

        val activeGroupDates = if (activeGroupId != null) {
            groupLogs.filter { it.groupId == activeGroupId }.map { it.dateIso }.toSet()
        } else {
            emptySet()
        }
        val groupCompletedTodayIds = groupList.mapNotNull { grp ->
            val gid = grp.inviteCode.ifBlank { grp.id }
            val gTodayIso = grp.currentGroupDate(ctrl.today).toIsoString()
            val doneViaLog = groupLogs.any { it.groupId == gid && it.dateIso == gTodayIso }
            val doneViaMirror = grp.memberLastCompletedIso[effectiveUserId] == gTodayIso
            if (doneViaLog || doneViaMirror) gid else null
        }.toSet()

        val allDaysByGroup = (group.allDaysMap as? StreamData.Ready)?.value.orEmpty()
        val daysMap = if (activeGroupId != null) allDaysByGroup[activeGroupId].orEmpty() else emptyMap()
        val groupTodayIso = groupToday.toIsoString()
        val dayStatusToday = daysMap[groupTodayIso]
        val activeGroupCompletedUids = if (activeGroup != null) {
            val fromCloud = activeGroup.completedUidsForDate(groupTodayIso, dayStatusToday)
            if (!isSignedIn && groupTodayIso in activeGroupDates) fromCloud + effectiveUserId else fromCloud
        } else {
            emptySet()
        }

        val activeGroupProgressByDate: Map<String, Float> = if (activeGroup != null) {
            val totalSlots = activeGroup.effectiveTotalSlots().toFloat()
            val allCandidateDates = buildSet {
                addAll(daysMap.keys)
                addAll(activeGroup.memberLastCompletedIso.values.filter { it.length == 10 })
                if (!isSignedIn) addAll(activeGroupDates)
            }
            buildMap {
                allCandidateDates.forEach { dIso ->
                    val base = activeGroup.completedUidsForDate(dIso, daysMap[dIso])
                    val merged = if (!isSignedIn && dIso in activeGroupDates) base + effectiveUserId else base
                    if (merged.isNotEmpty()) {
                        put(dIso, (merged.size.toFloat() / totalSlots).coerceIn(0f, 1f))
                    }
                }
            }
        } else {
            emptyMap()
        }

        val allPersonalCompletedDates: Map<String, Set<String>> = personalLogs
            .groupBy { it.trackerId }
            .mapValues { (_, list) -> list.map { it.dateIso }.toSet() }

        val allGroupCompletedDates: Map<String, Set<String>> = groupList.associate { grp ->
            val gid = grp.inviteCode.ifBlank { grp.id }
            val grpDays = allDaysByGroup[gid].orEmpty()
            val dates = buildSet {
                groupLogs.forEach { log ->
                    if (log.groupId == gid) add(log.dateIso)
                }
                grp.memberLastCompletedIso[effectiveUserId]
                    ?.takeIf { it.length == 10 }
                    ?.let { add(it) }
                grpDays.forEach { (dIso, status) ->
                    if (effectiveUserId in status.completedUids) add(dIso)
                }
            }
            gid to dates
        }

        val allGroupDayCompletedCounts: Map<String, Map<String, Int>> = groupList.associate { grp ->
            val gid = grp.inviteCode.ifBlank { grp.id }
            val grpDays = allDaysByGroup[gid].orEmpty()
            val myDates = allGroupCompletedDates[gid].orEmpty()
            val candidateDates = buildSet {
                addAll(grpDays.keys)
                addAll(grp.memberLastCompletedIso.values.filter { it.length == 10 })
                if (!isSignedIn) addAll(myDates)
            }
            val counts = buildMap<String, Int> {
                candidateDates.forEach { dIso ->
                    val base = grp.completedUidsForDate(dIso, grpDays[dIso])
                    val merged = if (!isSignedIn && dIso in myDates) base + effectiveUserId else base
                    if (merged.isNotEmpty()) {
                        put(dIso, merged.size.coerceAtMost(grp.effectiveTotalSlots()))
                    }
                }
            }
            gid to counts
        }

        val isLoading = personal.trackers is StreamData.Loading && group.groups is StreamData.Loading
        val editingPersonal = ctrl.editingPersonalTrackerId?.let { id ->
            personalList.firstOrNull { it.id == id }
        }
        val editingGroup = ctrl.editingGroupId?.let { id ->
            groupList.firstOrNull { (it.inviteCode.ifBlank { it.id }) == id }
        }
        val pausedGroups = emptySet<String>()

        ReadingUiState(
            isSignedIn = isSignedIn,
            hasDismissedGroupAuthPrompt = ctrl.hasDismissedGroupAuthPrompt,
            currentUserId = effectiveUserId,
            userDisplayName = userDisplayName,
            activeTab = ctrl.activeTab,
            isDetailOpen = ctrl.isDetailOpen,
            isWizardOpen = ctrl.isWizardOpen,
            isLoading = isLoading,
            streamError = streamErr,
            actionError = ctrl.actionError,
            isSaving = ctrl.isSaving,
            today = ctrl.today,
            displayedMonth = ctrl.displayedMonth,
            personalTrackers = personalList,
            activePersonalTracker = activePersonal,
            personalCompletedDates = activePersonalDates,
            personalCompletedTodayIds = personalCompletedTodayIds,
            allPersonalCompletedDates = allPersonalCompletedDates,
            isCreatingPersonal = ctrl.isCreatingPersonal,
            editingPersonalTracker = editingPersonal,
            pendingPersonalPreset = ctrl.pendingPersonalPreset,
            groupTrackers = groupList,
            activeGroupTracker = activeGroup,
            groupToday = groupToday,
            selectedGroupDate = selectedGroupDate,
            groupCompletedDates = activeGroupDates,
            groupCompletedTodayIds = groupCompletedTodayIds,
            allGroupCompletedDates = allGroupCompletedDates,
            allGroupDayCompletedCounts = allGroupDayCompletedCounts,
            activeGroupDayStatus = dayStatusToday,
            activeGroupDaysMap = daysMap,
            activeGroupCompletedUids = activeGroupCompletedUids,
            activeGroupProgressByDate = activeGroupProgressByDate,
            pausedGroupIds = pausedGroups,
            isCreatingGroup = ctrl.isCreatingGroup,
            editingGroupTracker = editingGroup,
            pendingGroupPreset = ctrl.pendingGroupPreset,
            inviteLookupState = ctrl.inviteLookupState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ReadingUiState(
            isSignedIn = isSignedIn,
            currentUserId = effectiveUserId,
            userDisplayName = userDisplayName,
            activeTab = initialTab
        )
    )

    // ==================== NAVIGATION & AUTH PROMPT CONTROLS ====================

    fun selectTab(tab: TrackerTab) {
        val current = localControl.value
        localControl.value = current.copy(
            activeTab = tab,
            isDetailOpen = false,
            isWizardOpen = false,
            displayedMonth = current.today,
            selectedGroupDate = null,
            isCreatingPersonal = false,
            editingPersonalTrackerId = null,
            isCreatingGroup = false,
            editingGroupId = null,
            actionError = null
        )
    }

    fun openCreationWizard() {
        localControl.value = localControl.value.copy(
            isWizardOpen = true,
            isCreatingPersonal = false,
            editingPersonalTrackerId = null,
            isCreatingGroup = false,
            editingGroupId = null,
            actionError = null
        )
    }

    fun closeCreationWizard() {
        localControl.value = localControl.value.copy(
            isWizardOpen = false,
            actionError = null
        )
    }

    fun closeDetail() {
        localControl.value = localControl.value.copy(
            isDetailOpen = false,
            selectedGroupDate = null,
            actionError = null
        )
    }

    fun selectGroupDate(date: SimpleDate) {
        localControl.value = localControl.value.copy(
            selectedGroupDate = date,
            displayedMonth = SimpleDate(date.year, date.month, 1)
        )
    }

    fun continueGroupWithoutSignIn() {
        localControl.value = localControl.value.copy(
            hasDismissedGroupAuthPrompt = true,
            actionError = null
        )
    }

    fun refreshDateIfNeeded() {
        val currentToday = SimpleDate.today()
        val ctrl = localControl.value
        if (currentToday != ctrl.today) {
            localControl.value = ctrl.copy(
                today = currentToday,
                displayedMonth = currentToday
            )
        }
    }

    fun showPreviousMonth() {
        localControl.value = localControl.value.copy(
            displayedMonth = localControl.value.displayedMonth.previousMonth()
        )
    }

    fun showNextMonth() {
        localControl.value = localControl.value.copy(
            displayedMonth = localControl.value.displayedMonth.nextMonth()
        )
    }

    fun jumpToMonth(date: SimpleDate) {
        localControl.value = localControl.value.copy(
            displayedMonth = SimpleDate(date.year, date.month, 1)
        )
    }

    // ==================== PERSONAL TAB ACTIONS ====================

    fun enterCreatePersonalMode() {
        localControl.value = localControl.value.copy(
            isCreatingPersonal = true,
            editingPersonalTrackerId = null,
            pendingPersonalPreset = null,
            actionError = null
        )
    }

    fun enterCreatePersonalWithPreset(preset: PersonalReadingPreset) {
        localControl.value = localControl.value.copy(
            isCreatingPersonal = true,
            editingPersonalTrackerId = null,
            pendingPersonalPreset = preset,
            actionError = null
        )
    }

    fun startEditPersonalTracker(trackerId: String) {
        localControl.value = localControl.value.copy(
            activeTab = TrackerTab.PERSONAL,
            isWizardOpen = false,
            isCreatingPersonal = true,
            editingPersonalTrackerId = trackerId,
            pendingPersonalPreset = null,
            actionError = null
        )
    }

    fun cancelCreatePersonalMode() {
        localControl.value = localControl.value.copy(
            isCreatingPersonal = false,
            editingPersonalTrackerId = null,
            pendingPersonalPreset = null,
            actionError = null
        )
    }

    fun selectPersonalTracker(trackerId: String) {
        val currentList = uiState.value.personalTrackers
        localControl.value = localControl.value.copy(
            activeTab = TrackerTab.PERSONAL,
            isDetailOpen = true,
            isWizardOpen = false,
            isCreatingPersonal = false,
            displayedMonth = localControl.value.today,
            actionError = null
        )
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.selectPersonalTracker(signedInUserId!!, trackerId, currentList)
            } else {
                localRepository.selectPersonalTracker(trackerId)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Takip seçilemedi."
                )
            }
        }
    }

    fun savePersonalTracker(targetAmount: Int, itemName: String) {
        val editingId = localControl.value.editingPersonalTrackerId
        if (editingId != null) {
            updatePersonalTracker(editingId, targetAmount, itemName)
        } else {
            createPersonalTracker(targetAmount, itemName)
        }
    }

    fun createPersonalTracker(targetAmount: Int, itemName: String) {
        val trimmed = itemName.trim()
        if (targetAmount !in 1..100_000 || trimmed.isEmpty()) return
        val existing = uiState.value.personalTrackers
        localControl.value = localControl.value.copy(isSaving = true, actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.createPersonalTracker(
                    userId = signedInUserId!!,
                    targetAmount = targetAmount,
                    itemName = trimmed,
                    existingTrackers = existing
                )
            } else {
                localRepository.createPersonalTracker(targetAmount, trimmed)
            }
            result.fold(
                onSuccess = {
                    localControl.value = localControl.value.copy(
                        activeTab = TrackerTab.PERSONAL,
                        isSaving = false,
                        isWizardOpen = false,
                        isCreatingPersonal = false,
                        isDetailOpen = true,
                        displayedMonth = localControl.value.today,
                        actionError = null
                    )
                },
                onFailure = { err ->
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        actionError = err.localizedMessage ?: "Takip kaydedilemedi."
                    )
                }
            )
        }
    }

    private fun updatePersonalTracker(trackerId: String, targetAmount: Int, itemName: String) {
        val trimmed = itemName.trim()
        if (targetAmount !in 1..100_000 || trimmed.isEmpty()) return
        localControl.value = localControl.value.copy(isSaving = true, actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.updatePersonalTracker(
                    userId = signedInUserId!!,
                    trackerId = trackerId,
                    targetAmount = targetAmount,
                    itemName = trimmed
                )
            } else {
                localRepository.updatePersonalTracker(trackerId, targetAmount, trimmed)
            }
            result.fold(
                onSuccess = {
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        isCreatingPersonal = false,
                        editingPersonalTrackerId = null,
                        actionError = null
                    )
                },
                onFailure = { err ->
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        actionError = err.localizedMessage ?: "Takip güncellenemedi."
                    )
                }
            )
        }
    }

    fun togglePersonalTrackerEnabled(trackerId: String) {
        val tracker = uiState.value.personalTrackers.firstOrNull { it.id == trackerId } ?: return
        val newEnabled = !tracker.enabled
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.setPersonalTrackerEnabled(
                    userId = signedInUserId!!,
                    trackerId = trackerId,
                    enabled = newEnabled
                )
            } else {
                localRepository.setPersonalTrackerEnabled(trackerId, newEnabled)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Durum güncellenemedi."
                )
            }
        }
    }

    fun deletePersonalTracker(trackerId: String) {
        val list = uiState.value.personalTrackers
        if (uiState.value.activePersonalTracker?.id == trackerId) {
            localControl.value = localControl.value.copy(isDetailOpen = false)
        }
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.deletePersonalTracker(
                    userId = signedInUserId!!,
                    trackerId = trackerId,
                    remainingTrackers = list
                )
            } else {
                localRepository.deletePersonalTracker(trackerId, list)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Takip silinemedi."
                )
            }
        }
    }

    fun markPersonalTodayCompleted() {
        val active = uiState.value.activePersonalTracker ?: return
        if (!active.enabled) return
        val today = SimpleDate.today()
        localControl.value = localControl.value.copy(today = today, displayedMonth = today, actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.markPersonalCompleted(signedInUserId!!, active.id, today)
            } else {
                localRepository.markPersonalCompleted(active.id, today)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Kaydedilemedi."
                )
            }
        }
    }

    fun markPersonalDateCompleted(date: SimpleDate) {
        val active = uiState.value.activePersonalTracker ?: return
        if (!active.enabled) return
        localControl.value = localControl.value.copy(actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.markPersonalCompleted(signedInUserId!!, active.id, date)
            } else {
                localRepository.markPersonalCompleted(active.id, date)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Kaydedilemedi."
                )
            }
        }
    }

    fun undoPersonalTodayCompletion() {
        val active = uiState.value.activePersonalTracker ?: return
        val today = localControl.value.today
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.undoPersonalCompleted(signedInUserId!!, active.id, today)
            } else {
                localRepository.undoPersonalCompleted(active.id, today)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Geri alınamadı."
                )
            }
        }
    }

    // ==================== GROUP TAB ACTIONS (TOPLU TAKIP) ====================

    fun enterCreateGroupMode() {
        localControl.value = localControl.value.copy(
            isCreatingGroup = true,
            editingGroupId = null,
            pendingGroupPreset = null,
            actionError = null
        )
    }

    fun enterCreateGroupWithPreset(preset: GroupReadingPreset) {
        localControl.value = localControl.value.copy(
            isCreatingGroup = true,
            editingGroupId = null,
            pendingGroupPreset = preset,
            actionError = null
        )
    }

    fun startEditGroupTracker(groupId: String) {
        localControl.value = localControl.value.copy(
            activeTab = TrackerTab.GROUP,
            isWizardOpen = false,
            isCreatingGroup = true,
            editingGroupId = groupId,
            pendingGroupPreset = null,
            actionError = null
        )
    }

    fun cancelCreateGroupMode() {
        localControl.value = localControl.value.copy(
            isCreatingGroup = false,
            editingGroupId = null,
            pendingGroupPreset = null,
            actionError = null
        )
    }

    fun selectGroupTracker(groupId: String) {
        val pickedGroup = uiState.value.groupTrackers.firstOrNull {
            (it.inviteCode.ifBlank { it.id }) == groupId
        }
        val groupToday = pickedGroup?.currentGroupDate(localControl.value.today) ?: localControl.value.today
        localControl.value = localControl.value.copy(
            activeTab = TrackerTab.GROUP,
            isDetailOpen = true,
            isWizardOpen = false,
            isCreatingGroup = false,
            preferredGroupId = groupId,
            displayedMonth = groupToday,
            selectedGroupDate = groupToday,
            actionError = null
        )
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.selectActiveGroup(signedInUserId!!, groupId)
            } else {
                localRepository.selectActiveGroup(groupId)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Grup seçilemedi."
                )
            }
        }
    }

    fun createGroupTracker(
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int = 1,
        isFlexibleMode: Boolean = false,
        targetDays: Int = 1
    ) {
        val trimmedTitle = title.trim()
        val trimmedUnit = unitName.trim().ifEmpty { "Parça" }
        val safeParticipants = participantCount.coerceIn(1, 500)
        val effectiveFlexible = isFlexibleMode || safeParticipants <= 1
        val safeTargetDays = targetDays.coerceIn(1, 3650)
        val safeQuota = dailyQuota.coerceAtLeast(1)
        if (trimmedTitle.isEmpty() || totalParts <= 0) return
        val safePosition = userPosition.coerceIn(1, safeParticipants)

        localControl.value = localControl.value.copy(isSaving = true, actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.createGroupTracker(
                    userId = signedInUserId!!,
                    displayName = userDisplayName,
                    title = trimmedTitle,
                    unitName = trimmedUnit,
                    totalParts = totalParts,
                    participantCount = safeParticipants,
                    dailyQuota = safeQuota,
                    userPosition = safePosition,
                    isFlexibleMode = effectiveFlexible,
                    targetDays = safeTargetDays,
                    startDate = SimpleDate.today()
                )
            } else {
                localRepository.createGroupTracker(
                    title = trimmedTitle,
                    unitName = trimmedUnit,
                    totalParts = totalParts,
                    participantCount = safeParticipants,
                    dailyQuota = safeQuota,
                    userPosition = safePosition,
                    isFlexibleMode = effectiveFlexible,
                    targetDays = safeTargetDays,
                    startDate = SimpleDate.today()
                )
            }
            result.fold(
                onSuccess = {
                    localControl.value = localControl.value.copy(
                        activeTab = TrackerTab.GROUP,
                        isSaving = false,
                        isWizardOpen = false,
                        isCreatingGroup = false,
                        isDetailOpen = true,
                        displayedMonth = localControl.value.today,
                        selectedGroupDate = localControl.value.today,
                        actionError = null
                    )
                },
                onFailure = { err ->
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        actionError = err.localizedMessage ?: "Grup oluşturulamadı."
                    )
                }
            )
        }
    }

    fun lookupGroupPreview(rawCodeOrUrl: String) {
        val extracted = InviteLinkHelper.extractInviteCode(rawCodeOrUrl)
        if (extracted == null) {
            localControl.value = localControl.value.copy(
                inviteLookupState = InviteLookupState.Idle
            )
            return
        }
        if (!isSignedIn) {
            localControl.value = localControl.value.copy(
                inviteLookupState = InviteLookupState.Idle
            )
            return
        }
        localControl.value = localControl.value.copy(
            inviteLookupState = InviteLookupState.Loading(extracted),
            actionError = null
        )
        viewModelScope.launch {
            val result = cloudRepository!!.fetchGroupPreview(extracted)
            result.fold(
                onSuccess = { group ->
                    val alreadyMember = signedInUserId != null && signedInUserId in group.memberUids
                    localControl.value = localControl.value.copy(
                        inviteLookupState = InviteLookupState.Found(
                            code = extracted,
                            group = group,
                            isAlreadyMember = alreadyMember
                        )
                    )
                },
                onFailure = { err ->
                    localControl.value = localControl.value.copy(
                        inviteLookupState = InviteLookupState.NotFound(
                            code = extracted,
                            message = err.localizedMessage ?: "Bu davet koduyla grup bulunamadı."
                        )
                    )
                }
            )
        }
    }

    fun clearInviteLookup() {
        localControl.value = localControl.value.copy(
            inviteLookupState = InviteLookupState.Idle,
            actionError = null
        )
    }

    fun joinGroupByCode(
        inviteCodeOrUrl: String,
        userPosition: Int? = null,
        onJoined: ((String) -> Unit)? = null
    ) {
        if (!isSignedIn) return
        val extracted = InviteLinkHelper.extractInviteCode(inviteCodeOrUrl)
        if (extracted == null) {
            localControl.value = localControl.value.copy(
                actionError = "Geçerli bir davet bağlantısı veya kodu girin."
            )
            return
        }
        localControl.value = localControl.value.copy(isSaving = true, actionError = null)
        viewModelScope.launch {
            val result = cloudRepository!!.joinGroupByCode(
                userId = signedInUserId!!,
                displayName = userDisplayName,
                rawCode = extracted,
                preferredPosition = userPosition
            )
            result.fold(
                onSuccess = { joinedCode ->
                    localControl.value = localControl.value.copy(
                        activeTab = TrackerTab.GROUP,
                        isSaving = false,
                        isWizardOpen = false,
                        isCreatingGroup = false,
                        isDetailOpen = true,
                        preferredGroupId = joinedCode,
                        inviteLookupState = InviteLookupState.Idle,
                        displayedMonth = localControl.value.today,
                        selectedGroupDate = null,
                        actionError = null
                    )
                    onJoined?.invoke(joinedCode)
                },
                onFailure = { err ->
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        actionError = err.localizedMessage ?: "Gruba katılınamadı."
                    )
                }
            )
        }
    }

    fun reorderActiveGroupMemberPositions(newPositions: Map<String, Long>) {
        val activeGroup = uiState.value.activeGroupTracker ?: return
        val groupId = activeGroup.inviteCode.ifBlank { activeGroup.id }
        val maxParticipants = activeGroup.effectiveTotalSlots()
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.reorderGroupMemberPositions(
                    userId = signedInUserId!!,
                    group = activeGroup,
                    newPositions = newPositions
                )
            } else {
                localRepository.reorderGroupMemberPositions(
                    groupId = groupId,
                    newPositions = newPositions,
                    maxParticipants = maxParticipants
                )
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Sıralama güncellenemedi."
                )
            }
        }
    }

    fun updateGroupTracker(
        groupId: String,
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ) {
        val targetGroup = uiState.value.groupTrackers.firstOrNull {
            (it.inviteCode.ifBlank { it.id }) == groupId
        } ?: return
        val trimmedTitle = title.trim()
        val trimmedUnit = unitName.trim().ifEmpty { "Parça" }
        val minParticipants = targetGroup.memberUids.size.coerceAtLeast(1)
        val safeParticipants = maxOf(participantCount.coerceIn(1, 500), minParticipants)
        val effectiveFlexible = isFlexibleMode || safeParticipants <= 1
        val safeTargetDays = targetDays.coerceIn(1, 3650)
        val safeQuota = dailyQuota.coerceAtLeast(1)
        val safePos = userPosition.coerceIn(1, safeParticipants)
        if (trimmedTitle.isEmpty() || totalParts <= 0) return

        localControl.value = localControl.value.copy(isSaving = true, actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.updateGroupTracker(
                    userId = signedInUserId!!,
                    group = targetGroup,
                    title = trimmedTitle,
                    unitName = trimmedUnit,
                    totalParts = totalParts,
                    participantCount = safeParticipants,
                    dailyQuota = safeQuota,
                    userPosition = safePos,
                    isFlexibleMode = effectiveFlexible,
                    targetDays = safeTargetDays
                )
            } else {
                localRepository.updateGroupTracker(
                    groupId = groupId,
                    title = trimmedTitle,
                    unitName = trimmedUnit,
                    totalParts = totalParts,
                    participantCount = safeParticipants,
                    dailyQuota = safeQuota,
                    userPosition = safePos,
                    isFlexibleMode = effectiveFlexible,
                    targetDays = safeTargetDays
                )
            }
            result.fold(
                onSuccess = {
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        isCreatingGroup = false,
                        editingGroupId = null,
                        actionError = null
                    )
                },
                onFailure = { err ->
                    localControl.value = localControl.value.copy(
                        isSaving = false,
                        actionError = err.localizedMessage ?: "Grup güncellenemedi."
                    )
                }
            )
        }
    }

    fun toggleGroupTrackerEnabled(groupId: String) {
        val currentPaused = uiState.value.pausedGroupIds
        val shouldPause = groupId !in currentPaused
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.setGroupPaused(
                    userId = signedInUserId!!,
                    groupId = groupId,
                    paused = shouldPause,
                    currentPausedIds = currentPaused
                )
            } else {
                localRepository.setGroupEnabled(groupId = groupId, enabled = !shouldPause)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Durum güncellenemedi."
                )
            }
        }
    }

    fun markGroupTodayCompleted() {
        val activeGroup = uiState.value.activeGroupTracker ?: return
        if (!uiState.value.isActiveGroupEnabled) return
        val deviceToday = SimpleDate.today()
        val groupDate = activeGroup.currentGroupDate(deviceToday)
        localControl.value = localControl.value.copy(
            today = deviceToday,
            displayedMonth = groupDate,
            actionError = null
        )
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.markGroupCompleted(
                    userId = signedInUserId!!,
                    displayName = userDisplayName,
                    group = activeGroup,
                    date = groupDate
                )
            } else {
                localRepository.markGroupCompleted(activeGroup, groupDate)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Grup okuması kaydedilemedi."
                )
            }
        }
    }

    fun markGroupDateCompleted(date: SimpleDate) {
        val activeGroup = uiState.value.activeGroupTracker ?: return
        if (!uiState.value.isActiveGroupEnabled) return
        localControl.value = localControl.value.copy(actionError = null)
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.markGroupCompleted(
                    userId = signedInUserId!!,
                    displayName = userDisplayName,
                    group = activeGroup,
                    date = date
                )
            } else {
                localRepository.markGroupCompleted(activeGroup, date)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Grup okuması kaydedilemedi."
                )
            }
        }
    }

    fun undoGroupTodayCompletion() {
        val activeGroup = uiState.value.activeGroupTracker ?: return
        val groupDate = activeGroup.currentGroupDate(localControl.value.today)
        undoGroupDateCompletion(groupDate)
    }

    fun undoGroupDateCompletion(date: SimpleDate) {
        val activeGroup = uiState.value.activeGroupTracker ?: return
        val groupId = activeGroup.inviteCode.ifBlank { activeGroup.id }
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.undoGroupCompleted(signedInUserId!!, activeGroup, date)
            } else {
                localRepository.undoGroupCompleted(groupId, date)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Geri alınamadı."
                )
            }
        }
    }

    fun leaveGroupById(groupId: String) {
        val target = uiState.value.groupTrackers.firstOrNull { (it.inviteCode.ifBlank { it.id }) == groupId }
            ?: return
        val wasActive = uiState.value.activeGroupTracker?.let { it.inviteCode.ifBlank { it.id } } == groupId
        if (wasActive) {
            localControl.value = localControl.value.copy(isDetailOpen = false)
        }
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.leaveGroup(signedInUserId!!, target)
            } else {
                localRepository.deleteGroupTracker(target.id, uiState.value.groupTrackers)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Gruptan ayrılınamadı."
                )
            }
        }
    }

    fun deleteGroupById(groupId: String) {
        val target = uiState.value.groupTrackers.firstOrNull { (it.inviteCode.ifBlank { it.id }) == groupId }
            ?: return
        val wasActive = uiState.value.activeGroupTracker?.let { it.inviteCode.ifBlank { it.id } } == groupId
        if (wasActive) {
            localControl.value = localControl.value.copy(isDetailOpen = false)
        }
        viewModelScope.launch {
            val result = if (isSignedIn) {
                cloudRepository!!.deleteGroup(signedInUserId!!, target)
            } else {
                localRepository.deleteGroupTracker(target.id, uiState.value.groupTrackers)
            }
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Grup silinemedi."
                )
            }
        }
    }

    fun toggleGroupMemberAdmin(groupId: String, targetMemberUid: String, makeAdmin: Boolean) {
        if (!isSignedIn) return
        val target = uiState.value.groupTrackers.firstOrNull { (it.inviteCode.ifBlank { it.id }) == groupId }
            ?: return
        viewModelScope.launch {
            val result = cloudRepository!!.setGroupMemberAdmin(
                userId = signedInUserId!!,
                group = target,
                targetMemberUid = targetMemberUid,
                makeAdmin = makeAdmin
            )
            result.onFailure { err ->
                localControl.value = localControl.value.copy(
                    actionError = err.localizedMessage ?: "Yönetici yetkisi güncellenemedi."
                )
            }
        }
    }

    private companion object {
        const val TAG = "ReadingVM"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
