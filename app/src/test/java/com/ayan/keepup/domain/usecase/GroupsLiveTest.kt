package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupNote
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.InboxNote
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.feature.ranks.FocusingFace
import com.ayan.keepup.feature.ranks.focusingNames
import com.ayan.keepup.feature.ranks.goalEachText
import com.ayan.keepup.feature.ranks.goalLeftText
import com.ayan.keepup.feature.ranks.goalSetByText
import com.ayan.keepup.feature.ranks.inboxDetail
import com.ayan.keepup.feature.ranks.inboxLines
import com.ayan.keepup.feature.ranks.inviteMessage
import com.ayan.keepup.feature.ranks.memberStatsText
import com.ayan.keepup.feature.ranks.namesText
import com.ayan.keepup.feature.ranks.noteProblemText
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeGroupServer
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeSyncRecordRepository
import com.ayan.keepup.testing.FakeTimeSource
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Part C step 15b: invite links, "focusing now", the group goal, cheers and nudges.
 */

class InviteLinksTest {
    @Test
    fun `links carry the code`() {
        assertEquals("https://stoic-9a515.web.app/join/K7P2QM", InviteLinks.link("K7P2QM"))
        assertEquals("K7P2QM", InviteLinks.codeIn("stoic-9a515.web.app", "/join/K7P2QM"))
        assertEquals("K7P2QM", InviteLinks.codeIn("STOIC-9A515.web.app", "/join/k7p2qm/"))
        assertNull(InviteLinks.codeIn("example.com", "/join/K7P2QM"))
        assertNull(InviteLinks.codeIn("stoic-9a515.web.app", "/join/K7P2Q0")) // 0 is never in a code
        assertNull(InviteLinks.codeIn("stoic-9a515.web.app", "/join/"))
        assertNull(InviteLinks.codeIn("stoic-9a515.web.app", "/other/K7P2QM"))
        assertNull(InviteLinks.codeIn("stoic-9a515.web.app", null))
    }

    @Test
    fun `the whole invite message pasted into Join finds the code`() {
        // A six-letter group name made of code letters comes before the link, so the link's code wins.
        val message = inviteMessage(Group("g", "SCREEN", "K7P2QM", 3))
        assertTrue(message.contains("https://stoic-9a515.web.app/join/K7P2QM"))
        assertTrue(message.endsWith("enter K7P2QM"))
        assertEquals("K7P2QM", InviteCodes.read(message))
    }

    @Test
    fun `a waiting invite is taken once`() {
        val pending = PendingInvite()
        assertNull(pending.take())
        pending.offer("AAAAAA")
        pending.offer("K7P2QM")
        assertEquals("K7P2QM", pending.code.value)
        assertEquals("K7P2QM", pending.take())
        assertNull(pending.take())
    }
}

class GroupPresenceTest {
    private val now = 1_000_000_000L

    private fun member(uid: String, since: Long?, beat: Long?, todayDate: Int = 20261224, today: Long = 0) =
        GroupMember(uid, uid, 20261221, 0, todayDate, today, since, beat)

    @Test
    fun `a member is focusing while the heartbeat is under ten minutes old`() {
        assertTrue(GroupPresence.isFocusing(member("a", now - 60_000, now - 9 * 60_000), now))
        assertTrue(GroupPresence.isFocusing(member("a", now - 60_000, now - 10 * 60_000), now))
        assertFalse(GroupPresence.isFocusing(member("a", now - 60_000, now - 10 * 60_000 - 1), now)) // closed or crashed
        assertFalse(GroupPresence.isFocusing(member("a", null, now), now)) // stopped: the old beat stays
        assertFalse(GroupPresence.isFocusing(member("a", now, null), now))
    }

    @Test
    fun `focusing members come longest first, today's time only from today's line`() {
        val list = listOf(member("late", now - 60_000, now), member("early", now - 3_600_000, now), member("off", null, null))
        assertEquals(listOf("early", "late"), GroupPresence.focusing(list, now).map { it.uid })
        assertEquals(900L, GroupPresence.todaySeconds(member("a", null, null, today = 900), 20261224))
        assertEquals(0L, GroupPresence.todaySeconds(member("a", null, null, todayDate = 20261223, today = 900), 20261224))
    }

