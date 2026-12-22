package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.min

/**
 * Shareable deep-link & invite code helper for Okudum reading groups.
 * Supports:
 * - Native Android deep links: `okudum://join/CODE`, `okudum://join?code=CODE`, `okudum://#/join/CODE`
 * - Web-style links: `https://okudum.app/join/CODE`, `https://okudum.app/#/join/CODE`, `https://okudum.app/join?code=CODE`
 * - Route paths & fragments: `/join/CODE`, `#/join/CODE`
 * - Shared messages containing `Davet Kodu: CODE` or plain 6-12 character alphanumeric codes.
 */
object InviteLinkHelper {
    const val HTTPS_HOST = "okudum.app"
    const val CUSTOM_SCHEME = "okudum"
    const val JOIN_PATH = "join"

    /**
     * Builds a direct Android app deep link (`okudum://join/CODE`) that opens Okudum
     * immediately without requiring external web domain verification.
     */
    fun buildShareUrl(inviteCode: String): String {
        val clean = inviteCode.trim().uppercase().filter(Char::isLetterOrDigit)
        return "$CUSTOM_SCHEME://$JOIN_PATH/$clean"
    }

    fun buildAppSchemeUrl(inviteCode: String): String = buildShareUrl(inviteCode)

    fun buildHttpsFallbackUrl(inviteCode: String): String {
        val clean = inviteCode.trim().uppercase().filter(Char::isLetterOrDigit)
        return "https://$HTTPS_HOST/$JOIN_PATH/$clean"
    }

    /**
     * Returns true when [rawInput] points to a `/join` route (even if the code segment is missing/invalid)
     * so the app can still open the "Gruba Katıl" screen instead of silently ignoring the route.
     */
    fun isJoinRoute(rawInput: String?): Boolean {
        if (rawInput.isNullOrBlank()) return false
        val lower = rawInput.trim().lowercase()
        return lower.startsWith("$CUSTOM_SCHEME://$JOIN_PATH") ||
            lower.contains("://$HTTPS_HOST/$JOIN_PATH") ||
            lower.contains("#/$JOIN_PATH") ||
            lower.startsWith("/$JOIN_PATH") ||
            lower.contains("code=")
    }

    /**
     * Extracts a valid 6-12 character uppercase invite code from an `okudum://join/CODE` link,
     * an `https://.../join/CODE` or `#/join/CODE` route, `?code=CODE`, a shared message
     * containing "Davet Kodu: CODE", or a plain alphanumeric code.
     */
    fun extractInviteCode(rawInput: String?): String? {
        if (rawInput.isNullOrBlank()) return null
        val trimmed = rawInput.trim()

        // 1. Direct app scheme, web /join/:code, hash #/join/:code, or relative /join/:code
        val linkRegex = Regex(
            "(?:okudum://(?:#/)?join/|https?://[^\\s/#?]+(?:/#)?/join/|#?/join/)([A-Za-z0-9]{6,12})(?:[/?#\\s]|$)",
            RegexOption.IGNORE_CASE
        )
        linkRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { matched ->
            return matched.uppercase()
        }

        // 2. Query param ?code=XXXX or &code=XXXX (e.g. okudum://join?code=XXXX, https://okudum.app/?code=XXXX)
        val queryRegex = Regex("[?&]code=([A-Za-z0-9]{6,12})(?:[&#\\s]|$)", RegexOption.IGNORE_CASE)
        queryRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { matched ->
            return matched.uppercase()
        }

        // 3. Labeled code inside a shared/forwarded message ("Davet Kodu: K7M4P2")
        val labeledRegex = Regex(
            "(?:davet\\s*kodu|kod)\\s*[:#\\-]?\\s*([A-Za-z0-9]{6,12})(?:\\b|$)",
            RegexOption.IGNORE_CASE
        )
        labeledRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { matched ->
            return matched.uppercase()
        }

        // 4. Plain alphanumeric invite code (reject strings that look like broken URLs)
        if (!trimmed.contains("://") && !trimmed.contains("/")) {
            val cleaned = trimmed.uppercase().filter(Char::isLetterOrDigit)
            if (cleaned.length in 6..12) {
                return cleaned
            }
        }

        return null
    }
}

