package com.ayan.keepup.domain.model

/**
 * The texts on a template (Figma "03 · Templates" and "03b · Photo posts"), already formatted.
 * @property sessionLabel "Evening study" (part of day + category); templates show it in capitals.
 * @property category "Study", "Deep work"…
 * @property dateLabel "24 May"
 * @property focusShort "2h 00m" (Halo, Minimal, the posts)
 * @property focusClock "02:00:00" (Film)
 * @property flipHours / flipMinutes "02" / "00" (Flip's two tiles)
 */
data class TemplateContent(
    val sessionLabel: String,
    val category: String,
    val dateLabel: String,
    val focusShort: String,
    val focusClock: String,
    val flipHours: String,
    val flipMinutes: String,
    val pauses: Int,
    val breakMinutes: Int,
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
