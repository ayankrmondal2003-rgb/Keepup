package com.ayan.keepup.domain.repository

import com.ayan.keepup.domain.model.GroupAlert
import kotlinx.coroutines.flow.StateFlow

/**
 * Shows group alerts as Android notifications (Part C step 16), one per kind per group: a new one
 * adds its names to the one still showing ("Maya and Leo cheered you on").
 *
 * The seam for push messages later: today the background check finds the alerts and hands them
 * here; a Cloud Functions + FCM version would hand the alerts from a push message to the same
 * [show], with nothing else changing.
 */
interface AlertNotifier {
    /** Whether Android lets Stoic show notifications right now (see [refresh]). */
    val permitted: StateFlow<Permission>

    /** Reads the permission again (the user may have changed it in Android's settings). */
    fun refresh()

    fun show(alerts: List<GroupAlert>)

    /** Takes away the notifications with these [com.ayan.keepup.domain.model.GroupAlert.key]s. */
    fun cancel(keys: Collection<String>)

    /** Takes away the group's notifications (the user left it). */
    fun cancelGroup(groupId: String)

    fun cancelAll()

    /** [needsPermission]: Android 13+, where the user grants POST_NOTIFICATIONS in a dialog. */
    data class Permission(val needsPermission: Boolean, val granted: Boolean, val enabled: Boolean) {
        val allowed: Boolean get() = (!needsPermission || granted) && enabled
    }
}

/** Runs the background check every 15 minutes while it is [wanted] (Part C step 16). */
interface AlertScheduler {
    fun schedule(wanted: Boolean)
}
