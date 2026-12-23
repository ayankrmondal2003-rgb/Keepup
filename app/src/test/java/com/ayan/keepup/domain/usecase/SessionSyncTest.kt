package com.ayan.keepup.domain.usecase

import com.ayan.keepup.data.sync.DayDocumentMapper
import com.ayan.keepup.domain.model.DayDocument
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.SessionStatus
import com.ayan.keepup.domain.model.SyncPhase
import com.ayan.keepup.domain.model.SyncProblem
import com.ayan.keepup.domain.model.SyncRecord
import com.ayan.keepup.domain.model.SyncRefusal
import com.ayan.keepup.domain.model.SyncStatus
import com.ayan.keepup.domain.model.SyncedEntry
import com.ayan.keepup.feature.signin.syncStatusText
import com.ayan.keepup.testing.FakeDayServer
import com.ayan.keepup.testing.FakeSessionRepository
import com.ayan.keepup.testing.FakeSyncRecordRepository
import com.ayan.keepup.testing.FakeTimeSource
import com.ayan.keepup.testing.SilentLogger
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val IST: ZoneId = ZoneId.of("Asia/Kolkata")

private fun at(day: Int, hour: Int, minute: Int = 0, month: Int = 12): Long =
    ZonedDateTime.of(2026, month, day, hour, minute, 0, 0, IST).toInstant().toEpochMilli()

/** Dec 23 2026, noon in India. */
private val NOW = at(23, 12)

private fun entry(start: Long, minutes: Int, credited: Long = minutes * 60L, category: String = "Study") =
    SyncedEntry(start = start, end = start + minutes * 60_000L, credited = credited, category = category, tzMinutes = 330)

private fun session(
    start: Long,
    minutes: Int,
    credited: Long = minutes * 60L,
    subject: String = "Study",
    status: SessionStatus = SessionStatus.SAVED,
) = ProductivitySession(
    subject = subject,
    startTimeMillis = start,
    endTimeMillis = start + minutes * 60_000L,
    status = status,
    creditedSeconds = credited,
)

class SyncedEntryTest {
    @Test
    fun `a session belongs to the day it started on, in the phone's time zone then`() {
        val lateNight = at(13, 23, 10) // 5:40 pm UTC
        assertEquals(20261213, entry(lateNight, 30).day)
        val earlyMorning = at(13, 2) // still Dec 12 in UTC
        assertEquals(20261213, entry(earlyMorning, 30).day)
        assertEquals(20261212, entry(earlyMorning, 30).copy(tzMinutes = 0).day)
        assertEquals(earlyMorning.toString(), entry(earlyMorning, 30).key)
    }
}

class DayRulesTest {
    @Test
    fun `the first session makes the day`() {
        val e = entry(at(13, 9), 90)
        val write = DayRules.add(DayDocument(), e, NOW) as DayChange.Write
        assertEquals(DayDocument(5400, 1, e.end, mapOf(e.key to e), e.key), write.document)
    }

    @Test
    fun `a later session raises the total by exactly its focus time`() {
        val first = entry(at(13, 9), 90)
        val second = entry(at(13, 14), 60, credited = 3000)
        val day = (DayRules.add(DayDocument(), first, NOW) as DayChange.Write).document
        val after = (DayRules.add(day, second, NOW) as DayChange.Write).document
        assertEquals(5400L + 3000, after.totalSeconds)
        assertEquals(2, after.sessionCount)
        assertEquals(second.end, after.lastEnd)
        assertEquals(second.key, after.changed)
    }

    @Test
    fun `a session starting before the day's last end is refused`() {
        val first = entry(at(13, 9), 90)
        val day = (DayRules.add(DayDocument(), first, NOW) as DayChange.Write).document
        assertEquals(DayChange.Refused(SyncRefusal.OVERLAPS), DayRules.add(day, entry(at(13, 10), 30), NOW))
        // Right at the end is fine.
        assertTrue(DayRules.add(day, entry(first.end, 30), NOW) is DayChange.Write)
    }

