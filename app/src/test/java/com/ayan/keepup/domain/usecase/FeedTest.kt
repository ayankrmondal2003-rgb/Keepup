package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.DayPart
import com.ayan.keepup.domain.model.Follow
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.feature.ranks.RanksTab
import com.ayan.keepup.feature.ranks.ranksTabShown
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeFeedLocal
import com.ayan.keepup.testing.FakeFeedServer
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.SilentLogger
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

private fun at(day: Int, hour: Int, minute: Int = 0): Long =
    ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, ZONE).toInstant().toEpochMilli()

private fun session(id: Long, start: Long, minutes: Int = 40, status: SessionStatus = SessionStatus.SAVED) = ProductivitySession(
    id = id,
    subject = "Study",
    startTimeMillis = start,
    endTimeMillis = start + minutes * 60_000L,
    status = status,
    creditedSeconds = minutes * 60L,
)

class FeedRulesTest {
    @Test
    fun `a session goes up once the part of the day it ended in is over`() {
        assertEquals(at(26, 21), FeedRules.releaseAt(at(26, 20, 40), ZONE))
        assertEquals(at(27, 0), FeedRules.releaseAt(at(26, 23, 30), ZONE))
        assertEquals(at(26, 5), FeedRules.releaseAt(at(26, 3), ZONE))
        assertEquals(at(26, 12), FeedRules.releaseAt(at(26, 11, 59), ZONE))
        // Ending exactly on a boundary belongs to the next part.
        assertEquals(at(26, 21), FeedRules.releaseAt(at(26, 17), ZONE))
    }

    @Test
    fun `which sessions are on the feed`() {
        val since = at(20, 9)
        val now = at(26, 22)
        val evening = session(1, at(26, 19))
        assertTrue(FeedRules.onFeed(evening, null, since, now, ZONE))
        assertFalse("sharing off", FeedRules.onFeed(evening, null, 0L, now, ZONE))
        assertFalse("kept back in the studio", FeedRules.onFeed(evening, false, since, now, ZONE))
        assertFalse("its part of the day isn't over", FeedRules.onFeed(session(2, at(26, 21)), null, since, now, ZONE))
        assertFalse("ended before sharing was on", FeedRules.onFeed(session(3, at(19, 9)), null, since, now, ZONE))
        assertTrue("…unless switched on in the studio", FeedRules.onFeed(session(3, at(19, 9)), true, since, now, ZONE))
        assertFalse("under a minute", FeedRules.onFeed(session(4, at(26, 9), minutes = 0), true, since, now, ZONE))
        assertFalse("waiting in the studio", FeedRules.onFeed(session(5, at(26, 9), status = SessionStatus.PENDING_REVIEW), true, since, now, ZONE))
        val old = session(6, ZonedDateTime.of(2026, 11, 26, 9, 0, 0, 0, ZONE).toInstant().toEpochMilli())
        assertFalse("older than 30 days", FeedRules.onFeed(old, true, since, now, ZONE))
        assertEquals(at(27, 0), FeedRules.nextRelease(listOf(evening, session(2, at(26, 21))), emptyMap(), since, now, ZONE))
    }

    @Test
    fun `a card holds the day and the part of the day, never a clock time`() {
        val card = FeedRules.card(session(1, at(26, 19, 37)), emptyList(), ZONE, "abc")
        assertEquals(20261226, card.day)
        assertEquals(DayPart.EVENING, card.part)
        assertEquals("Evening Study", card.title)
        assertEquals(2400L, card.focusSeconds)
        assertEquals(12, card.blocks.size)
        assertFalse(card.contentKey.contains("19"))
        assertEquals(DayPart.LATE_NIGHT, DayPart.ofHour(4))
        assertEquals(DayPart.NIGHT, DayPart.ofHour(23))
    }

    @Test
    fun `Ranks opens on My groups until the user follows someone, then on the last chip`() {
        assertEquals(RanksTab.GROUPS, ranksTabShown(null, null, followsSomeone = false))
        assertEquals(RanksTab.FRIENDS, ranksTabShown(null, null, followsSomeone = true))
        assertEquals(RanksTab.GLOBAL, ranksTabShown(null, "GLOBAL", followsSomeone = true))
        assertEquals(RanksTab.GROUPS, ranksTabShown("GROUPS", "FRIENDS", followsSomeone = true))
    }
}