    @Test
    fun `today so far adds the session being recorded, only while the mark is fresh`() {
        // 15 min synced today + a session started 25 min ago: the face and the member card both say 40 min.
        assertEquals(2_400L, GroupPresence.todaySecondsNow(member("a", now - 1_500_000, now - 60_000, today = 900), 20261224, now))
        // A stale mark (Stoic closed mid-session) adds nothing.
        assertEquals(900L, GroupPresence.todaySecondsNow(member("a", now - 1_500_000, now - 11 * 60_000, today = 900), 20261224, now))
        // A start in the future (a wrong phone clock) adds nothing.
        assertEquals(900L, GroupPresence.todaySecondsNow(member("a", now + 60_000, now, today = 900), 20261224, now))
    }
}

class GroupGoalsTest {
    private val monday = LocalDate.of(2026, 12, 21)

    private fun line(uid: String, seconds: Long, week: Int = 20261221) = GroupMember(uid, uid.replaceFirstChar(Char::uppercase), week, seconds)

    @Test
    fun `no goal, no progress`() {
        assertNull(GroupGoals.progress(Group("g", "Owls", "K7P2QM", 2), listOf(line("me", 100)), "me", monday))
    }

    @Test
    fun `shares come biggest first, the rest as others, last week's lines count nothing`() {
        val group = Group("g", "Owls", "K7P2QM", 7, weeklyGoalHours = 20, goalSetBy = "maya")
        val members = listOf(
            line("me", 3_600), line("maya", 7_200), line("leo", 5_400), line("noah", 1_800),
            line("priya", 900), line("sam", 600), line("old", 9_999, week = 20261214), line("zero", 0),
        )
        val progress = GroupGoals.progress(group, members, "me", monday)!!
        assertEquals(20 * 3600L, progress.goalSeconds)
        assertEquals(19_500L, progress.totalSeconds)
        assertEquals(listOf("Maya", "Leo", "Me", "Noah", "2 others"), progress.shares.map { it.name })
        assertEquals(listOf(false, false, true, false, false), progress.shares.map { it.isMe })
        assertEquals(1_500L, progress.shares.last().seconds)
        assertNull(progress.shares.last().uid)
        assertEquals("maya", progress.setByUid)
        assertEquals("Maya", progress.setByName)
        // The setter left: no name any more.
        assertNull(GroupGoals.progress(group.copy(goalSetBy = "gone"), members, "me", monday)!!.setByName)
        assertFalse(progress.reached)
        assertEquals(20 * 3600L - 19_500, progress.leftSeconds)
    }

    @Test
    fun `a first suggestion of ten hours a member`() {
        assertEquals(5, GroupGoals.suggested(0))
        assertEquals(10, GroupGoals.suggested(1))
        assertEquals(60, GroupGoals.suggested(6))
        assertEquals(Group.MAX_GOAL_HOURS, GroupGoals.suggested(50))
    }
}

class NudgesTest {
    private val now = 1_000_000_000L
    private val today = 20261224

    private fun line(uid: String, todaySeconds: Long = 0, todayDate: Int = today, since: Long? = null, beat: Long? = null) =
        GroupMember(uid, uid.replaceFirstChar(Char::uppercase), 20261221, 0, todayDate, todaySeconds, since, beat)

    @Test
    fun `only friends with under a minute today who aren't focusing`() {
        assertTrue(Nudges.canNudge(line("meera"), "me", today, now))
        assertTrue(Nudges.canNudge(line("meera", todaySeconds = 59), "me", today, now))
        assertTrue(Nudges.canNudge(line("meera", todaySeconds = 5_000, todayDate = 20261223), "me", today, now)) // yesterday's line
        assertFalse(Nudges.canNudge(line("meera", todaySeconds = 60), "me", today, now))
        assertFalse(Nudges.canNudge(line("me"), "me", today, now))
        assertFalse(Nudges.canNudge(line("meera", since = now - 60_000, beat = now), "me", today, now))
    }

