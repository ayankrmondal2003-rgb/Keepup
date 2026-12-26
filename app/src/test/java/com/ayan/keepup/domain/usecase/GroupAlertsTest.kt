package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.AppVisibility
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.model.GroupMarks
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.model.NotificationAccess
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.feature.settings.clockText
import com.ayan.keepup.feature.settings.notificationsButtonText
import com.ayan.keepup.feature.settings.notificationsOffText
import com.ayan.keepup.feature.settings.quietHoursBody
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeAlertNotifier
import com.ayan.keepup.testing.FakeAlertScheduler
import com.ayan.keepup.testing.FakeGroupMemory
import com.ayan.keepup.testing.FakeGroupServer
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeTimeSource
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Part C step 16: notifications for cheers, nudges, new members and reached goals.
 */

class QuietHoursTest {
    @Test
    fun `the default span crosses midnight`() {
        val quiet = QuietHours()
        assertTrue(quiet.contains(22 * 60))
        assertTrue(quiet.contains(23 * 60 + 59))
        assertTrue(quiet.contains(0))
        assertTrue(quiet.contains(6 * 60 + 59))
        assertFalse(quiet.contains(7 * 60)) // until is the first minute allowed again
        assertFalse(quiet.contains(21 * 60 + 59))
        assertFalse(quiet.contains(12 * 60))
    }

    @Test
    fun `a daytime span, off, and equal times`() {
        val afternoon = QuietHours(on = true, fromMinutes = 13 * 60, untilMinutes = 15 * 60)
        assertTrue(afternoon.contains(14 * 60))
        assertFalse(afternoon.contains(15 * 60))
        assertFalse(afternoon.contains(23 * 60))
        assertFalse(QuietHours(on = false).contains(23 * 60))
        assertFalse(QuietHours(on = true, fromMinutes = 600, untilMinutes = 600).contains(600))
    }
}

class AlertTextsTest {
    private fun alert(kind: AlertKind, vararg names: String, members: Int = 0, hours: Int = 0) =
        GroupAlert(kind, "g1", "Night Owls", names.toList(), memberCount = members, goalHours = hours)

    @Test
    fun `the owner's drafts`() {
        assertEquals("Maya cheered you on", AlertTexts.title(alert(AlertKind.CHEER, "Maya")))
        assertEquals("In Night Owls", AlertTexts.body(alert(AlertKind.CHEER, "Maya")))
        assertEquals("Leo nudged you", AlertTexts.title(alert(AlertKind.NUDGE, "Leo")))
        assertEquals("Night Owls · A short session still counts today", AlertTexts.body(alert(AlertKind.NUDGE, "Leo")))
        assertEquals("Sam joined Night Owls", AlertTexts.title(alert(AlertKind.JOINED, "Sam", members = 4)))
        assertEquals("4 members now", AlertTexts.body(alert(AlertKind.JOINED, "Sam", members = 4)))
        assertEquals("Night Owls reached its goal", AlertTexts.title(alert(AlertKind.GOAL, hours = 60)))
        assertEquals("60h together this week", AlertTexts.body(alert(AlertKind.GOAL, hours = 60)))
    }

    @Test
    fun `several names merge, newest first`() {
        assertEquals("Maya and Leo cheered you on", AlertTexts.title(alert(AlertKind.CHEER, "Maya", "Leo")))
        assertEquals("Maya, Leo and Sam cheered you on", AlertTexts.title(alert(AlertKind.CHEER, "Maya", "Leo", "Sam")))
        assertEquals("Maya, Leo and 2 others joined Night Owls", AlertTexts.title(alert(AlertKind.JOINED, "Maya", "Leo", "Sam", "Noah", members = 9)))
        val merged = alert(AlertKind.CHEER, "Leo").copy(atMillis = 20).mergedWith(alert(AlertKind.CHEER, "Maya", "Leo").copy(atMillis = 10))
        assertEquals(listOf("Leo", "Maya"), merged.names)
        assertEquals(20L, merged.atMillis)
        // A blank name (shouldn't happen) still reads well.
        assertEquals("A friend nudged you", AlertTexts.title(alert(AlertKind.NUDGE, "")))
        assertEquals("CHEER:g1", alert(AlertKind.CHEER).key)
    }
}

