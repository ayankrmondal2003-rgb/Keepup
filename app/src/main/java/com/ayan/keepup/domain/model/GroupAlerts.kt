package com.ayan.keepup.domain.model

/**
 * The three kinds of notification the user can turn off (Part C step 16): each is an Android
 * notification channel and a switch in Settings → Notifications.
 */
enum class AlertChannel(
    /** A study group's news (the 15-min check reads the groups for it); [KUDOS] comes from the feed. */
    val group: Boolean = true,
) { CHEERS, NUDGES, GROUP_UPDATES, KUDOS(group = false) }

/** What a group alert is about. New members and reached goals share the "Group updates" channel. */
enum class AlertKind(val channel: AlertChannel) {
    CHEER(AlertChannel.CHEERS),
    NUDGE(AlertChannel.NUDGES),
    JOINED(AlertChannel.GROUP_UPDATES),
    GOAL(AlertChannel.GROUP_UPDATES),
    /** S3: kudos on a shared session; its "group" is the session (id = card ID, name = its title). */
    KUDOS(AlertChannel.KUDOS),
}

/**
 * Something new in one of the user's study groups (step 16): cheers or nudges they got, people who
 * joined, or the group's weekly goal reached. Shown as a notification, or as a banner while Stoic
 * is open. There is one per kind per group: a newer one adds its names to the one still showing.
 */
data class GroupAlert(
    val kind: AlertKind,
    val groupId: String,
    val groupName: String,
    /** Who cheered, nudged or joined, newest first; empty for a goal. */
    val names: List<String> = emptyList(),
    /** How many members the group has now (for "4 members now"). */
    val memberCount: Int = 0,
    /** The goal that was reached, in hours. */
    val goalHours: Int = 0,
    /** When it happened (server time, epoch ms). */
    val atMillis: Long = 0L,
) {
    /** Which notification (and banner) it is: one per kind per group. */
    val key: String get() = key(kind, groupId)

    /** This alert with [older]'s names added after its own (the same kind and group). */
    fun mergedWith(older: GroupAlert): GroupAlert = copy(
        names = (names + older.names).distinct(),
        atMillis = maxOf(atMillis, older.atMillis),
    )

    companion object {
        fun key(kind: AlertKind, groupId: String): String = "${kind.name}:$groupId"
    }
}

/**
 * What the alerts have already been raised for, for one account (step 16), kept on the phone so the
 * background check and the open app never raise the same thing twice.
 */
data class AlertMarks(
    val uid: String,
    /** Cheers and nudges sent up to this server time (epoch ms) were raised already. */
    val notesAfter: Long,
    /** Per group the user is in. A group missing here is new to the check: it starts quietly. */
    val groups: Map<String, GroupMarks> = emptyMap(),
)

data class GroupMarks(
    /** The member count last seen: a higher one means someone joined. */
    val memberCount: Int,
    /** Members who joined up to this server time (epoch ms) were raised already. */
    val joinedAfter: Long,
    /** The reached goal raised already: its week (Monday, yyyymmdd; 0 = none) and hours. */
    val goalWeek: Int = 0,
    val goalHours: Int = 0,
)

/**
 * Quiet hours (step 16): no notifications between [fromMinutes] and [untilMinutes] (minutes after
 * midnight, phone time; the span may cross midnight). What happens meanwhile is raised by the first
 * check after them. On by default, 10 pm to 7 am.
 */
data class QuietHours(
    val on: Boolean = true,
    val fromMinutes: Int = DEFAULT_FROM,
    val untilMinutes: Int = DEFAULT_UNTIL,
) {
    /** Whether [minuteOfDay] (0..1439) falls inside them. Equal times = never quiet. */
    fun contains(minuteOfDay: Int): Boolean = when {
        !on || fromMinutes == untilMinutes -> false
        fromMinutes < untilMinutes -> minuteOfDay in fromMinutes until untilMinutes
        else -> minuteOfDay >= fromMinutes || minuteOfDay < untilMinutes
    }

    companion object {
        const val DEFAULT_FROM = 22 * 60
        const val DEFAULT_UNTIL = 7 * 60
    }
}

/**
 * Whether Stoic may show notifications, and if not, what turns them on: [NOT_ASKED] Android's dialog
 * (Android 13+, never shown yet), [DENIED] the user said no in it (Android shows it at most once
 * more, then only its settings can allow it), [OFF] turned off in Android's settings.
 */
enum class NotificationAccess {
    ALLOWED,
    NOT_ASKED,
    DENIED,
    OFF;

    companion object {
        /**
         * [needsPermission]: Android 13 or newer. [granted]: the permission (always true below 13).
         * [enabled]: notifications for the app are on in Android's settings. [asked]: Stoic showed
         * the dialog before.
         */
        fun of(needsPermission: Boolean, granted: Boolean, enabled: Boolean, asked: Boolean): NotificationAccess = when {
            needsPermission && !granted -> if (asked) DENIED else NOT_ASKED
            !enabled -> OFF
            else -> ALLOWED
        }
    }
}
