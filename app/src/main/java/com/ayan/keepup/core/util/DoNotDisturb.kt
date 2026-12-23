package com.ayan.keepup.core.util

import kotlinx.coroutines.flow.StateFlow

/**
 * Phase 3 A3: Stoic's own Do Not Disturb rule ("Stoic session"), switched on while the
 * camera records and off otherwise. Behind an interface so the "when" logic stays
 * testable without Android.
 */
interface DoNotDisturb {
    /** False below Android 10, where an app can't add a rule of its own without an old, deprecated service. */
    val supported: Boolean

    /** Whether the user allowed Stoic to manage Do Not Disturb (Android's "Do Not Disturb access"). */
    val accessGranted: StateFlow<Boolean>

    /** Reads the access again, e.g. when the user comes back from Android's settings screen. */
    fun refreshAccess()

    /** Turns the rule on or off. Does nothing without access. Blocking (a quick call into Android). */
    fun setActive(active: Boolean)

    /**
     * Deletes the rule from the phone's Do Not Disturb settings, when the user switches the
     * feature off, so no "Stoic session" is left there. [setActive] makes it again when needed.
     */
    fun removeRule()
}
