package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.DayGrid
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupWeek
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.usecase.Tier1Fixtures.session
import com.ayan.keepup.domain.usecase.Tier1Fixtures.zone
import com.ayan.keepup.feature.recap.groupCard
import com.ayan.keepup.feature.recap.ordinal
import com.ayan.keepup.feature.recap.recapCards
import com.ayan.keepup.feature.recap.recapCorner
import com.ayan.keepup.feature.recap.recapFileName
import com.ayan.keepup.feature.recap.recapSpan
import com.ayan.keepup.feature.recap.recapTitle
import com.ayan.keepup.feature.recap.recapsLinkSubtitle
import com.ayan.keepup.feature.recap.weekNumberLine
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeAlertNotifier
import com.ayan.keepup.testing.FakeGroupMemory
import com.ayan.keepup.testing.FakeGroupServer
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeSyncRecordRepository
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.FakeWrapNotifier
import com.ayan.keepup.testing.FakeWrapScheduler
import com.ayan.keepup.testing.SilentLogger
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Part C step 19: the Sunday wrap. The week of Monday Dec 21 – Sunday Dec 27, 2026.

private val MONDAY: LocalDate = LocalDate.of(2026, 12, 21)
private val SUNDAY: LocalDate = LocalDate.of(2026, 12, 27)
private fun at(date: LocalDate, hour: Int, minute: Int = 0): LocalDateTime = date.atTime(hour, minute)

class WeeklyWrapTimesTest {
    @Test
    fun `the wrap opens on Sunday at 6 pm and stays new all Monday`() {
        assertNull(WeeklyWrap.freshWeek(at(SUNDAY, 17, 59)))
        assertEquals(MONDAY, WeeklyWrap.freshWeek(at(SUNDAY, 18)))
        assertEquals(MONDAY, WeeklyWrap.freshWeek(at(SUNDAY, 23, 59)))
        assertEquals(MONDAY, WeeklyWrap.freshWeek(at(SUNDAY.plusDays(1), 23, 59)))
        assertNull(WeeklyWrap.freshWeek(at(SUNDAY.plusDays(2), 8)))
        assertNull(WeeklyWrap.freshWeek(at(LocalDate.of(2026, 12, 24), 20)))
        assertFalse(WeeklyWrap.isOpen(MONDAY, at(SUNDAY, 17, 59)))
        assertTrue(WeeklyWrap.isOpen(MONDAY, at(SUNDAY, 18)))
    }

    @Test
    fun `the Recaps page lists eight weeks, this one from Sunday 6 pm`() {
        val before = WeeklyWrap.listedWeeks(at(SUNDAY, 17))
        assertEquals(8, before.size)
        assertEquals(MONDAY.minusDays(7), before.first())
        assertEquals(MONDAY.minusDays(56), before.last())
        assertEquals(MONDAY, WeeklyWrap.listedWeeks(at(SUNDAY, 18)).first())
        assertEquals(MONDAY, WeeklyWrap.listedWeeks(at(SUNDAY.plusDays(3), 9)).first())
    }

    @Test
    fun `the job runs Sunday at 6 pm, at 11 30 pm, then next Sunday`() {
        val quiet = QuietHours()
        assertEquals(at(SUNDAY, 18), WeeklyWrap.nextRun(at(LocalDate.of(2026, 12, 24), 10), quiet, noticeWaiting = false))
        assertEquals(at(SUNDAY, 23, 30), WeeklyWrap.nextRun(at(SUNDAY, 18), quiet, noticeWaiting = false))
        assertEquals(at(SUNDAY.plusDays(7), 18), WeeklyWrap.nextRun(at(SUNDAY, 23, 30), quiet, noticeWaiting = false))
        // On Monday the week is a new one: its own Sunday comes next.
        assertEquals(at(SUNDAY.plusDays(7), 18), WeeklyWrap.nextRun(at(SUNDAY.plusDays(1), 0, 10), quiet, noticeWaiting = false))
    }

    @Test
    fun `a notification held back by quiet hours comes when they end, while the wrap is new`() {
        val night = QuietHours(on = true, fromMinutes = 22 * 60, untilMinutes = 7 * 60)
        assertEquals(at(SUNDAY.plusDays(1), 7), WeeklyWrap.nextRun(at(SUNDAY, 23, 30), night, noticeWaiting = true))
        val evening = QuietHours(on = true, fromMinutes = 17 * 60, untilMinutes = 20 * 60)
        assertEquals(at(SUNDAY, 20), WeeklyWrap.nextRun(at(SUNDAY, 18), evening, noticeWaiting = true))
        // Quiet until 1 am on Tuesday: the wrap isn't new any more then.
        val late = QuietHours(on = true, fromMinutes = 23 * 60, untilMinutes = 60)
        assertEquals(at(SUNDAY.plusDays(7), 18), WeeklyWrap.nextRun(at(SUNDAY.plusDays(1), 23, 30), late, noticeWaiting = true))
    }
}

