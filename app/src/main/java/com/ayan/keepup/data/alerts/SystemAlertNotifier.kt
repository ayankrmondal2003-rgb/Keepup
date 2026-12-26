package com.ayan.keepup.data.alerts

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ayan.keepup.MainActivity
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.NotificationColors
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.AlertChannel
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.domain.usecase.AlertTexts
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Group alerts as Android notifications (Part C step 16). Each kind of alert in each group is one
 * notification (tag = the alert's key), so a newer one replaces it, keeping the names it showed
 * ("Maya and Leo cheered you on"). A tap opens Ranks on that group; a nudge also has "Start a
 * session", which opens Record. Nothing here logs names.
 */
@Singleton
class SystemAlertNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val log: AppLogger,
) : AlertNotifier {

    private val manager = NotificationManagerCompat.from(context)
    private val state = MutableStateFlow(read())
    override val permitted: StateFlow<AlertNotifier.Permission> = state.asStateFlow()

    override fun refresh() {
        state.value = read()
    }

    private fun read() = AlertNotifier.Permission(
        needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        enabled = manager.areNotificationsEnabled(),
    )

    /**
     * Makes the three channels (Cheers, Nudges, Group updates), at every launch: Android keeps
     * the user's own choices for a channel that already exists, and lists them in its settings.
     */
    fun createChannels() {
        val channels = AlertChannel.entries.map { channel ->
            NotificationChannelCompat.Builder(channel.id, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(channel.title)
                .setDescription(channel.description)
                .build()
        }
        manager.createNotificationChannelsCompat(channels)
    }

    override fun show(alerts: List<GroupAlert>) {
        if (alerts.isEmpty()) return
        refresh()
        if (!state.value.allowed) return
        val showing = showingAlerts()
        alerts.forEach { alert -> post(showing[alert.key]?.let(alert::mergedWith) ?: alert) }
        log.info(TAG, "${alerts.size} notifications shown (${alerts.joinToString { it.kind.name.lowercase() }})")
    }

    override fun cancel(keys: Collection<String>) {
        keys.forEach { manager.cancel(it, NOTIFICATION_ID) }
    }

    override fun cancelGroup(groupId: String) {
        cancel(AlertKind.entries.map { GroupAlert.key(it, groupId) })
    }

    override fun cancelAll() {
        cancel(showingAlerts().keys)
    }

    /** Stoic's alert notifications still in the shade, by key, as they were shown. */
    private fun showingAlerts(): Map<String, GroupAlert> {
        val system = context.getSystemService(NotificationManager::class.java) ?: return emptyMap()
        return system.activeNotifications
            .filter { it.id == NOTIFICATION_ID && it.tag != null }
            .mapNotNull { shown ->
                val extras = shown.notification.extras
                val kind = AlertKind.entries.firstOrNull { it.name == extras.getString(EXTRA_KIND) } ?: return@mapNotNull null
                val groupId = extras.getString(EXTRA_GROUP) ?: return@mapNotNull null
                val alert = GroupAlert(
                    kind = kind,
                    groupId = groupId,
                    groupName = extras.getString(EXTRA_GROUP_NAME).orEmpty(),
                    names = extras.getStringArray(EXTRA_NAMES)?.toList().orEmpty(),
                    atMillis = shown.notification.`when`,
                )
                alert.key to alert
            }
            .toMap()
    }

    // show() returned early unless Android allows notifications.
    @SuppressLint("MissingPermission")
    private fun post(alert: GroupAlert) {
        val extras = Bundle().apply {
            putString(EXTRA_KIND, alert.kind.name)
            putString(EXTRA_GROUP, alert.groupId)
            putString(EXTRA_GROUP_NAME, alert.groupName)
            putStringArray(EXTRA_NAMES, alert.names.toTypedArray())
        }
        val builder = NotificationCompat.Builder(context, alert.kind.channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(NotificationColors.Accent.toArgb())
            .setContentTitle(AlertTexts.title(alert))
            .setContentText(AlertTexts.body(alert))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setWhen(alert.atMillis)
            .setShowWhen(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(alert, if (alert.kind == AlertKind.KUDOS) MainActivity.ACTION_OPEN_SESSION else MainActivity.ACTION_OPEN_GROUP, requestCode = 0))
            .addExtras(extras)
        if (alert.kind == AlertKind.NUDGE) {
            builder.addAction(0, AlertTexts.START_SESSION, openApp(alert, MainActivity.ACTION_RECORD, requestCode = 1))
        }
        manager.notify(alert.key, NOTIFICATION_ID, builder.build())
    }

    /** Opens Stoic (the one activity, or a new task) with [action]; the notification goes once used. */
    private fun openApp(alert: GroupAlert, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(action)
            .putExtra(MainActivity.EXTRA_GROUP_ID, alert.groupId)
            .putExtra(MainActivity.EXTRA_ALERT_KEY, alert.key)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        // One request code per notification and button, so each keeps its own extras.
        val code = alert.key.hashCode() * 2 + requestCode
        return PendingIntent.getActivity(context, code, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private val AlertChannel.id: String
        get() = when (this) {
            AlertChannel.CHEERS -> "cheers"
            AlertChannel.NUDGES -> "nudges"
            AlertChannel.GROUP_UPDATES -> "group_updates"
            AlertChannel.KUDOS -> "kudos"
        }

    private val AlertChannel.title: String
        get() = when (this) {
            AlertChannel.CHEERS -> "Cheers"
            AlertChannel.NUDGES -> "Nudges"
            AlertChannel.GROUP_UPDATES -> "Group updates"
            AlertChannel.KUDOS -> "Kudos"
        }

    private val AlertChannel.description: String
        get() = when (this) {
            AlertChannel.CHEERS -> "When a friend in your study groups cheers you on"
            AlertChannel.NUDGES -> "When a friend nudges you to focus today"
            AlertChannel.GROUP_UPDATES -> "When someone joins your group or it reaches its weekly goal"
            AlertChannel.KUDOS -> "When someone gives kudos to a session you shared"
        }

    private companion object {
        const val TAG = "KeepupAlerts"

        /** Every alert notification has this ID; its tag (the alert's key) tells them apart. */
        const val NOTIFICATION_ID = 16
        const val EXTRA_KIND = "com.ayan.keepup.alert.KIND"
        const val EXTRA_GROUP = "com.ayan.keepup.alert.GROUP"
        const val EXTRA_GROUP_NAME = "com.ayan.keepup.alert.GROUP_NAME"
        const val EXTRA_NAMES = "com.ayan.keepup.alert.NAMES"
    }
}
