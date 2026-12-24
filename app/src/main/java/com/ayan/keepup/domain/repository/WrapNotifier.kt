package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.WrapNotice

/**
 * The weekly wrap's notification (Part C step 19), on its own "Weekly wrap" channel. Whether
 * Android allows notifications at all is [AlertNotifier.permitted], shared with the group alerts.
 */
interface WrapNotifier {
    /** Shows [notice] (a tap opens that week's wrap), replacing an older one; nothing when not allowed. */
    fun show(notice: WrapNotice)

    /** Takes the wrap's notification away (the wrap was opened). */
    fun cancel()
}

/**
 * Runs the weekly wrap's job (step 19) at the times `WeeklyWrap.nextRun` picks: Sunday 6 pm, a
 * late refresh at 11:30 pm, and when quiet hours end if they held the notification back.
 */
interface WrapScheduler {
    /**
     * While [wanted], keeps a waiting run as it is, or makes the first one in [firstRunInMillis];
     * otherwise takes it away. Called at every app start, so it must never replace a waiting run:
     * Android may have started Stoic just to do it.
     */
    fun schedule(wanted: Boolean, firstRunInMillis: Long)

    /** From inside a run: the next one, [inMillis] after this one ends. */
    fun next(inMillis: Long)
}
