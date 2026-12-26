package com.ayan.keepup.domain.usecase

import com.ayan.keepup.core.util.AppVisibility
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.FeedHeader
import com.ayan.keepup.domain.model.Follow
import com.ayan.keepup.domain.model.FollowStatus
import com.ayan.keepup.domain.model.GroupProblem
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.model.People
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.testing.FakeAccountRepository
import com.ayan.keepup.testing.FakeAlertNotifier
import com.ayan.keepup.testing.FakeFeedLocal
import com.ayan.keepup.testing.FakeFeedServer
import com.ayan.keepup.testing.FakeGroupMemory
import com.ayan.keepup.testing.FakeGroupServer
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeSettingsRepository
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.SilentLogger
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/*
 * Kudos (Tier 2 S3) on the in-memory Firestore (FakeFeedServer checks what firestore.rules checks).
 * Made-up people: Ana shares her sessions, the user (Kim, "me") and Leo follow her.
 */

private val ZONE: ZoneId = ZoneId.of("Asia/Kolkata")

private fun at(day: Int, hour: Int, minute: Int = 0): Long =
    ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, ZONE).toInstant().toEpochMilli()

private fun people(vararg followed: String) =
    People("me", emptyList(), followed.map { Follow("me", it, FollowStatus.FOLLOWING) }, emptyList(), emptyList())

/** Ana's phone and the friends' feed of the user's phone, on one in-memory server. */
private class World {
    val server = FakeFeedServer().apply { readers["ana"] = mutableSetOf("me", "leo") }
    val clock = FakeTimeSource(wallClockMs = at(26, 22)).also { c -> server.clock = { c.wallClockMs } }
    val anaSessions = FakeSessionRepository()
    val anaLocal = FakeFeedLocal()
    var ana = ShareSessions(server, anaLocal, SilentLogger)
    val myLocal = FakeFeedLocal()
    val me = FakeAccountRepository(signedIn = Account("me", "Kim", "k@example.com"))
    var feed = FriendsFeed(server, myLocal, me, clock, SilentLogger)
    val sessionIds = mutableListOf<Long>()

    suspend fun anaHas(vararg starts: Long) {
        starts.forEach { start ->
            sessionIds += anaSessions.createSession(
                ProductivitySession(subject = "Physics", startTimeMillis = start, endTimeMillis = start + 40 * 60_000L, status = SessionStatus.SAVED, creditedSeconds = 2_400L),
            )
        }
        anaPublishes()
    }

    suspend fun anaPublishes(since: Long = at(20, 9), choices: Map<Long, Boolean> = emptyMap()) = asAna {
        val history = sessionIds.mapNotNull { anaSessions.getSession(it) }
        ana.publish("ana", "Ana", since, history, choices, at(26, 22), ZONE) { emptyList() }
    }

    suspend fun <T> asAna(block: suspend () -> T): T = signedAs("ana", block)

    suspend fun <T> signedAs(uid: String, block: suspend () -> T): T {
        server.me = uid
        return try { block() } finally { server.me = "me" }
    }

    fun cardOf(sessionId: Long): String = anaLocal.uploads["ana"]!![sessionId]!!.cardId

    suspend fun myCard(sessionId: Long) = feed.cards.first().single { it.card.id == cardOf(sessionId) }

    suspend fun toggle(sessionId: Long): GroupResult<Unit> {
        val card = myCard(sessionId)
        return feed.toggleKudos("ana", card.card.id, card.kudos, card.kudosGiven) { "Kim" }
    }

    suspend fun later() {
        clock.wallClockMs += FeedRules.REFRESH_MS
        feed.refresh(people("ana"))
    }
}

