package com.ayan.keepup.feature.settings

import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.DeleteProblem
import com.ayan.keepup.domain.model.Group
import com.ayan.keepup.domain.model.Live
import com.ayan.keepup.domain.model.NotificationAccess
import com.ayan.keepup.domain.model.QuietHours
import com.ayan.keepup.domain.model.KeepFullRecordings
import com.ayan.keepup.domain.usecase.CleanupResult
import java.util.Locale

/** "0 MB", "<1 MB", "45 MB", "1.2 GB": decimal units, like the phone's own storage screen. */
fun storageSize(bytes: Long): String = when {
    bytes <= 0 -> "0 MB"
    bytes < MB -> "<1 MB"
    bytes < GB -> "${bytes / MB} MB"
    else -> String.format(Locale.US, "%.1f GB", bytes.toDouble() / GB)
}

/** The line under "clean up now", or null when there is nothing to say. */
fun cleanupMessage(keep: KeepFullRecordings, cleaning: Boolean, result: CleanupResult?): String? = when {
    cleaning -> "Cleaning up…"
    keep == KeepFullRecordings.FOREVER -> "Full videos are kept forever, so nothing is removed."
    result == null -> null
    result.videosRemoved == 0 -> "Nothing to clean up right now."
    else -> "Removed ${result.videosRemoved} full video${if (result.videosRemoved == 1) "" else "s"} · ${storageSize(result.bytesFreed)} freed"
}

/** Shown when old sessions still keep their full video because they have no time-lapse yet. */
fun waitingMessage(waiting: Int): String? = when (waiting) {
    0 -> null
    1 -> "1 older session keeps its full video until its time-lapse is made: open it in Studio once."
    else -> "$waiting older sessions keep their full video until their time-lapses are made: open them in Studio once."
}

private const val MB = 1_000_000L
private const val GB = 1_000_000_000L

/** The daily goals offered in Settings (minutes): 1, 2, 3, 4, 6 (default) and 8 hours. */
val DAILY_GOAL_CHOICES = listOf(60, 120, 180, 240, 360, 480)

/**
 * Focus days a week for the weekly streak (T7): 1 (Strava's rule: one a week) to 6; 3 by default.
 * 7 is left out: every day is what the daily streak already counts.
 */
val WEEKLY_TARGET_CHOICES = listOf(1, 2, 3, 4, 5, 6)

/** "1 day", "3 days". */
fun weeklyTargetLabel(days: Int): String = if (days == 1) "1 day" else "$days days"

/** Under "Show when I'm focusing" in Settings (Part C step 15b). */
const val SHOW_FOCUSING_BODY =
    "While you record, your study groups see that you're focusing. Off: they see only your focus time."

/** Under "Private profile" in Settings → Privacy (Part C step 18). */
const val PRIVATE_PROFILE_BODY =
    "Your study groups see only your name and this week's focus time. Today's time and when you're focusing stay on this phone, and nobody can nudge you."

/** "Show when I'm focusing" while the profile is private: off, and it can't be turned on. */
fun showFocusingBody(privateProfile: Boolean): String =
    if (privateProfile) "Off while your profile is private." else SHOW_FOCUSING_BODY

/** Settings → Privacy → Your study groups, when there is no list to show. */
fun privacyGroupsNote(groups: Live<List<Group>>?): String? = when (groups) {
    null, Live.Loading -> "Loading your groups…"
    is Live.Failed -> "Couldn't load your groups. Check your connection."
    is Live.Ready -> if (groups.value.isEmpty()) "You're not in a study group." else null
}

/**
 * The question before deleting (step 18): what goes, what stays, and that Google asks next.
 * [groupCount] null: the groups haven't loaded yet.
 */
fun deleteAccountMessage(groupCount: Int?): String {
    val groups = when (groupCount) {
        0 -> ""
        null -> ", and your place in your study groups, with the cheers and nudges you sent or got there (a group you're the only member of is deleted with its invite code)"
        1 -> ", and your place in your study group, with the cheers and nudges you sent or got there (a group you're the only member of is deleted with its invite code)"
        else -> ", and your place in your $groupCount study groups, with the cheers and nudges you sent or got there (a group you're the only member of is deleted with its invite code)"
    }
    return "This deletes your Stoic account and what it keeps online: your synced sessions, the sessions you shared with followers and their kudos, the kudos you gave, your followers and the people you follow$groups. " +
        "Sessions and videos on this phone stay. You can't undo this.\n\nNext, pick your Google account to confirm it's you."
}

/** The Account card while deleting, after it, or when something stopped it. */
fun deleteStatusText(deleting: Boolean, deleted: Boolean, problem: DeleteProblem?, email: String?): String? = when {
    deleting -> "Deleting your account…"
    deleted -> "Your account was deleted. Your sessions and videos are still on this phone."
    problem == null -> null
    else -> when (problem) {
        DeleteProblem.OFFLINE -> "You're offline. Try again when you're connected: Stoic carries on where it stopped."
        DeleteProblem.WRONG_ACCOUNT ->
            "That's a different Google account. Pick the one you're signed in with" + (email?.let { ": $it." } ?: ".")
        DeleteProblem.NOT_SIGNED_IN -> "You're not signed in."
        DeleteProblem.FAILED -> "Your account couldn't be deleted completely. Try again: Stoic carries on where it stopped."
    }
}

