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
    /** Video quality picked in Record's options (720p by default; 1080p only where the camera can). */
    val videoQuality: VideoQuality = VideoQuality.HD,
    /** The name on Profile ("Edit profile"); null until the user sets one. Only on this phone until accounts (Part C). */
    val displayName: String? = null,
    /** The 4 onboarding pages were finished or skipped (shown once, at the first launch). */
    val onboardingDone: Boolean = false,
    /** The sticker layout and ink picked last (Phase 4 T2); a new session's Sticker tab starts with them. */
    val stickerLayout: StickerLayout = StickerLayout.DEFAULT,
    val stickerInk: StickerInk = StickerInk.Light,
    /** Focus days a week that keep the weekly streak going (Phase 4 T7; owner's answer 3: default 3). */
    val weeklyStreakTarget: Int = DEFAULT_WEEKLY_STREAK_TARGET,
    /** Dark, light or the phone's mode (light Momentum, L1). */
    val appearance: Appearance = Appearance.DEFAULT,
    /**
     * "Do Not Disturb" in the Record preferences (Phase 3 A3): the user wants notifications
     * silenced while recording. It only works once Android's Do Not Disturb access is allowed.
     */
    val doNotDisturb: Boolean = false,
    /** "Lock mode" in the Record preferences (Phase 3 A4): pin Stoic to the screen during a session. */
    val lockMode: Boolean = false,
    /** Send crash reports (Part B step 12): on by default, Settings → Crash reports; release builds only. */
    val crashReports: Boolean = true,
    /** Study groups see "focusing now" while this phone records (Part C step 15b): on by default, Settings → Study groups. */
    val showFocusing: Boolean = true,
    /**
     * Settings → Privacy → Private profile (Part C step 18), off by default: study groups then see only the
     * name and this week's focus time (no today, no "focusing now"), and nobody can nudge the user.
     */
    val privateProfile: Boolean = false,
    /**
     * Settings → Privacy → Approve followers (Tier 2 S1): on, each new follower waits for the user's
     * OK; off, anyone with their follow link or a shared group's card follows at once.
     */
    val approveFollowers: Boolean = true,
    /**
     * Settings → Privacy → Share my sessions with followers (Tier 2 S2), off by default: the epoch ms it
     * was turned on (0 = off). Only sessions that ended from then on are shared by default.
     */
    val shareSessionsSince: Long = 0L,
    /** The Ranks chip last picked (S2: Ranks opens on it once the user follows someone); null = none yet. */
    val ranksChip: String? = null,
    /** Cheers and nudges sent up to this server time (epoch ms) were closed on Ranks (step 15b). */
    val notesSeenAt: Long = 0L,
    /** Settings → Notifications (Part C step 16): which kinds notify, each on by default. */
    val alertChannels: Set<AlertChannel> = AlertChannel.entries.toSet(),
    /** No notifications at night (step 16): on by default, 10 pm to 7 am. */
    val quietHours: QuietHours = QuietHours(),
    /** The "Get cheers and nudges" sheet was answered (Allow or Not now), so Ranks doesn't show it again. */
    val notificationsPromptDone: Boolean = false,
    /** Android's notification dialog was shown once; after a "no" it may not show again. */
    val notificationsAsked: Boolean = false,
    /** Settings → Notifications → Weekly wrap (Part C step 19): Sunday evening's "Your week in focus is ready". */
    val weeklyWrapAlert: Boolean = true,
    /** The week (its Monday, yyyymmdd) whose wrap was last announced in a notification; 0 = none yet. */
    val wrapNotifiedWeek: Int = 0,
    /** The week (its Monday, yyyymmdd) whose wrap was last opened; 0 = none yet. Progress stops offering it then. */
    val wrapSeenWeek: Int = 0,
) {
    val shareSessions: Boolean get() = shareSessionsSince > 0L

    companion object {
        const val DEFAULT_DAILY_GOAL_MINUTES = 6 * 60
        const val MAX_DISPLAY_NAME_LENGTH = 30
        const val DEFAULT_WEEKLY_STREAK_TARGET = 3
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