class KudosGivingTest {
    @Test
    fun `giving and taking back change the card at once and the count on the server`() = runTest {
        val w = World()
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        val id = w.sessionIds[0]
        assertEquals(0, w.myCard(id).kudos)

        assertTrue(w.toggle(id) is GroupResult.Ok)
        assertEquals(1, w.server.countOf("ana", w.cardOf(id)))
        assertEquals(1 to true, w.myCard(id).let { it.kudos to it.kudosGiven })
        assertEquals("Kim", w.server.kudos["ana"]!![w.cardOf(id)]!!["me"]!!.name)

        assertTrue(w.toggle(id) is GroupResult.Ok)
        assertEquals(0, w.server.countOf("ana", w.cardOf(id)))
        assertEquals(0 to false, w.myCard(id).let { it.kudos to it.kudosGiven })

        assertTrue(w.toggle(id) is GroupResult.Ok)
        assertEquals(1, w.server.countOf("ana", w.cardOf(id)))
    }

    @Test
    fun `a refused or offline kudos goes back as it was`() = runTest {
        val w = World()
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        val id = w.sessionIds[0]

        w.server.offline = true
        assertEquals(GroupProblem.OFFLINE, (w.toggle(id) as GroupResult.Problem).problem)
        assertEquals(0 to false, w.myCard(id).let { it.kudos to it.kudosGiven })
        w.server.offline = false

        // Ana removed the user as a follower meanwhile.
        w.server.readers["ana"] = mutableSetOf("leo")
        assertEquals(GroupProblem.NOT_ALLOWED, (w.toggle(id) as GroupResult.Problem).problem)
        assertEquals(0 to false, w.myCard(id).let { it.kudos to it.kudosGiven })
        assertEquals(0, w.server.countOf("ana", w.cardOf(id)))
    }

    @Test
    fun `one kudos per person, and a reinstall finds the ones the user gave`() = runTest {
        val w = World()
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        val id = w.sessionIds[0]
        w.signedAs("leo") { w.server.giveKudos("ana", w.cardOf(id), "leo", "Leo") }
        w.toggle(id)
        // Twice from the same person: refused.
        assertTrue(w.server.giveKudos("ana", w.cardOf(id), "me", "Kim") is GroupResult.Problem)

        // Counts come with every refresh, even when the cards didn't change.
        w.later()
        assertEquals(2 to true, w.myCard(id).let { it.kudos to it.kudosGiven })

        // A new phone (empty copy): the server's list says which ones the user gave.
        val fresh = FakeFeedLocal()
        w.feed = FriendsFeed(w.server, fresh, w.me, w.clock, SilentLogger)
        w.feed.refresh(people("ana"))
        assertEquals(2 to true, w.myCard(id).let { it.kudos to it.kudosGiven })
    }
}

class KudosRemovalTest {
    @Test
    fun `taking a session off the feed or turning sharing off takes its kudos away`() = runTest {
        val w = World()
        w.anaHas(at(26, 9), at(26, 14))
        w.feed.refresh(people("ana"))
        val (one, two) = w.sessionIds
        val cardTwo = w.cardOf(two)
        w.toggle(one)
        w.toggle(two)

        // Hidden in the studio.
        w.anaPublishes(choices = mapOf(two to false))
        assertEquals(mapOf(w.cardOf(one) to 1), w.server.tally["ana"]!!.toMap())
        assertTrue(w.server.kudos["ana"]?.get(cardTwo).isNullOrEmpty())

        // Sharing off: everything.
        w.anaPublishes(since = 0L)
        assertTrue(w.server.tally["ana"].isNullOrEmpty())
        assertTrue(w.server.kudos["ana"].isNullOrEmpty())
        w.later()
        assertTrue(w.feed.cards.first().isEmpty())
    }

    @Test
    fun `Delete account takes back every kudos the user gave`() = runTest {
        val w = World()
        w.anaHas(at(26, 9), at(26, 14))
        w.feed.refresh(people("ana"))
        w.sessionIds.forEach { w.toggle(it) }
        w.signedAs("leo") { w.server.giveKudos("ana", w.cardOf(w.sessionIds[0]), "leo", "Leo") }

        assertEquals(GroupResult.Ok(2), w.feed.takeBackAll("me"))
        assertEquals(1, w.server.countOf("ana", w.cardOf(w.sessionIds[0])))
        assertEquals(0, w.server.countOf("ana", w.cardOf(w.sessionIds[1])))
        assertEquals(listOf("leo"), w.server.kudos["ana"]!![w.cardOf(w.sessionIds[0])]!!.keys.toList())
    }
}

