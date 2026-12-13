package com.ayan.keepup.domain.model

/**
 * Everything a session has besides its recorded segments: the thumbnail, the
 * time-lapse made from it, and the look chosen on the Recap screen.
 *
 * Stored on the session row but written separately from the rest of the session
 * ([com.ayan.keepup.domain.repository.SessionRepository.updateMedia]), so a time-lapse
 * finishing and, say, the recap saving the session can never overwrite each other.
 *
 * @property thumbnailPath a small JPEG of one frame, for the Home polaroid and the recap.
 * @property timelapseError a short reason, shown with Retry when [timelapseStatus] is FAILED.
 * @property fullVideoDeletedAtMillis set when the storage setting removed the original
 *   segments. From then on the time-lapse is the session's only video.
 */
data class SessionMedia(
    val thumbnailPath: String? = null,
    val timelapseStatus: TimelapseStatus = TimelapseStatus.NONE,
    val timelapsePath: String? = null,
    val timelapseError: String? = null,
    val timelapseLength: TimelapseLength = TimelapseLength.DEFAULT,
    val style: RecapStyle = RecapStyle.DEFAULT,
    val frame: RecapFrame = RecapFrame.DEFAULT,
    val fullVideoDeletedAtMillis: Long? = null,
) {
    val hasFullVideo: Boolean get() = fullVideoDeletedAtMillis == null
}

enum class TimelapseStatus {
    /** Not made yet. */
    NONE,

    /** Being made right now (only while Keepup is open). Found on launch → the app closed mid-way. */
    MAKING,

    /** Finished and checked playable; [SessionMedia.timelapsePath] points at it. */
    DONE,

    /** Something went wrong; the original video is untouched and the user can retry. */
    FAILED,
}

/** The time-lapse lengths offered on the Recap screen. */
enum class TimelapseLength(val seconds: Int) {
    S30(30), S45(45), S60(60);

    companion object {
        val DEFAULT = S30

        fun fromSeconds(seconds: Int): TimelapseLength = entries.firstOrNull { it.seconds == seconds } ?: DEFAULT
    }
}

/** The "style" chips on the Recap screen: what is drawn over the video. */
enum class RecapStyle(val label: String) {
    Minimal("Minimal"), Journal("Journal"), Clock("Clock"), None("None");

    companion object {
        val DEFAULT = Journal
    }
}

/** The "frame" swatches on the Recap screen: the polaroid's paper colour. */
enum class RecapFrame(val label: String) {
    White("white"), Blush("blush"), Sage("sage"), Lilac("lilac");

    companion object {
        val DEFAULT = White
    }
}