    @Test
    fun `a day never passes 24 hours`() {
        val day = DayDocument(totalSeconds = 23 * 3600L, sessionCount = 3, lastEnd = at(13, 8))
        assertEquals(DayChange.Refused(SyncRefusal.OVER_A_DAY), DayRules.add(day, entry(at(13, 9), 61), NOW))
        assertTrue(DayRules.add(day, entry(at(13, 9), 60), NOW) is DayChange.Write)
    }

    @Test
    fun `sessions that make no sense are refused`() {
        val start = at(13, 9)
        listOf(
            entry(start, 30, credited = 30 * 60 + 61), // more focus than time
            entry(start, 30).copy(end = start), // ends as it starts
            entry(NOW, 30), // ends 30 min from now
            entry(at(1, 9, month = 1).minus(366L * 24 * 3600 * 1000 * 3), 30), // before 2024
            entry(start, 30).copy(tzMinutes = 900),
            entry(start, 30).copy(category = ""),
            entry(start, 30).copy(category = "x".repeat(41)),
        ).forEach { assertEquals(it.toString(), DayChange.Refused(SyncRefusal.NOT_VALID), DayRules.add(DayDocument(), it, NOW)) }
        // A minute's leeway for focus time against the wall clock, ten for a clock running ahead.
        assertTrue(DayRules.add(DayDocument(), entry(start, 30, credited = 30 * 60 + 60), NOW) is DayChange.Write)
        assertTrue(DayRules.add(DayDocument(), entry(NOW - 25 * 60_000, 30), NOW) is DayChange.Write)
    }

    @Test
    fun `adding a session that is already there changes nothing, or only its category`() {
        val e = entry(at(13, 9), 90)
        val day = (DayRules.add(DayDocument(), e, NOW) as DayChange.Write).document
        assertEquals(DayChange.NothingToDo, DayRules.add(day, e, NOW))
        val renamed = (DayRules.add(day, e.copy(category = "Reading"), NOW) as DayChange.Write).document
        assertEquals("Reading", renamed.sessions.getValue(e.key).category)
        assertEquals(day.totalSeconds, renamed.totalSeconds)
        assertEquals(day.sessionCount, renamed.sessionCount)
    }

    @Test
    fun `removing a session lowers the total and keeps the last end`() {
        val first = entry(at(13, 9), 90)
        val second = entry(at(13, 14), 60)
        var day = (DayRules.add(DayDocument(), first, NOW) as DayChange.Write).document
        day = (DayRules.add(day, second, NOW) as DayChange.Write).document
        val after = (DayRules.remove(day, second.key) as DayChange.Write).document
        assertEquals(5400L, after.totalSeconds)
        assertEquals(1, after.sessionCount)
        assertEquals(second.end, after.lastEnd)
        assertEquals(setOf(first.key), after.sessions.keys)
        assertEquals(DayChange.NothingToDo, DayRules.remove(after, second.key))
    }

    @Test
    fun `changing the category of a session the day doesn't hold says it's missing`() {
        assertEquals(DayChange.Missing, DayRules.recategorize(DayDocument(), "123", "Reading"))
    }
}

class SyncPlannerTest {
    @Test
    fun `only kept sessions with focus time sync`() {
        val kept = session(at(13, 9), 30)
        val list = listOf(
            kept,
            session(at(13, 10), 30, status = SessionStatus.INTERRUPTED),
            session(at(13, 11), 30, status = SessionStatus.PENDING_REVIEW),
            session(at(13, 12), 30, status = SessionStatus.ACTIVE).copy(endTimeMillis = null),
            session(at(13, 13), 30, credited = 0),
        )
        val adds = SyncPlanner.plan(list, emptyList(), IST).map { (it as SyncOp.Add).entry.start }
        assertEquals(listOf(at(13, 9), at(13, 10)), adds)
    }

    @Test
    fun `categories are tidied and never empty`() {
        assertEquals("Deep work", SyncPlanner.syncCategory("  Deep \n work "))
        assertEquals("Other", SyncPlanner.syncCategory("   "))
        assertEquals(40, SyncPlanner.syncCategory("a".repeat(60)).length)
    }

