package com.ayan.keepup.feature.studio

import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.JourneyStamp
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.TemplateContent
import com.ayan.keepup.domain.model.TimelapseStatus
import com.ayan.keepup.domain.usecase.MakeTimelapse
import com.ayan.keepup.domain.usecase.TimelapsePlanner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import com.ayan.keepup.domain.usecase.SessionTitler
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

/**
 * The Studio grid: "This week" (sessions started since this Monday) and "Earlier", newest first.
 * Each card's state comes from the session's time-lapse; [progress] is [MakeTimelapse.progress]
 * (0..1 for the exports running now). Empty sections are left out.
 */
fun studioSections(
    sessions: List<ProductivitySession>,
    progress: Map<Long, Float>,
    today: LocalDate,
    zone: ZoneId,
): List<StudioSection> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val (thisWeek, earlier) = sessions.sortedByDescending { it.startTimeMillis }
        .partition { !Instant.ofEpochMilli(it.startTimeMillis).atZone(zone).toLocalDate().isBefore(monday) }
    return listOf("This week" to thisWeek, "Earlier" to earlier)
        .filter { it.second.isNotEmpty() }
        .map { (title, list) -> StudioSection(title, sessionCount(list.size), list.map { studioClip(it, progress[it.id], zone) }) }
}

/** The Studio tab's page: the newest clip as the Latest card, and the sections without it. */
data class StudioPage(val latest: StudioClip?, val sections: List<StudioSection>)

/**
 * Takes the newest clip out for the Latest card (drawing 04: it is not repeated in the grid). A
 * section left without cards goes; the captions keep counting all of a section's sessions.
 */
fun studioPage(sections: List<StudioSection>): StudioPage {
    val latest = sections.firstOrNull()?.clips?.firstOrNull() ?: return StudioPage(null, sections.filter { it.clips.isNotEmpty() })
    val rest = sections
        .mapIndexed { i, section -> if (i == 0) section.copy(clips = section.clips.drop(1)) else section }
        .filter { it.clips.isNotEmpty() }
    return StudioPage(latest, rest)
}

/** "1 session", "3 sessions". */
fun sessionCount(n: Int): String = if (n == 1) "1 session" else "$n sessions"

/** One card: "Evening study" / "Dec 21 · Study" / "2h 00m" and the time-lapse's state. */
fun studioClip(session: ProductivitySession, making: Float?, zone: ZoneId): StudioClip {
    val media = session.media
    val start = Instant.ofEpochMilli(session.startTimeMillis).atZone(zone)
    // The time-lapse is planned from the saved video, which is the credited time.
    val clipMs = TimelapsePlanner.plan(session.creditedSeconds * 1000, media.timelapseSeconds)?.outputMs ?: 0
    val state = when {
        media.timelapseStatus == TimelapseStatus.DONE && media.timelapsePath != null ->
            ClipState.Ready(clipLabel((clipMs / 1000.0).roundToInt().coerceAtLeast(1)))
        media.timelapseStatus == TimelapseStatus.FAILED -> ClipState.Failed
        session.creditedSeconds <= 0 || !media.hasFullVideo -> ClipState.NoVideo
        media.timelapseStatus == TimelapseStatus.MAKING || making != null ->
            ClipState.Making(making?.let { (it * 100).toInt().coerceIn(0, 99) })
        else -> ClipState.NotMade
    }
    return StudioClip(
        sessionId = session.id,
        title = SessionTitler.title(session, zone),
        subtitle = listOf(start.format(DAY_FORMAT), session.subject.trim()).filter { it.isNotEmpty() }.joinToString(" · "),
        focusTime = formatStudyTime(session.creditedSeconds),
        thumbnailPath = media.thumbnailPath,
        state = state,
    )
}

// ---- Time-lapse studio ----

/** The categories offered first in the studio (owner's decision 8); the user can add their own. */
val DEFAULT_CATEGORIES = listOf("Study", "Deep work", "Reading", "Other")

private val DATE_LABEL = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

/** Under "Time-lapse studio": "Evening Study · May 24" (the session's title, T3). */
fun studioSubtitle(title: String, startMillis: Long, zone: ZoneId): String =
    "$title · ${Instant.ofEpochMilli(startMillis).atZone(zone).format(DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH))}"

