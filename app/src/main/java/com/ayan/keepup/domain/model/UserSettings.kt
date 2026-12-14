package com.ayan.keepup.domain.model

/** Small user preferences, stored with DataStore. */
data class UserSettings(
    /** Daily goal for the Home progress ring. Mockup shows "goal 6h". */
    val dailyGoalMinutes: Int = DEFAULT_DAILY_GOAL_MINUTES,
    /** "✓ Dim screen" toggle on Setup. */
    val dimScreenWhileRecording: Boolean = true,
    /** Remember the camera the user picked last time. */
    val useFrontCamera: Boolean = false,
    /** Pre-select the last subject on Setup. */
    val lastSubject: String? = null,
    /** How long the original recordings stay after the time-lapse is made. */
    val keepFullRecordings: KeepFullRecordings = KeepFullRecordings.DEFAULT,
    /** The timer picked on Setup last time (mode and its minutes). */
    val timer: TimerSettings = TimerSettings(),
    /** The background sound picked on Setup last time. */
    val ambientSound: AmbientSound = AmbientSound.Silence,
) {
    companion object {
        const val DEFAULT_DAILY_GOAL_MINUTES = 6 * 60
    }
}

/**
 * "Keep full recordings for 1 / 3 / 7 days / forever". After that the original segments
 * are deleted, but only once the session's time-lapse exists; the time-lapse, thumbnail
 * and credited time always stay.
 */
enum class KeepFullRecordings(val days: Int?, val label: String) {
    ONE_DAY(1, "1 day"),
    THREE_DAYS(3, "3 days"),
    SEVEN_DAYS(7, "7 days"),
    FOREVER(null, "forever");

    /**
     * Sessions that ended before this moment may lose their full video; null = never.
     * Days are counted as 24-hour periods from [nowMillis].
     */
    fun cutoffMillis(nowMillis: Long): Long? = days?.let { nowMillis - it * 24L * 60 * 60 * 1000 }

    companion object {
        val DEFAULT = THREE_DAYS
    }
}