    @Test
    fun `discards go first, then category changes, then new sessions oldest first`() {
        val stays = session(at(13, 9), 30, subject = "Reading")
        val newer = session(at(14, 9), 30)
        val older = session(at(12, 9), 30)
        val records = listOf(
            SyncRecord(stays.startTimeMillis.toString(), 20261213, "Study", 1800),
            SyncRecord(at(11, 9).toString(), 20261211, "Study", 1800), // discarded on the phone
        )
        val ops = SyncPlanner.plan(listOf(newer, stays, older), records, IST)
        assertEquals(
            listOf("Remove ${at(11, 9)}", "Recategorize ${at(13, 9)}", "Add ${at(12, 9)}", "Add ${at(14, 9)}"),
            ops.map { "${it.javaClass.simpleName} ${it.key}" },
        )
    }

    @Test
    fun `refused sessions are left alone, and forgotten once discarded`() {
        val refused = session(at(13, 9), 30, subject = "Reading")
        val record = SyncRecord(refused.startTimeMillis.toString(), 20261213, "Study", 1800, refused = SyncRefusal.OVERLAPS)
        assertEquals(emptyList<SyncOp>(), SyncPlanner.plan(listOf(refused), listOf(record), IST))
        assertEquals(listOf(SyncOp.Forget(record)), SyncPlanner.plan(emptyList(), listOf(record), IST))
    }
}

class SyncSessionsTest {
    private val phone = FakeSessionRepository()
    private val records = FakeSyncRecordRepository()
    private val server = FakeDayServer()
    private val sync = SyncSessions(phone, records, server, FakeTimeSource(wallClockMs = NOW), SilentLogger)

    @Test
    fun `the first sign-in uploads every kept session, day by day`() = runTest {
        phone.createSession(session(at(13, 9), 90))
        phone.createSession(session(at(13, 14), 60, subject = "physics"))
        phone.createSession(session(at(20, 23, 30), 120, credited = 6000, status = SessionStatus.INTERRUPTED))

        assertEquals(SyncRun(null), sync.run("me", IST))

        assertEquals(5400L + 3600, server.day("me", 20261213).totalSeconds)
        assertEquals("physics", server.day("me", 20261213).sessions.getValue(at(13, 14).toString()).category)
        assertEquals(6000L, server.day("me", 20261220).totalSeconds) // runs past midnight, counted on its start day
        assertEquals(SyncStatus(SyncPhase.UP_TO_DATE, pending = 0, synced = 3), sync.status.value)

        // Nothing changed: no more writes.
        val writes = server.writes
        sync.run("me", IST)
        assertEquals(writes, server.writes)
    }

    @Test
    fun `a new category and a discard follow`() = runTest {
        val a = phone.createSession(session(at(13, 9), 90))
        val b = phone.createSession(session(at(13, 14), 60))
        sync.run("me", IST)

        phone.updateSession(phone.getSession(a)!!.copy(subject = "Reading"))
        phone.deleteSession(b)
        sync.run("me", IST)

        val day = server.day("me", 20261213)
        assertEquals(5400L, day.totalSeconds)
        assertEquals(1, day.sessionCount)
        assertEquals("Reading", day.sessions.getValue(at(13, 9).toString()).category)
        assertEquals(listOf("Reading"), records.records("me").map { it.category })
    }

    @Test
    fun `offline it stops, keeps the order and finishes later`() = runTest {
        phone.createSession(session(at(13, 9), 90))
        phone.createSession(session(at(13, 14), 60))
        server.down = SyncProblem.OFFLINE

        assertEquals(SyncRun(SyncProblem.OFFLINE), sync.run("me", IST))
        assertEquals(SyncStatus(SyncPhase.WAITING, pending = 2, problem = SyncProblem.OFFLINE), sync.status.value)
        assertTrue(records.records("me").isEmpty())

        server.down = null
        assertEquals(SyncRun(null), sync.run("me", IST))
        assertEquals(2, server.day("me", 20261213).sessionCount)
    }