/**
 * The category chips: the defaults, then the session's own, then the user's other ones
 * (most recent first), each once (ignoring case).
 */
fun categoryChoices(current: String, recent: List<String>): List<String> {
    // The session's own spelling wins over an older one that differs only in case.
    val all = DEFAULT_CATEGORIES + current.trim() + recent.map { it.trim() }
    return all.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.ENGLISH) }
}

/** Everything the video templates and photo posts write, from the session. */
fun templateContent(
    title: String,
    startMillis: Long,
    creditedSeconds: Long,
    category: String,
    pauses: Int,
    breakMinutes: Int,
    zone: ZoneId,
    note: String? = null,
    /** The running journey as of the session's day (T4), or null. */
    journey: JourneyStamp? = null,
): TemplateContent {
    val hours = creditedSeconds / 3600
    val minutes = (creditedSeconds / 60) % 60
    val seconds = creditedSeconds % 60
    return TemplateContent(
        title = title,
        category = category.trim().ifEmpty { DEFAULT_CATEGORIES.first() },
        dateLabel = Instant.ofEpochMilli(startMillis).atZone(zone).format(DATE_LABEL),
        focusShort = formatStudyTime(creditedSeconds),
        focusClock = "%02d:%02d:%02d".format(hours, minutes, seconds),
        flipHours = "%02d".format(hours),
        flipMinutes = "%02d".format(minutes),
        pauses = pauses,
        breakMinutes = breakMinutes,
        note = note?.trim()?.ifEmpty { null },
        journey = journey?.dayLine,
        countdown = journey?.countdown,
    )
}

/** The pill next to the title: "18s clip" (the time-lapse's real length). */
fun clipLabel(seconds: Int): String = "${seconds}s clip"

/** Under the clip when a 1080p session's time-lapse was made in 720p (the reason is kept by MakeTimelapse). */
fun timelapseNote(status: TimelapseStatus, note: String?): String? = when {
    status != TimelapseStatus.DONE -> null
    note == MakeTimelapse.MADE_720_FOR_SPACE -> "Made in 720p to save space."
    note == MakeTimelapse.MADE_720_AFTER_FAILURE -> MADE_IN_720_LINE
    else -> null
}

/** A 1080p session's video or time-lapse that this phone could only make in 720p. */
const val MADE_IN_720_LINE = "Made in 720p: this phone couldn't make it in 1080p."

/** Under the pauses in the studio's numbers: "Pause" for one (drawing 04c), else "Pauses". */
fun pausesLabel(pauses: Int): String = if (pauses == 1) "Pause" else "Pauses"

/** How much of the score ring is sage: "92" → 0.92 (0 when it isn't a number). */
fun scoreFraction(score: String): Float = ((score.toIntOrNull() ?: 0) / 100f).coerceIn(0f, 1f)

// ---- Focus quality (Phase 4 T8; not in Figma) -----------------------------------------------------

/** The studio's focus quality card: "82" in the ring, "Steady focus", and the gentle facts behind it. */
data class FocusQualityUi(val score: String, val words: String, val detail: String)

/** Facts only, never blame: "On camera the whole time · 1 pause", "On camera 84% of the time · no pauses". */
fun qualityDetail(cameraPercent: Int, pauses: Int, endedEarly: Boolean): String {
    val camera = if (cameraPercent >= WHOLE_TIME_PERCENT) "On camera the whole time" else "On camera $cameraPercent% of the time"
    val pauseText = when (pauses) {
        0 -> "no pauses"
        1 -> "1 pause"
        else -> "$pauses pauses"
    }
    return listOfNotNull(camera, pauseText, "the phone ended it early".takeIf { endedEarly }).joinToString(" · ")
}

/** Shown under the card on "How it works". */
const val QUALITY_EXPLAINER =
    "It starts at 100 and drops a little for time off camera, pauses, and very short sessions. Breaks you take never count against it."

/** The camera starts a moment after Start, so a few percent short still reads as the whole time. */
private const val WHOLE_TIME_PERCENT = 97
