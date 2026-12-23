package com.ayan.keepup.domain.model

/**
 * The texts on a template (Figma "03 · Templates" and "03b · Photo posts"), already formatted.
 * @property title The session's title, "Evening Study" or the user's own (T3); templates show it in capitals.
 * @property note The user's short note, or null; drawn above the numbers (T3).
 * @property category "Study", "Deep work"…
 * @property dateLabel "24 May"
 * @property focusShort "2h 00m" (Halo, Minimal, the posts)
 * @property focusClock "02:00:00" (Film)
 * @property flipHours / flipMinutes "02" / "00" (Flip's two tiles)
 * @property journey "Day 47 of JEE prep" when the session is part of a journey (T4), else null.
 * @property countdown "32 days to go" / "Exam day" when the journey has an exam date.
 */
data class TemplateContent(
    val title: String,
    val category: String,
    val dateLabel: String,
    val focusShort: String,
    val focusClock: String,
    val flipHours: String,
    val flipMinutes: String,
    val pauses: Int,
    val breakMinutes: Int,
    val note: String? = null,
    val journey: String? = null,
    val countdown: String? = null,
)

/** What is made to share or save: the 9:16 video, or the 4:5 photo post. */
sealed interface StoryFormat {
    /** File extension: "mp4" or "png". */
    val extension: String

    data class Video(val template: VideoTemplate) : StoryFormat {
        override val extension get() = "mp4"
    }

    data class Post(val template: PostTemplate) : StoryFormat {
        override val extension get() = "png"
    }
}

/** Everything a shareable video or photo post needs; both are made from the finished time-lapse. */
data class StoryRequest(
    val sessionId: Long,
    val timelapsePath: String,
    val format: StoryFormat,
    val content: TemplateContent,
    /** Used for the saved file's name, e.g. stoic_20261212_1410.mp4. */
    val sessionStartMillis: Long,
)