    @Test
    fun `a session the day can't take is marked refused and never retried`() = runTest {
        // Another phone on the same account already sent a session that runs until 11.
        server.days["me" to 20261213] = DayDocument(3600, 1, at(13, 11), mapOf("1" to entry(at(13, 10), 60)), "1")
        val overlapping = phone.createSession(session(at(13, 10, 30), 60))

        sync.run("me", IST)
        assertEquals(SyncRefusal.OVERLAPS, records.records("me").single().refused)
        assertEquals(SyncStatus(SyncPhase.UP_TO_DATE, synced = 0, refused = 1), sync.status.value)
        val writes = server.writes
        sync.run("me", IST)
        assertEquals(writes, server.writes)

        phone.deleteSession(overlapping)
        sync.run("me", IST)
        assertTrue(records.records("me").isEmpty())
    }

    @Test
    fun `a session gone from the server is uploaded again`() = runTest {
        val a = phone.createSession(session(at(13, 9), 90))
        sync.run("me", IST)
        server.days.clear() // deleted in the console
        phone.updateSession(phone.getSession(a)!!.copy(subject = "Reading"))

        assertEquals(SyncRun(null, again = true), sync.run("me", IST))
        sync.run("me", IST)
        assertEquals("Reading", server.day("me", 20261213).sessions.getValue(at(13, 9).toString()).category)
    }

    @Test
    fun `another account signing in on this phone gets the sessions too`() = runTest {
        phone.createSession(session(at(13, 9), 90))
        sync.run("me", IST)
        sync.run("someone else", IST)
        assertEquals(5400L, server.day("someone else", 20261213).totalSeconds)
    }

    @Test
    fun `without a Firebase project it says so and does nothing`() {
        val none = SyncSessions(phone, records, FakeDayServer(available = false), FakeTimeSource(), SilentLogger)
        assertFalse(none.available)
        assertEquals(SyncPhase.NOT_AVAILABLE, none.status.value.phase)
    }
}

class DayDocumentMapperTest {
    @Test
    fun `a day is written with whole numbers and read back the same`() {
        val e = entry(at(13, 9), 90, category = "physics")
        val day = DayDocument(5400, 1, e.end, mapOf(e.key to e), e.key)
        val written = DayDocumentMapper.write(day)
        assertEquals(setOf("totalSeconds", "sessionCount", "lastEnd", "changed", "sessions"), written.keys)
        @Suppress("UNCHECKED_CAST")
        val fields = (written["sessions"] as Map<String, Map<String, Any>>).getValue(e.key)
        assertEquals(setOf("start", "end", "credited", "category", "tz"), fields.keys)
        assertTrue(fields.values.filter { it !is String }.all { it is Long })
        assertEquals(day, DayDocumentMapper.read(written))
    }
}

class SyncStatusTextTest {
    @Test
    fun `the sync line in Settings`() {
        assertNull(syncStatusText(SyncStatus(SyncPhase.SIGNED_OUT)))
        assertNull(syncStatusText(SyncStatus(SyncPhase.NOT_AVAILABLE)))
        assertEquals("Syncing 3 sessions…", syncStatusText(SyncStatus(SyncPhase.SYNCING, pending = 3)))
        assertEquals("5 sessions synced · up to date", syncStatusText(SyncStatus(SyncPhase.UP_TO_DATE, synced = 5)))
        assertEquals("1 session synced · up to date", syncStatusText(SyncStatus(SyncPhase.UP_TO_DATE, synced = 1)))
        assertEquals("No sessions to sync yet", syncStatusText(SyncStatus(SyncPhase.UP_TO_DATE)))
        assertEquals(
            "2 sessions waiting for a connection",
            syncStatusText(SyncStatus(SyncPhase.WAITING, pending = 2, problem = SyncProblem.OFFLINE)),
        )
        assertEquals(
            "1 session not synced yet · Stoic will try again",
            syncStatusText(SyncStatus(SyncPhase.WAITING, pending = 1, problem = SyncProblem.NO_DATABASE)),
        )
        assertEquals(
            "4 sessions synced · up to date. 1 session can't sync: it overlaps another one or its day would pass 24 hours",
            syncStatusText(SyncStatus(SyncPhase.UP_TO_DATE, synced = 4, refused = 1)),
        )
    }
}
