package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.GroupMember
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.JoinPreview
import com.ayan.keepup.domain.model.MemberStats
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.SyncRefusal
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.feature.profile.profileNameNote
import com.ayan.keepup.feature.ranks.groupProblemText
import com.ayan.keepup.feature.ranks.groupsCardLine
import com.ayan.keepup.feature.ranks.inviteMessage
import com.ayan.keepup.feature.ranks.leaderTime
import com.ayan.keepup.feature.ranks.leaveMessage
import com.ayan.keepup.feature.ranks.memberCountText
import com.ayan.keepup.feature.ranks.rankLabel
import com.ayan.keepup.feature.ranks.spacedCode
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeGroupServer
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeSyncRecordRepository
import com.ayan.keepup.testing.FakeTimeSource
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InviteCodesTest {
    @Test
    fun `new codes are six characters without look-alikes`() {
        val random = Random(7)
        repeat(200) {
            val code = InviteCodes.generate(random)
            assertEquals(6, code.length)
            assertTrue(code, code.all { it in InviteCodes.ALPHABET })
            assertTrue(code, code.none { it in "IO01" })
        }
    }

    @Test
    fun `a code is read however it was typed or pasted`() {
        assertEquals("K7P2QM", InviteCodes.read("k7p2qm"))
        assertEquals("K7P2QM", InviteCodes.read(" K7P 2QM "))
        assertEquals("K7P2QM", InviteCodes.read("K7P-2QM"))
        val group = Group("g", "Pranks", "K7P2QM", 3) // "PRANKS" is a six-letter word made of code letters too
        assertEquals("K7P2QM", InviteCodes.read(inviteMessage(group)))
        assertNull(InviteCodes.read("K7P2Q"))
        assertNull(InviteCodes.read("K7P2QMX"))
        assertNull(InviteCodes.read("hello there"))
        assertNull(InviteCodes.read("K7P2Q0")) // 0 is never in a code
    }
}

class GroupWeeksTest {
    @Test
    fun `weeks run Monday to Sunday`() {
        val monday = LocalDate.of(2026, 12, 21)
        assertEquals(monday, GroupWeeks.monday(monday))
        assertEquals(monday, GroupWeeks.monday(LocalDate.of(2026, 12, 23)))
        assertEquals(monday, GroupWeeks.monday(LocalDate.of(2026, 12, 27)))
        assertEquals(LocalDate.of(2026, 12, 28), GroupWeeks.monday(LocalDate.of(2026, 12, 28)))
        assertEquals(20261221, GroupWeeks.number(monday))
    }

