package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.AlertMarks
import com.ayan.keepup.domain.model.DeleteProblem
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.NoteType
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.feature.ranks.memberStatsText
import com.ayan.keepup.feature.ranks.whoSeesWhat
import com.ayan.keepup.feature.settings.SHOW_FOCUSING_BODY
import com.ayan.keepup.feature.settings.deleteAccountMessage
import com.ayan.keepup.feature.settings.deleteStatusText
import com.ayan.keepup.feature.settings.privacyGroupsNote
import com.ayan.keepup.feature.settings.showFocusingBody
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeDayServer
import com.ayan.keepup.testing.FakeGroupMemory
import com.ayan.keepup.testing.FakeGroupServer
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeSyncRecordRepository
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.SilentLogger
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Part C step 18: the private profile and "Delete account".
 */

private val INDIA: ZoneId = ZoneId.of("Asia/Kolkata")

private fun at(day: Int, hour: Int): Long = ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, INDIA).toInstant().toEpochMilli()

class PrivateProfileTest {
    private val account = Account("me", "Ayan Mondal", "a@example.com")
    private val server = FakeGroupServer()
    private val settings = FakeSettingsRepository(UserSettings(privateProfile = true))
    private val records = FakeSyncRecordRepository()
    private val time = FakeTimeSource(wallClockMs = at(24, 12))

    private fun TestScope.groups() = StudyGroups(server, FakeAccountRepository(signedIn = account), settings, records, time, backgroundScope)

    @Test
    fun `a private line holds only the name and the week, never today or focusing`() = runTest {
        records.put("me", SyncRecord("1", 20261224, "Study", 1_200))
        records.put("me", SyncRecord("2", 20261222, "Study", 3_000))
        val stats = groups().myStats(account, INDIA, focusingSince = 42L)
        assertEquals(MemberStats("Ayan", 20261221, 4_200, isPrivate = true), stats)
        assertEquals(0, stats.todayDate)
        assertEquals(0L, stats.todaySeconds)
        assertNull(stats.focusingSince)

        settings.setPrivateProfile(false)
        assertEquals(MemberStats("Ayan", 20261221, 4_200, 20261224, 1_200, 42L), groups().myStats(account, INDIA, focusingSince = 42L))
    }

    @Test
    fun `nobody can nudge a private member, cheers still go`() = runTest {
        val friend = (server.create("friend", "Night Owls", MemberStats("Riya", 20261221, 0, isPrivate = true)) as GroupResult.Ok).value
        val groups = groups()
        groups.join((groups.lookUp(friend.code) as GroupResult.Ok).value, INDIA)
        val riya = GroupMember("friend", "Riya", 20261221, 0, isPrivate = true)

        assertFalse(Nudges.canNudge(riya, "me", 20261224, time.wallClockMs))
        assertTrue(Nudges.canNudge(riya.copy(isPrivate = false), "me", 20261224, time.wallClockMs))
        assertEquals(GroupResult.Problem(GroupProblem.NOT_ALLOWED), groups.send(NoteType.NUDGE, friend.id, riya, INDIA))
        assertEquals(GroupResult.Ok(Unit), groups.send(NoteType.CHEER, friend.id, riya, INDIA))
    }

    @Test
    fun `the texts say what a private profile shows`() {
        assertEquals("1h 20m this week · 25m today", memberStatsText(4_800, 1_500))
        assertEquals("1h 20m this week · Private profile", memberStatsText(4_800, 1_500, privateProfile = true))
        assertTrue(whoSeesWhat("Ayan").contains("today and this week, and when you're recording"))
        assertEquals(
            "Members see your name, Ayan, and your focus time this week (your profile is private). Change your name in Profile.",
            whoSeesWhat("Ayan", privateProfile = true),
        )
        assertEquals(SHOW_FOCUSING_BODY, showFocusingBody(privateProfile = false))
        assertEquals("Off while your profile is private.", showFocusingBody(privateProfile = true))
    }
}

class DeleteAccountTest {
    private val account = Account("me", "Ayan Mondal", "a@example.com")
    private val accounts = FakeAccountRepository(signedIn = account)
    private val groups = FakeGroupServer()
    private val phone = FakeSessionRepository()
    private val records = FakeSyncRecordRepository()
    private val days = FakeDayServer()
    private val sync = SyncSessions(phone, records, days, FakeTimeSource(wallClockMs = at(23, 12)), SilentLogger)
    private val memory = FakeGroupMemory()
    private val follows = com.ayan.keepup.testing.FakeFollowServer()
    private val following = Following(
        follows, accounts, com.ayan.keepup.testing.FakeSettingsRepository(),
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
    )
    private val feedServer = com.ayan.keepup.testing.FakeFeedServer()
    private val feed = ShareSessions(feedServer, com.ayan.keepup.testing.FakeFeedLocal(), SilentLogger)
    private val friendsFeed = FriendsFeed(feedServer, com.ayan.keepup.testing.FakeFeedLocal(), accounts, FakeTimeSource(wallClockMs = at(23, 12)), SilentLogger)
    private val deleteAccount = DeleteAccount(accounts, groups, following, feed, friendsFeed, sync, memory, SilentLogger)

