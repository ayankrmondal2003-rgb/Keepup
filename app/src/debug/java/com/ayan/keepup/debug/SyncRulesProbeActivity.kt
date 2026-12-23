package com.ayan.keepup.debug

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.ayan.keepup.data.account.awaitResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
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
 * Valid writes are checked by the real sync (a session saved, recategorised, discarded).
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
        outcome("existing day: delete") { ref.delete().awaitResult() }
        outcome("someone else's day: read") { db.collection("stats").document("not-$uid").collection("days").document(day).get().awaitResult() }
    }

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
