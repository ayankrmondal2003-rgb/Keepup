package com.ayan.keepup.debug

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.work.WorkManager
import com.ayan.keepup.MainActivity
import com.ayan.keepup.data.alerts.GroupAlertWorker
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.model.GroupResult
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.domain.repository.GroupMemoryRepository
import com.ayan.keepup.domain.repository.GroupRepository
import com.ayan.keepup.domain.repository.SettingsRepository
import com.ayan.keepup.domain.usecase.AlertBanners
import com.ayan.keepup.domain.usecase.BackgroundAlerts
import com.ayan.keepup.domain.usecase.GroupWeeks
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Debug builds only (Part C step 16): the notifications on one phone with one account, which can't
 * get cheers, nudges or new members from anyone. Logcat tag KeepupAlertsProbe; no UI.
 *
 *   adb shell am start -n com.ayan.keepup/.debug.AlertsProbeActivity --es mode post --es kind cheer|cheer2|nudge|joined|goal|all
 *     posts sample notifications ("Sample Group", made-up names) through the real notifier; cheer2 adds
 *     "Ben" to a cheer still showing, as a second cheer would. --es group <id> ties them to a real group,
 *     so a tap opens that group on Ranks.
 *   … --es mode banner
 *     queues the four samples as in-app banners and opens Stoic (they show on Progress one by one).
 *   … --es mode check
 *     runs the real background check now (as WorkManager would, Stoic in the background).
 *   … --es mode goal --es group <id>
 *     marks the user's group <id> as having reached its goal this week (a real write; the rules
 *     allow any member), so the next check raises a real "reached its goal" notification.
 *   … --es mode dump
 *     the alert marks (counts and ages, no names), the settings, the permission and the scheduled check.
 *   … --es mode wrap
 *     runs the weekly wrap's real job now (Part C step 19) in place of the queued one: saves the groups'
 *     week and shows the notification when it's due by the phone's clock (on the emulator, set the clock
 *     to Sunday evening first); the job then asks for its next run as usual (logcat KeepupWrap). Logs the
 *     saved weeks (IDs and totals, no names) a few seconds later.
 *   … --es mode wrapreset
 *     forgets that the weekly wrap was announced and opened, so the notification and the Progress card
 *     come again (the saved group weeks stay).
 *   … --es mode clear
 *     takes Stoic's notifications away.
 *   … --es mode still
 *     draws Stoic's notifications now showing (only Stoic's) with Android's own templates, collapsed and
 *     expanded, on a grey page, for a screenshot. Stays open until Back.
 * Sample people exist only here, never in the app.
 */
