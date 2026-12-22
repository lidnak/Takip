package com.example.data.local

import com.example.data.GroupTracker
import com.example.data.PersonalCompletion
import com.example.data.PersonalTracker
import com.example.data.ReadingPresetCatalog
import com.example.data.SimpleDate
import com.example.data.UserGroupLog
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date
import java.util.UUID

const val GUEST_USER_ID = "local_guest"

class LocalOkudumRepository(
    private val dao: LocalOkudumDao
) {
    fun observePersonalTrackers(): Flow<List<PersonalTracker>> =
        dao.observePersonalTrackers().map { entities ->
            entities.map { entity ->
                PersonalTracker(
                    id = entity.id,
                    targetAmount = entity.targetAmount,
                    itemName = entity.itemName,
                    active = entity.active,
                    enabled = entity.enabled,
                    startDateIso = entity.startDateIso,
                    createdAt = Timestamp(Date(entity.createdAtMillis)),
                    updatedAt = Timestamp(Date(entity.createdAtMillis))
                )
            }
        }

    fun observePersonalCompletions(): Flow<List<PersonalCompletion>> =
        dao.observePersonalCompletions().map { entities ->
            entities.map { entity ->
                PersonalCompletion(
                    id = "${entity.trackerId}_${entity.dateIso}",
                    trackerId = entity.trackerId,
                    dateIso = entity.dateIso,
                    createdAt = Timestamp(Date(entity.createdAtMillis))
                )
            }
        }

    fun observeGroupTrackers(): Flow<List<GroupTracker>> =
        dao.observeGroupTrackers().map { entities ->
            entities.map { entity ->
                GroupTracker(
                    id = entity.id,
                    ownerId = GUEST_USER_ID,
                    inviteCode = "",
                    title = entity.title,
                    unitName = entity.unitName,
                    itemName = entity.itemName,
                    totalParts = entity.totalParts,
                    participantCount = entity.participantCount,
                    dailyQuota = entity.dailyQuota,
                    isFlexibleMode = entity.isFlexibleMode,
                    targetDays = entity.targetDays,
                    startDateIso = entity.startDateIso,
                    memberUids = listOf(GUEST_USER_ID),
                    memberNames = mapOf(GUEST_USER_ID to "Misafir"),
                    memberPositions = mapOf(GUEST_USER_ID to entity.userPosition),
                    createdAt = Timestamp(Date(entity.createdAtMillis)),
                    updatedAt = Timestamp(Date(entity.createdAtMillis))
                )
            }
        }

    fun observeActiveLocalGroupId(): Flow<String?> =
        dao.observeGroupTrackers().map { list ->
            list.firstOrNull { it.active }?.id ?: list.firstOrNull()?.id
        }

    fun observePausedLocalGroupIds(): Flow<Set<String>> =
        dao.observeGroupTrackers().map { list ->
            list.filter { !it.enabled }.map { it.id }.toSet()
        }

    fun observeUserGroupLogs(): Flow<List<UserGroupLog>> =
        dao.observeGroupLogs().map { entities ->
            entities.map { entity ->
                UserGroupLog(
                    id = "${entity.groupId}_${entity.dateIso}",
                    groupId = entity.groupId,
                    dateIso = entity.dateIso,
                    rangeText = entity.rangeText,
                    createdAt = Timestamp(Date(entity.createdAtMillis))
                )
            }
        }

    suspend fun ensureInitialData(
        defaultItemName: String = "sayfa kitap",
        seedDefaultGroups: Boolean = false,
        onDefaultGroupsSeeded: () -> Unit = {}
    ): Result<Unit> {
        return try {
            val todayIso = SimpleDate.today().toIsoString()

            if (seedDefaultGroups) {
                val existingGroups = dao.getAllGroupTrackersOnce()
                val existingKinds = existingGroups
                    .mapNotNull {
                        ReadingPresetCatalog.detectKind(
                            "${it.title} ${it.unitName} ${it.itemName}",
                            it.totalParts.toInt()
                        )
                    }
                    .toSet()
                val hasActiveGroup = existingGroups.any { it.active }
                val baseMillis = System.currentTimeMillis()
                var seededFirstId: String? = null

                ReadingPresetCatalog.groupPresets.forEachIndexed { index, preset ->
                    if (preset.kind !in existingKinds) {
                        val id = "local_group_${preset.id}"
                        if (seededFirstId == null) seededFirstId = id
                        dao.insertGroupTracker(
                            LocalGroupTrackerEntity(
                                id = id,
                                title = preset.title,
                                unitName = preset.unitName,
                                itemName = preset.itemName,
                                totalParts = preset.totalParts.toLong(),
                                participantCount = preset.participantCount.toLong(),
                                dailyQuota = preset.dailyQuota.toLong(),
                                isFlexibleMode = preset.isFlexibleMode,
                                targetDays = preset.targetDays.toLong(),
                                userPosition = preset.defaultPosition.toLong(),
                                startDateIso = todayIso,
                                active = !hasActiveGroup && index == 0,
                                enabled = true,
                                createdAtMillis = baseMillis + index
                            )
                        )
                    }
                }
                if (!hasActiveGroup && seededFirstId != null) {
                    dao.setActiveGroupTracker(seededFirstId!!)
                }
                onDefaultGroupsSeeded()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createPersonalTracker(targetAmount: Int, itemName: String): Result<String> {
        return try {
            val safeAmount = targetAmount.coerceIn(1, 100_000).toLong()
            val safeName = itemName.trim().take(60)
            require(safeName.isNotEmpty()) { "Okunacak şeyin adı boş olamaz." }
            val id = UUID.randomUUID().toString()
            dao.insertPersonalTracker(
                LocalPersonalTrackerEntity(
                    id = id,
                    targetAmount = safeAmount,
                    itemName = safeName,
                    active = true,
                    enabled = true,
                    startDateIso = SimpleDate.today().toIsoString(),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            dao.setActivePersonalTracker(id)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun selectPersonalTracker(trackerId: String): Result<Unit> {
        return try {
            dao.setActivePersonalTracker(trackerId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePersonalTracker(trackerId: String, targetAmount: Int, itemName: String): Result<Unit> {
        return try {
            val safeAmount = targetAmount.coerceIn(1, 100_000).toLong()
            val safeName = itemName.trim().take(60)
            require(safeName.isNotEmpty()) { "Okunacak şeyin adı boş olamaz." }
            dao.updatePersonalTracker(trackerId, safeAmount, safeName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setPersonalTrackerEnabled(trackerId: String, enabled: Boolean): Result<Unit> {
        return try {
            if (enabled) {
                dao.enablePersonalTrackerWithStartDate(trackerId, SimpleDate.today().toIsoString())
            } else {
                dao.setPersonalTrackerEnabledOnly(trackerId, false)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePersonalTracker(trackerId: String, remaining: List<PersonalTracker>): Result<Unit> {
        return try {
            dao.deleteCompletionsForPersonalTracker(trackerId)
            dao.deletePersonalTracker(trackerId)
            remaining.firstOrNull { it.id != trackerId }?.let { next ->
                dao.setActivePersonalTracker(next.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markPersonalCompleted(trackerId: String, date: SimpleDate): Result<Unit> {
        return try {
            dao.insertPersonalCompletion(
                LocalPersonalCompletionEntity(
                    trackerId = trackerId,
                    dateIso = date.toIsoString(),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun undoPersonalCompleted(trackerId: String, date: SimpleDate): Result<Unit> {
        return try {
            dao.deletePersonalCompletion(trackerId, date.toIsoString())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== LOCAL GROUP TRACKERS (GUEST MODE) ====================

    suspend fun createGroupTracker(
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int = 1,
        isFlexibleMode: Boolean = false,
        targetDays: Int = 1,
        startDate: SimpleDate = SimpleDate.today()
    ): Result<String> {
        return try {
            val safeTitle = title.trim().take(60)
            require(safeTitle.isNotEmpty()) { "Grup başlığı boş olamaz." }
            val safeUnit = unitName.trim().ifEmpty { "Parça" }.take(60)
            val safeTotal = totalParts.coerceIn(1, 100_000).toLong()
            val safeParticipants = participantCount.coerceIn(1, 500).toLong()
            val effectiveFlexible = isFlexibleMode || safeParticipants <= 1L
            val safeTargetDays = targetDays.coerceIn(1, 3650).toLong()
            val safeQuota = dailyQuota.coerceIn(1, 100_000).toLong()
            val safePos = userPosition.coerceIn(1, safeParticipants.toInt()).toLong()
            val id = "local_group_${UUID.randomUUID()}"

            dao.insertGroupTracker(
                LocalGroupTrackerEntity(
                    id = id,
                    title = safeTitle,
                    unitName = safeUnit,
                    itemName = safeTitle,
                    totalParts = safeTotal,
                    participantCount = safeParticipants,
                    dailyQuota = safeQuota,
                    isFlexibleMode = effectiveFlexible,
                    targetDays = safeTargetDays,
                    userPosition = safePos,
                    startDateIso = startDate.toIsoString(),
                    active = true,
                    enabled = true,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            dao.setActiveGroupTracker(id)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun selectActiveGroup(groupId: String): Result<Unit> {
        return try {
            dao.setActiveGroupTracker(groupId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateGroupTracker(
        groupId: String,
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ): Result<Unit> {
        return try {
            val safeTitle = title.trim().take(60)
            require(safeTitle.isNotEmpty()) { "Grup başlığı boş olamaz." }
            val safeUnit = unitName.trim().ifEmpty { "Parça" }.take(60)
            val safeParticipants = participantCount.coerceIn(1, 500)
            val effectiveFlexible = isFlexibleMode || safeParticipants <= 1
            dao.updateGroupTracker(
                groupId = groupId,
                title = safeTitle,
                unitName = safeUnit,
                itemName = safeTitle,
                totalParts = totalParts.coerceIn(1, 100_000).toLong(),
                participantCount = safeParticipants.toLong(),
                dailyQuota = dailyQuota.coerceIn(1, 100_000).toLong(),
                isFlexibleMode = effectiveFlexible,
                targetDays = targetDays.coerceIn(1, 3650).toLong(),
                userPosition = userPosition.coerceIn(1, safeParticipants).toLong()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reorderGroupMemberPositions(
        groupId: String,
        newPositions: Map<String, Long>,
        maxParticipants: Int
    ): Result<Unit> {
        return try {
            val newPos = newPositions[GUEST_USER_ID] ?: return Result.success(Unit)
            val safePos = newPos.coerceIn(1L, maxParticipants.coerceAtLeast(1).toLong())
            dao.updateGroupUserPosition(groupId, safePos)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setGroupEnabled(groupId: String, enabled: Boolean): Result<Unit> {
        return try {
            dao.setGroupTrackerEnabled(groupId, enabled)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteGroupTracker(groupId: String, remaining: List<GroupTracker>): Result<Unit> {
        return try {
            dao.deleteLogsForGroup(groupId)
            dao.deleteGroupTracker(groupId)
            remaining.firstOrNull { it.id != groupId }?.let { next ->
                dao.setActiveGroupTracker(next.id)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markGroupCompleted(group: GroupTracker, date: SimpleDate): Result<Unit> {
        return try {
            val rangeText = group.targetTextForDate(date, GUEST_USER_ID).take(40)
            dao.insertGroupLog(
                LocalGroupLogEntity(
                    groupId = group.id,
                    dateIso = date.toIsoString(),
                    rangeText = rangeText,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markGroupCompletedById(
        groupId: String,
        date: SimpleDate,
        rangeText: String
    ): Result<Unit> {
        return try {
            dao.insertGroupLog(
                LocalGroupLogEntity(
                    groupId = groupId,
                    dateIso = date.toIsoString(),
                    rangeText = rangeText.take(40),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun undoGroupCompleted(groupId: String, date: SimpleDate): Result<Unit> {
        return try {
            dao.deleteGroupLog(groupId, date.toIsoString())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