    private val me = MemberStats("Ayan", 20261221, 0)
    private lateinit var owls: Group
    private lateinit var solo: Group

    /** Two synced sessions on two days; in "Night Owls" with Riya and alone in "Solo"; marks remembered. */
    private suspend fun signedInWithData() {
        phone.createSession(session(at(13, 9)))
        phone.createSession(session(at(20, 18)))
        assertEquals(SyncRun(null), sync.run("me", INDIA))
        owls = (groups.create("riya", "Night Owls", MemberStats("Riya", 20261221, 0)) as GroupResult.Ok).value
        groups.join("me", JoinPreview(owls.id, owls.name, owls.code), me)
        solo = (groups.create("me", "Solo", me) as GroupResult.Ok).value
        memory.marks.value = AlertMarks("me", 1_000L, emptyMap())
        memory.published = "me|Ayan|20261221|0|0|0|null|false"
    }

    private fun session(start: Long) = ProductivitySession(
        subject = "Study",
        startTimeMillis = start,
        endTimeMillis = start + 30 * 60_000L,
        status = SessionStatus.SAVED,
        creditedSeconds = 1_800,
    )

    private fun daysOnTheAccount() = days.days.keys.count { it.first == "me" }

    @Test
    fun `everything online goes, the account last, and the phone keeps its sessions`() = runTest {
        signedInWithData()
        assertEquals(2, daysOnTheAccount())

        assertNull(deleteAccount("token"))

        assertEquals(listOf("confirm token", "delete"), accounts.calls)
        assertNull(accounts.account.value)
        // Left both groups: Riya stays in Night Owls, Solo is gone with its code.
        assertEquals(setOf("riya"), groups.groups.getValue(owls.id).members.keys)
        assertFalse(solo.id in groups.groups)
        assertFalse(solo.code in groups.codes)
        assertTrue(groups.joinedBy["me"].orEmpty().isEmpty())
        // No day left, nothing remembered as synced or shown.
        assertEquals(0, daysOnTheAccount())
        assertTrue(records.records("me").isEmpty())
        assertNull(memory.marks.value)
        assertNull(memory.published)
        // The phone's sessions stay, and nothing syncs to the deleted account any more.
        assertEquals(2, phone.getSessionsWithStatus(setOf(SessionStatus.SAVED)).size)
        assertEquals(SyncRun(null), sync.run("me", INDIA))
        assertEquals(0, daysOnTheAccount())
    }

    @Test
    fun `another Google account stops it before anything is touched`() = runTest {
        signedInWithData()
        accounts.confirmProblem = DeleteProblem.WRONG_ACCOUNT

        assertEquals(DeleteProblem.WRONG_ACCOUNT, deleteAccount("someone else"))

        assertEquals(listOf("confirm someone else"), accounts.calls)
        assertEquals(account, accounts.account.value)
        assertEquals(setOf(owls.id, solo.id), groups.joinedBy.getValue("me").toSet())
        assertEquals(2, daysOnTheAccount())
        assertEquals(2, records.records("me").size)
    }

    @Test
    fun `offline while deleting the days, nothing changes`() = runTest {
        signedInWithData()
        days.down = SyncProblem.OFFLINE

        assertEquals(DeleteProblem.OFFLINE, deleteAccount("token"))
        assertEquals(account, accounts.account.value)
        assertFalse("delete" in accounts.calls)
        assertEquals(setOf(owls.id, solo.id), groups.joinedBy.getValue("me").toSet())
        assertEquals(2, daysOnTheAccount())
        // Syncing is open again and checks every session (each is found where it is).
        days.down = null
        assertEquals(SyncRun(null), sync.run("me", INDIA))
        assertEquals(2, records.records("me").size)
    }

    @Test
    fun `offline while leaving the groups, the account stays, its days sync back, and trying again carries on`() = runTest {
        signedInWithData()
        groups.down = GroupProblem.OFFLINE

        assertEquals(DeleteProblem.OFFLINE, deleteAccount("token"))
        assertEquals(account, accounts.account.value)
        assertFalse("delete" in accounts.calls)
        assertEquals(0, daysOnTheAccount())
        assertEquals(SyncRun(null), sync.run("me", INDIA))
        assertEquals(2, daysOnTheAccount())

        groups.down = null
        assertNull(deleteAccount("token"))
        assertEquals(0, daysOnTheAccount())
        assertTrue(groups.joinedBy["me"].orEmpty().isEmpty())
        assertNull(accounts.account.value)
    }