class GroupWeekSnapshotsTest {
    private val group = Group("g1", "Night Owls", "ABC234", 3, weeklyGoalHours = 20)
    private val week = GroupWeeks.number(MONDAY)

    private fun line(uid: String, weekStart: Int, seconds: Long) = GroupMember(uid, uid, weekStart, seconds)

    @Test
    fun `while the week goes, the lines are the week and the user's own comes from the phone`() {
        val lines = listOf(line("me", week, 100), line("maya", week, 7200), line("leo", GroupWeeks.number(MONDAY.minusDays(7)), 9000))
        val saved = GroupWeekSnapshots.update(null, group, lines, "me", MONDAY, mySeconds = 3600, current = true, nowMillis = 5)!!
        assertEquals(mapOf("me" to 3600L, "maya" to 7200L, "leo" to 0L), saved.seconds)
        assertEquals(10_800L, saved.totalSeconds)
        assertEquals(20, saved.goalHours)
        assertEquals(2, saved.myRank)
        assertEquals(3, saved.memberCount)
    }

    @Test
    fun `afterwards a line still on that week updates it, the others keep what was saved, nothing new is made`() {
        val saved = GroupWeek("g1", "Night Owls", week, "me", 20, mapOf("me" to 3600L, "maya" to 7200L, "leo" to 1800L, "sam" to 600L), 5)
        val next = GroupWeeks.number(MONDAY.plusDays(7))
        // Maya moved on to the new week; Leo still shows last week (with a late session); Sam left.
        val lines = listOf(line("me", next, 0), line("maya", next, 0), line("leo", week, 2400))
        val after = GroupWeekSnapshots.update(saved, group.copy(weeklyGoalHours = 30), lines, "me", MONDAY, mySeconds = 3900, current = false, nowMillis = 9)!!
        assertEquals(mapOf("me" to 3900L, "maya" to 7200L, "leo" to 2400L, "sam" to 600L), after.seconds)
        // The goal stays that week's.
        assertEquals(20, after.goalHours)
        assertNull(GroupWeekSnapshots.update(null, group, lines, "me", MONDAY, 3900, current = false, nowMillis = 9))
    }

    @Test
    fun `a friend whose Monday has begun keeps their week while ours still goes`() {
        val saved = GroupWeek("g1", "Night Owls", week, "me", 20, mapOf("me" to 600L, "priya" to 14_400L), 5)
        val next = GroupWeeks.number(MONDAY.plusDays(7))
        // Sunday 11:38 pm here, already Monday where Priya is; Zoe joined there today.
        val lines = listOf(line("me", week, 600), line("priya", next, 0), line("zoe", next, 0))
        val now = GroupWeekSnapshots.update(saved, group, lines, "me", MONDAY, mySeconds = 600, current = true, nowMillis = 9)!!
        assertEquals(mapOf("me" to 600L, "priya" to 14_400L, "zoe" to 0L), now.seconds)
    }

    @Test
    fun `equal times share a place`() {
        val tie = GroupWeek("g1", "Night Owls", week, "me", 0, mapOf("me" to 600L, "maya" to 600L, "leo" to 900L), 0)
        assertEquals(2, tie.myRank)
    }
}

class WeeklyWrapRecapTest {
    private val streaks = StreakCalculator()
    private val calculator = RecapCalculator(RecordsCalculator(streaks), TrophyCase(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks))
    private val week = RecapPeriod.Week(MONDAY)

    /** The week before: 1 h. This week: Tue 1 h, Thu 2 h 30 m, Sun 30 m. */
    private val history = listOf(
        session(1, LocalDate.of(2026, 12, 16), 18, 60),
        session(2, LocalDate.of(2026, 12, 22), 9, 60, subject = "physics"),
        session(3, LocalDate.of(2026, 12, 24), 19, 150),
        session(4, SUNDAY, 10, 30),
    )

