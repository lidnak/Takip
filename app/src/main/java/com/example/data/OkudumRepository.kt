package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.TimeZone

class OkudumRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val random = SecureRandom()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google hesabı ile oturum açmanız gerekiyor.")

    private fun sanitizeName(raw: String, fallback: String = "Okuyucu"): String {
        val trimmed = raw.trim().replace(Regex("\\s+"), " ")
        return (if (trimmed.isEmpty()) fallback else trimmed).take(60)
    }

    // ==================== OBSERVERS ====================

    fun observeUserPreferences(userId: String): Flow<UserPreferences?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observePersonalTrackers(userId: String): Flow<List<PersonalTracker>> = flow {
        val path = "users/$userId/personalTrackers"
        emitAll(
            db.collection("users").document(userId)
                .collection("personalTrackers")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PersonalTracker::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observePersonalCompletions(userId: String): Flow<List<PersonalCompletion>> = flow {
        val path = "users/$userId/personalCompletions"
        emitAll(
            db.collection("users").document(userId)
                .collection("personalCompletions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PersonalCompletion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeGroupTrackers(userId: String): Flow<List<GroupTracker>> = flow {
        val path = "groupTrackers"
        emitAll(
            db.collection("groupTrackers")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GroupTracker::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserGroupLogs(userId: String): Flow<List<UserGroupLog>> = flow {
        val path = "users/$userId/groupLogs"
        emitAll(
            db.collection("users").document(userId)
                .collection("groupLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserGroupLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeGroupDayStatus(groupId: String, dateIso: String, userId: String): Flow<GroupDayStatus?> = flow {
        val path = "groupTrackers/$groupId/days/$dateIso"
        emitAll(
            db.collection("groupTrackers").document(groupId)
                .collection("days").document(dateIso)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            GroupDayStatus::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeGroupDays(groupId: String, userId: String): Flow<Map<String, GroupDayStatus>> = flow {
        val path = "groupTrackers/$groupId/days"
        emitAll(
            db.collection("groupTrackers").document(groupId)
                .collection("days")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GroupDayStatus::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associateBy { status -> status.dateIso.ifBlank { status.id } }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, op, path)
        }
    }

    // ==================== INITIALIZATION & PREFERENCES ====================

    suspend fun ensureInitialUserData(
        userId: String,
        displayName: String,
        defaultItemName: String = "sayfa kitap",
        seedDefaultGroups: Boolean = false,
        onDefaultGroupsSeeded: () -> Unit = {}
    ): Result<Unit> {
        var path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val safeName = sanitizeName(displayName)

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()

            val today = SimpleDate.today()
            val todayIso = today.toIsoString()
            val existingTrackers = userRef.collection("personalTrackers").get().await()
            val defaultTrackerId: String? = existingTrackers.documents.firstOrNull {
                it.getBoolean("active") == true
            }?.id ?: existingTrackers.documents.firstOrNull()?.id

            if (!userSnap.exists()) {
                path = userRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "activePersonalTrackerId" to defaultTrackerId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
            }

            if (seedDefaultGroups) {
                path = "groupTrackers"
                val existingGroupsSnap = db.collection("groupTrackers")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val existingKinds = existingGroupsSnap.documents
                    .mapNotNull { doc ->
                        val title = doc.getString("title").orEmpty()
                        val unitName = doc.getString("unitName").orEmpty()
                        val itemName = doc.getString("itemName").orEmpty()
                        val totalParts = doc.getLong("totalParts")?.toInt()
                        ReadingPresetCatalog.detectKind("$title $unitName $itemName", totalParts)
                    }
                    .toSet()

                val hadExistingActiveGroup = !userSnap.getString("activeGroupId").isNullOrBlank() ||
                    !existingGroupsSnap.isEmpty
                var firstSeededCode: String? = null

                for (preset in ReadingPresetCatalog.groupPresets) {
                    if (preset.kind !in existingKinds) {
                        val created = createGroupTracker(
                            userId = uid,
                            displayName = safeName,
                            title = preset.title,
                            unitName = preset.unitName,
                            totalParts = preset.totalParts,
                            participantCount = preset.participantCount,
                            dailyQuota = preset.dailyQuota,
                            userPosition = preset.defaultPosition,
                            isFlexibleMode = preset.isFlexibleMode,
                            targetDays = preset.targetDays,
                            startDate = today
                        )
                        val code = created.getOrNull()
                        if (code != null && firstSeededCode == null) {
                            firstSeededCode = code
                        }
                    }
                }

                if (!hadExistingActiveGroup && firstSeededCode != null) {
                    updateUserActivePreference(uid, activeGroupId = firstSeededCode)
                } else if (hadExistingActiveGroup) {
                    val preservedActive = userSnap.getString("activeGroupId")
                    if (!preservedActive.isNullOrBlank()) {
                        updateUserActivePreference(uid, activeGroupId = preservedActive)
                    }
                }
                onDefaultGroupsSeeded()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // ==================== PERSONAL TRACKER MUTATIONS ====================

    suspend fun createPersonalTracker(
        userId: String,
        targetAmount: Int,
        itemName: String,
        existingTrackers: List<PersonalTracker>
    ): Result<String> {
        var path = "users/$userId/personalTrackers"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val safeAmount = targetAmount.coerceIn(1, 100_000).toLong()
            val safeName = itemName.trim().take(60)
            require(safeName.isNotEmpty()) { "Okunacak şeyin adı boş olamaz." }

            val userRef = db.collection("users").document(uid)
            val trackersCol = userRef.collection("personalTrackers")
            val newRef = trackersCol.document()
            path = newRef.path

            val batch = db.batch()
            existingTrackers.filter { it.active }.forEach { existing ->
                batch.update(
                    trackersCol.document(existing.id),
                    mapOf(
                        "active" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                newRef,
                mapOf(
                    "targetAmount" to safeAmount,
                    "itemName" to safeName,
                    "active" to true,
                    "enabled" to true,
                    "startDateIso" to SimpleDate.today().toIsoString(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            updateUserActivePreference(uid, activePersonalTrackerId = newRef.id)
            Result.success(newRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun selectPersonalTracker(
        userId: String,
        trackerId: String,
        existingTrackers: List<PersonalTracker>
    ): Result<Unit> {
        var path = "users/$userId/personalTrackers/$trackerId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(trackerId.isNotBlank())

            val trackersCol = db.collection("users").document(uid).collection("personalTrackers")
            val batch = db.batch()
            existingTrackers.forEach { item ->
                val shouldBeActive = item.id == trackerId
                if (item.active != shouldBeActive) {
                    batch.update(
                        trackersCol.document(item.id),
                        mapOf(
                            "active" to shouldBeActive,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            updateUserActivePreference(uid, activePersonalTrackerId = trackerId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePersonalTracker(
        userId: String,
        trackerId: String,
        targetAmount: Int,
        itemName: String
    ): Result<Unit> {
        val path = "users/$userId/personalTrackers/$trackerId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(trackerId.isNotBlank())
            val safeAmount = targetAmount.coerceIn(1, 100_000).toLong()
            val safeName = itemName.trim().take(60)
            require(safeName.isNotEmpty()) { "Okunacak şeyin adı boş olamaz." }

            db.collection("users").document(uid)
                .collection("personalTrackers").document(trackerId)
                .update(
                    mapOf(
                        "targetAmount" to safeAmount,
                        "itemName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setPersonalTrackerEnabled(
        userId: String,
        trackerId: String,
        enabled: Boolean
    ): Result<Unit> {
        val path = "users/$userId/personalTrackers/$trackerId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(trackerId.isNotBlank())

            val updates = buildMap<String, Any> {
                put("enabled", enabled)
                if (enabled) {
                    put("startDateIso", SimpleDate.today().toIsoString())
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("users").document(uid)
                .collection("personalTrackers").document(trackerId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePersonalTracker(
        userId: String,
        trackerId: String,
        remainingTrackers: List<PersonalTracker>
    ): Result<Unit> {
        val path = "users/$userId/personalTrackers/$trackerId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(trackerId.isNotBlank())

            val userRef = db.collection("users").document(uid)
            val completionsSnap = userRef.collection("personalCompletions")
                .whereEqualTo("trackerId", trackerId)
                .get()
                .await()

            val batch = db.batch()
            completionsSnap.documents.forEach { doc ->
                batch.delete(doc.reference)
            }
            batch.delete(userRef.collection("personalTrackers").document(trackerId))
            batch.commit().await()

            val nextActive = remainingTrackers.firstOrNull { it.id != trackerId }
            if (nextActive != null) {
                selectPersonalTracker(uid, nextActive.id, remainingTrackers.filter { it.id != trackerId })
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun markPersonalCompleted(
        userId: String,
        trackerId: String,
        date: SimpleDate
    ): Result<Unit> {
        val dateIso = date.toIsoString()
        val docId = "${trackerId}_${dateIso}"
        val path = "users/$userId/personalCompletions/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(trackerId.isNotBlank())

            val docRef = db.collection("users").document(uid)
                .collection("personalCompletions").document(docId)
            docRef.set(
                mapOf(
                    "trackerId" to trackerId,
                    "dateIso" to dateIso,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun undoPersonalCompleted(
        userId: String,
        trackerId: String,
        date: SimpleDate
    ): Result<Unit> {
        val dateIso = date.toIsoString()
        val docId = "${trackerId}_${dateIso}"
        val path = "users/$userId/personalCompletions/$docId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            db.collection("users").document(uid)
                .collection("personalCompletions").document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // ==================== SHARED GROUP TRACKER MUTATIONS (TOPLU TAKIP) ====================

    suspend fun selectActiveGroup(userId: String, groupId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            updateUserActivePreference(uid, activeGroupId = groupId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun createGroupTracker(
        userId: String,
        displayName: String,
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
        var path = "groupTrackers"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val safeTitle = title.trim().take(60)
            require(safeTitle.isNotEmpty()) { "Grup başlığı boş olamaz." }
            val safeUnit = unitName.trim().ifEmpty { "Parça" }.take(60)
            val safeTotal = totalParts.coerceIn(1, 100_000).toLong()
            val safeParticipants = participantCount.coerceIn(1, 500).toLong()
            val effectiveFlexible = isFlexibleMode || safeParticipants <= 1L
            val safeTargetDays = targetDays.coerceIn(1, 3650).toLong()
            val safeQuota = dailyQuota.coerceIn(1, 100_000).toLong()
            val safePos = userPosition.coerceIn(1, safeParticipants.toInt()).toLong()
            val memberLabel = sanitizeName(displayName)

            val code = generateUniqueInviteCode()
            val groupRef = db.collection("groupTrackers").document(code)
            path = groupRef.path

            val timeZoneId = TimeZone.getDefault().id.ifBlank { "UTC" }.take(64)
            val payload = mapOf(
                "ownerId" to uid,
                "inviteCode" to code,
                "title" to safeTitle,
                "unitName" to safeUnit,
                "itemName" to safeTitle,
                "totalParts" to safeTotal,
                "participantCount" to safeParticipants,
                "dailyQuota" to safeQuota,
                "isFlexibleMode" to effectiveFlexible,
                "targetDays" to safeTargetDays,
                "startDateIso" to startDate.toIsoString(),
                "timeZoneId" to timeZoneId,
                "memberUids" to listOf(uid),
                "adminUids" to listOf(uid),
                "memberNames" to mapOf(uid to memberLabel),
                "memberPositions" to mapOf(uid to safePos),
                "memberLastCompletedIso" to emptyMap<String, String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            groupRef.set(payload).await()
            updateUserActivePreference(uid, activeGroupId = code)
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Fetches a live preview of a group by its invite code (permitted for any signed-in user by Firestore rules).
     */
    suspend fun fetchGroupPreview(rawCode: String): Result<GroupTracker> {
        val code = InviteLinkHelper.extractInviteCode(rawCode).orEmpty()
        val path = "groupTrackers/$code"
        return try {
            requireUserId()
            require(code.length in 6..12) { "Geçerli bir davet bağlantısı veya kodu girin." }
            val snap = db.collection("groupTrackers").document(code).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Bu davet koduyla ($code) grup bulunamadı."))
            }
            val group = snap.toObject(GroupTracker::class.java)
                ?: return Result.failure(IllegalStateException("Grup bilgileri okunamadı."))
            Result.success(
                group.copy(
                    id = snap.id,
                    inviteCode = group.inviteCode.ifBlank { snap.id }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupByCode(
        userId: String,
        displayName: String,
        rawCode: String,
        preferredPosition: Int? = null
    ): Result<String> {
        val code = InviteLinkHelper.extractInviteCode(rawCode).orEmpty()
        val path = "groupTrackers/$code"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(code.length in 6..12) { "Geçerli bir davet bağlantısı veya kodu girin." }

            val memberLabel = sanitizeName(displayName)
            val groupRef = db.collection("groupTrackers").document(code)

            db.runTransaction { tx ->
                val snap = tx.get(groupRef)
                if (!snap.exists()) {
                    throw IllegalArgumentException("Bu davet bağlantısıyla grup bulunamadı.")
                }

                @Suppress("UNCHECKED_CAST")
                val existingUids = (snap.get("memberUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?: emptyList()

                val participantCount = (snap.getLong("participantCount") ?: 1L).toInt().coerceAtLeast(1)
                val isFlexible = (snap.getBoolean("isFlexibleMode") == true) || participantCount <= 1

                val existingNames = buildMap<String, String> {
                    val rawMap = snap.get("memberNames") as? Map<*, *>
                    rawMap?.forEach { (k, v) ->
                        if (k is String && v is String) put(k, v)
                    }
                }
                val existingPositions = buildMap<String, Long> {
                    val rawMap = snap.get("memberPositions") as? Map<*, *>
                    rawMap?.forEach { (k, v) ->
                        if (k is String && v is Number) put(k, v.toLong())
                    }
                }

                val nextMemberCount = if (uid in existingUids) existingUids.size else existingUids.size + 1
                val updatedParticipantCount = if (isFlexible) {
                    maxOf(participantCount, nextMemberCount)
                } else {
                    maxOf(participantCount, nextMemberCount)
                }

                val usedPositions = existingPositions.values.map { it.toInt() }.toSet()
                val autoSlot = (1..updatedParticipantCount).firstOrNull { it !in usedPositions }
                    ?: ((existingUids.size % updatedParticipantCount) + 1)
                val safePos = (preferredPosition ?: autoSlot).coerceIn(1, updatedParticipantCount).toLong()

                if (uid in existingUids) {
                    val keepPos = preferredPosition?.coerceIn(1, updatedParticipantCount)?.toLong()
                        ?: existingPositions[uid]
                        ?: safePos
                    tx.update(
                        groupRef,
                        mapOf(
                            "memberNames" to (existingNames + (uid to memberLabel)),
                            "memberPositions" to (existingPositions + (uid to keepPos)),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }
                if (existingUids.size >= 50) {
                    throw IllegalStateException("Bu grup maksimum üye sayısına ulaştı.")
                }

                val joinUpdates = mutableMapOf<String, Any>(
                    "memberUids" to (existingUids + uid),
                    "memberNames" to (existingNames + (uid to memberLabel)),
                    "memberPositions" to (existingPositions + (uid to safePos)),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (updatedParticipantCount != participantCount) {
                    joinUpdates["participantCount"] = updatedParticipantCount.toLong()
                }
                tx.update(groupRef, joinUpdates)
            }.await()

            updateUserActivePreference(uid, activeGroupId = code)
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markGroupCompleted(
        userId: String,
        displayName: String,
        group: GroupTracker,
        date: SimpleDate
    ): Result<Unit> {
        val dateIso = date.toIsoString()
        val groupId = group.inviteCode.ifBlank { group.id }
        var path = "groupTrackers/$groupId/days/$dateIso"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val memberLabel = sanitizeName(displayName)
            val rangeText = group.targetTextForDate(date, uid).take(40)

            // 1. Mirror latest daily completion directly onto groupTrackers/{groupId} for instant
            //    cross-device real-time sync over the already-active group snapshot listener (works offline too).
            val groupRef = db.collection("groupTrackers").document(groupId)
            val existingLastIso = group.memberLastCompletedIso[uid].orEmpty()
            if (existingLastIso.isBlank() || dateIso >= existingLastIso) {
                path = groupRef.path
                groupRef.update(
                    mapOf(
                        "memberLastCompletedIso.$uid" to dateIso,
                        "memberNames.$uid" to memberLabel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 2. Update shared group day document atomically (create or add strictly self)
            val dayRef = groupRef.collection("days").document(dateIso)
            path = dayRef.path
            db.runTransaction { tx ->
                val snap = tx.get(dayRef)
                if (!snap.exists()) {
                    tx.set(
                        dayRef,
                        mapOf(
                            "dateIso" to dateIso,
                            "completedUids" to listOf(uid),
                            "completedNames" to mapOf(uid to memberLabel),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val existingUids = (snap.get("completedUids") as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?: emptyList()
                    if (uid !in existingUids && existingUids.size < 50) {
                        val existingNames = buildMap<String, String> {
                            val rawMap = snap.get("completedNames") as? Map<*, *>
                            rawMap?.forEach { (k, v) ->
                                if (k is String && v is String) put(k, v)
                            }
                        }
                        tx.update(
                            dayRef,
                            mapOf(
                                "completedUids" to (existingUids + uid),
                                "completedNames" to (existingNames + (uid to memberLabel)),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
            }.await()

            // 3. Write user's own calendar log for monthly history view
            val logDocId = "${groupId}_${dateIso}"
            path = "users/$uid/groupLogs/$logDocId"
            db.collection("users").document(uid)
                .collection("groupLogs").document(logDocId)
                .set(
                    mapOf(
                        "groupId" to groupId,
                        "dateIso" to dateIso,
                        "rangeText" to rangeText,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markGroupCompletedById(
        userId: String,
        displayName: String,
        groupId: String,
        date: SimpleDate
    ): Result<Unit> {
        val path = "groupTrackers/$groupId"
        return try {
            val snap = db.collection("groupTrackers").document(groupId).get().await()
            val group = snap.toObject(GroupTracker::class.java)
                ?: return Result.failure(IllegalStateException("Grup bulunamadı."))
            markGroupCompleted(
                userId = userId,
                displayName = displayName,
                group = group,
                date = date
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun undoGroupCompletedById(
        userId: String,
        groupId: String,
        date: SimpleDate
    ): Result<Unit> {
        val path = "groupTrackers/$groupId"
        return try {
            val snap = db.collection("groupTrackers").document(groupId).get().await()
            val group = snap.toObject(GroupTracker::class.java)
                ?: return Result.failure(IllegalStateException("Grup bulunamadı."))
            undoGroupCompleted(
                userId = userId,
                group = group,
                date = date
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun undoGroupCompleted(
        userId: String,
        group: GroupTracker,
        date: SimpleDate
    ): Result<Unit> {
        val groupId = group.inviteCode.ifBlank { group.id }
        val dateIso = date.toIsoString()
        var path = "groupTrackers/$groupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }

            val groupRef = db.collection("groupTrackers").document(groupId)
            if (group.memberLastCompletedIso[uid] == dateIso) {
                groupRef.update(
                    mapOf(
                        "memberLastCompletedIso.$uid" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val dayRef = groupRef.collection("days").document(dateIso)
            path = dayRef.path
            db.runTransaction { tx ->
                val snap = tx.get(dayRef)
                if (!snap.exists()) return@runTransaction
                val existingUids = (snap.get("completedUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?: emptyList()
                if (uid in existingUids) {
                    val existingNames = buildMap<String, String> {
                        val rawMap = snap.get("completedNames") as? Map<*, *>
                        rawMap?.forEach { (k, v) ->
                            if (k is String && v is String) put(k, v)
                        }
                    }
                    tx.update(
                        dayRef,
                        mapOf(
                            "completedUids" to existingUids.filter { it != uid },
                            "completedNames" to (existingNames - uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()

            val logDocId = "${groupId}_${dateIso}"
            path = "users/$uid/groupLogs/$logDocId"
            db.collection("users").document(uid)
                .collection("groupLogs").document(logDocId)
                .delete()
                .await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Leaves the group ONLY for the current user (removes self from memberUids/names/positions/admins).
     * If a group admin leaves and other members remain, whoever is at Rank 1 today (or the highest
     * remaining rank today) automatically becomes Group Admin (and owner if the owner left).
     * Only deletes the doc if no other members remain.
     */
    suspend fun leaveGroup(userId: String, group: GroupTracker): Result<Unit> {
        val groupId = group.inviteCode.ifBlank { group.id }
        val path = "groupTrackers/$groupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val groupRef = db.collection("groupTrackers").document(groupId)

            var shouldDeleteEmptyGroup = false
            db.runTransaction { tx ->
                val snap = tx.get(groupRef)
                if (!snap.exists()) return@runTransaction
                val existingUids = (snap.get("memberUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?: emptyList()
                if (uid !in existingUids) return@runTransaction

                val remainingUids = existingUids.filter { it != uid }
                if (remainingUids.isEmpty()) {
                    shouldDeleteEmptyGroup = true
                    return@runTransaction
                }

                val existingOwnerId = snap.getString("ownerId").orEmpty()
                val existingAdmins = (snap.get("adminUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                    .ifEmpty { listOf(existingOwnerId).filter { it.isNotBlank() } }

                val existingNames = buildMap<String, String> {
                    val rawMap = snap.get("memberNames") as? Map<*, *>
                    rawMap?.forEach { (k, v) ->
                        if (k is String && v is String) put(k, v)
                    }
                }
                val existingPositions = buildMap<String, Long> {
                    val rawMap = snap.get("memberPositions") as? Map<*, *>
                    rawMap?.forEach { (k, v) ->
                        if (k is String && v is Number) put(k, v.toLong())
                    }
                }

                // Determine today's Rank 1 member among remaining members using the group's live rotation
                val liveGroup = group.copy(
                    startDateIso = snap.getString("startDateIso")?.takeIf { it.isNotBlank() } ?: group.startDateIso,
                    timeZoneId = snap.getString("timeZoneId")?.takeIf { it.isNotBlank() } ?: group.timeZoneId,
                    participantCount = snap.getLong("participantCount") ?: group.participantCount,
                    isFlexibleMode = snap.getBoolean("isFlexibleMode") ?: group.isFlexibleMode,
                    memberUids = existingUids,
                    memberPositions = existingPositions
                )
                val groupToday = liveGroup.currentGroupDate(SimpleDate.today())
                val todayFirstMemberUid = remainingUids.minByOrNull { memberUid ->
                    liveGroup.effectiveSlotForUser(groupToday, memberUid)
                } ?: remainingUids.first()

                val isLeavingUserAdmin = uid == existingOwnerId || uid in existingAdmins
                val otherRemainingAdmins = existingAdmins
                    .filter { it != uid && it in remainingUids }
                    .distinct()

                val nextAdmins = if (isLeavingUserAdmin) {
                    (listOf(todayFirstMemberUid) + otherRemainingAdmins).distinct()
                } else {
                    otherRemainingAdmins.ifEmpty { listOf(todayFirstMemberUid) }
                }

                val nextOwnerId = if (existingOwnerId == uid || existingOwnerId !in remainingUids) {
                    if (isLeavingUserAdmin) todayFirstMemberUid else nextAdmins.first()
                } else {
                    existingOwnerId
                }

                tx.update(
                    groupRef,
                    mapOf(
                        "ownerId" to nextOwnerId,
                        "adminUids" to nextAdmins,
                        "memberUids" to remainingUids,
                        "memberNames" to (existingNames - uid),
                        "memberPositions" to (existingPositions - uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            if (shouldDeleteEmptyGroup) {
                groupRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes the entire group for ALL members. Strictly restricted to Group Admins.
     */
    suspend fun deleteGroup(userId: String, group: GroupTracker): Result<Unit> {
        val groupId = group.inviteCode.ifBlank { group.id }
        val path = "groupTrackers/$groupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(group.isAdmin(uid)) { "Grubu yalnızca yöneticiler silebilir." }
            db.collection("groupTrackers").document(groupId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Promotes or demotes a group member as Group Admin. Strictly restricted to existing admins,
     * and always guarantees at least one admin remains in the group.
     */
    suspend fun setGroupMemberAdmin(
        userId: String,
        group: GroupTracker,
        targetMemberUid: String,
        makeAdmin: Boolean
    ): Result<Unit> {
        val groupId = group.inviteCode.ifBlank { group.id }
        val path = "groupTrackers/$groupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            require(group.isAdmin(uid)) { "Yönetici yetkisi yalnızca yöneticiler tarafından değiştirilebilir." }
            require(targetMemberUid in group.memberUids) { "Üye grupta bulunamadı." }

            val currentAdmins = group.effectiveAdminUids().toMutableSet()
            if (makeAdmin) {
                currentAdmins.add(targetMemberUid)
            } else {
                if (currentAdmins.size <= 1 && targetMemberUid in currentAdmins) {
                    throw IllegalStateException("Grupta en az bir yönetici kalmalıdır.")
                }
                currentAdmins.remove(targetMemberUid)
            }

            val updatedAdminList = group.memberUids.filter { it in currentAdmins }
                .ifEmpty { listOf(uid) }

            db.collection("groupTrackers").document(groupId)
                .update(
                    mapOf(
                        "adminUids" to updatedAdminList,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun reorderGroupMemberPositions(
        userId: String,
        group: GroupTracker,
        newPositions: Map<String, Long>
    ): Result<Unit> {
        val groupId = group.inviteCode.ifBlank { group.id }
        val path = "groupTrackers/$groupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val maxSlot = group.effectiveTotalSlots().toLong().coerceAtLeast(1L)
            val mergedPositions = buildMap<String, Long> {
                group.memberUids.forEach { memberUid ->
                    val raw = newPositions[memberUid] ?: group.positionForUser(memberUid).toLong()
                    put(memberUid, raw.coerceIn(1L, maxSlot))
                }
            }
            if (mergedPositions.isEmpty()) return Result.success(Unit)
            db.collection("groupTrackers").document(groupId)
                .update(
                    mapOf(
                        "memberPositions" to mergedPositions,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupTracker(
        userId: String,
        group: GroupTracker,
        title: String,
        unitName: String,
        totalParts: Int,
        participantCount: Int,
        dailyQuota: Int,
        userPosition: Int,
        isFlexibleMode: Boolean,
        targetDays: Int
    ): Result<Unit> {
        val groupId = group.inviteCode.ifBlank { group.id }
        val path = "groupTrackers/$groupId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val groupRef = db.collection("groupTrackers").document(groupId)

            val safeTitle = title.trim().take(60)
            require(safeTitle.isNotEmpty()) { "Grup başlığı boş olamaz." }
            val safeUnit = unitName.trim().ifEmpty { "Parça" }.take(60)
            val safeTotal = totalParts.coerceIn(1, 100_000).toLong()
            val minParticipants = group.memberUids.size.coerceAtLeast(1)
            val safeParticipants = maxOf(participantCount.coerceIn(1, 500), minParticipants).toLong()
            val effectiveFlexible = isFlexibleMode || safeParticipants <= 1L
            val safeTargetDays = targetDays.coerceIn(1, 3650).toLong()
            val safeQuota = dailyQuota.coerceIn(1, 100_000).toLong()
            val maxSlot = safeParticipants.toInt().coerceAtLeast(1)

            val updatedPositions = buildMap<String, Long> {
                group.memberUids.forEachIndexed { idx, memberUid ->
                    val raw = if (memberUid == uid) {
                        userPosition.toLong()
                    } else {
                        group.memberPositions[memberUid] ?: (idx + 1).toLong()
                    }
                    put(memberUid, raw.coerceIn(1L, maxSlot.toLong()))
                }
            }

            val updates = mutableMapOf<String, Any>(
                "title" to safeTitle,
                "unitName" to safeUnit,
                "itemName" to safeTitle,
                "totalParts" to safeTotal,
                "participantCount" to safeParticipants,
                "dailyQuota" to safeQuota,
                "isFlexibleMode" to effectiveFlexible,
                "targetDays" to safeTargetDays,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (updatedPositions.isNotEmpty()) {
                updates["memberPositions"] = updatedPositions
            }
            if (group.timeZoneId.isBlank()) {
                updates["timeZoneId"] = TimeZone.getDefault().id.ifBlank { "UTC" }.take(64)
            }
            groupRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setGroupPaused(
        userId: String,
        groupId: String,
        paused: Boolean,
        currentPausedIds: Set<String>
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Oturum değişti." }
            val updated = if (paused) {
                (currentPausedIds + groupId).take(50)
            } else {
                (currentPausedIds - groupId).take(50)
            }
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val displayName = sanitizeName(auth.currentUser?.displayName.orEmpty())
            if (!snap.exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName,
                        "pausedGroupIds" to updated,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "pausedGroupIds" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ==================== HELPERS ====================

    private suspend fun updateUserActivePreference(
        uid: String,
        activePersonalTrackerId: String? = null,
        activeGroupId: String? = null
    ) {
        val userRef = db.collection("users").document(uid)
        val snap = userRef.get().await()
        val displayName = sanitizeName(auth.currentUser?.displayName.orEmpty())
        if (!snap.exists()) {
            val createPayload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "activePersonalTrackerId" to activePersonalTrackerId,
                "activeGroupId" to activeGroupId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            userRef.set(createPayload).await()
        } else {
            val updatePayload = buildMap<String, Any> {
                if (activePersonalTrackerId != null) put("activePersonalTrackerId", activePersonalTrackerId)
                if (activeGroupId != null) put("activeGroupId", activeGroupId)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userRef.update(updatePayload).await()
        }
    }

    private suspend fun generateUniqueInviteCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        repeat(6) {
            val candidate = buildString(6) {
                repeat(6) { append(alphabet[random.nextInt(alphabet.length)]) }
            }
            val exists = db.collection("groupTrackers").document(candidate).get().await().exists()
            if (!exists) return candidate
        }
        return buildString(8) {
            repeat(8) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }
}