    @Test
    fun `when the account itself can't go, its sessions sync back`() = runTest {
        signedInWithData()
        accounts.deleteProblem = DeleteProblem.FAILED

        assertEquals(DeleteProblem.FAILED, deleteAccount("token"))
        assertEquals(account, accounts.account.value)
        assertEquals(0, daysOnTheAccount())
        assertEquals(SyncRun(null), sync.run("me", INDIA))
        assertEquals(2, daysOnTheAccount())
        // The alert memory stays until the account is really gone.
        assertTrue(memory.marks.value != null)
    }

    @Test
    fun `a list read that missed a group stops it before the account goes`() = runTest {
        signedInWithData()
        groups.staleIdsOnce = listOf(solo.id) // Night Owls missing from the first read

        assertEquals(DeleteProblem.FAILED, deleteAccount("token"))
        assertFalse(solo.id in groups.groups)
        assertEquals(listOf(owls.id), groups.joinedBy.getValue("me"))
        assertEquals(account, accounts.account.value)
        assertFalse("delete" in accounts.calls)

        // Trying again finds Night Owls and finishes.
        assertNull(deleteAccount("token"))
        assertEquals(setOf("riya"), groups.groups.getValue(owls.id).members.keys)
        assertEquals(0, daysOnTheAccount())
    }

    @Test
    fun `following goes too, after the groups and before the account (Tier 2 S1)`() = runTest {
        signedInWithData()
        follows.saveCard("riya", "Riya", approvesFollowers = false)
        assertEquals(GroupResult.Ok(com.ayan.keepup.domain.model.FollowStatus.FOLLOWING), following.follow("riya"))
        follows.follow("riya", "me")
        assertNull(deleteAccount("token"))
        assertTrue(follows.follows.value.isEmpty())
        assertNull(follows.cards["me"])
        assertEquals(setOf("riya"), follows.cards.keys)
    }

    @Test
    fun `offline while unfollowing, the account stays`() = runTest {
        signedInWithData()
        following.myCard()
        follows.offline = true
        assertEquals(DeleteProblem.OFFLINE, deleteAccount("token"))
        assertTrue(accounts.account.value != null)
    }

    @Test
    fun `signed out, there's nothing to delete`() = runTest {
        val nobody = DeleteAccount(FakeAccountRepository(), groups, following, feed, friendsFeed, sync, memory, SilentLogger)
        assertEquals(DeleteProblem.NOT_SIGNED_IN, nobody("token"))
    }

    @Test
    fun `the dialog says what goes and what stays, and the card what happened`() {
        val none = deleteAccountMessage(0)
        assertTrue(none.startsWith("This deletes your Stoic account and what it keeps online: your synced sessions, the sessions you shared with followers and their kudos, the kudos you gave, your followers and the people you follow. "))
        assertTrue(none.contains("Sessions and videos on this phone stay. You can't undo this."))
        assertTrue(none.endsWith("Next, pick your Google account to confirm it's you."))
        assertTrue(deleteAccountMessage(1).contains("the people you follow, and your place in your study group, with the cheers"))
        assertTrue(deleteAccountMessage(3).contains("your place in your 3 study groups"))
        assertTrue(deleteAccountMessage(null).contains("your place in your study groups"))

        assertNull(deleteStatusText(deleting = false, deleted = false, problem = null, email = "a@example.com"))
        assertEquals("Deleting your account…", deleteStatusText(true, false, null, null))
        assertEquals("Your account was deleted. Your sessions and videos are still on this phone.", deleteStatusText(false, true, null, null))
        assertEquals(
            "That's a different Google account. Pick the one you're signed in with: a@example.com.",
            deleteStatusText(false, false, DeleteProblem.WRONG_ACCOUNT, "a@example.com"),
        )
        assertTrue(deleteStatusText(false, false, DeleteProblem.OFFLINE, null)!!.startsWith("You're offline."))
        assertTrue(deleteStatusText(false, false, DeleteProblem.FAILED, null)!!.contains("Try again"))
    }

    @Test
    fun `the Privacy card's group list`() {
        assertEquals("Loading your groups…", privacyGroupsNote(Live.Loading))
        assertEquals("Couldn't load your groups. Check your connection.", privacyGroupsNote(Live.Failed(GroupProblem.OFFLINE)))
        assertEquals("You're not in a study group.", privacyGroupsNote(Live.Ready(emptyList())))
        assertNull(privacyGroupsNote(Live.Ready(listOf(Group("g", "Night Owls", "K7P2QM", 3)))))
    }
}