    @Test
    fun `a week counts Monday to Sunday and compares with the week before on Sunday already`() {
        val recap = calculator.of(history, week, SUNDAY, zone)!!
        assertTrue(recap.inProgress) // Sunday isn't over: "so far"
        assertEquals(7, recap.daily.size)
        assertEquals(4 * 3600L, recap.totalSeconds)
        assertEquals(3, recap.sessions)
        assertEquals(LocalDate.of(2026, 12, 24), recap.bestDay?.date)
        assertEquals(300, recap.changePercent) // 4 h against 1 h
        assertFalse(calculator.of(history, week, SUNDAY.plusDays(1), zone)!!.inProgress)
        assertEquals(RecapTotals(4 * 3600L, 3, inProgress = false), calculator.totals(history, week, SUNDAY.plusDays(1), zone))
        assertEquals(RecapPeriod.Week(MONDAY.minusDays(7)), week.previous)
    }

    @Test
    fun `the week's words`() {
        assertEquals("Week of Dec 21", recapTitle(week))
        assertEquals("DEC 21–27", recapCorner(week))
        assertEquals("Dec 21 – 27, 2026", recapSpan(week, SUNDAY))
        assertEquals("Dec 21 – 24, 2026", recapSpan(week, LocalDate.of(2026, 12, 24)))
        assertEquals("Week 52 · 2026", weekNumberLine(MONDAY))
        assertEquals("Week 53 · 2026", weekNumberLine(LocalDate.of(2026, 12, 28)))
        assertEquals("stoic_week_2026_12_21_2.png", recapFileName(week, "2", "png"))
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "22nd", "101st"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 101).map(::ordinal))
        assertEquals("Your week in focus is ready", recapsLinkSubtitle(emptyList(), SUNDAY, freshWrap = true))
    }

    @Test
    fun `the cards of a week, with a group card after the total`() {
        val recap = calculator.of(history, week, SUNDAY, zone)!!
        val group = GroupWeek("g1", "Night Owls", GroupWeeks.number(MONDAY), "me", 20, mapOf("me" to 14_400L, "maya" to 21_600L, "leo" to 3600L), 0)
        val cards = recapCards(recap, zone, listOf(group))
        val cover = cards[0] as RecapCard.Cover
        assertEquals("YOUR WEEK IN FOCUS", cover.overline)
        assertEquals("Dec 21–27", cover.title)
        assertEquals("Week 52 · 2026", cover.span)
        assertEquals("4h 00m of focus", cover.total)
        val total = cards[1] as RecapCard.Total
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), total.barLabels)
        assertEquals(3, total.best)
        assertEquals("300% more than the week before", total.comparison)
        assertEquals("Best day · Thu, Dec 24 · 2h 30m", total.note)
        assertTrue(cards[2] is RecapCard.Group)
        val days = cards.filterIsInstance<RecapCard.FocusDays>().single()
        assertEquals("3 days", days.days)
        assertEquals("out of 7 so far", days.line)
        assertEquals(listOf(21, 22, 23, 24, 25, 26, 27), (days.grid as DayGrid.Week).dates)
        val summary = cards.last() as RecapCard.Summary
        assertEquals("WEEK OF DEC 21, 2026", summary.overline)
        assertEquals("My week in focus", summary.title)
        assertEquals("BEST DAY", summary.cells[3].label)
        assertEquals("Thursday", summary.cells[3].value)
        assertEquals("2h 30m", summary.cells[3].sub)
        // A month gets no group cards, even when some are given.
        val month = calculator.of(history, RecapPeriod.Month(java.time.YearMonth.of(2026, 12)), SUNDAY, zone)!!
        assertTrue(recapCards(month, zone, listOf(group)).none { it is RecapCard.Group })
    }

    @Test
    fun `a group card names nobody but the user`() {
        val group = GroupWeek("g1", "Night Owls", GroupWeeks.number(MONDAY), "me", 20, mapOf("me" to 14_400L, "maya" to 21_600L, "leo" to 3600L), 0)
        val going = groupCard(group, "DEC 21–27", inProgress = true)
        assertEquals("STUDY GROUP · 3 MEMBERS", going.overline)
        assertEquals("Night Owls", going.name)
        assertEquals("11h 00m", going.total)
        assertEquals("of 20h together", going.line)
        assertEquals(0.55f, going.filled, 0.001f)
        assertEquals(0.2f, going.mine, 0.001f)
        assertEquals(listOf("You · 4h 00m", "Everyone else · 7h 00m"), going.legend)
        assertEquals(listOf("Your place" to "2nd of 3", "Goal" to "9h 00m to go"), going.rows)
        assertEquals("Goal" to "9h 00m short", groupCard(group, "", inProgress = false).rows.last())
        val reached = groupCard(group.copy(goalHours = 10), "", inProgress = false)
        assertEquals("Goal" to "Reached", reached.rows.last())
        assertEquals(1f, reached.filled, 0f)
        // No goal: the bar is the total, the user's part of it.
        val noGoal = groupCard(group.copy(goalHours = 0), "", inProgress = false)
        assertEquals("together", noGoal.line)
        assertEquals(1f, noGoal.filled, 0f)
        assertEquals(4f / 11, noGoal.mine, 0.001f)
        assertEquals(listOf("Your place" to "2nd of 3"), noGoal.rows)
        // Alone in it: no place, no "everyone else".
        val alone = groupCard(group.copy(goalHours = 0, seconds = mapOf("me" to 600L)), "", inProgress = true)
        assertEquals("STUDY GROUP · 1 MEMBER", alone.overline)
        assertEquals(listOf("You · 10m"), alone.legend)
        assertTrue(alone.rows.isEmpty())
    }

    @Test
    fun `the notification's words`() {
        val recap = calculator.of(history, week, SUNDAY, zone)!!
        assertEquals("4h 00m of focus · 300% more than the week before", WrapTexts.body(recap))
        val first = calculator.of(history.drop(1), week, SUNDAY, zone)!!
        assertEquals("4h 00m of focus · best day Thursday", WrapTexts.body(first))
    }
}