class KudosWithVersion070Test {
    @Test
    fun `a phone on 0_7_0 rewriting the header keeps every count`() = runTest {
        val w = World()
        w.anaHas(at(26, 9), at(26, 14))
        w.feed.refresh(people("ana"))
        w.sessionIds.forEach { w.toggle(it) }
        val counts = w.server.tally["ana"]!!.toMap()

        // 0.7.0's publish: the whole header (name, rev, cards) in a transaction, nothing about kudos.
        val header = w.server.headers["ana"]!!
        val cards = w.server.cards["ana"]!!.values.toList()
        w.asAna { w.server.publish("ana", "Ana B", cards, cards.map { it.id }.toSet()) }
        assertEquals(counts, w.server.tally["ana"]!!.toMap())
        assertTrue(w.server.headers["ana"]!!.rev > header.rev)

        // Friends still read the cards and the counts.
        w.later()
        assertEquals(listOf(1, 1), w.feed.cards.first().map { it.kudos })
        assertEquals("Ana B", w.feed.cards.first().first().ownerName)
    }

    @Test
    fun `kudos on a card 0_7_0 hid are cleared once that phone updates`() = runTest {
        val w = World()
        w.anaHas(at(26, 9), at(26, 14))
        w.feed.refresh(people("ana"))
        w.sessionIds.forEach { w.toggle(it) }
        val (one, two) = w.sessionIds
        val cardTwo = w.cardOf(two)

        // On 0.7.0, Ana hid session two: its card leaves the header, its kudos and count stay behind.
        val old = w.server.headers["ana"]!!
        w.server.headers["ana"] = FeedHeader(old.name, old.rev + 1, old.cards - cardTwo)
        w.server.cards["ana"]!!.remove(cardTwo)
        w.anaLocal.saveUploads("ana", emptyList(), listOf(two))
        w.anaLocal.setChoice(two, false)
        assertEquals(1, w.server.countOf("ana", cardTwo))

        // Friends never show it: it isn't on the header.
        w.later()
        assertEquals(listOf(w.cardOf(one)), w.feed.cards.first().map { it.card.id })

        // Updated to this version: the first publish of a run clears what was left.
        w.ana = ShareSessions(w.server, w.anaLocal, SilentLogger)
        w.anaPublishes(choices = mapOf(two to false))
        assertFalse(w.server.tally["ana"]!!.containsKey(cardTwo))
        assertTrue(w.server.kudos["ana"]?.get(cardTwo).isNullOrEmpty())
        assertEquals(1, w.server.countOf("ana", w.cardOf(one)))
    }

    @Test
    fun `0_7_0 turning sharing off leaves kudos behind that the next version's sharing off clears`() = runTest {
        val w = World()
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        w.toggle(w.sessionIds[0])
        w.server.deleteFeedLikeVersion070("ana")
        assertEquals(1, w.server.countOf("ana", w.cardOf(w.sessionIds[0])))
        // Friends drop the cards (no header).
        w.later()
        assertTrue(w.feed.cards.first().isEmpty())
        // Shared again on this version: the left-over card is cleared at the first publish.
        w.ana = ShareSessions(w.server, w.anaLocal, SilentLogger)
        w.anaPublishes()
        assertTrue(w.server.tally["ana"]!!.keys.all { it in w.server.headers["ana"]!!.cards.keys })
    }
}

class KudosAlertsTest {
    private val w = World()
    private val memory = FakeGroupMemory()
    private val marks = KudosMarksStore(memory)
    private val alerts = KudosAlerts(w.server, w.anaLocal, w.anaSessions, marks, w.clock, SilentLogger)
    private val ana = FakeAccountRepository(signedIn = Account("ana", "Ana", "a@example.com"))
    private val author = AuthorKudos(w.server, w.anaLocal, ana, marks)

