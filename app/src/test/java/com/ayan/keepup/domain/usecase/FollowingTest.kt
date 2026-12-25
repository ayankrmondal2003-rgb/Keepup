package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.Follow
import com.ayan.keepup.domain.model.FollowNumbers
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.feature.people.FollowState
import com.ayan.keepup.feature.people.followStateOf
import com.ayan.keepup.feature.people.peopleLine
import com.ayan.keepup.feature.people.personLine
import com.ayan.keepup.feature.people.personStats
import com.ayan.keepup.feature.people.totalText
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeFollowServer
import com.ayan.keepup.testing.FakeSettingsRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tier 2 S1: links, the numbers followers see, the lists, and following itself. */
class FollowLinksTest {
    @Test
    fun `a follow link holds a valid code, and invite links stay apart`() {
        assertEquals("https://stoic-9a515.web.app/follow/K7P2QM", FollowLinks.link("K7P2QM"))
        assertEquals("K7P2QM", FollowLinks.codeIn("stoic-9a515.web.app", "/follow/k7p2qm/"))
        assertNull(FollowLinks.codeIn("stoic-9a515.web.app", "/join/K7P2QM"))
        assertNull(FollowLinks.codeIn("stoic-9a515.web.app", "/follow/K7P2Q0"))
        assertNull(FollowLinks.codeIn("example.com", "/follow/K7P2QM"))
        assertNull(InviteLinks.codeIn("stoic-9a515.web.app", "/follow/K7P2QM"))
        assertTrue(FollowLinks.message("K7P2QM").endsWith("https://stoic-9a515.web.app/follow/K7P2QM"))
    }
}

class FollowNumbersTest {
    private val saturday = LocalDate.of(2026, 12, 26)

    @Test
    fun `the user's numbers - this Monday, the streak's last day, the bounds`() {
        val studied = FollowNumbersRules.of(saturday, weekSeconds = 7_200, streakDays = 5, studiedToday = true, totalSeconds = 300_000)
        assertEquals(FollowNumbers(20261221, 7_200, 5, 20261226, 300_000), studied)
        // Not yet today: the streak counts up to yesterday.
        assertEquals(20261225, FollowNumbersRules.of(saturday, 0, 5, studiedToday = false, totalSeconds = 0).streakDay)
        assertEquals(0, FollowNumbersRules.of(saturday, 0, 0, studiedToday = false, totalSeconds = 0).streakDay)
        assertEquals(604_800, FollowNumbersRules.of(saturday, 9_000_000, 0, false, -5).weekSeconds)
    }