    @Test
    fun `the card offers the first by name not nudged today`() {
        val members = listOf(line("zoe"), line("meera"), line("me"), line("arjun", todaySeconds = 4_000))
        assertEquals("meera", Nudges.candidate(members, "me", today, now, emptySet())?.uid)
        assertEquals("zoe", Nudges.candidate(members, "me", today, now, setOf("meera"))?.uid)
        assertNull(Nudges.candidate(members, "me", today, now, setOf("meera", "zoe")))
    }
}

class StudyGroupsLiveTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val account = Account("me", "Ayan Mondal", "a@example.com")
    private val server = FakeGroupServer()
    private val settings = FakeSettingsRepository(UserSettings())
    private val records = FakeSyncRecordRepository()
    private val time = FakeTimeSource(wallClockMs = ZonedDateTime.of(2026, 12, 24, 12, 0, 0, 0, zone).toInstant().toEpochMilli())

    /** Shared flows run in the test's background scope. */
    private fun TestScope.groups() = StudyGroups(server, FakeAccountRepository(signedIn = account), settings, records, time, backgroundScope)

    private suspend fun TestScope.friendGroup(): Group {
        val group = (server.create("friend", "Night Owls", MemberStats("Riya", 20261221, 0, 20261224, 0)) as GroupResult.Ok).value
        val groups = groups()
        groups.join((groups.lookUp(group.code) as GroupResult.Ok).value, zone)
        return group
    }

    @Test
    fun `member lines carry today and focusing`() = runTest {
        records.put("me", SyncRecord("1", 20261224, "Study", 1_200))
        records.put("me", SyncRecord("2", 20261222, "Study", 3_000))
        records.put("me", SyncRecord("3", 20261224, "Study", 500, refused = com.ayan.keepup.domain.model.SyncRefusal.OVERLAPS))
        val stats = groups().myStats(account, zone, focusingSince = 42L)
        assertEquals(MemberStats("Ayan", 20261221, 4_200, 20261224, 1_200, 42L), stats)
    }

    @Test
    fun `any member sets the goal, signed with their user ID`() = runTest {
        val group = friendGroup()
        assertEquals(GroupResult.Ok(Unit), groups().setGoal(group, 40))
        assertEquals(40, server.groups.getValue(group.id).group.weeklyGoalHours)
        assertEquals("me", server.groups.getValue(group.id).group.goalSetBy)
        groups().setGoal(group, 9_999)
        assertEquals(Group.MAX_GOAL_HOURS, server.groups.getValue(group.id).group.weeklyGoalHours)
    }

    @Test
    fun `one cheer a day, and no nudge for someone who focused`() = runTest {
        val group = friendGroup()
        val riya = GroupMember("friend", "Riya", 20261221, 0)
        val groups = groups()
        assertEquals(GroupResult.Ok(Unit), groups.send(NoteType.CHEER, group.id, riya, zone))
        assertEquals(GroupResult.Problem(GroupProblem.NOT_ALLOWED), groups.send(NoteType.CHEER, group.id, riya, zone))
        assertEquals("cheer_me_friend_20261224", server.notes.keys.single())
        assertEquals(listOf("cheer_me_friend_20261224"), (groups.sent(group.id, 20261224).first() as com.ayan.keepup.domain.model.Live.Ready).value.map { it.id })

        server.publish("friend", group.id, MemberStats("Riya", 20261221, 600, 20261224, 600))
        assertEquals(GroupResult.Problem(GroupProblem.NOT_ALLOWED), groups.send(NoteType.NUDGE, group.id, riya, zone))
        // Never to yourself.
        assertEquals(GroupResult.Problem(GroupProblem.FAILED), groups.send(NoteType.CHEER, group.id, riya.copy(uid = "me"), zone))
    }

    @Test
    fun `the inbox shows what's new and closing keeps today's notes`() = runTest {
        val group = friendGroup()
        server.notes["cheer_friend_me_20261224"] = GroupNote("cheer_friend_me_20261224", group.id, NoteType.CHEER, "friend", "Riya", "me", 20261224, 2_000)
        server.notes["nudge_friend_me_20261220"] = GroupNote("nudge_friend_me_20261220", group.id, NoteType.NUDGE, "friend", "Riya", "me", 20261220, 1_000)
        server.notes["cheer_me_friend_20261224"] = GroupNote("cheer_me_friend_20261224", group.id, NoteType.CHEER, "me", "Ayan", "friend", 20261224, 3_000)
        val groups = groups()
        val inbox = groups.inbox.first { it.isNotEmpty() }
        assertEquals(listOf("cheer_friend_me_20261224", "nudge_friend_me_20261220"), inbox.map { it.note.id })
        assertEquals("Night Owls", inbox.first().groupName)

        groups.markSeen(inbox, zone)
        assertEquals(2_000L, settings.settings.first().notesSeenAt)
        assertTrue(groups.inbox.first().isEmpty())
        // The old nudge is gone; today's cheer stays so Riya can't send another today.
        assertEquals(setOf("cheer_friend_me_20261224", "cheer_me_friend_20261224"), server.notes.keys)
    }
}