    @Test
    fun `the week label follows Figma`() {
        assertEquals("Dec 21–27", GroupWeeks.rangeLabel(LocalDate.of(2026, 12, 21)))
        assertEquals("Dec 28 – Jan 3", GroupWeeks.rangeLabel(LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `the week total counts synced sessions that started this week`() {
        val records = listOf(
            SyncRecord("1", 20261220, "Study", 3_600), // Sunday before
            SyncRecord("2", 20261221, "Study", 1_800), // Monday
            SyncRecord("3", 20261227, "Reading", 600), // Sunday
            SyncRecord("4", 20261223, "Study", 900, refused = SyncRefusal.OVERLAPS), // not on the account
            SyncRecord("5", 20261228, "Study", 1_200), // next Monday
        )
        assertEquals(2_400, GroupWeeks.weekSeconds(records, LocalDate.of(2026, 12, 21)))
    }
}

class GroupLeaderboardTest {
    @Test
    fun `most focus first, ties by name, old weeks count as nothing`() {
        val week = 20261221
        val members = listOf(
            GroupMember("a", "maya", week, 3_600),
            GroupMember("b", "Leo", week, 7_200),
            GroupMember("c", "Arjun", week, 3_600),
            GroupMember("me", "Ayan", week, 1_000),
            GroupMember("d", "Riya", 20261214, 90_000), // last week's line: hasn't opened Stoic since Monday
        )
        val rows = GroupLeaderboard.rows(members, "me", LocalDate.of(2026, 12, 21))
        assertEquals(listOf("Leo", "Arjun", "maya", "Ayan", "Riya"), rows.map { it.name })
        assertEquals(listOf(1, 2, 3, 4, 5), rows.map { it.rank })
        assertEquals(listOf(7_200L, 3_600L, 3_600L, 1_000L, 0L), rows.map { it.seconds })
        assertEquals(listOf(false, false, false, true, false), rows.map { it.isMe })
    }
}

class GroupNamesTest {
    private val account = Account("u", "  Ayan   Kumar Mondal ", "a@example.com")

    @Test
    fun `names are tidied and capped`() {
        assertEquals("Night Owls", GroupNames.tidy("  Night    Owls "))
        assertEquals(30, GroupNames.tidy("x".repeat(50)).length)
        assertEquals("", GroupNames.tidy("   "))
    }

    @Test
    fun `the Profile name wins, else the Google first name`() {
        assertEquals("Ace", GroupNames.suggested(" Ace ", account))
        assertEquals("Ayan", GroupNames.suggested(null, account))
        assertEquals("Ayan", GroupNames.suggested("  ", account))
        assertEquals("", GroupNames.suggested(null, Account("u", null, "a@example.com"))) // never the email
        assertEquals("Stoic friend", GroupNames.shown(null, Account("u", null, null)))
    }
}

class StudyGroupsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val account = Account("me", "Ayan Mondal", "a@example.com")
    private val server = FakeGroupServer()
    private val settings = FakeSettingsRepository(UserSettings())
    private val records = FakeSyncRecordRepository()
    private val time = FakeTimeSource(wallClockMs = ZonedDateTime.of(2026, 12, 23, 12, 0, 0, 0, zone).toInstant().toEpochMilli())

    private fun groups(signedIn: Account? = account) =
        StudyGroups(server, FakeAccountRepository(signedIn = signedIn), settings, records, time, TestScope())

    @Test
    fun `making a group uses the Google first name and this week's synced time`() = runTest {
        records.put("me", SyncRecord("1", 20261222, "Study", 5_400))
        records.put("me", SyncRecord("2", 20261219, "Study", 9_999)) // last week
        val made = groups().create("  Night   Owls ", zone)
        val group = (made as GroupResult.Ok).value
        assertEquals("Night Owls", group.name)
        // Today (Dec 23) has nothing synced yet.
        assertEquals(MemberStats("Ayan", 20261221, 5_400, 20261223, 0), server.line(group.id, "me"))
        // Saved as the Profile name, so Profile shows what the group sees.
        assertEquals("Ayan", settings.settings.first().displayName)
    }

    @Test
    fun `a Profile name the user set is kept`() = runTest {
        settings.setDisplayName("Ace")
        val group = (groups().create("Night Owls", zone) as GroupResult.Ok).value
        assertEquals("Ace", server.line(group.id, "me")?.name)
        assertEquals("Ace", settings.settings.first().displayName)
    }

    @Test
    fun `codes are looked up before joining`() = runTest {
        val friendGroup = (server.create("friend", "Night Owls", MemberStats("Riya", 20261221, 0)) as GroupResult.Ok).value
        val groups = groups()
        assertEquals(GroupResult.Problem(GroupProblem.NO_SUCH_CODE), groups.lookUp("hello"))
        assertEquals(GroupResult.Problem(GroupProblem.NO_SUCH_CODE), groups.lookUp("ZZZZZZ"))
        val found = groups.lookUp("Join with ${friendGroup.code.lowercase()}")
        assertEquals(GroupResult.Ok(JoinPreview(friendGroup.id, "Night Owls", friendGroup.code)), found)

        assertEquals(GroupResult.Ok(Unit), groups.join((found as GroupResult.Ok).value, zone))
        assertEquals(2, server.groups.getValue(friendGroup.id).members.size)
        assertEquals(GroupResult.Problem(GroupProblem.ALREADY_MEMBER), groups.lookUp(friendGroup.code))
    }

    @Test
    fun `ten groups is the most`() = runTest {
        val groups = groups()
        repeat(Group.MAX_GROUPS_PER_PERSON) { groups.create("Group $it", zone) }
        assertEquals(GroupResult.Problem(GroupProblem.TOO_MANY_GROUPS), groups.create("One more", zone))
        val other = (server.create("friend", "Other", MemberStats("Riya", 20261221, 0)) as GroupResult.Ok).value
        assertEquals(GroupResult.Problem(GroupProblem.TOO_MANY_GROUPS), groups.lookUp(other.code))
    }

    @Test
    fun `the last member leaving removes the group and its code`() = runTest {
        val groups = groups()
        val group = (groups.create("Night Owls", zone) as GroupResult.Ok).value
        assertEquals(GroupResult.Ok(Unit), groups.leave(group.id))
        assertTrue(server.groups.isEmpty())
        assertTrue(server.codes.isEmpty())
        assertEquals(GroupResult.Problem(GroupProblem.NO_SUCH_CODE), groups.lookUp(group.code))
    }

    @Test
    fun `problems come back as they are, and nothing happens signed out`() = runTest {
        server.down = GroupProblem.OFFLINE
        assertEquals(GroupResult.Problem(GroupProblem.OFFLINE), groups().create("Night Owls", zone))
        assertEquals(GroupResult.Problem(GroupProblem.OFFLINE), groups().lookUp("K7P2QM"))
        server.down = null
        assertEquals(GroupResult.Problem(GroupProblem.FAILED), groups(signedIn = null).create("Night Owls", zone))
        assertEquals(GroupResult.Problem(GroupProblem.FAILED), groups().create("   ", zone))
        assertTrue(server.groups.isEmpty())
    }
}

class RanksTextTest {
    @Test
    fun `ranking lines read like the drawings`() {
        assertEquals("1", rankLabel(1))
        assertEquals("12", rankLabel(12))
        assertEquals("32h 15m", leaderTime(116_100))
        assertEquals("25h 05m", leaderTime(90_300))
        assertEquals("45m", leaderTime(2_700))
        assertEquals("0m", leaderTime(30))
        assertEquals("1 member", memberCountText(1))
        assertEquals("18 members", memberCountText(18))
        assertEquals("K7P 2QM", spacedCode("K7P2QM"))
    }

    @Test
    fun `texts about groups`() {
        val group = Group("g", "Night Owls", "K7P2QM", 6)
        assertTrue(inviteMessage(group).endsWith("enter K7P2QM"))
        assertTrue(leaveMessage(group.copy(memberCount = 1)).contains("deleted"))
        assertTrue(leaveMessage(group).contains("join again"))
        assertEquals("No group has the code K7P2QM. Check it with the friend who sent it.", groupProblemText(GroupProblem.NO_SUCH_CODE, "K7P2QM"))
        assertTrue(groupProblemText(GroupProblem.NO_SUCH_CODE).startsWith("That isn't an invite code"))
        assertEquals("Sign in to join one", groupsCardLine(signedIn = false, groups = null))
        assertEquals("Make one or join with an invite code", groupsCardLine(signedIn = true, groups = emptyList()))
        assertEquals("Night Owls · 6 members", groupsCardLine(signedIn = true, groups = listOf(group)))
        assertEquals("Night Owls and 1 more group", groupsCardLine(signedIn = true, groups = listOf(group, group)))
        assertEquals("Night Owls and 2 more groups", groupsCardLine(signedIn = true, groups = listOf(group, group, group)))
        assertEquals("Shown in your study groups and to followers", profileNameNote(inGroups = true))
        assertEquals("Shown to people who follow you", profileNameNote(inGroups = false, signedIn = true))
        assertEquals("Only on this phone", profileNameNote(inGroups = false))
    }
}