class GoalMarksTest {
    private val thursday = LocalDate.of(2026, 12, 24)

    @Test
    fun `a mark is news during its week and a day either side`() {
        assertTrue(GoalMarks.isCurrent(20261221, thursday))
        assertTrue(GoalMarks.isCurrent(20261221, LocalDate.of(2026, 12, 27))) // Sunday
        assertTrue(GoalMarks.isCurrent(20261221, LocalDate.of(2026, 12, 28))) // next Monday, after quiet hours
        assertFalse(GoalMarks.isCurrent(20261214, thursday)) // last week
        assertTrue(GoalMarks.isCurrent(20261228, LocalDate.of(2026, 12, 27))) // a member already in Monday
        assertFalse(GoalMarks.isCurrent(20261231, thursday))
        assertFalse(GoalMarks.isCurrent(0, thursday))
        assertFalse(GoalMarks.isCurrent(20261399, thursday))
    }

    @Test
    fun `marked once the week totals reach the goal`() {
        val monday = LocalDate.of(2026, 12, 21)
        val group = Group("g1", "Night Owls", "K7P2QM", 2, weeklyGoalHours = 5)
        val members = listOf(GroupMember("me", "Ayan", 20261221, 3 * 3600L), GroupMember("u2", "Riya", 20261221, 2 * 3600L))
        assertTrue(GoalMarks.shouldMark(group, members, "me", monday))
        assertFalse(GoalMarks.shouldMark(group.copy(goalReachedWeek = 20261221), members, "me", monday))
        assertFalse(GoalMarks.shouldMark(group.copy(weeklyGoalHours = 0), members, "me", monday))
        // A line from last week counts nothing this week.
        assertFalse(GoalMarks.shouldMark(group, listOf(members[0], members[1].copy(weekStart = 20261214)), "me", monday))
    }
}

class AlertDiffTest {
    private val today = LocalDate.of(2026, 12, 24)
    private val now = 1_000_000L
    private val group = Group("g1", "Night Owls", "K7P2QM", memberCount = 3)
    private val marks = AlertMarks("me", notesAfter = 500L, groups = mapOf("g1" to GroupMarks(3, joinedAfter = 400L)))

    private fun note(type: NoteType, from: String, name: String, at: Long?, to: String = "me", groupId: String = "g1") =
        GroupNote(GroupNote.id(type, from, to, 20261224), groupId, type, from, name, to, 20261224, at)

    private fun diff(
        marks: AlertMarks = this.marks,
        groups: List<Group> = listOf(group),
        notes: List<GroupNote> = emptyList(),
        joined: Map<String, List<GroupMember>> = emptyMap(),
        seenAt: Long = 0L,
    ) = AlertDiff.diff(marks, seenAt, groups, notes, joined, today, now)

    @Test
    fun `new cheers and nudges become one alert per kind per group`() {
        val outcome = diff(
            notes = listOf(
                note(NoteType.CHEER, "u2", "Maya", 600),
                note(NoteType.CHEER, "u3", "Leo", 700),
                note(NoteType.NUDGE, "u3", "Leo", 650),
                note(NoteType.CHEER, "u4", "Old", 500), // up to the mark: raised before
                note(NoteType.CHEER, "u5", "Pending", null), // not confirmed by the server yet
                note(NoteType.CHEER, "u2", "Maya", 800, to = "someone"), // not for me
            ),
        )
        assertEquals(2, outcome.alerts.size)
        val cheer = outcome.alerts.first { it.kind == AlertKind.CHEER }
        assertEquals(listOf("Leo", "Maya"), cheer.names)
        assertEquals("Night Owls", cheer.groupName)
        assertEquals(700L, cheer.atMillis)
        assertEquals(listOf("Leo"), outcome.alerts.first { it.kind == AlertKind.NUDGE }.names)
        assertEquals(700L, outcome.marks.notesAfter)
        // The same notes again: nothing new.
        assertTrue(diff(marks = outcome.marks, notes = listOf(note(NoteType.CHEER, "u3", "Leo", 700))).alerts.isEmpty())
    }