    private suspend fun check() = w.asAna { alerts.check("ana", ZONE) }!!

    @Test
    fun `the first check announces only the last day's kudos`() = runTest {
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        w.clock.wallClockMs = at(24, 22)
        w.signedAs("leo") { w.server.giveKudos("ana", w.cardOf(w.sessionIds[0]), "leo", "Leo") }
        w.clock.wallClockMs = at(26, 22)
        w.toggle(w.sessionIds[0])
        assertEquals(listOf("Kim"), check().single().names)
        assertTrue(check().isEmpty())
    }

    @Test
    fun `new kudos become one alert per session, newest name first, and never twice`() = runTest {
        w.anaHas(at(26, 9), at(26, 14))
        w.feed.refresh(people("ana"))
        w.toggle(w.sessionIds[0])
        assertEquals(listOf("Kim"), check().single().names)

        w.signedAs("leo") { w.server.giveKudos("ana", w.cardOf(w.sessionIds[0]), "leo", "Leo") }
        w.toggle(w.sessionIds[1])
        val found = check().sortedBy { it.groupId }
        assertEquals(2, found.size)
        assertTrue(found.all { it.kind == AlertKind.KUDOS })
        assertEquals(w.sessionIds[0].toString(), found[0].groupId)
        assertEquals("Morning Physics", found[0].groupName)
        assertEquals(listOf("Leo"), found[0].names)
        assertEquals(listOf("Kim"), found[1].names)
        assertTrue(check().isEmpty())

        // Taken back and given again: only the new kudos counts.
        w.toggle(w.sessionIds[1])
        assertTrue(check().isEmpty())
        w.signedAs("leo") { w.server.giveKudos("ana", w.cardOf(w.sessionIds[1]), "leo", "Leo") }
        assertEquals(listOf("Leo"), check().single().names)
    }

    @Test
    fun `kudos seen in the studio are not announced again`() = runTest {
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        w.toggle(w.sessionIds[0])
        val seen = w.asAna { author.people(w.sessionIds[0]) }!!
        assertEquals(listOf("Kim"), seen.map { it.name })
        assertTrue(check().isEmpty())
    }

    @Test
    fun `the background check announces kudos while sharing, outside quiet hours`() = runTest {
        val settings = FakeSettingsRepository(UserSettings(displayName = "Ana", shareSessionsSince = at(20, 9), alertChannels = setOf(AlertChannel.KUDOS)))
        val notifier = FakeAlertNotifier()
        val groups = FakeGroupServer()
        val check = GroupAlertCheck(groups, ana, settings, memory, w.clock)
        val background = BackgroundAlerts(check, alerts, memory, groups, ana, settings, notifier, AppVisibility(), w.clock)
        w.anaHas(at(26, 9))
        w.feed.refresh(people("ana"))
        settings.setQuietHours(QuietHours(on = false))
        assertEquals("kudos: 0 new", w.asAna { background.run(ZONE) })

        w.toggle(w.sessionIds[0])
        w.signedAs("leo") { w.server.giveKudos("ana", w.cardOf(w.sessionIds[0]), "leo", "Leo") }
        // 22:00 is in the default quiet hours (10 pm to 7 am): it waits for the first check after them.
        settings.setQuietHours(QuietHours())
        assertEquals("quiet hours", w.asAna { background.run(ZONE) })
        settings.setQuietHours(QuietHours(on = false))
        assertEquals("kudos: 1 new", w.asAna { background.run(ZONE) })
        val shown = notifier.shade.values.single()
        assertEquals(listOf("Leo", "Kim"), shown.names)
        assertEquals("Leo and Kim gave you kudos", AlertTexts.title(shown))
        assertEquals("On Morning Physics", AlertTexts.body(shown))

        // Kudos switched off in Settings: the check does nothing.
        settings.setAlertChannel(AlertChannel.KUDOS, false)
        assertEquals("every kind is off", w.asAna { background.run(ZONE) })
    }
}