/**
 * Pure range calculation helper for Group Reading ("Toplu / Esnek Takip").
 *
 * Supports two modes:
 * 1) Fixed Mode ([formatRange]):
 *    - Splits [totalParts] (T) across [participants] (N) slots of [dailyQuota] (Q) parts per day.
 *    - Slot 1 ALWAYS starts at 1..Q on Day 0 (and every day when N * Q >= T so 1-10 never shifts to slot 10).
 *    - When N * Q < T (multi-day cycle), the group pool advances by N * Q each day modulo T.
 *
 * 2) Flexible Mode ([formatFlexibleRange]):
 *    - Distributes [totalParts] (T) across [targetDays] (D) days, and splits each day's pool equally
 *      among the currently active [memberCount] (M) members.
 *    - If a day's pool does not divide evenly by M (e.g. 100 parts / 12 members = 8 rem 4),
 *      the first `rem` members in rank order read +1 part (ranks 1..4 read 9, ranks 5..12 read 8).
 */
object GroupRangeCalculator {
    fun formatRange(
        dayIndex: Long,
        totalParts: Int,
        participants: Int,
        dailyQuota: Int,
        userPosition: Int
    ): String {
        val t = totalParts.coerceAtLeast(1).toLong()
        val n = participants.coerceAtLeast(1).toLong()
        val q = dailyQuota.coerceAtLeast(1).toLong()
        val p = userPosition.coerceIn(1, participants.coerceAtLeast(1)).toLong()
        val d = dayIndex

        if (q >= t) {
            return if (t == 1L) "1." else "1-$t"
        }

        val groupDailyStep = n * q
        // If the full group completes all T parts in a single day (e.g. 10 people x 10 babs = 100),
        // keep each rank anchored to its exact slice (Rank 1 -> 1-10, ..., Rank 10 -> 91-100) while
        // members rotate ranks day-by-day via GroupTracker.effectiveSlotForUser().
        val dailyAdvance = if (groupDailyStep >= t) 0L else groupDailyStep
        val rawOffset = (p - 1L) * q + d * dailyAdvance
        val startOffset = ((rawOffset % t) + t) % t
        val start = startOffset + 1L

        return if (startOffset + q <= t) {
            val end = min(startOffset + q, t)
            if (start == end) "$start." else "$start-$end"
        } else {
            val wrappedEnd = (startOffset + q) - t
            val firstSegment = if (start == t) "$t" else "$start-$t"
            val secondSegment = if (wrappedEnd == 1L) "1" else "1-$wrappedEnd"
            "$firstSegment, $secondSegment"
        }
    }