    @Test
    fun `notes closed on Ranks are not raised`() {
        val outcome = diff(notes = listOf(note(NoteType.CHEER, "u2", "Maya", 600)), seenAt = 650)
        assertTrue(outcome.alerts.isEmpty())
        assertEquals(650L, outcome.marks.notesAfter)
    }

    @Test
    fun `a group new to the marks starts quietly`() {
        val newGroup = Group("g2", "Probe Pals", "AAAAAA", memberCount = 5, weeklyGoalHours = 20, goalReachedWeek = 20261221)
        val outcome = diff(groups = listOf(group, newGroup))
        assertTrue(outcome.alerts.isEmpty())
        assertEquals(GroupMarks(5, joinedAfter = now, goalWeek = 20261221, goalHours = 20), outcome.marks.groups["g2"])
    }

    @Test
    fun `a first check ever looks back one day for cheers`() {
        val fresh = AlertDiff.start(null, "me", 100_000_000L)
        assertEquals(100_000_000L - AlertDiff.FIRST_LOOK_BACK_MS, fresh.notesAfter)
        assertEquals(fresh, AlertDiff.start(marks.copy(uid = "someone else"), "me", 100_000_000L))
        assertEquals(marks, AlertDiff.start(marks, "me", 100_000_000L))
    }

    @Test
    fun `a bigger member count names who joined`() {
        val grown = group.copy(memberCount = 5)
        assertEquals(mapOf("g1" to 400L), AlertDiff.grown(marks, listOf(grown)))
        val members = listOf(
            GroupMember("me", "Ayan", 0, 0, joinedAt = 100),
            GroupMember("u2", "Maya", 0, 0, joinedAt = 300),
            GroupMember("u6", "Sam", 0, 0, joinedAt = 900),
            GroupMember("u7", "Priya", 0, 0, joinedAt = 950),
        )
        val outcome = diff(groups = listOf(grown), joined = mapOf("g1" to members))
        val joined = outcome.alerts.single()
        assertEquals(AlertKind.JOINED, joined.kind)
        assertEquals(listOf("Priya", "Sam"), joined.names)
        assertEquals(5, joined.memberCount)
        assertEquals(GroupMarks(5, joinedAfter = 950), outcome.marks.groups["g1"])
    }

    @Test
    fun `new members that couldn't be read are tried again`() {
        val outcome = diff(groups = listOf(group.copy(memberCount = 4)), joined = emptyMap())
        assertTrue(outcome.alerts.isEmpty())
        assertEquals(3, outcome.marks.groups.getValue("g1").memberCount) // still lower: the next check reads them
    }

    @Test
    fun `someone leaving says nothing`() {
        val outcome = diff(groups = listOf(group.copy(memberCount = 2)))
        assertTrue(outcome.alerts.isEmpty())
        assertEquals(2, outcome.marks.groups.getValue("g1").memberCount)
        assertTrue(AlertDiff.grown(outcome.marks, listOf(group.copy(memberCount = 2))).isEmpty())
    }

    @Test
    fun `a reached goal is raised once per week and goal`() {
        val reached = group.copy(weeklyGoalHours = 60, goalReachedWeek = 20261221)
        val first = diff(groups = listOf(reached))
        assertEquals(AlertKind.GOAL, first.alerts.single().kind)
        assertEquals(60, first.alerts.single().goalHours)
        assertTrue(diff(marks = first.marks, groups = listOf(reached)).alerts.isEmpty())
        // A bigger goal reached later the same week is news again.
        val bigger = reached.copy(weeklyGoalHours = 80)
        assertEquals(80, diff(marks = first.marks, groups = listOf(bigger)).alerts.single().goalHours)
        // A mark from an earlier week (first seen late) is remembered but not raised.
        val old = diff(groups = listOf(group.copy(weeklyGoalHours = 60, goalReachedWeek = 20261207)))
        assertTrue(old.alerts.isEmpty())
        assertEquals(20261207, old.marks.groups.getValue("g1").goalWeek)
    }

