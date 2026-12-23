package com.ayan.keepup.data.system

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import com.ayan.keepup.MainActivity
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.core.util.DoNotDisturb
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [DoNotDisturb] with an `AutomaticZenRule`: a rule that belongs to Stoic and shows up in
 * the phone's Do Not Disturb settings as "Stoic session". Stoic never touches the user's own
 * Do Not Disturb switch: it only turns its own rule on and off with `setAutomaticZenRuleState`
 * (Android 10+). Android combines all active rules, so the user's own settings still decide
 * what may come through (alarms, favourite contacts…), because the rule uses "Priority only"
 * without a policy of its own.
 *
 * The rule is created the first time it is turned on and found again by its condition id
 * (an app only sees its own rules). Android keeps it across restarts, so a rule left on by a
 * crash is turned off at the next launch (`KeepupApplication`).
 */
@Singleton
class AndroidDoNotDisturb @Inject constructor(
    @ApplicationContext private val context: Context,
    private val log: AppLogger,
) : DoNotDisturb {

    private val manager: NotificationManager = context.getSystemService(NotificationManager::class.java)

    override val supported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private val access = MutableStateFlow(readAccess())
    override val accessGranted: StateFlow<Boolean> = access.asStateFlow()

    override fun refreshAccess() {
        access.value = readAccess()
    }

    private fun readAccess(): Boolean = supported && manager.isNotificationPolicyAccessGranted

    // Synchronized: on and off calls from different threads must reach Android in order.
    @Synchronized
    override fun setActive(active: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        refreshAccess()
        if (!access.value) return
        try {
            // Nothing to turn off if the rule was never made (or the user deleted it).
            val id = findRule() ?: if (active) addRule() else null
            if (id == null) return
            val state = if (active) Condition.STATE_TRUE else Condition.STATE_FALSE
            manager.setAutomaticZenRuleState(id, Condition(CONDITION_ID, if (active) SUMMARY else "", state))
        } catch (e: SecurityException) {
            // The access was taken away in the meantime: Android removes the app's rules then.
            log.warn(TAG, "Do Not Disturb access is gone", e)
            access.value = false
        } catch (e: RuntimeException) {
            log.warn(TAG, "Couldn't turn Do Not Disturb ${if (active) "on" else "off"}", e)
        }
    }

    @Synchronized
    override fun removeRule() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        refreshAccess()
        if (!access.value) return
        try {
            findRule()?.let { id -> if (manager.removeAutomaticZenRule(id)) log.info(TAG, "Removed the Do Not Disturb rule $id") }
        } catch (e: RuntimeException) {
            log.warn(TAG, "Couldn't remove the Do Not Disturb rule", e)
        }
    }

    private fun findRule(): String? =
        manager.automaticZenRules.entries.firstOrNull { it.value.conditionId == CONDITION_ID }?.key

    private fun addRule(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        // Tapping the rule in the phone's settings opens Stoic (no settings screen of our own).
        val openStoic = ComponentName(context, MainActivity::class.java)
        val rule = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            // Android 15's "Modes" show a type and a line saying when the rule is on.
            AutomaticZenRule.Builder(RULE_NAME, CONDITION_ID)
                .setConfigurationActivity(openStoic)
                .setType(AutomaticZenRule.TYPE_OTHER)
                .setTriggerDescription(TRIGGER)
                .setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                .build()
        } else {
            AutomaticZenRule(
                RULE_NAME,
                /* owner = */ null,
                openStoic,
                CONDITION_ID,
                /* policy = */ null, // the user's own Do Not Disturb settings
                NotificationManager.INTERRUPTION_FILTER_PRIORITY,
                /* enabled = */ true,
            )
        }
        return manager.addAutomaticZenRule(rule).also { log.info(TAG, "Added the Do Not Disturb rule $it") }
    }

    private companion object {
        const val TAG = "StoicDnd"
        const val RULE_NAME = "Stoic session"
        const val SUMMARY = "Recording a session"
        const val TRIGGER = "While you record a session in Stoic"
        // Built by hand (not with BuildConfig) so it's the same in every build.
        val CONDITION_ID: Uri = Uri.Builder().scheme(Condition.SCHEME).authority("com.ayan.keepup").appendPath("session").build()
    }
}
