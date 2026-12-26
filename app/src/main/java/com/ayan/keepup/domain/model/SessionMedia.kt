package com.ayan.keepup.domain.model

/**
 * Everything a session has besides its recorded segments: the thumbnail, the
 * time-lapse made from it, and the templates chosen in the Time-lapse studio (video and photo post).
 *
 * Stored on the session row but written separately from the rest of the session
 * ([com.ayan.keepup.domain.repository.SessionRepository.updateMedia]), so a time-lapse
 * finishing and, say, the studio saving the session can never overwrite each other.
 *
 * @property thumbnailPath a small JPEG of one frame (template thumbnails, the Studio list).
 * @property timelapseError a short reason, shown with "Try again" when [timelapseStatus] is FAILED; when DONE,
 *   why a 1080p session's time-lapse was made in 720p (`MakeTimelapse.MADE_720_*`), else null.
 * @property timelapseSeconds the length the time-lapse is made at ([TimelapseLength.forFocus]).
 * @property fullVideoDeletedAtMillis set when the storage setting removed the original
 *   segments. From then on the time-lapse is the session's only video.
 */
data class SessionMedia(
    val thumbnailPath: String? = null,
    val timelapseStatus: TimelapseStatus = TimelapseStatus.NONE,
    val timelapsePath: String? = null,
    val timelapseError: String? = null,
    val timelapseSeconds: Int = TimelapseLength.MAX_SECONDS,
    val template: VideoTemplate = VideoTemplate.DEFAULT,
    val postTemplate: PostTemplate = PostTemplate.DEFAULT,
    val fullVideoDeletedAtMillis: Long? = null,
) {
    val hasFullVideo: Boolean get() = fullVideoDeletedAtMillis == null
}

enum class TimelapseStatus {
    /** Not made yet. */
    NONE,

    /** Being made right now (only while Stoic is open). Found on launch → the app closed mid-way. */
    MAKING,

    /** Finished and checked playable; [SessionMedia.timelapsePath] points at it. */
    DONE,

    /** Something went wrong; the original video is untouched and the user can retry. */
    FAILED,
}

/**
 * The time-lapse's length is automatic (owner's decision, 14 Dec 2026): it grows with the
 * session, one second per four minutes of focus, between 15 and 30 seconds.
 */
object TimelapseLength {
    const val MIN_SECONDS = 15
    const val MAX_SECONDS = 30
    private const val FOCUS_SECONDS_PER_SECOND = 4 * 60

    /** 1 h 12 m of focus → 18 s; under an hour → 15 s; 2 h or more → 30 s. */
    fun forFocus(creditedSeconds: Long): Int =
        (creditedSeconds / FOCUS_SECONDS_PER_SECOND).toInt().coerceIn(MIN_SECONDS, MAX_SECONDS)
}

/** The video templates in the Time-lapse studio (Figma "03 · Templates"). */
enum class VideoTemplate(val label: String) {
    Halo("Halo"), Film("Film"), Flip("Flip"), Minimal("Minimal");

    companion object {
        val DEFAULT = Halo
    }
}

/** The photo post templates in the Time-lapse studio (Figma "03b · Photo posts", 4:5). */
enum class PostTemplate(val label: String) {
    Ledger("Ledger"), Split("Split"), Dial("Dial"), Stamp("Stamp");

    companion object {
        val DEFAULT = Ledger
    }
}