    @Test
    fun `a change still waiting for the server is not news yet`() {
        // The phone's own "reached" mark, not yet confirmed (the server may refuse it).
        val pending = group.copy(weeklyGoalHours = 60, goalReachedWeek = 20261221, memberCount = 4, unconfirmed = true)
        val waiting = diff(groups = listOf(pending))
        assertTrue(waiting.alerts.isEmpty())
        assertEquals(marks.groups["g1"], waiting.marks.groups["g1"])
        // Refused: the group reads as before, nothing was ever raised.
        assertTrue(diff(marks = waiting.marks, groups = listOf(group)).alerts.isEmpty())
        // Confirmed: raised now.
        assertEquals(AlertKind.GOAL, diff(marks = waiting.marks, groups = listOf(pending.copy(memberCount = 3, unconfirmed = false))).alerts.single().kind)
    }

    @Test
    fun `groups the user left are reported and dropped`() {
        val outcome = diff(groups = emptyList(), notes = listOf(note(NoteType.CHEER, "u2", "Maya", 600)))
        assertEquals(setOf("g1"), outcome.leftGroups)
        assertTrue(outcome.marks.groups.isEmpty())
        assertTrue(outcome.alerts.isEmpty()) // a note from a group they're no longer in
    }
}

class BackgroundAlertsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val me = Account("me", "Ayan Test", "me@example.com")
    private fun at(hour: Int, minute: Int = 0, day: Int = 24) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private val time = FakeTimeSource(wallClockMs = at(12))
    private val server = FakeGroupServer().apply { clock = time.wallClockMs }
    private val settings = FakeSettingsRepository(UserSettings(displayName = "Ayan"))
    private val memory = FakeGroupMemory()
    private val notifier = FakeAlertNotifier()
    private val visibility = AppVisibility()
    private val accounts = FakeAccountRepository(signedIn = me)
    private val check = GroupAlertCheck(server, accounts, settings, memory, time)
    private val kudos = KudosAlerts(
        com.ayan.keepup.testing.FakeFeedServer(), com.ayan.keepup.testing.FakeFeedLocal(), com.ayan.keepup.testing.FakeSessionRepository(),
        KudosMarksStore(memory), time, com.ayan.keepup.testing.SilentLogger,
    )
    private val background = BackgroundAlerts(check, kudos, memory, server, accounts, settings, notifier, visibility, time)

    private fun moveTo(millis: Long) {
        time.wallClockMs = millis
        server.clock = millis
    }

    /** A friend's group that the user joined; the first check sees it quietly. */
    private suspend fun joinedGroup(): Group {
        val group = (server.create("friend", "Night Owls", MemberStats("Riya", 20261221, 0)) as GroupResult.Ok).value
        moveTo(time.wallClockMs + 1_000)
        server.join("me", JoinPreview(group.id, group.name, group.code), MemberStats("Ayan", 20261221, 0))
        assertEquals("checked 1 groups: 0 new", background.run(zone))
        return group
    }

    private suspend fun cheerFromFriend(groupId: String, type: NoteType = NoteType.CHEER, name: String = "Riya", from: String = "friend") {
        moveTo(time.wallClockMs + 60_000)
        server.send(GroupNote(GroupNote.id(type, from, "me", 20261224), groupId, type, from, name, "me", 20261224, null))
    }

    @Test
    fun `a cheer becomes a notification once`() = runTest {
        val group = joinedGroup()
        cheerFromFriend(group.id)
        assertEquals("checked 1 groups: 1 new", background.run(zone))
        assertEquals("Riya cheered you on", AlertTexts.title(notifier.shade.getValue("CHEER:${group.id}")))
        assertEquals("checked 1 groups: 0 new", background.run(zone))
    }

    @Test
    fun `a check with no news costs three reads for one group`() = runTest {
        joinedGroup()
        server.onceReads = 0
        background.run(zone)
        assertEquals(3, server.onceReads) // the user's list + the group + the (empty) new notes
    }

    @Test
    fun `a later cheer joins the one still in the shade`() = runTest {
        val group = joinedGroup()
        moveTo(time.wallClockMs + 1_000)
        server.join("leo", JoinPreview(group.id, group.name, group.code), MemberStats("Leo", 20261221, 0))
        background.run(zone) // Leo joined
        cheerFromFriend(group.id)
        background.run(zone)
        cheerFromFriend(group.id, name = "Leo", from = "leo")
        background.run(zone)
        assertEquals(listOf("Leo", "Riya"), notifier.shade.getValue("CHEER:${group.id}").names)
        assertEquals("Leo joined Night Owls", AlertTexts.title(notifier.shade.getValue("JOINED:${group.id}")))
        assertEquals("3 members now", AlertTexts.body(notifier.shade.getValue("JOINED:${group.id}")))
    }

    @Test
    fun `quiet hours hold the news until after them`() = runTest {
        val group = joinedGroup()
        moveTo(at(23))
        cheerFromFriend(group.id)
        assertEquals("quiet hours", background.run(zone))
        assertTrue(notifier.shade.isEmpty())
        moveTo(at(7, 5, day = 25))
        assertEquals("checked 1 groups: 1 new", background.run(zone))
        assertTrue("CHEER:${group.id}" in notifier.shade)
    }

    @Test
    fun `nothing while Stoic is open, without permission, or signed out`() = runTest {
        val group = joinedGroup()
        cheerFromFriend(group.id)
        visibility.set(true)
        assertEquals("Stoic is open", background.run(zone))
        visibility.set(false)
        notifier.allow(granted = false)
        assertEquals("notifications not allowed", background.run(zone))
        notifier.allow(granted = true)
        assertTrue(notifier.shade.isEmpty())
        // Still new afterwards: nothing was marked while skipped.
        assertEquals("checked 1 groups: 1 new", background.run(zone))
        accounts.signOut()
        assertEquals("signed out", background.run(zone))
    }

    @Test
    fun `a kind turned off is marked but not shown`() = runTest {
        val group = joinedGroup()
        settings.setAlertChannel(AlertChannel.NUDGES, false)
        server.publish("friend", group.id, MemberStats("Riya", 20261221, 0))
        cheerFromFriend(group.id, type = NoteType.NUDGE)
        assertEquals("checked 1 groups: 0 new", background.run(zone))
        assertTrue(notifier.shade.isEmpty())
        settings.setAlertChannel(AlertChannel.NUDGES, true)
        assertEquals("checked 1 groups: 0 new", background.run(zone)) // not raised a second time
    }

    @Test
    fun `a reached goal is marked by the member who reached it and raised for everyone`() = runTest {
        val group = joinedGroup()
        server.setGoal(group.id, 5, "friend")
        server.publish("friend", group.id, MemberStats("Riya", 20261221, 3 * 3600L))
        server.publish("me", group.id, MemberStats("Ayan", 20261221, 2 * 3600L))
        MarkReachedGoals(server, NoLog)("me", listOf(group.id), LocalDate.of(2026, 12, 24))
        assertEquals(20261221, server.groups.getValue(group.id).group.goalReachedWeek)
        background.run(zone)
        assertEquals("Night Owls reached its goal", AlertTexts.title(notifier.shade.getValue("GOAL:${group.id}")))
        assertEquals("5h together this week", AlertTexts.body(notifier.shade.getValue("GOAL:${group.id}")))
        notifier.cancelAll()
        background.run(zone)
        assertTrue(notifier.shade.isEmpty())
        // A new goal clears the mark.
        server.setGoal(group.id, 10, "me")
        assertEquals(0, server.groups.getValue(group.id).group.goalReachedWeek)
    }

    @Test
    fun `leaving a group takes its notifications away`() = runTest {
        val group = joinedGroup()
        cheerFromFriend(group.id)
        background.run(zone)
        server.leave("me", group.id)
        background.run(zone)
        assertTrue(notifier.shade.isEmpty())
    }

    @Test
    fun `the open app's live lists raise the same news once`() = runTest {
        val group = joinedGroup()
        cheerFromFriend(group.id)
        val list = listOf(server.groups.getValue(group.id).group.copy(memberCount = 2))
        val notes = server.notes.values.toList()
        assertEquals(AlertKind.CHEER, check.update(list, notes, zone)!!.alerts.single().kind)
        assertTrue(check.update(list, notes, zone)!!.alerts.isEmpty())
        assertEquals("checked 1 groups: 0 new", background.run(zone)) // the background check doesn't repeat it
    }

    private object NoLog : AppLogger {
        override fun info(tag: String, message: String) = Unit
        override fun warn(tag: String, message: String, error: Throwable?) = Unit
    }
}