class ShareSessionsTest {
    private val server = FakeFeedServer()
    private val local = FakeFeedLocal()
    private val share = ShareSessions(server, local, SilentLogger)
    private val since = at(20, 9)

    private suspend fun publish(history: List<ProductivitySession>, now: Long, choices: Map<Long, Boolean> = emptyMap(), name: String = "Ayan") =
        share.publish("me", name, since, history, choices, now, ZONE) { emptyList() }

    @Test
    fun `shares released sessions, then writes only what changed`() = runTest {
        val morning = session(1, at(26, 9))
        val evening = session(2, at(26, 20))
        assertEquals(GroupResult.Ok(1), publish(listOf(morning, evening), now = at(26, 20, 50)))
        assertEquals(1, server.headers["me"]!!.cards.size)
        assertEquals("Ayan", server.headers["me"]!!.name)

        // Nothing new: no read, no write.
        val reads = server.reads
        assertEquals(GroupResult.Ok(0), publish(listOf(morning, evening), now = at(26, 20, 55)))
        assertEquals(reads, server.reads)

        // The evening is over: its card goes up.
        assertEquals(GroupResult.Ok(1), publish(listOf(morning, evening), now = at(26, 21, 1)))
        assertEquals(2, server.cards["me"]!!.size)

        // A new title: that card again, same ID.
        val id = local.uploads["me"]!![1L]!!.cardId
        publish(listOf(morning.copy(title = "Chapter 7"), evening), now = at(26, 21, 5))
        assertEquals("Chapter 7", server.cards["me"]!![id]!!.title)
        assertEquals(2, server.cards["me"]!!.size)

        // Kept back in the studio, then discarded: both cards go.
        publish(listOf(morning.copy(title = "Chapter 7"), evening), now = at(26, 21, 6), choices = mapOf(1L to false))
        assertEquals(1, server.cards["me"]!!.size)
        publish(emptyList(), now = at(26, 21, 7), choices = mapOf(1L to false))
        assertTrue(server.cards["me"]!!.isEmpty())
        assertTrue(server.headers["me"]!!.cards.isEmpty())
    }

    @Test
    fun `turning sharing off deletes the feed`() = runTest {
        publish(listOf(session(1, at(26, 9))), now = at(26, 13))
        assertEquals(1, server.cards["me"]!!.size)
        share.publish("me", "Ayan", 0L, listOf(session(1, at(26, 9))), emptyMap(), at(26, 14), ZONE) { emptyList() }
        assertNull(server.headers["me"])
        assertTrue(local.uploads["me"].isNullOrEmpty())
    }

    @Test
    fun `with sharing never on, a run costs one read and no writes`() = runTest {
        repeat(3) { share.publish("me", "Ayan", 0L, listOf(session(1, at(26, 9))), emptyMap(), at(26, 14), ZONE) { emptyList() } }
        assertEquals(1, server.reads)
        assertEquals(0, server.writes)
        // A feed left by an earlier install (sharing off here) is still found and deleted.
        val leftOver = ShareSessions(server, FakeFeedLocal(), SilentLogger)
        leftOver.publish("me", "Ayan", since, listOf(session(9, at(25, 9))), emptyMap(), at(26, 13), ZONE) { emptyList() }
        ShareSessions(server, FakeFeedLocal(), SilentLogger).publish("me", "Ayan", 0L, emptyList(), emptyMap(), at(26, 14), ZONE) { emptyList() }
        assertNull(server.headers["me"])
    }

    @Test
    fun `cards from an earlier install are cleared on the first run`() = runTest {
        val other = ShareSessions(server, FakeFeedLocal(), SilentLogger)
        other.publish("me", "Ayan", since, listOf(session(9, at(25, 9))), emptyMap(), at(26, 13), ZONE) { emptyList() }
        assertEquals(1, server.cards["me"]!!.size)
        publish(listOf(session(1, at(26, 9))), now = at(26, 13))
        assertEquals(1, server.cards["me"]!!.size)
        assertEquals(local.uploads["me"]!![1L]!!.cardId, server.cards["me"]!!.keys.single())
    }