    fun formatFlexibleRange(
        dayIndex: Long,
        totalParts: Int,
        targetDays: Int,
        memberCount: Int,
        userPosition: Int
    ): String {
        val t = totalParts.coerceAtLeast(1).toLong()
        val days = targetDays.coerceAtLeast(1).toLong()
        val m = memberCount.coerceAtLeast(1).toLong()
        val idx = (userPosition.coerceIn(1, memberCount.coerceAtLeast(1)) - 1).toLong()
        val cycleDay = ((dayIndex % days) + days) % days

        // Divide totalParts T across `days` days cleanly
        val dayBase = t / days
        val dayRem = t % days
        val dayPoolCount = dayBase + if (cycleDay < dayRem) 1L else 0L
        val dayStartOffset = cycleDay * dayBase + min(cycleDay, dayRem)

        if (dayPoolCount <= 0L) {
            // More target days than total parts: map cleanly within 1..T
            val singlePart = ((cycleDay % t) + 1L)
            return "$singlePart."
        }

        // Divide dayPoolCount across active members M; earlier ranks absorb remainder (+1 each)
        val memberBase = dayPoolCount / m
        val memberRem = dayPoolCount % m
        val memberCountForSlot = memberBase + if (idx < memberRem) 1L else 0L

        if (memberCountForSlot <= 0L) {
            // More members than parts in today's pool: wrap cleanly across today's pool
            val start = ((dayStartOffset + (idx % dayPoolCount)) % t) + 1L
            return "$start."
        }

        val memberOffsetInDay = idx * memberBase + min(idx, memberRem)
        val startOffset = (dayStartOffset + memberOffsetInDay) % t
        val start = startOffset + 1L

        return if (startOffset + memberCountForSlot <= t) {
            val end = startOffset + memberCountForSlot
            if (start == end) "$start." else "$start-$end"
        } else {
            val wrappedEnd = (startOffset + memberCountForSlot) - t
            val firstSegment = if (start == t) "$t" else "$start-$t"
            val secondSegment = if (wrappedEnd == 1L) "1" else "1-$wrappedEnd"
            "$firstSegment, $secondSegment"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val activePersonalTrackerId: String? = null,
    val activeGroupId: String? = null,
    val pausedGroupIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalTracker(
    @DocumentId val id: String = "",
    val targetAmount: Long = 25L,
    val itemName: String = "",
    val active: Boolean = false,
    val enabled: Boolean = true,
    val startDateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun targetText(): String = targetAmount.coerceAtLeast(1L).toString()

    fun disambiguatedTitle(): String = "${targetText()} $itemName"

    fun resolvedStartDate(): SimpleDate {
        if (startDateIso.isNotBlank()) {
            SimpleDate.fromIsoString(startDateIso)?.let { return it }
        }
        val created = createdAt
        if (created != null) {
            return SimpleDate.fromEpochMillis(created.toDate().time)
        }
        return SimpleDate.today()
    }
}

@Keep
@IgnoreExtraProperties
data class PersonalCompletion(
    @DocumentId val id: String = "",
    val trackerId: String = "",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserGroupLog(
    @DocumentId val id: String = "",
    val groupId: String = "",
    val dateIso: String = "",
    val rangeText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupTracker(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val inviteCode: String = "",
    val title: String = "",
    val unitName: String = "",
    val itemName: String = "",
    val totalParts: Long = 30L,
    val participantCount: Long = 5L,
    val dailyQuota: Long = 1L,
    val isFlexibleMode: Boolean = false,
    val targetDays: Long = 1L,
    val startDateIso: String = SimpleDate.today().toIsoString(),
    val timeZoneId: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberPositions: Map<String, Long> = emptyMap(),
    val memberLastCompletedIso: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Effective set of Group Admins. The creator ([ownerId]) is always an admin by default unless
     * they left the group, plus any additional members explicitly promoted in [adminUids].
     */
    fun effectiveAdminUids(): Set<String> {
        val raw = (adminUids + ownerId).filter { it.isNotBlank() }
        val filtered = if (memberUids.isEmpty()) raw else raw.filter { it in memberUids }
        return if (filtered.isNotEmpty()) {
            filtered.toSet()
        } else {
            memberUids.firstOrNull()?.let { setOf(it) } ?: emptySet()
        }
    }

    fun isAdmin(userId: String): Boolean = userId.isNotBlank() && userId in effectiveAdminUids()
    /**
     * Clean display heading of the group (e.g. "Cevşen", "Kur'an-ı Kerim").
     * Falls back gracefully to legacy [itemName] for older Firestore documents.
     */
    fun displayTitle(): String = title.trim().ifBlank { itemName.trim() }

    /**
     * Clean part/unit label (e.g. "Bâb", "Cüz", "Sayfa").
     * Falls back to inferring from legacy [itemName] if [unitName] is blank.
     */
    fun displayUnitName(): String {
        val explicit = unitName.trim()
        if (explicit.isNotEmpty()) return explicit
        val legacy = itemName.trim()
        val firstWord = legacy.split(Regex("\\s+")).firstOrNull().orEmpty()
        val lower = firstWord.lowercase()
        val knownUnits = setOf("bab", "bâb", "cüz", "cuz", "hizb", "sayfa", "parça", "parca", "bölüm", "bolum", "adet")
        return if (lower in knownUnits) firstWord else legacy
    }

    /**
     * A 1-person group automatically operates in flexible mode unless explicitly configured as a multi-slot fixed group.
     */
    fun isEffectivelyFlexible(): Boolean =
        isFlexibleMode || (memberUids.size <= 1 && participantCount <= 1L)

    /**
     * True when the group currently has only a single member in flexible/solo mode.
     * As soon as a second member joins via invite link, this becomes false and the full group roster activates!
     */
    fun isSinglePersonMode(): Boolean =
        memberUids.size <= 1 && isEffectivelyFlexible()

    fun resolvedTargetDays(): Int {
        if (targetDays >= 1L) return targetDays.toInt().coerceAtMost(3650)
        val quota = dailyQuota.coerceAtLeast(1L)
        return ((totalParts + quota - 1L) / quota).toInt().coerceIn(1, 3650)
    }

    fun resolvedTimeZoneId(): String = timeZoneId.ifBlank { "UTC" }

    fun currentGroupDate(fallbackDate: SimpleDate = SimpleDate.today()): SimpleDate {
        return if (inviteCode.isBlank()) {
            fallbackDate
        } else {
            SimpleDate.todayInTimeZone(resolvedTimeZoneId())
        }
    }

    fun completedUidsForDate(dateIso: String, dayStatus: GroupDayStatus?): Set<String> {
        val fromDayDoc = if (dayStatus?.dateIso == dateIso) {
            dayStatus.completedUids.toSet()
        } else {
            emptySet()
        }
        val fromGroupDoc = memberLastCompletedIso
            .filterValues { it == dateIso }
            .keys
        val merged = fromDayDoc + fromGroupDoc
        return if (memberUids.isEmpty()) merged else merged.intersect(memberUids.toSet())
    }

    fun effectiveTotalSlots(): Int {
        return if (isEffectivelyFlexible()) {
            memberUids.size.coerceAtLeast(1)
        } else {
            maxOf(participantCount.toInt(), memberUids.size).coerceAtLeast(1)
        }
    }

    fun positionForUser(userId: String): Int {
        val maxSlots = effectiveTotalSlots()
        val raw = memberPositions[userId] ?: 1L
        return raw.toInt().coerceIn(1, maxSlots)
    }

    /**
     * Daily rotating slot (1..N) for a base position on a given calendar [date].
     * Advances +1 slot each day (wrapping cleanly around N) and works for both past and future dates:
     * e.g., if a member is in Slot 2 today, they were in Slot 1 yesterday and will be in Slot 3 tomorrow!
     */
    fun effectiveSlotForBasePosition(basePosition: Int, date: SimpleDate): Int {
        val n = effectiveTotalSlots().coerceAtLeast(1).toLong()
        if (n <= 1L) return 1
        val startDate = SimpleDate.fromIsoString(startDateIso) ?: date
        val dayIndex = startDate.daysUntil(date)
        val baseZero = (basePosition.coerceIn(1, n.toInt()) - 1).toLong()
        val rotatedZero = (((baseZero + dayIndex) % n) + n) % n
        return rotatedZero.toInt() + 1
    }

    fun effectiveSlotForUser(date: SimpleDate, userId: String): Int =
        effectiveSlotForBasePosition(positionForUser(userId), date)

    /**
     * Inverse of [effectiveSlotForBasePosition]: converts a member's dragged slot position on
     * [date] back into their persisted base position so all past & future dates rotate accurately.
     */
    fun basePositionFromEffectiveSlot(effectiveSlotOnDate: Int, date: SimpleDate): Int {
        val n = effectiveTotalSlots().coerceAtLeast(1).toLong()
        if (n <= 1L) return 1
        val startDate = SimpleDate.fromIsoString(startDateIso) ?: date
        val dayIndex = startDate.daysUntil(date)
        val effZero = (effectiveSlotOnDate.coerceIn(1, n.toInt()) - 1).toLong()
        val baseZero = (((effZero - dayIndex) % n) + n) % n
        return baseZero.toInt() + 1
    }

    fun startPartForUser(userId: String): Int = positionForUser(userId)

    fun targetTextForSlot(date: SimpleDate, slotPosition: Int): String {
        val startDate = SimpleDate.fromIsoString(startDateIso) ?: date
        val dayIndex = startDate.daysUntil(date)
        val totalSlots = effectiveTotalSlots()
        val safeSlot = slotPosition.coerceIn(1, totalSlots)
        return if (isEffectivelyFlexible()) {
            GroupRangeCalculator.formatFlexibleRange(
                dayIndex = dayIndex,
                totalParts = totalParts.toInt().coerceAtLeast(1),
                targetDays = resolvedTargetDays(),
                memberCount = totalSlots,
                userPosition = safeSlot
            )
        } else {
            GroupRangeCalculator.formatRange(
                dayIndex = dayIndex,
                totalParts = totalParts.toInt().coerceAtLeast(1),
                participants = totalSlots,
                dailyQuota = dailyQuota.toInt().coerceAtLeast(1),
                userPosition = safeSlot
            )
        }
    }

    fun targetTextForDate(date: SimpleDate, userId: String): String =
        targetTextForSlot(date, effectiveSlotForUser(date, userId))

    fun disambiguatedTitle(date: SimpleDate, userId: String): String =
        "${targetTextForDate(date, userId)} ${displayUnitName()}"
}

@Keep
@IgnoreExtraProperties
data class GroupDayStatus(
    @DocumentId val id: String = "",
    val dateIso: String = "",
    val completedUids: List<String> = emptyList(),
    val completedNames: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Unified lightweight representation used by the 3D Pull-Down Roller Picker.
 */
data class RollerTrackerItem(
    val id: String,
    val itemName: String,
    val targetBadge: String,
    val disambiguatedLabel: String,
    val enabled: Boolean = true,
    val canEdit: Boolean = true
)