class AlertBannersTest {
    private fun cheer(name: String, at: Long) = GroupAlert(AlertKind.CHEER, "g1", "Night Owls", listOf(name), atMillis = at)

    private fun nudge(name: String, at: Long) = GroupAlert(AlertKind.NUDGE, "g1", "Night Owls", listOf(name), atMillis = at)

    @Test
    fun `banners show one at a time in the order the news came, each only once`() {
        val banners = AlertBanners()
        banners.offer(listOf(cheer("Maya", 10)))
        val first = banners.showNext()!!
        assertEquals(first, banners.queue.value.current)
        assertEquals(listOf("Maya"), first.names)
        // A nudge arrives while the cheer is on screen: it waits, the cheer stays as it is, and a
        // second page asking for a banner meanwhile gets none.
        banners.offer(listOf(nudge("Leo", 20)))
        assertNull(banners.showNext())
        assertEquals(first, banners.queue.value.current)
        assertEquals(listOf("NUDGE:g1"), banners.queue.value.waiting.map { it.key })
        // The cheer finishes: the nudge comes next, and the cheer never again.
        banners.finished(first)
        val second = banners.showNext()!!
        assertEquals("NUDGE:g1", second.key)
        banners.finished(second)
        assertNull(banners.showNext())
        assertTrue(banners.queue.value.isEmpty)
    }