    @Test
    fun `a reader counts an old week as 0 and an old streak as over`() {
        val numbers = FollowNumbers(20261221, 7_200, 5, 20261226, 300_000)
        assertEquals(7_200, FollowNumbersRules.weekSeconds(numbers, saturday))
        assertEquals(0, FollowNumbersRules.weekSeconds(numbers, LocalDate.of(2026, 12, 28)))
        assertEquals(5, FollowNumbersRules.streakDays(numbers, LocalDate.of(2026, 12, 27)))
        assertEquals(0, FollowNumbersRules.streakDays(numbers, LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `the texts`() {
        val numbers = FollowNumbers(20261221, 22_800, 5, 20261226, 302_400)
        assertEquals("6h 20m this week · 5-day streak", personLine(numbers, saturday))
        assertEquals("6h 20m this week", personLine(numbers.copy(streakDays = 1), saturday))
        assertEquals("Nothing yet this week", personLine(numbers.copy(weekSeconds = 30, streakDays = 0), saturday))
        assertEquals(listOf("6h 20m" to "This week", "5 days" to "Streak", "84h" to "Total"), personStats(numbers, saturday))
        assertEquals("1 day", personStats(numbers.copy(streakDays = 1), saturday)[1].first)
        assertEquals("1,392h", totalText(1_392 * 3600L + 59))
        assertEquals("45m", totalText(45 * 60L))
        assertEquals("1 follower · 0 following", peopleLine(1, 0))
        assertEquals("12 followers · 8 following", peopleLine(12, 8))
    }
}

class PeopleListsTest {
    @Test
    fun `follows split into followers, following, requests and sent`() {
        val people = People.of(
            "me",
            listOf(
                Follow("ana", "me", FollowStatus.FOLLOWING, 2),
                Follow("ben", "me", FollowStatus.REQUESTED, 3),
                Follow("me", "ana", FollowStatus.FOLLOWING, 1),
                Follow("me", "cleo", FollowStatus.REQUESTED, 4),
            ),
        )
        assertEquals(listOf("ana"), people.followers.map { it.from })
        assertEquals(listOf("ana"), people.following.map { it.to })
        assertEquals(listOf("ben"), people.requests.map { it.from })
        assertEquals(listOf("cleo"), people.sent.map { it.to })
        assertTrue(people.followsMe("ana"))
        assertEquals(FollowState.FOLLOWING, followStateOf(people, "ana"))
        assertEquals(FollowState.REQUESTED, followStateOf(people, "cleo"))
        assertEquals(FollowState.NOT_FOLLOWING, followStateOf(people, "ben"))
    }
}

class FollowingTest {
    private val server = FakeFollowServer()
    private val accounts = FakeAccountRepository(signedIn = Account("me", "Ayan Mondal", "a@example.com"))
    private val settings = FakeSettingsRepository(UserSettings(displayName = "Ayan"))

    private fun following(scope: kotlinx.coroutines.CoroutineScope) = Following(server, accounts, settings, scope)

    @Test
    fun `following makes the user's card first, then asks or follows as the other card says`() = runTest {
        server.saveCard("ana", "Ana", approvesFollowers = true)
        server.saveCard("ben", "Ben", approvesFollowers = false)
        val f = following(backgroundScope)
        assertEquals(GroupResult.Ok(FollowStatus.REQUESTED), f.follow("ana"))
        assertEquals("Ayan", server.cards.getValue("me").name)
        assertEquals(GroupResult.Ok(FollowStatus.FOLLOWING), f.follow("ben"))
        // The card is written once per run while nothing in it changes.
        assertEquals(3, server.cardWrites)
        // Following again changes nothing.
        assertEquals(GroupResult.Ok(FollowStatus.REQUESTED), f.follow("ana"))
    }

    @Test
    fun `never oneself, and someone without a card can't be followed`() = runTest {
        val f = following(backgroundScope)
        assertEquals(GroupResult.Problem(GroupProblem.FAILED), f.follow("me"))
        assertEquals(GroupResult.Problem(GroupProblem.NO_SUCH_CODE), f.follow("old-app"))
    }

    @Test
    fun `a new name or Approve followers rewrites the card, with the same code`() = runTest {
        val f = following(backgroundScope)
        val first = (f.myCard() as GroupResult.Ok).value
        assertTrue(first.approvesFollowers)
        settings.setApproveFollowers(false)
        settings.setDisplayName("Ayan K")
        val second = (f.myCard() as GroupResult.Ok).value
        assertEquals(first.code, second.code)
        assertEquals("Ayan K", second.name)
        assertEquals(false, server.cards.getValue("me").approvesFollowers)
        assertEquals(GroupResult.Ok(second), f.findByCode(first.code))
        assertEquals(GroupResult.Problem(GroupProblem.NO_SUCH_CODE), f.findByCode("NOBODY"))
    }

    @Test
    fun `requests are accepted and declined, follows ended, and the lists follow`() = runTest {
        server.saveCard("ana", "Ana", true)
        server.saveCard("ben", "Ben", true)
        server.saveCard("me", "Ayan", true)
        server.follow("ana", "me")
        server.follow("ben", "me")
        val f = following(backgroundScope)
        f.accept("ana")
        f.removeFollower("ben")
        val people = (f.people.first { (it as? Live.Ready)?.value?.requests?.isEmpty() == true } as Live.Ready).value
        assertEquals(listOf("ana"), people.followers.map { it.from })
        f.removeFollower("ana")
        assertTrue(server.follows.value.isEmpty())
    }

    @Test
    fun `signed out there are no lists`() = runTest {
        val f = Following(server, FakeAccountRepository(), settings, backgroundScope)
        assertNull(f.people.first())
    }

    @Test
    fun `delete account takes every follow both ways, the numbers, the code and the card`() = runTest {
        server.saveCard("ana", "Ana", false)
        val f = following(backgroundScope)
        f.follow("ana")
        server.follow("ana", "me")
        server.publishNumbers("me", FollowNumbers(20261221, 60, 1, 20261226, 60))
        val code = server.cards.getValue("me").code
        assertEquals(GroupResult.Ok(Unit), f.deleteAll("me"))
        assertTrue(server.follows.value.isEmpty())
        assertNull(server.cards["me"])
        assertNull(server.codes[code])
        assertNull(server.numbers["me"])
        assertEquals("ana", server.cards.getValue("ana").uid)
    }
}
