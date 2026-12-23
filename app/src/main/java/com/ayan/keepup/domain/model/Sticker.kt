package com.ayan.keepup.domain.model

import com.ayan.keepup.domain.usecase.FocusSpan

/**
 * Transparent stat stickers (Phase 4 T2), Stoic's version of Strava's stat sticker: put over
 * the user's own photo or video, or saved as a see-through PNG.
 */
enum class StickerLayout {
    /** Focus time, category and streak stacked, the focus line under them. */
    Stats,

    /** The session's title over a wide focus line (Strava's route line). */
    Line,

    /** "DAY 47" of a journey (T4) or of the current streak. */
    DayCount,

    /** One line: focus time · streak (or journey day), with the symbol. */
    Compact,

    /** The session as equal blocks, each bar its share of focus (T5; Strava's splits sticker). */
    FocusChart,

    /** The session's week, Monday to Sunday, one bar a day (T5). */
    WeekChart,

    /**
     * A milestone or new record the session reached (T4): offered only for such a session, and
     * never kept as the default layout for the next one.
     */
    Milestone,

    /**
     * A month's or year's totals (T9): "1,392 hours · 312 sessions · 41-day streak". Made from a
     * recap, never offered in a session's Sticker tab.
     */
    Totals;

    companion object {
        val DEFAULT = Stats
    }
}

/** White with a soft shadow (over photos), or dark ink (over light backgrounds). */
enum class StickerInk { Light, Dark }

/** The words and numbers on a sticker, already formatted. */
data class StickerContent(
    /** "Evening Deep Work". */
    val title: String,
    /** "2h 40m". */
    val focusTime: String,
    /** "Deep work". */
    val category: String,
    /** "Dec 22". */
    val dateLabel: String,
    /** Current daily streak in days (0 = none). */
    val streakDays: Int,
    /** The journey as of the session's day (T4): "Day 47 of JEE prep · 32 days to go"; null = none. */
    val journey: JourneyStamp? = null,
    /** What the Milestone layout celebrates (T4); null = the session reached none. */
    val milestone: MilestoneCard? = null,
    /** The session's focus line ([com.ayan.keepup.domain.usecase.FocusLine.spans]); empty = flat. */
    val spans: List<FocusSpan> = emptyList(),
    /** The user's note (T3), shown on the Line layout; null = none. */
    val note: String? = null,
    /** The Focus chart (T5); null = the session has no timeline. */
    val blocks: SessionBlocks? = null,
    /** The Week chart (T5); null = not worked out. */
    val week: WeekBars? = null,
    /** The Totals layout's words (T9); null = not a recap's sticker. */
    val totals: TotalsSticker? = null,
)

/** The session cut into equal blocks for the Focus chart sticker (T5). */
data class SessionBlocks(
    /** Share of focus (0..1) in each block, start to end. */
    val shares: List<Float>,
    /** "9:12 pm": when the session started. */
    val startClock: String,
    /** "11:52 pm": when it ended. */
    val endClock: String,
    /** "94% focused · 1 pause · 1 break". */
    val summary: String,
)

/**
 * The session's week (Monday to Sunday) for the Week chart sticker (T5), as of the session: later
 * sessions are left out, as the streak on the other stickers is.
 */
data class WeekBars(
    /** Credited seconds per day, Monday first (7 values). */
    val dailySeconds: List<Long>,
    /** The session's day, 0 = Monday. */
    val dayIndex: Int,
    /** "Dec 7": the week's Monday. */
    val mondayLabel: String,
    /** "12h 40m": the week so far. */
    val total: String,
    /** "2h 40m": the session's day. */
    val dayTotal: String,
    /** "4 days of focus · 7 sessions". */
    val summary: String,
)

/** The shape of what the editor exports. */
enum class StickerFrame(val width: Int, val height: Int, val label: String) {
    /** Instagram / WhatsApp story, 9:16. */
    Story(9, 16, "Story · 9:16"),

    /** Feed post, 4:5. */
    Post(4, 5, "Post · 4:5"),
}

/** What the sticker goes over. */
sealed interface StickerBackground {
    /** Nothing: a see-through PNG of the sticker alone ("Save sticker"). */
    data object None : StickerBackground

    /** The user's photo ([uri] = a content:// or file:// address). */
    data class Image(val uri: String) : StickerBackground

    /** The user's video (made into an MP4 of at most [StickerRequest.MAX_VIDEO_MS]). */
    data class Video(val uri: String) : StickerBackground
}

/**
 * Where the sticker sits in the frame, as fractions so the editor's preview and the exported file
 * (any size) agree: its centre ([centerX], [centerY] of the frame's width and height), its width
 * ([width] of the frame's width) and its turn in degrees.
 */
data class StickerPlacement(
    val centerX: Float = 0.5f,
    val centerY: Float = 0.62f,
    val width: Float = DEFAULT_WIDTH,
    val rotation: Float = 0f,
) {
    /** After a pinch/drag/twist: moved by ([dx], [dy]) fractions, scaled by [zoom], turned by [turn]. */
    fun moved(dx: Float, dy: Float, zoom: Float, turn: Float) = copy(
        centerX = (centerX + dx).coerceIn(0f, 1f),
        centerY = (centerY + dy).coerceIn(0f, 1f),
        width = (width * zoom).coerceIn(MIN_WIDTH, MAX_WIDTH),
        rotation = ((rotation + turn) % 360f),
    )

    companion object {
        const val DEFAULT_WIDTH = 0.72f
        const val MIN_WIDTH = 0.2f
        const val MAX_WIDTH = 1.4f
    }
}

/** One sticker export: a PNG (no background or a photo) or an MP4 (a video). */
data class StickerRequest(
    val sessionId: Long,
    val sessionStartMillis: Long,
    val layout: StickerLayout,
    val ink: StickerInk,
    val content: StickerContent,
    val background: StickerBackground = StickerBackground.None,
    val frame: StickerFrame = StickerFrame.Story,
    val placement: StickerPlacement = StickerPlacement(),
) {
    val extension: String get() = if (background is StickerBackground.Video) "mp4" else "png"

    companion object {
        /** Longer videos are cut to their first minute (a story shows up to 60 s). */
        const val MAX_VIDEO_MS = 60_000L
    }
}