    @Test
    fun `news of the kind on screen waits as its own banner, and waiting news of one kind merges in place`() {
        val banners = AlertBanners()
        banners.offer(listOf(cheer("Maya", 10)))
        banners.showNext()
        banners.offer(listOf(nudge("Leo", 20)))
        banners.offer(listOf(cheer("Leo", 30)))
        banners.offer(listOf(cheer("Sam", 40)))
        val q = banners.queue.value
        assertEquals(listOf("Maya"), q.current!!.names) // never changed while on screen
        assertEquals(listOf("NUDGE:g1", "CHEER:g1"), q.waiting.map { it.key })
        assertEquals(listOf("Sam", "Leo"), q.waiting[1].names)
        // A batch is queued in the order it happened, whatever order it came in.
        val other = AlertBanners()
        other.offer(listOf(nudge("Leo", 20), cheer("Maya", 10)))
        assertEquals(listOf("CHEER:g1", "NUDGE:g1"), other.queue.value.waiting.map { it.key })
    }

    @Test
    fun `at most five wait, the newest kept, and going to the background takes only what never showed`() {
        val banners = AlertBanners()
        val groups = (1..7).map { GroupAlert(AlertKind.JOINED, "g$it", "Group $it", listOf("Maya"), atMillis = it.toLong()) }
        banners.offer(groups)
        assertEquals((3..7).map { "JOINED:g$it" }, banners.queue.value.waiting.map { it.key })
        banners.showNext()
        val left = banners.takeAll()
        assertEquals((4..7).map { "JOINED:g$it" }, left.map { it.key }) // g3 was on screen: seen
        assertTrue(banners.queue.value.isEmpty)
        // Finishing a banner that is no longer on screen (cleared meanwhile) changes nothing.
        banners.offer(listOf(cheer("Maya", 50)))
        banners.finished(groups[2])
        assertEquals(1, banners.queue.value.waiting.size)
    }

    @Test
    fun `a tapped group waits once for Ranks`() {
        val pending = PendingGroupOpen()
        assertNull(pending.take())
        pending.offer("g1")
        assertEquals("g1", pending.groupId.value)
        assertEquals("g1", pending.take())
        assertNull(pending.take())
    }
}

