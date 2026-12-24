package com.ayan.keepup.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.ayan.keepup.data.account.awaitResult
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.launch

/**
 * Debug builds only (Part C step 14): checks the published Firestore rules from the phone, as the
 * signed-in user. Results go to logcat, tag KeepupSyncProbe; nothing personal is logged.
 *
 *   adb shell am start -n com.ayan.keepup/.debug.SyncRulesProbeActivity --es mode dump
 *     lists the account's day documents: day, total, session count, each session's focus time and category.
 *   adb shell am start -n com.ayan.keepup/.debug.SyncRulesProbeActivity --es mode probe --es day 20261223
 *     sends writes the rules must refuse: new days (a 2025 day that must not exist yet) and changes to
 *     the existing day [day] (it must hold at least one session). Every line should say "denied (ok)".
 *     A write that goes through ("ALLOWED") is a rules bug, and that document then needs fixing by hand.
 *
 *   adb shell am start -n com.ayan.keepup/.debug.SyncRulesProbeActivity --es mode groups
 *     lists the user's study groups (Part C step 15a): id, member count, member lines, the user's own
 *     week numbers. No names.
 *   adb shell am start -n com.ayan.keepup/.debug.SyncRulesProbeActivity --es mode groupprobe --es group <id>
 *     with [group] a group the user is in: reads that must work, then writes the group rules must
 *     refuse (another user's line, counts that don't add up, codes, lists…), all "denied (ok)"; then
 *     step 15b (run as the group's only member): goal, focusing and note lists allowed (4), bad goals,
 *     heartbeats, today's totals and notes refused (12); step 16: the goal's "reached" mark, a new goal
 *     clearing it and the new-notes query allowed (3), bad marks refused (5); goal and focusing are put back.
 *
 * Valid writes are checked by the real app (sync; making, joining and leaving groups).
 */
class SyncRulesProbeActivity : ComponentActivity() {