    @Test
    fun `nothing is published to an account being deleted`() = runTest {
        publish(listOf(session(1, at(26, 9))), now = at(26, 13))
        assertEquals(GroupResult.Ok(Unit), share.deleteAll("me"))
        assertNull(server.headers["me"])
        publish(listOf(session(1, at(26, 9))), now = at(26, 14))
        assertNull(server.headers["me"])
        share.reopen("me")
        publish(listOf(session(1, at(26, 9))), now = at(26, 15))
        assertEquals(1, server.cards["me"]!!.size)
    }
}

class FriendsFeedTest {
    private val server = FakeFeedServer()
    private val local = FakeFeedLocal()
    private val clock = FakeTimeSource(wallClockMs = at(26, 22))
    private val accounts = FakeAccountRepository(signedIn = Account("me", "Kim", "k@example.com"))
    private val feed = FriendsFeed(server, local, accounts, clock, SilentLogger)

    /** Ana's own phone publishing her sessions. */
    private val ana = ShareSessions(server, FakeFeedLocal(), SilentLogger)

    private fun people(vararg followed: String) =
        People("me", emptyList(), followed.map { Follow("me", it, FollowStatus.FOLLOWING) }, emptyList(), emptyList())

    private suspend fun anaShares(vararg sessions: ProductivitySession) {
        server.me = "ana"
        ana.publish("ana", "Ana", at(20, 9), sessions.toList(), emptyMap(), at(26, 22), ZONE) { emptyList() }
        server.me = "me"
    }

    @Test
    fun `reads new cards once, then only what changed`() = runTest {
        server.readers["ana"] = mutableSetOf("me")
        anaShares(session(1, at(26, 9)), session(2, at(26, 14)))
        feed.refresh(people("ana"))
        assertEquals(2, local.cardsOf("me", "ana").size)
        assertEquals(listOf("Ana", "Ana"), feed.cards.first().map { it.ownerName })

        // Within 5 minutes: nothing read.
        val reads = server.reads
        feed.refresh(people("ana"))
        assertEquals(reads, server.reads)

        // Later, nothing new: just the header and the kudos counts (S3: they change without the header).
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
        assertEquals(reads + 2, server.reads)

        // Ana keeps one back: it goes from the copy without reading any card.
        anaShares(session(1, at(26, 9)))
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
        assertEquals(1, local.cardsOf("me", "ana").size)
    }

    @Test
    fun `a removed follower, an unfollow or sharing off take everything away`() = runTest {
        server.readers["ana"] = mutableSetOf("me")
        anaShares(session(1, at(26, 9)))
        feed.refresh(people("ana"))
        assertEquals(1, local.cardsOf("me", "ana").size)

        server.readers["ana"] = mutableSetOf()
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
        assertTrue(local.cardsOf("me", "ana").isEmpty())

        server.readers["ana"] = mutableSetOf("me")
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
        assertEquals(1, local.cardsOf("me", "ana").size)
        feed.refresh(people())
        assertTrue(local.cardsOf("me", "ana").isEmpty())

        feed.refresh(people("ana"))
        server.me = "ana"
        ana.publish("ana", "Ana", 0L, emptyList(), emptyMap(), at(26, 23), ZONE) { emptyList() }
        server.me = "me"
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
        assertTrue(local.cardsOf("me", "ana").isEmpty())
    }

    @Test
    fun `offline keeps the copy and says so`() = runTest {
        server.readers["ana"] = mutableSetOf("me")
        anaShares(session(1, at(26, 9)))
        feed.refresh(people("ana"))
        server.offline = true
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
        assertEquals(1, local.cardsOf("me", "ana").size)
        assertTrue(feed.status.value.offline)
        server.offline = false
        feed.refresh(people("ana"))
        assertFalse(feed.status.value.offline)
    }
}