class AlertScheduleTest {
    @Test
    fun `the check runs only while it has something to do, and signing out clears the shade`() = runTest {
        val accounts = FakeAccountRepository(signedIn = Account("me", "Ayan", null))
        val settings = FakeSettingsRepository()
        val memory = FakeGroupMemory()
        val notifier = FakeAlertNotifier()
        val scheduler = FakeAlertScheduler()
        val banners = AlertBanners()
        AlertSchedule(accounts, settings, memory, notifier, scheduler, banners, FakeGroupServer()).start(backgroundScope)
        runCurrent()
        assertFalse(scheduler.on) // in no group yet
        memory.setAlertMarks(AlertMarks("me", 0, mapOf("g1" to GroupMarks(2, 0))))
        runCurrent()
        assertTrue(scheduler.on)
        AlertChannel.entries.forEach { settings.setAlertChannel(it, false) }
        runCurrent()
        assertFalse(scheduler.on)
        settings.setAlertChannel(AlertChannel.CHEERS, true)
        runCurrent()
        assertTrue(scheduler.on)
        notifier.allow(granted = false)
        runCurrent()
        assertFalse(scheduler.on)
        notifier.allow(granted = true)
        notifier.show(listOf(GroupAlert(AlertKind.CHEER, "g1", "Night Owls", listOf("Maya"))))
        banners.offer(listOf(GroupAlert(AlertKind.NUDGE, "g1", "Night Owls", listOf("Leo"))))
        runCurrent()
        assertTrue(scheduler.on)
        accounts.signOut()
        runCurrent()
        assertFalse(scheduler.on)
        assertTrue(notifier.shade.isEmpty())
        assertTrue(banners.queue.value.isEmpty)
    }

    @Test
    fun `a build without Firebase never schedules it`() = runTest {
        val scheduler = FakeAlertScheduler()
        AlertSchedule(
            FakeAccountRepository(available = false), FakeSettingsRepository(), FakeGroupMemory(), FakeAlertNotifier(), scheduler, AlertBanners(),
            FakeGroupServer(available = false),
        ).start(backgroundScope)
        assertEquals(listOf(false), scheduler.calls)
    }
}

class NotificationAccessTest {
    @Test
    fun `what turns notifications on`() {
        assertEquals(NotificationAccess.NOT_ASKED, NotificationAccess.of(needsPermission = true, granted = false, enabled = false, asked = false))
        assertEquals(NotificationAccess.DENIED, NotificationAccess.of(needsPermission = true, granted = false, enabled = false, asked = true))
        assertEquals(NotificationAccess.ALLOWED, NotificationAccess.of(needsPermission = true, granted = true, enabled = true, asked = true))
        assertEquals(NotificationAccess.OFF, NotificationAccess.of(needsPermission = true, granted = true, enabled = false, asked = true))
        // Android 12 and older: no dialog, only Android's settings.
        assertEquals(NotificationAccess.ALLOWED, NotificationAccess.of(needsPermission = false, granted = true, enabled = true, asked = false))
        assertEquals(NotificationAccess.OFF, NotificationAccess.of(needsPermission = false, granted = true, enabled = false, asked = false))
    }

    @Test
    fun `settings texts`() {
        assertNull(notificationsOffText(NotificationAccess.ALLOWED))
        assertEquals("Notifications are off until you allow them.", notificationsOffText(NotificationAccess.NOT_ASKED))
        assertEquals("Allow notifications", notificationsButtonText(NotificationAccess.DENIED))
        assertEquals("Open Android settings", notificationsButtonText(NotificationAccess.OFF))
        assertEquals("10:00 pm", clockText(22 * 60, is24Hour = false))
        assertEquals("7:00 am", clockText(7 * 60, is24Hour = false))
        assertEquals("12:30 am", clockText(30, is24Hour = false))
        assertEquals("12:00 pm", clockText(12 * 60, is24Hour = false))
        assertEquals("22:00", clockText(22 * 60, is24Hour = true))
        assertEquals("07:05", clockText(7 * 60 + 5, is24Hour = true))
        assertEquals(
            "No notifications from 10:00 pm to 7:00 am. What happens meanwhile comes after.",
            quietHoursBody(QuietHours(), is24Hour = false),
        )
        assertEquals("Notifications can come at any time of day.", quietHoursBody(QuietHours(on = false), is24Hour = false))
    }
}
