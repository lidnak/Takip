package com.example

import com.example.data.GroupRangeCalculator
import com.example.data.GroupTracker
import com.example.data.SimpleDate
import org.junit.Assert.assertEquals
import org.junit.Test

class GroupRangeCalculatorTest {

    @Test
    fun `100 parts 5 people 5 daily quota distributes 5 each and advances by 25 per day`() {
        // Day 1 distribution across all 5 slots
        assertEquals("1-5", GroupRangeCalculator.formatRange(0, 100, 5, 5, 1))
        assertEquals("6-10", GroupRangeCalculator.formatRange(0, 100, 5, 5, 2))
        assertEquals("11-15", GroupRangeCalculator.formatRange(0, 100, 5, 5, 3))
        assertEquals("16-20", GroupRangeCalculator.formatRange(0, 100, 5, 5, 4))
        assertEquals("21-25", GroupRangeCalculator.formatRange(0, 100, 5, 5, 5))

        // Slot 2 across subsequent days: 6-10 -> 31-35 -> 56-60 -> 81-85 -> wraps to 6-10
        assertEquals("31-35", GroupRangeCalculator.formatRange(1, 100, 5, 5, 2))
        assertEquals("56-60", GroupRangeCalculator.formatRange(2, 100, 5, 5, 2))
        assertEquals("81-85", GroupRangeCalculator.formatRange(3, 100, 5, 5, 2))
        assertEquals("6-10", GroupRangeCalculator.formatRange(4, 100, 5, 5, 2))
    }

    @Test
    fun `single daily part displays ordinal part number`() {
        assertEquals("2.", GroupRangeCalculator.formatRange(0, 30, 5, 1, 2))
        assertEquals("7.", GroupRangeCalculator.formatRange(1, 30, 5, 1, 2))
        assertEquals("12.", GroupRangeCalculator.formatRange(2, 30, 5, 1, 2))
    }

    @Test
    fun `full circle group rotates by daily quota instead of staying stuck`() {
        // 30 parts, 30 people, 1/day, slot 2 -> 2. -> 3. -> ... -> 30. -> 1.
        assertEquals("2.", GroupRangeCalculator.formatRange(0, 30, 30, 1, 2))
        assertEquals("3.", GroupRangeCalculator.formatRange(1, 30, 30, 1, 2))
        assertEquals("30.", GroupRangeCalculator.formatRange(28, 30, 30, 1, 2))
        assertEquals("1.", GroupRangeCalculator.formatRange(29, 30, 30, 1, 2))
    }

    @Test
    fun `group range handles quota wrapping across total parts`() {
        assertEquals("9-10, 1-2", GroupRangeCalculator.formatRange(2, 10, 1, 4, 1))
        assertEquals("21-25, 1-5", GroupRangeCalculator.formatRange(1, 25, 2, 10, 1))
    }

    @Test
    fun `group tracker computes target text across dates for slot 2`() {
        val uid = "user_1"
        val tracker = GroupTracker(
            id = "K7M4P2",
            ownerId = uid,
            inviteCode = "K7M4P2",
            itemName = "parça",
            totalParts = 100L,
            participantCount = 5L,
            dailyQuota = 5L,
            startDateIso = "2026-12-18",
            memberUids = listOf(uid),
            memberNames = mapOf(uid to "Ayşe"),
            memberPositions = mapOf(uid to 2L)
        )
        assertEquals("6-10", tracker.targetTextForDate(SimpleDate(2026, 12, 18), uid))
        assertEquals("31-35", tracker.targetTextForDate(SimpleDate(2026, 12, 19), uid))
        assertEquals("56-60", tracker.targetTextForDate(SimpleDate(2026, 12, 20), uid))
    }

    @Test
    fun `100 parts 10 people 10 daily quota gives distinct non-overlapping ranges per slot on same day`() {
        // Day 0: Slot 1 = 1-10, Slot 2 = 11-20, Slot 3 = 21-30, ..., Slot 10 = 91-100
        assertEquals("1-10", GroupRangeCalculator.formatRange(0, 100, 10, 10, 1))
        assertEquals("11-20", GroupRangeCalculator.formatRange(0, 100, 10, 10, 2))
        assertEquals("21-30", GroupRangeCalculator.formatRange(0, 100, 10, 10, 3))
        assertEquals("91-100", GroupRangeCalculator.formatRange(0, 100, 10, 10, 10))

        // Day 1: each slot shifts by 10 -> Slot 1 = 11-20, Slot 2 = 21-30, Slot 3 = 31-40, Slot 10 = 1-10
        assertEquals("11-20", GroupRangeCalculator.formatRange(1, 100, 10, 10, 1))
        assertEquals("21-30", GroupRangeCalculator.formatRange(1, 100, 10, 10, 2))
        assertEquals("31-40", GroupRangeCalculator.formatRange(1, 100, 10, 10, 3))
        assertEquals("1-10", GroupRangeCalculator.formatRange(1, 100, 10, 10, 10))
    }

    @Test
    fun `completedUidsForDate merges mirrored group completions with day status and ignores departed members`() {
        val tracker = GroupTracker(
            id = "SYNC42",
            ownerId = "alice",
            inviteCode = "SYNC42",
            itemName = "parça",
            totalParts = 100L,
            participantCount = 10L,
            dailyQuota = 10L,
            startDateIso = "2026-12-19",
            timeZoneId = "Europe/Istanbul",
            memberUids = listOf("alice", "bob"),
            memberNames = mapOf("alice" to "Ayşe", "bob" to "Mehmet"),
            memberPositions = mapOf("alice" to 3L, "bob" to 2L),
            memberLastCompletedIso = mapOf(
                "alice" to "2026-12-19",
                "departed_user" to "2026-12-19"
            )
        )
        val dayStatus = com.example.data.GroupDayStatus(
            id = "2026-12-19",
            dateIso = "2026-12-19",
            completedUids = listOf("bob"),
            completedNames = mapOf("bob" to "Mehmet")
        )
        assertEquals(setOf("alice", "bob"), tracker.completedUidsForDate("2026-12-19", dayStatus))
        assertEquals(setOf("alice"), tracker.completedUidsForDate("2026-12-19", null))
        assertEquals(emptySet<String>(), tracker.completedUidsForDate("2026-12-20", dayStatus))
    }
}