class WeeklyWrapRunTest {
    private val streaks = StreakCalculator()
    private val calculator = RecapCalculator(RecordsCalculator(streaks), TrophyCase(MilestoneDetector(streaks), RecordsCalculator(streaks), streaks))
    private val me = Account("me", "Ayan", "ayan@example.com")

    private class World(signedIn: Account?, settings: UserSettings = UserSettings(), allowed: Boolean = true) {
        val accounts = FakeAccountRepository(signedIn = signedIn)
        val settings = FakeSettingsRepository(settings)
        val sessions = FakeSessionRepository()
        val server = FakeGroupServer()
        val records = FakeSyncRecordRepository()
        val memory = FakeGroupMemory()
        val permission = FakeAlertNotifier().also { it.allow(granted = allowed) }
        val notifier = FakeWrapNotifier()
        val scheduler = FakeWrapScheduler()
        val time = FakeTimeSource()
    }

    private suspend fun World.run(at: LocalDateTime): String {
        time.wallClockMs = at.toInstant(zone).toEpochMilli()
        val recorder = GroupWeekRecorder(accounts, server, records, memory, time, SilentLogger)
        return WeeklyWrapRun(settings, sessions, calculator, recorder, permission, notifier, scheduler, time).run(zone)
    }

    /** "me" in Night Owls with Maya (2 h this week), 1 h of own focus synced on Thursday. */
    private suspend fun World.withGroupAndFocus() {
        sessions.createSession(session(0, LocalDate.of(2026, 12, 24), 19, 60))
        records.put("me", SyncRecord("k1", 20261224, "Study", 3600))
        val group = server.create("me", "Night Owls", MemberStats("Ayan", 20261221, 3600)) as com.ayan.keepup.domain.model.GroupResult.Ok
        server.groups.getValue(group.value.id).members["maya"] = MemberStats("Maya", 20261221, 7200)
    }

    @Test
    fun `on Sunday at 6 pm it saves the groups' week and announces the wrap once`() = runTest {
        val world = World(me)
        world.withGroupAndFocus()
        val said = world.run(at(SUNDAY, 18, 5))
        assertTrue(said, "notification shown" in said)
        assertEquals("Your week in focus is ready", world.notifier.shown.single().title)
        assertEquals("1h 00m of focus · best day Thursday", world.notifier.shown.single().body)
        assertEquals(20261221, world.settings.settings.first().wrapNotifiedWeek)
        val saved = world.memory.weeks.value.single()
        assertEquals(10_800L, saved.totalSeconds)
        assertEquals(2, saved.myRank)
        // Next: 11:30 pm the same evening.
        assertEquals(java.time.Duration.ofMinutes(5 * 60 + 25).toMillis(), world.scheduler.delays.last())

        // 11:30 pm: Maya did another hour; saved again, not announced twice.
        world.server.groups.values.single().members["maya"] = MemberStats("Maya", 20261221, 10_800)
        val late = world.run(at(SUNDAY, 23, 30))
        assertTrue(late, "already announced" in late)
        assertEquals(1, world.notifier.shown.size)
        assertEquals(14_400L, world.memory.weeks.value.single().totalSeconds)

        // Monday: Maya's phone started the new week; the saved week keeps her 3 h.
        world.server.groups.values.single().members["maya"] = MemberStats("Maya", 20261228, 0)
        world.run(at(SUNDAY.plusDays(1), 9))
        assertEquals(mapOf("me" to 3600L, "maya" to 10_800L), world.memory.weeks.value.single().seconds)
    }

