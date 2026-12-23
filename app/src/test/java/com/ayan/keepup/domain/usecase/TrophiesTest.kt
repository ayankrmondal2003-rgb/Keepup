package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Achievement
import com.ayan.keepup.domain.model.MilestoneCard
import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import com.ayan.keepup.testing.FakeAchievementRepository
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrophyCaseTest {
    private val streaks = StreakCalculator()
    private val trophyCase = TrophyCase(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks)
    private val tue = LocalDate.of(2026, 12, 1)
    private val today = LocalDate.of(2026, 12, 23)

    @Test
    fun `badges are dated by the session that first reached them, the rest show how far along`() {
        // Seven days in a row from Tue Dec 1, 75 min each (8h 45m in all), then a 2h 10m session on Dec 9.
        val week = (0 until 7).map { session(it + 1L, tue.plusDays(it.toLong()), 9, 75) }
        val long = session(20, tue.plusDays(8), 7, 130, minute = 15)
        val tiny = session(21, tue.plusDays(9), 6, 0, credited = 40) // under a minute: earns nothing
        val trophies = trophyCase.of(week + long + tiny, today, zone)
        val byMilestone = trophies.badges.associateBy { it.milestone }

        assertEquals(TrophyCase.ORDER, trophies.badges.map { it.milestone })
        assertEquals("Dec 1", byMilestone.getValue(Milestone.FIRST_SESSION).note)
        assertEquals(1L, byMilestone.getValue(Milestone.FIRST_SESSION).sessionId)
        assertEquals("Dec 7", byMilestone.getValue(Milestone.STREAK_7).note) // the 7th day in a row
        assertEquals(20L, byMilestone.getValue(Milestone.HOURS_10).sessionId) // 8h 45m before it, 10h 55m after
        assertEquals("Dec 9", byMilestone.getValue(Milestone.FIRST_TWO_HOUR_SESSION).note)
        with(byMilestone.getValue(Milestone.HOURS_100)) {
            assertNull(earnedAtMillis)
            assertEquals("10h 55m so far", note)
            assertEquals("100h", badge)
        }
        assertEquals("Nov 20, 2025", trophyCase.of(listOf(session(9, LocalDate.of(2025, 11, 20), 10, 20)), today, zone).badges.first().note)
        assertEquals("Best 7 days", byMilestone.getValue(Milestone.STREAK_30).note)
        assertEquals(4, trophies.earnedCount)
        assertEquals(listOf(Milestone.FIRST_TWO_HOUR_SESSION, Milestone.HOURS_10, Milestone.STREAK_7, Milestone.FIRST_SESSION),
            trophies.latest.map { it.milestone }.take(4))
    }

    @Test
    fun `records with their dates, and a session that opens the record it holds`() {
        val a = session(1, tue, 9, 90)
        val b = session(2, tue.plusDays(1), 5, 45, minute = 40) // earliest start 5:40 am
        val c = session(3, tue.plusDays(1), 18, 60)
        val last = session(4, LocalDate.of(2025, 11, 20), 10, 20) // a year earlier
        val records = trophyCase.of(listOf(a, b, c, last), today, zone).records.associateBy { it.kind }

        assertEquals("1h 30m", records.getValue(RecordKind.LONGEST_SESSION).value)
        assertEquals("Dec 1", records.getValue(RecordKind.LONGEST_SESSION).detail)
        assertEquals(1L, records.getValue(RecordKind.LONGEST_SESSION).sessionId)
        assertEquals("1h 45m", records.getValue(RecordKind.BEST_DAY).value)
        assertEquals("Dec 2", records.getValue(RecordKind.BEST_DAY).detail)
        assertEquals("Week of Nov 30", records.getValue(RecordKind.BEST_WEEK).detail)
        assertEquals("2 days", records.getValue(RecordKind.LONGEST_STREAK).value)
        assertEquals("5:40 am", records.getValue(RecordKind.EARLIEST_START).value)
        assertEquals(2L, records.getValue(RecordKind.EARLIEST_START).sessionId)
        assertEquals("3 sessions", records.getValue(RecordKind.MOST_SESSIONS_IN_WEEK).value)
    }

    @Test
    fun `no history - nothing earned, every record not set yet`() {
        val trophies = trophyCase.of(emptyList(), today, zone)
        assertEquals(0, trophies.earnedCount)
        assertEquals(0, trophies.recordCount)
        assertEquals("Record a minute", trophies.badges.first().note)
        assertEquals("2h in one go", trophies.badges[1].note)
        assertEquals("No streak yet", trophies.badges.last().note)
        assertTrue(trophies.records.all { it.value == null && it.detail == "Not set yet" && it.sessionId == null })
    }
}

class CelebrationsTest {
    private val achievements = FakeAchievementRepository()
    private val celebrations = Celebrations(achievements)
    private val day = LocalDate.of(2026, 12, 10)

    private val badge = MilestoneCard("hours_10", MilestoneCard.Kind.MILESTONE, "10h", "10 hours of focus", "")
    private val record = MilestoneCard("record_longest_session", MilestoneCard.Kind.RECORD, "", "Longest session yet", "", value = 7200)

    @Test
    fun `each badge is celebrated once, a record again whenever a later session beats it`() = runTest {
        val first = session(5, day, 9, 120)
        assertEquals(listOf(badge, record), celebrations.unseen(first, listOf(badge, record)))
        celebrations.markSeen(first, listOf(badge, record))
        assertEquals(Achievement("record_longest_session", first.startTimeMillis, 5, 7200), achievements.getAll().first { it.key == record.key })
        assertEquals(emptyList<MilestoneCard>(), celebrations.unseen(first, listOf(badge, record))) // opened again

        val later = session(6, day.plusDays(1), 9, 150)
        assertEquals(listOf(record), celebrations.unseen(later, listOf(badge, record)))
        celebrations.markSeen(later, listOf(record.copy(value = 9000)))
        assertEquals(6L, achievements.getAll().first { it.key == record.key }.sessionId)
        assertEquals(5L, achievements.getAll().first { it.key == badge.key }.sessionId) // the badge keeps its first session
    }

    @Test
    fun `discarding a session forgets what it earned`() = runTest {
        val s = session(7, day, 9, 60)
        celebrations.markSeen(s, listOf(badge))
        achievements.removeFor(7)
        assertEquals(listOf(badge), celebrations.unseen(s, listOf(badge)))
    }
}
