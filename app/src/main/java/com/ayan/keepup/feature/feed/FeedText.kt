package com.ayan.keepup.feature.feed

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Tier 2 S2, the feed of friends' sessions (Ranks → Friends). Screens only so far, drawn from
 * made-up people for the owner's stills; nothing reads Firestore yet.
 *
 * A card never holds a clock time (the owner, 26 Dec 2026): only the day and the part of the day
 * the session started in ("Today · Evening"), its title, category, focus time, pauses, breaks and
 * the focus chart (12 shares of the session, no times on it). The note stays on the phone.
 */
data class FeedCardUi(
    val id: String,
    val uid: String,
    val name: String,
    /** "Today · Evening". */
    val whenLine: String,
    val title: String,
    val category: String,
    /** "2h 05m". */
    val focus: String,
    val pauses: Int,
    val breakMinutes: Int,
    /** 12 shares of focus, start to finish (0..1 each), as the focus chart sticker (T5). */
    val blocks: List<Float>,
    /** S3: how many people gave kudos, the user included when [kudosGiven]. */
    val kudosCount: Int = 0,
    /** S3: the user gave this session kudos (a second tap takes it back). */
    val kudosGiven: Boolean = false,
)

/** What the Friends part shows. */
data class FriendsUi(
    val cards: List<FeedCardUi> = emptyList(),
    /** How many people the user follows (0 = the "follow a friend" card). */
    val followingCount: Int = 0,
    val loading: Boolean = false,
    /** Not null when the last refresh couldn't reach Firebase: "You're offline…". */
    val offlineLine: String? = null,
    /** The user's own sessions aren't shared (Settings → Privacy): a small note under the cards. */
    val sharingOff: Boolean = false,
)

/**
 * The Friends chip from [cards] kept on this phone: only people the user follows now, the last 30
 * days, newest first; the offline line when the last refresh couldn't reach Firebase.
 */
fun friendsUi(
    people: com.ayan.keepup.domain.model.People,
    cards: List<com.ayan.keepup.domain.model.FriendCard>,
    status: com.ayan.keepup.domain.model.FeedStatus,
    sharing: Boolean,
    today: LocalDate,
    nowMillis: Long,
): FriendsUi {
    val followed = people.following.map { it.to }.toSet()
    val first = com.ayan.keepup.domain.usecase.GroupWeeks.number(com.ayan.keepup.domain.usecase.FeedRules.firstDay(today))
    val shown = cards.filter { it.owner in followed && it.card.day >= first }
        .sortedWith(com.ayan.keepup.domain.usecase.FeedRules.newestFirst)
        .map { friend ->
            val card = friend.card
            FeedCardUi(
                id = card.id,
                uid = friend.owner,
                name = friend.ownerName,
                whenLine = feedWhenLine(com.ayan.keepup.domain.usecase.FeedRules.dateOf(card.day), card.part.label, today),
                title = card.title,
                category = card.category,
                focus = com.ayan.keepup.core.util.formatStudyTime(card.focusSeconds),
                pauses = card.pauses,
                breakMinutes = card.breakMinutes,
                blocks = card.blocks,
                kudosCount = friend.kudos,
                kudosGiven = friend.kudosGiven,
            )
        }
    val minutesAgo = status.lastSuccessMillis.takeIf { it > 0L }?.let { ((nowMillis - it) / 60_000L).toInt().coerceAtLeast(0) }
    return FriendsUi(
        cards = shown,
        followingCount = followed.size,
        loading = status.refreshing,
        offlineLine = if (status.offline) feedOfflineText(minutesAgo) else null,
        sharingOff = !sharing,
    )
}

/** "Today", "Yesterday", "Monday" (this week), "Dec 19" (earlier), "Dec 19, 2025" (another year). */
fun feedDayLabel(day: LocalDate, today: LocalDate): String {
    val daysAgo = ChronoUnit.DAYS.between(day, today)
    return when {
        daysAgo == 0L -> "Today"
        daysAgo == 1L -> "Yesterday"
        daysAgo in 2..6 -> day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
        day.year == today.year -> day.format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))
        else -> day.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH))
    }
}

/** "Today · Evening": the part of the day in sentence case ("Late night"). */
fun feedWhenLine(day: LocalDate, partOfDay: String, today: LocalDate): String =
    "${feedDayLabel(day, today)} · ${partOfDay.lowercase(Locale.ENGLISH).replaceFirstChar { it.titlecase(Locale.ENGLISH) }}"

/** "1 pause" / "No pauses" (TalkBack). */
fun pausesText(count: Int): String = when (count) {
    0 -> "No pauses"
    1 -> "1 pause"
    else -> "$count pauses"
}