    @Test
    fun `no notification when it's off, not allowed, already opened, or the week had no focus`() = runTest {
        val off = World(me, UserSettings(weeklyWrapAlert = false)).apply { withGroupAndFocus() }
        assertTrue("notification off" in off.run(at(SUNDAY, 18)))
        val notAllowed = World(me, allowed = false).apply { withGroupAndFocus() }
        assertTrue("notifications not allowed" in notAllowed.run(at(SUNDAY, 18)))
        val opened = World(me, UserSettings(wrapSeenWeek = 20261221)).apply { withGroupAndFocus() }
        assertTrue("already announced" in opened.run(at(SUNDAY, 18)))
        val idle = World(null)
        assertTrue("no focus that week" in idle.run(at(SUNDAY, 18)))
        listOf(off, notAllowed, opened, idle).forEach { assertTrue(it.notifier.shown.isEmpty()) }
        // Signed out: nothing to save, and no group read.
        assertEquals(0, idle.server.onceReads)
    }

    @Test
    fun `quiet hours hold it back until they end`() = runTest {
        val world = World(me, UserSettings(quietHours = QuietHours(on = true, fromMinutes = 17 * 60, untilMinutes = 20 * 60)))
        world.withGroupAndFocus()
        assertTrue("quiet hours" in world.run(at(SUNDAY, 18)))
        assertTrue(world.notifier.shown.isEmpty())
        assertEquals(java.time.Duration.ofHours(2).toMillis(), world.scheduler.delays.last())
        assertTrue("notification shown" in world.run(at(SUNDAY, 20)))
    }

    @Test
    fun `on other days it only asks for Sunday`() = runTest {
        val world = World(me)
        world.withGroupAndFocus()
        assertTrue("no new wrap now" in world.run(at(LocalDate.of(2026, 12, 24), 12)))
        assertEquals(0, world.server.onceReads)
        assertEquals(java.time.Duration.ofHours(3 * 24 + 6).toMillis(), world.scheduler.delays.last())
    }
}

class GroupWeekRecorderTest {
    @Test
    fun `this week a group the user left drops out, and weeks too old to list are forgotten`() = runTest {
        val accounts = FakeAccountRepository(signedIn = Account("me", "Ayan", null))
        val server = FakeGroupServer()
        val memory = FakeGroupMemory()
        val time = FakeTimeSource(wallClockMs = at(SUNDAY, 19).toInstant(zone).toEpochMilli())
        val week = GroupWeeks.number(MONDAY)
        memory.weeks.value = listOf(
            GroupWeek("gone", "Left Group", week, "me", 0, mapOf("me" to 60L), 0),
            GroupWeek("old", "Old", GroupWeeks.number(MONDAY.minusDays(9 * 7)), "me", 0, mapOf("me" to 60L), 0),
            GroupWeek("kept", "Last week's", GroupWeeks.number(MONDAY.minusDays(7)), "me", 0, mapOf("me" to 60L), 0),
        )
        server.create("me", "Night Owls", MemberStats("Ayan", week, 0))
        GroupWeekRecorder(accounts, server, FakeSyncRecordRepository(), memory, time, SilentLogger).refresh(MONDAY, zone)
        assertEquals(listOf("kept", server.groups.keys.single()), memory.weeks.value.map { it.groupId })
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WeeklyWrapScheduleTest {
    @Test
    fun `the job is kept while the notification is wanted and allowed, or the user is in a group`() = runTest {
        val accounts = FakeAccountRepository(signedIn = Account("me", "Ayan", null))
        val settings = FakeSettingsRepository()
        val memory = FakeGroupMemory()
        val permission = FakeAlertNotifier()
        val scheduler = FakeWrapScheduler()
        val time = FakeTimeSource(wallClockMs = at(LocalDate.of(2026, 12, 24), 12).toInstant(zone).toEpochMilli())
        WeeklyWrapSchedule(accounts, settings, memory, permission, scheduler, time).start(backgroundScope)
        runCurrent()
        assertTrue(scheduler.on)
        settings.setWeeklyWrapAlert(false)
        runCurrent()
        assertFalse(scheduler.on)
        memory.setAlertMarks(AlertMarks("me", 0, mapOf("g1" to GroupMarks(2, 0))))
        runCurrent()
        assertTrue(scheduler.on) // the group's week is saved on Sunday
        accounts.signOut()
        runCurrent()
        assertFalse(scheduler.on)
        settings.setWeeklyWrapAlert(true)
        permission.allow(granted = false)
        runCurrent()
        assertFalse(scheduler.on)
    }
}