/** Under "Crash reports" in Settings (B12); the privacy policy says the same in more detail. */
const val CRASH_REPORTS_BODY =
    "If Stoic crashes, send a report so the problem can be fixed. It holds technical details only: no videos, photos or session details."

/** A line under the switch when this build can't send reports at all (debug builds, or no Firebase project). */
fun crashReportsNote(available: Boolean): String? = if (available) null else "This build never sends crash reports."

// ---- Notifications (Part C step 16) ----

const val NOTIFICATIONS_BODY =
    "Cheers, nudges and news from your study groups, kudos on the sessions you share, and your weekly wrap. " +
        "Stoic looks for news about every 15 minutes while you're online."

/** Signed out, only the weekly wrap can notify (step 19). */
const val NOTIFICATIONS_BODY_SIGNED_OUT = "Stoic can tell you on Sunday evening when your week in focus is ready."

const val WEEKLY_WRAP_TITLE = "Weekly wrap"
const val WEEKLY_WRAP_BODY = "Sunday at 6 pm, when your week in focus is ready to share"

fun alertChannelTitle(channel: AlertChannel): String = when (channel) {
    AlertChannel.CHEERS -> "Cheers"
    AlertChannel.NUDGES -> "Nudges"
    AlertChannel.GROUP_UPDATES -> "Group updates"
    AlertChannel.KUDOS -> "Kudos"
}

fun alertChannelBody(channel: AlertChannel): String = when (channel) {
    AlertChannel.CHEERS -> "When a friend cheers you on"
    AlertChannel.NUDGES -> "When a friend nudges you to focus today"
    AlertChannel.GROUP_UPDATES -> "When someone joins your group or it reaches its weekly goal"
    AlertChannel.KUDOS -> "When someone gives kudos to a session you shared"
}

/** Why no notifications come, or null when they can. */
fun notificationsOffText(access: NotificationAccess): String? = when (access) {
    NotificationAccess.ALLOWED -> null
    NotificationAccess.NOT_ASKED -> "Notifications are off until you allow them."
    NotificationAccess.DENIED -> "Notifications aren't allowed for Stoic yet."
    NotificationAccess.OFF -> "Notifications for Stoic are turned off in Android's settings."
}

/** The button under [notificationsOffText]: Android's dialog when it can still show, else its settings. */
fun notificationsButtonText(access: NotificationAccess): String =
    if (access == NotificationAccess.OFF) "Open Android settings" else "Allow notifications"

/** "10:00 pm", "12:30 am" or, with the phone set to 24-hour time, "22:00". */
fun clockText(minutes: Int, is24Hour: Boolean): String {
    val hour = minutes / 60 % 24
    val minute = minutes % 60
    return if (is24Hour) {
        String.format(Locale.US, "%02d:%02d", hour, minute)
    } else {
        val twelve = if (hour % 12 == 0) 12 else hour % 12
        String.format(Locale.US, "%d:%02d %s", twelve, minute, if (hour < 12) "am" else "pm")
    }
}

/** Under the "Quiet hours" switch. */
fun quietHoursBody(quiet: QuietHours, is24Hour: Boolean): String = when {
    !quiet.on -> "Notifications can come at any time of day."
    quiet.fromMinutes == quiet.untilMinutes -> "From and until are the same time, so notifications can come at any time."
    else -> "No notifications from ${clockText(quiet.fromMinutes, is24Hour)} to ${clockText(quiet.untilMinutes, is24Hour)}. " +
        "What happens meanwhile comes after."
}

/**
 * How full Storage's tube is: Stoic's files as a share of the room they could take (Stoic's files
 * plus what is still free on the phone). 0 while it is being measured.
 */
fun storageShare(usage: com.ayan.keepup.domain.model.StorageUsage?): Float {
    if (usage == null) return 0f
    val room = usage.totalBytes + usage.freeBytes
    return if (room <= 0L) 0f else (usage.totalBytes.toDouble() / room).toFloat().coerceIn(0f, 1f)
}

// ---- Tier 2 S2: sharing sessions with followers ----

const val SHARE_SESSIONS_TITLE = "Share my sessions with followers"

/** Says exactly what a follower sees, before anything is shared (the owner, 26 Dec 2026). */
const val SHARE_SESSIONS_BODY =
    "Followers see each session you save from now on, for 30 days: its title, category, focus time, pauses, breaks, " +
        "the day and part of the day (like \"Today · Evening\") and its focus chart. Never the exact time, your note, " +
        "photos or videos. A session shows once that part of the day is over. You can keep any session back in the studio."

/** Under the switch while sharing is on and anyone can follow. */
const val SHARE_OPEN_WARNING =
    "Approve followers is off: anyone with your follow link or your study group card can follow you at once and see your sessions."

/** Turning sharing on while Approve followers is off. */
const val SHARE_OPEN_TITLE = "Anyone can see your sessions"
const val SHARE_OPEN_ON_MESSAGE =
    "Approve followers is off, so anyone with your follow link or your study group card can follow you at once and see " +
        "your sessions. Turn on Approve followers to choose who sees them."

/** Turning Approve followers off while sharing is on. */
const val SHARE_OPEN_OFF_MESSAGE =
    "You share your sessions with followers. Without approval, anyone with your follow link or your study group card can " +
        "follow you at once and see your sessions."