/** TalkBack: "Ana, Today · Evening. Evening Study, Study. 2h 05m of focus, 1 pause, 10 min of breaks. No kudos yet." */
fun feedCardDescription(card: FeedCardUi): String {
    val breaks = if (card.breakMinutes <= 0) "no breaks" else "${card.breakMinutes} min of breaks"
    return "${card.name}, ${card.whenLine}. ${card.title}, ${card.category}. ${card.focus} of focus, " +
        "${pausesText(card.pauses).lowercase(Locale.ENGLISH)}, $breaks. ${feedKudosLine(card.kudosCount, card.kudosGiven)}."
}

/**
 * S3: the line beside a card's Kudos button. Followers see only how many, never who (the owner,
 * 26 Dec 2026): "No kudos yet", "Kudos from 3 people", "Kudos from you and 2 others".
 */
fun feedKudosLine(count: Int, given: Boolean): String {
    val others = (count - 1).coerceAtLeast(0)
    return when {
        given && others == 0 -> "Kudos from you"
        given -> "Kudos from you and $others ${if (others == 1) "other" else "others"}"
        count <= 0 -> "No kudos yet"
        count == 1 -> "Kudos from 1 person"
        else -> "Kudos from $count people"
    }
}

/** TalkBack's action on a card: "Give Ana kudos" / "Take back your kudos". */
fun kudosActionLabel(name: String, given: Boolean): String = if (given) "Take back your kudos" else "Give $name kudos"

const val KUDOS_BUTTON = "Kudos"

/** S3: one person who gave kudos on the user's own session (only the author sees who). */
data class KudosPersonUi(val uid: String, val name: String, /** "Today", "Yesterday", "Monday", "Dec 19". */ val dayLabel: String)

/** S3: the studio's kudos row and its list, newest first. */
data class StudioKudosUi(val people: List<KudosPersonUi>) {
    /** "Kudos from 3 people". */
    val title: String get() = if (people.size == 1) "Kudos from 1 person" else "Kudos from ${people.size} people"
    /** "Ana, Ben and 1 other". */
    val names: String get() = com.ayan.keepup.domain.usecase.GroupNames.listed(people.map { it.name })
}

/** S3: kudos couldn't be given or taken back (the card went back as it was). */
fun kudosProblemText(problem: com.ayan.keepup.domain.model.GroupProblem, takingBack: Boolean): String {
    val what = if (takingBack) "Couldn't take your kudos back" else "Couldn't give kudos"
    return when (problem) {
        com.ayan.keepup.domain.model.GroupProblem.OFFLINE -> "$what: you're offline. Try again once you're online."
        com.ayan.keepup.domain.model.GroupProblem.NOT_ALLOWED -> "$what. The session may have been taken off the feed. Pull down to see what's new."
        else -> "$what. Try again in a moment."
    }
}

const val KUDOS_LIST_TITLE = "Kudos"
const val KUDOS_LIST_NOTE = "Only you see who gave kudos. Your followers see how many."

/**
 * The studio's line under "Shared with followers" (S2): when followers see it ([releaseAt], the end
 * of the part of the day the session ended in at [endHour]), or that only the user does.
 */
fun studioShareLine(shared: Boolean, releaseAt: Long, nowMillis: Long, endHour: Int): String = when {
    !shared -> "Only you see this session"
    releaseAt <= nowMillis -> "Followers can see it, without the time"
    else -> when (com.ayan.keepup.domain.model.DayPart.ofHour(endHour)) {
        com.ayan.keepup.domain.model.DayPart.LATE_NIGHT -> "Followers see it after 5 am, without the time"
        com.ayan.keepup.domain.model.DayPart.NIGHT -> "Followers see it after midnight, without the time"
        else -> "Followers see it after this ${com.ayan.keepup.domain.model.DayPart.ofHour(endHour).label.lowercase(Locale.ENGLISH)}, without the time"
    }
}

const val FEED_SUBTITLE = "See what the people you follow got done."
const val FEED_HEADING = "Recent sessions"
const val FEED_HEADING_NOTE = "Last 30 days"
const val FEED_FOLLOW_TITLE = "Follow a friend"
const val FEED_FOLLOW_TEXT =
    "Sessions shared by people you follow show here: the title, focus time and when in the day. " +
        "Send your follow link or follow someone from a study group."
const val FEED_NOTHING_TITLE = "Nothing shared yet"
const val FEED_NOTHING_TEXT =
    "When the people you follow share a session, it shows here for 30 days. A session shows once that part of the day is over."
const val FEED_SHARING_OFF = "Your own sessions aren't shared. You can turn that on in Settings → Privacy."
const val FEED_LOADING = "Loading your friends' sessions…"

/** The offline line, with when the cards on screen were last brought up to date. */
fun feedOfflineText(minutesAgo: Int?): String = when (minutesAgo) {
    null -> "You're offline. Your friends' sessions show once you're connected."
    0, 1 -> "You're offline. Showing what was shared up to a minute ago."
    in 2..59 -> "You're offline. Showing what was shared up to $minutesAgo minutes ago."
    else -> "You're offline. Showing what was shared up to ${minutesAgo / 60} h ago."
}