    private val db by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            Log.i(TAG, "not signed in")
            finish()
            return
        }
        val mode = intent.getStringExtra("mode") ?: "dump"
        val day = intent.getStringExtra("day")
        lifecycleScope.launch {
            try {
                when (mode) {
                    "probe" -> probe(uid, day ?: error("--es day yyyymmdd is needed"))
                    "groups" -> dumpGroups(uid)
                    "groupprobe" -> probeGroups(uid, intent.getStringExtra("group") ?: error("--es group <id> is needed"))
                    else -> dump(uid)
                }
            } catch (e: Exception) {
                Log.w(TAG, "probe failed", e)
            }
            Log.i(TAG, "done")
            finish()
        }
    }

    private fun days(uid: String) = db.collection("stats").document(uid).collection("days")

    private suspend fun dump(uid: String) {
        val docs = days(uid).get().awaitResult().documents
        Log.i(TAG, "${docs.size} day documents")
        for (doc in docs) {
            @Suppress("UNCHECKED_CAST")
            val sessions = (doc.get("sessions") as? Map<String, Map<String, Any>>).orEmpty()
            val list = sessions.entries.sortedBy { it.key }.joinToString { (key, s) ->
                "${s["credited"]}s ${s["category"]}" + if (key != s["start"].toString()) " (KEY MISMATCH)" else ""
            }
            Log.i(TAG, "${doc.id}: total ${doc.getLong("totalSeconds")}s, ${doc.getLong("sessionCount")} sessions: $list")
        }
    }

    private suspend fun probe(uid: String, day: String) {
        // New days: a day in 2025 that has no document yet.
        val newDay = "20250102"
        check(!days(uid).document(newDay).get().awaitResult().exists()) { "$newDay already exists: pick another" }
        val start = LocalDateTime.of(2025, 1, 2, 10, 0).toEpochSecond(ZoneOffset.ofHoursMinutes(5, 30)) * 1000
        val good = session(start, 30 * 60_000L, 1800)
        fun dayOf(vararg sessions: Map<String, Any>, total: Long = sessions.sumOf { it["credited"] as Long }) = mapOf(
            "totalSeconds" to total,
            "sessionCount" to sessions.size.toLong(),
            "lastEnd" to sessions.maxOf { it["end"] as Long },
            "changed" to sessions.last()["start"].toString(),
            "sessions" to sessions.associateBy { it["start"].toString() },
        )
        val mine = days(uid).document(newDay)
        expectDenied("new day: total doesn't match", mine, dayOf(good, total = 1801))
        expectDenied("new day: key isn't the start", mine, dayOf(good) + ("sessions" to mapOf("${start + 1}" to good)) + ("changed" to "${start + 1}"))
        val tooMuch = session(start, 30 * 60_000L, 1861)
        expectDenied("new day: more focus than time", mine, dayOf(tooMuch))
        expectDenied("new day: wrong day", days(uid).document("20250103"), dayOf(good))
        expectDenied("new day: extra field", mine, dayOf(good) + ("name" to "x"))
        expectDenied("new day: someone else's account", db.collection("stats").document("not-$uid").collection("days").document(newDay), dayOf(good))
        val longOne = session(start, 25 * 3_600_000L, 90_000)
        expectDenied("new day: over 24 hours", mine, dayOf(longOne))
        val second = session(start + 3_600_000L, 30 * 60_000L, 1800)
        expectDenied("new day: two sessions at once", mine, dayOf(good, second))
        val old = LocalDateTime.of(2023, 1, 2, 10, 0).toEpochSecond(ZoneOffset.ofHoursMinutes(5, 30)) * 1000
        expectDenied("new day: before 2024", days(uid).document("20230102"), dayOf(session(old, 30 * 60_000L, 1800)))
        val soon = System.currentTimeMillis() + 3_600_000L
        val soonDay = LocalDateTime.ofEpochSecond(soon / 1000, 0, ZoneOffset.ofHoursMinutes(5, 30)).toLocalDate()
        expectDenied(
            "new day: ends in the future",
            days(uid).document("%04d%02d%02d".format(soonDay.year, soonDay.monthValue, soonDay.dayOfMonth)),
            dayOf(session(soon, 30 * 60_000L, 1800)),
        )

        // Changes to an existing day.
        val ref = days(uid).document(day)
        val snapshot = ref.get().awaitResult()
        check(snapshot.exists()) { "day $day has no document" }
        Log.i(TAG, "reading my own day: allowed (ok)")
        val data: Map<String, Any> = snapshot.data!!
        @Suppress("UNCHECKED_CAST")
        val sessions = data["sessions"] as Map<String, Map<String, Any>>
        val total = data["totalSeconds"] as Long
        val count = data["sessionCount"] as Long
        val lastEnd = data["lastEnd"] as Long
        val (someKey, someSession) = sessions.entries.first()

        val overlapping = session(lastEnd - 60_000L, 60_000L, 60)
        expectDenied("existing day: overlapping session", ref, added(data, overlapping, total + 60, count + 1))
        val after = session(lastEnd + 1_000L, 60_000L, 60)
        expectDenied("existing day: total not raised by the new focus", ref, added(data, after, total, count + 1))
        expectDenied("existing day: new session, 'changed' names another", ref, added(data, after, total + 60, count + 1) + ("changed" to someKey))
        expectDenied("existing day: total changed alone", ref, data + ("totalSeconds" to total + 100) + ("changed" to someKey))
        expectDenied(
            "existing day: removed, total kept",
            ref,
            data + ("sessions" to sessions - someKey) + ("sessionCount" to count - 1) + ("changed" to someKey),
        )
        val boosted = someSession + ("category" to "Other") + ("credited" to (someSession["credited"] as Long) + 10)
        expectDenied(
            "existing day: new category and more focus",
            ref,
            data + ("sessions" to sessions + (someKey to boosted)) + ("totalSeconds" to total + 10) + ("changed" to someKey),
        )
        // Not our own day: since step 18 the owner may delete their days (Delete account), so trying
        // it here would really delete one. Someone else's must still be refused.
        outcome("someone else's day: delete") { db.collection("stats").document("not-$uid").collection("days").document(day).delete().awaitResult() }
        outcome("someone else's day: read") { db.collection("stats").document("not-$uid").collection("days").document(day).get().awaitResult() }
    }

    private suspend fun dumpGroups(uid: String) {
        val mine = db.collection("users").document(uid).collection("groups").get().awaitResult().documents
        Log.i(TAG, "${mine.size} groups")
        for (entry in mine) {
            val group = db.collection("groups").document(entry.id).get().awaitResult()
            val lines = group.reference.collection("members").get().awaitResult().documents
            val me = lines.firstOrNull { it.id == uid }
            Log.i(
                TAG,
                "${entry.id}: memberCount ${group.getLong("memberCount")}, ${lines.size} member lines, " +
                    "my line week ${me?.getLong("weekStart")} ${me?.getLong("weekSeconds")}s, " +
                    "today ${me?.getLong("todayDate")} ${me?.getLong("todaySeconds")}s, " +
                    "focusing ${if (me?.getTimestamp("focusingSince") == null) "no" else "yes"}, " +
                    "last beat ${me?.getTimestamp("beatAt")?.let { (System.currentTimeMillis() - it.toDate().time) / 1000 }?.let { "${it}s ago" } ?: "never"}, " +
                    "goal ${group.getLong("weeklyGoalHours") ?: 0}h, code ${if (group.getString("code").isNullOrEmpty()) "missing" else "set"}",
            )
        }
    }

    private suspend fun probeGroups(uid: String, groupId: String) {
        val group = db.collection("groups").document(groupId)
        val myLine = group.collection("members").document(uid)
        val myEntry = db.collection("users").document(uid).collection("groups").document(groupId)

        // Reads a member needs.
        val snapshot = group.get().awaitResult()
        check(snapshot.exists()) { "group $groupId doesn't exist or isn't readable" }
        val code = snapshot.getString("code")!!
        Log.i(TAG, "reading my group: allowed (ok)")
        group.collection("members").get().awaitResult()
        Log.i(TAG, "listing its members: allowed (ok)")
        db.collection("inviteCodes").document(code).get().awaitResult()
        Log.i(TAG, "reading its invite code: allowed (ok)")
        val line = myLine.get().awaitResult()
        myLine.update(mapOf("weekSeconds" to (line.getLong("weekSeconds") ?: 0L), "updatedAt" to FieldValue.serverTimestamp())).awaitResult()
        Log.i(TAG, "updating my own line: allowed (ok)")

        // Lists and other people's things.
        outcome("listing all groups") { db.collection("groups").get().awaitResult() }
        outcome("listing all invite codes") { db.collection("inviteCodes").get().awaitResult() }
        outcome("reading a group I'm not in") { db.collection("groups").document("not-$groupId").get().awaitResult() }
        outcome("reading someone else's group list") { db.collection("users").document("not-$uid").collection("groups").get().awaitResult() }
        outcome("writing someone else's line") { group.collection("members").document("not-$uid").set(memberLine(code)).awaitResult() }

        // The group document.
        outcome("group: one more member, no new line") { group.update("memberCount", FieldValue.increment(1)).awaitResult() }
        outcome("group: renamed") { group.update("name", "Renamed").awaitResult() }
        outcome("group: deleted while my line stays") { group.delete().awaitResult() }

        // My own line and list entry.
        outcome("my line: a week over 7 days") {
            myLine.update(mapOf("weekSeconds" to 700_000L, "updatedAt" to FieldValue.serverTimestamp())).awaitResult()
        }
        outcome("my line: another code") { myLine.update(mapOf("code" to "AAAAAA", "updatedAt" to FieldValue.serverTimestamp())).awaitResult() }
        outcome("my line: the phone's own time") { myLine.update(mapOf("weekSeconds" to 0L, "updatedAt" to Timestamp.now())).awaitResult() }
        outcome("my line: deleted alone") { myLine.delete().awaitResult() }
        outcome("my list entry: deleted alone") { myEntry.delete().awaitResult() }

        // Joining my own group again.
        outcome("joining a group I'm in") {
            db.batch()
                .update(group, "memberCount", FieldValue.increment(1))
                .set(myLine, memberLine(code))
                .set(myEntry, mapOf("joinedAt" to FieldValue.serverTimestamp()))
                .commit().awaitResult()
        }

        // New groups that break the rules.
        val fresh = db.collection("groups").document()
        fun newGroup(count: Long, groupCode: String) = mapOf(
            "name" to "Probe",
            "code" to groupCode,
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "memberCount" to count,
        )
        val freshEntry = db.collection("users").document(uid).collection("groups").document(fresh.id)
        outcome("new group without its invite code") {
            db.batch()
                .set(fresh, newGroup(1, "PRBQZ2"))
                .set(fresh.collection("members").document(uid), memberLine("PRBQZ2"))
                .set(freshEntry, mapOf("joinedAt" to FieldValue.serverTimestamp()))
                .commit().awaitResult()
        }
        outcome("new group with 2 members") {
            db.batch()
                .set(fresh, newGroup(2, "PRBQZ2"))
                .set(db.collection("inviteCodes").document("PRBQZ2"), mapOf("groupId" to fresh.id, "name" to "Probe"))
                .set(fresh.collection("members").document(uid), memberLine("PRBQZ2"))
                .set(freshEntry, mapOf("joinedAt" to FieldValue.serverTimestamp()))
                .commit().awaitResult()
        }
        outcome("new group taking an existing code") {
            db.batch()
                .set(fresh, newGroup(1, code))
                .set(db.collection("inviteCodes").document(code), mapOf("groupId" to fresh.id, "name" to "Probe"))
                .set(fresh.collection("members").document(uid), memberLine(code))
                .set(freshEntry, mapOf("joinedAt" to FieldValue.serverTimestamp()))
                .commit().awaitResult()
        }
        outcome("a second code for my group") {
            db.collection("inviteCodes").document("PRBQZ3").set(mapOf("groupId" to groupId, "name" to "Probe")).awaitResult()
        }

        probeGroupsLive(uid, group, myLine, line)
    }

    /**
     * Step 15b: the weekly goal, today's time and "focusing now" on my line, cheers and nudges. Run
     * by the only member of a group, so notes can only go to people who aren't members (refused).
     * Allowed writes are put back at the end (goal and focusing cleared).
     */
    private suspend fun probeGroupsLive(uid: String, group: DocumentReference, myLine: DocumentReference, line: com.google.firebase.firestore.DocumentSnapshot) {
        val myName = line.getString("name")!!
        val notes = group.collection("notes")
        val today = java.time.LocalDate.now().let { it.year * 10_000L + it.monthValue * 100L + it.dayOfMonth }

        // Allowed for a member.
        group.update(mapOf("weeklyGoalHours" to 40L, "goalSetBy" to uid)).awaitResult()
        Log.i(TAG, "setting the group goal: allowed (ok)")
        myLine.update(
            mapOf(
                "todayDate" to today,
                "todaySeconds" to (line.getLong("todaySeconds") ?: 0L),
                "focusingSince" to Timestamp.now(),
                "beatAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).awaitResult()
        Log.i(TAG, "my line: focusing with a heartbeat: allowed (ok)")
        notes.whereEqualTo("to", uid).get().awaitResult()
        Log.i(TAG, "listing notes to me: allowed (ok)")
        notes.whereEqualTo("from", uid).whereEqualTo("day", today).get().awaitResult()
        Log.i(TAG, "listing my notes today: allowed (ok)")

        // Step 16: the "reached" mark (the group has a 40 h goal now), and the background check's query.
        val monday = java.time.LocalDate.now().let { it.minusDays(it.dayOfWeek.value - 1L) }
        val mondayNumber = monday.year * 10_000L + monday.monthValue * 100L + monday.dayOfMonth
        group.update("goalReachedWeek", mondayNumber).awaitResult()
        Log.i(TAG, "marking the goal reached this week: allowed (ok)")
        group.update(mapOf("weeklyGoalHours" to 40L, "goalSetBy" to uid, "goalReachedWeek" to FieldValue.delete())).awaitResult()
        Log.i(TAG, "a new goal clearing the mark: allowed (ok)")
        try {
            notes.whereEqualTo("to", uid).whereGreaterThan("at", Timestamp(java.util.Date(0))).get().awaitResult()
            Log.i(TAG, "listing notes to me since a time: allowed (ok, the index exists)")
        } catch (e: FirebaseFirestoreException) {
            Log.w(TAG, "listing notes to me since a time: ${e.code} (FAILED_PRECONDITION = the notes index isn't built yet)")
        }
        outcome("goal reached: next year") { group.update("goalReachedWeek", mondayNumber + 10_000L).awaitResult() }
        outcome("goal reached: three weeks ago") {
            val old = monday.minusWeeks(3)
            group.update("goalReachedWeek", old.year * 10_000L + old.monthValue * 100L + old.dayOfMonth).awaitResult()
        }
        outcome("goal reached: as text") { group.update("goalReachedWeek", mondayNumber.toString()).awaitResult() }
        outcome("goal reached: with a new goal") {
            group.update(mapOf("weeklyGoalHours" to 30L, "goalSetBy" to uid, "goalReachedWeek" to mondayNumber)).awaitResult()
        }

        // Refused.
        outcome("goal: 501 hours") { group.update(mapOf("weeklyGoalHours" to 501L, "goalSetBy" to uid)).awaitResult() }
        outcome("goal: signed as someone else") { group.update(mapOf("weeklyGoalHours" to 20L, "goalSetBy" to "not-$uid")).awaitResult() }
        outcome("goal: signed with a name") { group.update(mapOf("weeklyGoalHours" to 20L, "goalSetBy" to myName)).awaitResult() }
        outcome("goal: with a new group name") {
            group.update(mapOf("weeklyGoalHours" to 20L, "goalSetBy" to uid, "name" to "Renamed")).awaitResult()
        }
        outcome("my line: a heartbeat from the phone's clock") {
            myLine.update(mapOf("beatAt" to Timestamp.now(), "updatedAt" to FieldValue.serverTimestamp())).awaitResult()
        }
        outcome("my line: over 24 h today") {
            myLine.update(mapOf("todaySeconds" to 90_000L, "updatedAt" to FieldValue.serverTimestamp())).awaitResult()
        }
        outcome("my line: focusing from tomorrow") {
            val tomorrow = Timestamp(java.util.Date(System.currentTimeMillis() + 24 * 3600 * 1000L))
            myLine.update(mapOf("focusingSince" to tomorrow, "updatedAt" to FieldValue.serverTimestamp())).awaitResult()
        }
        fun note(type: String, to: String, day: Long = today, name: String = myName) = mapOf(
            "type" to type, "from" to uid, "fromName" to name, "to" to to, "day" to day, "at" to FieldValue.serverTimestamp(),
        )
        outcome("note: a cheer to myself") { notes.document("cheer_${uid}_${uid}_$today").set(note("cheer", uid)).awaitResult() }
        outcome("note: a cheer to someone not in the group") {
            notes.document("cheer_${uid}_nobody_$today").set(note("cheer", "nobody")).awaitResult()
        }
        outcome("note: a nudge to someone not in the group") {
            notes.document("nudge_${uid}_nobody_$today").set(note("nudge", "nobody")).awaitResult()
        }
        outcome("note: an ID that doesn't match") { notes.document("cheer_anything").set(note("cheer", "nobody")).awaitResult() }
        outcome("note: last year") { notes.document("cheer_${uid}_nobody_20251224").set(note("cheer", "nobody", 20251224L)).awaitResult() }

        // Put back: no goal, not focusing.
        group.update(mapOf("weeklyGoalHours" to 0L, "goalSetBy" to uid, "goalReachedWeek" to FieldValue.delete())).awaitResult()
        myLine.update(mapOf("focusingSince" to null, "updatedAt" to FieldValue.serverTimestamp())).awaitResult()
        Log.i(TAG, "put back: no goal, not focusing")
        outcome("goal reached: a group without a goal") { group.update("goalReachedWeek", mondayNumber).awaitResult() }
    }

    private fun memberLine(code: String) = mapOf(
        "name" to "Probe",
        "code" to code,
        "joinedAt" to FieldValue.serverTimestamp(),
        "weekStart" to 20261221L,
        "weekSeconds" to 0L,
        "updatedAt" to FieldValue.serverTimestamp(),
    )

    private fun session(start: Long, lengthMs: Long, credited: Long): Map<String, Any> = mapOf(
        "start" to start,
        "end" to start + lengthMs,
        "credited" to credited,
        "category" to "Probe",
        "tz" to 330L,
    )

    @Suppress("UNCHECKED_CAST")
    private fun added(data: Map<String, Any>, session: Map<String, Any>, total: Long, count: Long): Map<String, Any> {
        val key = session["start"].toString()
        return data + mapOf(
            "sessions" to (data["sessions"] as Map<String, Any>) + (key to session),
            "totalSeconds" to total,
            "sessionCount" to count,
            "lastEnd" to session["end"] as Long,
            "changed" to key,
        )
    }

    private suspend fun expectDenied(name: String, ref: DocumentReference, data: Map<String, Any>) =
        outcome(name) { ref.set(data).awaitResult() }

    private suspend fun outcome(name: String, call: suspend () -> Any?) {
        try {
            call()
            Log.w(TAG, "$name: ALLOWED (rules bug!)")
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) Log.i(TAG, "$name: denied (ok)") else Log.w(TAG, "$name: ${e.code}")
        }
    }

    private companion object {
        const val TAG = "KeepupSyncProbe"
    }
}