class RanksLiveTextTest {
    private fun note(type: NoteType, from: String, group: String = "Night Owls") =
        InboxNote(GroupNote("$type$from", "g", type, from, from, "me", 20261224, 1), group)

    @Test
    fun `focusing now reads like Figma`() {
        val faces = listOf("Maya", "Leo", "Priya", "Sam").mapIndexed { i, n -> FocusingFace("u$i", n, 0, false) }
        assertEquals("Maya, Leo, Priya", focusingNames(faces.take(3)))
        assertEquals("Maya, Leo, Priya +1", focusingNames(faces))
        assertEquals("You, Leo", focusingNames(listOf(FocusingFace("me", "Ayan", 0, true), faces[1])))
    }

    @Test
    fun `goal lines`() {
        assertEquals("7h 30m to go · 4 days left", goalLeftText(27_000, 4))
        assertEquals("1m to go · last day", goalLeftText(20, 1))
        assertEquals("Goal reached together", goalLeftText(0, 3))
        assertEquals("Set by you", goalSetByText("me", "Tester", "me"))
        assertEquals("Set by Maya", goalSetByText("u1", "Maya", "me"))
        assertNull(goalSetByText("u1", null, "me")) // Maya left
        assertNull(goalSetByText(null, null, "me"))
        assertEquals("About 10h each for 2 members", goalEachText(20, 2))
        assertEquals("About 6h 40m each for 3 members", goalEachText(20, 3))
        assertEquals("Everyone who joins adds to it.", goalEachText(20, 1))
        assertEquals("1h 20m this week · 25m today", memberStatsText(4_800, 1_500))
    }

    @Test
    fun `cheers and nudges in a line each`() {
        assertEquals("Maya", namesText(listOf("Maya")))
        assertEquals("Maya and Leo", namesText(listOf("Maya", "Leo")))
        assertEquals("Maya, Leo and Priya", namesText(listOf("Maya", "Leo", "Priya")))
        assertEquals("Maya, Leo and 2 others", namesText(listOf("Maya", "Leo", "Priya", "Sam")))
        val notes = listOf(note(NoteType.CHEER, "Maya"), note(NoteType.NUDGE, "Leo"), note(NoteType.CHEER, "Priya", "Pals"))
        assertEquals(listOf("Maya and Priya cheered you on", "Leo nudged you to focus today"), inboxLines(notes))
        assertEquals("In your groups", inboxDetail(notes))
        assertEquals("In Night Owls", inboxDetail(notes.take(2)))
        assertTrue(noteProblemText(GroupProblem.NOT_ALLOWED, NoteType.CHEER).contains("already"))
    }
}