@AndroidEntryPoint
class AlertsProbeActivity : ComponentActivity() {
    @Inject lateinit var notifier: AlertNotifier
    @Inject lateinit var banners: AlertBanners
    @Inject lateinit var background: BackgroundAlerts
    @Inject lateinit var groups: GroupRepository
    @Inject lateinit var accounts: AccountRepository
    @Inject lateinit var memory: GroupMemoryRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var wrapJob: com.ayan.keepup.data.alerts.WorkManagerWrapScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra("mode") ?: "dump"
        if (mode == "still") {
            showStill()
            return
        }
        lifecycleScope.launch {
            try {
                when (mode) {
                    "post" -> post(intent.getStringExtra("kind") ?: "all")
                    "banner" -> {
                        banners.offer(samples())
                        startActivity(Intent(this@AlertsProbeActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        Log.i(TAG, "4 sample banners queued")
                    }
                    "check" -> Log.i(TAG, "background check: ${background.run()}")
                    "wrapreset" -> {
                        settings.setWrapNotifiedWeek(0)
                        settings.setWrapSeenWeek(0)
                        Log.i(TAG, "weekly wrap: announced and opened forgotten")
                    }
                    "wrap" -> {
                        wrapJob.runNow()
                        kotlinx.coroutines.delay(WRAP_WAIT_MS)
                        memory.groupWeeks.first().forEach { w ->
                            Log.i(TAG, "saved week ${w.monday} of group ${w.groupId}: ${w.memberCount} members, total ${w.totalSeconds} s, mine ${w.mySeconds} s, place ${w.myRank}, goal ${w.goalHours} h")
                        }
                    }
                    "goal" -> markGoal(intent.getStringExtra("group") ?: error("--es group <id> is needed"))
                    "clear" -> {
                        notifier.cancelAll()
                        Log.i(TAG, "notifications cleared")
                    }
                    else -> dump()
                }
            } catch (e: Exception) {
                Log.w(TAG, "probe failed", e)
            }
            Log.i(TAG, "done")
            finish()
        }
    }

    private fun samples(): List<GroupAlert> {
        val now = System.currentTimeMillis()
        val group = intent.getStringExtra("group") ?: SAMPLE_GROUP
        return listOf(
            // Made-up names that are not in the Momentum drawings (M8).
            GroupAlert(AlertKind.CHEER, group, "Sample Group", listOf("Ana"), atMillis = now),
            GroupAlert(AlertKind.NUDGE, group, "Sample Group", listOf("Ben"), atMillis = now - 60_000),
            GroupAlert(AlertKind.JOINED, group, "Sample Group", listOf("Cleo"), memberCount = 4, atMillis = now - 120_000),
            GroupAlert(AlertKind.GOAL, group, "Sample Group", goalHours = 60, atMillis = now - 180_000),
        )
    }

    private fun post(kind: String) {
        val all = samples()
        val chosen = when (kind) {
            "all" -> all
            "cheer2" -> listOf(all.first().copy(names = listOf("Ben"), atMillis = System.currentTimeMillis()))
            else -> all.filter { it.kind.name.equals(kind, ignoreCase = true) }
        }
        notifier.show(chosen)
        Log.i(TAG, "${chosen.size} sample notifications posted (allowed: ${notifier.permitted.value.allowed})")
    }

    private suspend fun markGoal(groupId: String) {
        val monday = GroupWeeks.number(GroupWeeks.monday(LocalDate.now()))
        when (val result = groups.markGoalReached(groupId, monday)) {
            is GroupResult.Ok -> Log.i(TAG, "goal marked reached for the week of $monday")
            is GroupResult.Problem -> Log.w(TAG, "goal mark refused: ${result.problem}")
        }
    }

    private suspend fun dump() {
        val now = System.currentTimeMillis()
        val uid = accounts.account.value?.uid
        val marks = memory.alertMarks.first()
        Log.i(TAG, "signed in: ${uid != null}; marks for this account: ${marks != null && marks.uid == uid}")
        marks?.let { m ->
            Log.i(TAG, "notes after: ${(now - m.notesAfter) / 1000} s ago; ${m.groups.size} groups")
            m.groups.forEach { (id, g) ->
                Log.i(TAG, "  $id: ${g.memberCount} members, joins after ${(now - g.joinedAfter) / 1000} s ago, goal mark ${g.goalWeek} (${g.goalHours} h)")
            }
        }
        val s = settings.settings.first()
        Log.i(TAG, "channels on: ${s.alertChannels.joinToString()}; quiet hours ${s.quietHours}; prompt done ${s.notificationsPromptDone}, asked ${s.notificationsAsked}")
        notifier.refresh()
        Log.i(TAG, "permission: ${notifier.permitted.value}")
        val work = withContext(Dispatchers.IO) {
            WorkManager.getInstance(this@AlertsProbeActivity).getWorkInfosForUniqueWork(GroupAlertWorker.WORK_NAME).get()
        }
        Log.i(TAG, "scheduled check: ${work.joinToString { "${it.state}, next in ${(it.nextScheduleTimeMillis - now) / 1000} s" }.ifEmpty { "none" }}")
    }

    /** Each of Stoic's own notifications, rebuilt from what Android shows, collapsed then expanded. */
    private fun showStill() {
        val page = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.rgb(0xE4, 0xE6, 0xE1))
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad * 3, pad, pad)
        }
        val shown = getSystemService(android.app.NotificationManager::class.java).activeNotifications
            .filter { it.tag?.contains(':') == true } // Stoic's own (Android's automatic bundle has no ':')
            .sortedByDescending { it.postTime }
        // Android picks the template's text colours from the phone's light/dark mode, so the cards follow it.
        val night = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        page.setBackgroundColor(if (night) android.graphics.Color.rgb(0x10, 0x10, 0x10) else android.graphics.Color.rgb(0xE4, 0xE6, 0xE1))
        val cardColour = if (night) android.graphics.Color.rgb(0x26, 0x26, 0x26) else android.graphics.Color.WHITE
        shown.forEach { posted ->
            val builder = android.app.Notification.Builder.recoverBuilder(this, posted.notification)
            listOfNotNull(builder.createContentView(), builder.createBigContentView()).forEach { views ->
                val card = android.widget.FrameLayout(this).apply {
                    setBackgroundColor(cardColour)
                    addView(views.apply(this@AlertsProbeActivity, this))
                }
                val gap = (8 * resources.displayMetrics.density).toInt()
                page.addView(card, android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = gap })
            }
        }
        setContentView(android.widget.ScrollView(this).apply { addView(page) })
        Log.i(TAG, "still of ${shown.size} notifications")
    }

    private companion object {
        const val TAG = "KeepupAlertsProbe"
        const val WRAP_WAIT_MS = 6_000L
        const val SAMPLE_GROUP = "sample"
    }
}
