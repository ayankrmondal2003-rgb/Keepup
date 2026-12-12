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
) {
    companion object {
        const val DEFAULT_DAILY_GOAL_MINUTES = 6 * 60
    }
}
