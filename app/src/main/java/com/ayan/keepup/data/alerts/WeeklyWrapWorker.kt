package com.ayan.keepup.data.alerts

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ayan.keepup.MainActivity
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.NotificationColors
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.model.WrapNotice
import com.ayan.keepup.domain.repository.AlertNotifier
import com.ayan.keepup.domain.repository.WrapNotifier
import com.ayan.keepup.domain.repository.WrapScheduler
import com.ayan.keepup.domain.usecase.WeeklyWrapRun
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * The weekly wrap's job (Part C step 19): Sunday at 6 pm, 11:30 pm, and when quiet hours end if
 * they held the notification back. Each run asks for the next one (see [WorkManagerWrapScheduler]).
 * As [GroupAlertWorker], it takes its objects from Hilt through [Deps].
 */
class WeeklyWrapWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun weeklyWrapRun(): WeeklyWrapRun
        fun scheduler(): WrapScheduler
        fun logger(): AppLogger
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Deps::class.java)
        try {
            deps.logger().info(TAG, "weekly wrap: ${deps.weeklyWrapRun().run()}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            deps.logger().warn(TAG, "weekly wrap failed", e)
            // Still a next run: a week without its job would end the chain.
            deps.scheduler().next(RETRY_MS)
        }
        // Always "success": a failed run would also fail the next one chained after it.
        return Result.success()
    }

    companion object {
        const val TAG = "KeepupWrap"
        const val WORK_NAME = "weekly-wrap"
        private const val RETRY_MS = 60 * 60 * 1000L
    }
}

/**
 * [WrapScheduler] with WorkManager: one unique one-off job at a time. App starts keep a waiting run
 * (KEEP), so a process Android started for the job doesn't cancel it; a run chains the next one
 * after itself (APPEND_OR_REPLACE), so it never cancels itself either. Android may run it a little
 * later than asked (Doze).
 */
@Singleton
class WorkManagerWrapScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val log: AppLogger,
) : WrapScheduler {
    override fun schedule(wanted: Boolean, firstRunInMillis: Long) {
        val work = WorkManager.getInstance(context)
        if (wanted) {
            work.enqueueUniqueWork(WeeklyWrapWorker.WORK_NAME, ExistingWorkPolicy.KEEP, request(firstRunInMillis))
            log.info(WeeklyWrapWorker.TAG, "weekly wrap job on")
        } else {
            work.cancelUniqueWork(WeeklyWrapWorker.WORK_NAME)
            log.info(WeeklyWrapWorker.TAG, "weekly wrap job off")
        }
    }

    /** Only from inside a run (the worker): from anywhere else it would wait behind the run still queued. */
    override fun next(inMillis: Long) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WeeklyWrapWorker.WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request(inMillis))
        log.info(WeeklyWrapWorker.TAG, "next weekly wrap run in ${inMillis / 60_000} min")
    }

    /** Debug probe: a run now in place of the queued one, so the job stays a single run long. */
    fun runNow() {
        WorkManager.getInstance(context).enqueueUniqueWork(WeeklyWrapWorker.WORK_NAME, ExistingWorkPolicy.REPLACE, request(0))
        log.info(WeeklyWrapWorker.TAG, "weekly wrap run now (debug)")
    }

    private fun request(delayMillis: Long) = OneTimeWorkRequestBuilder<WeeklyWrapWorker>()
        .setInitialDelay(delayMillis.coerceAtLeast(0), TimeUnit.MILLISECONDS)
        .build()
}

/** The wrap's notification (step 19): one at a time on the "Weekly wrap" channel; a tap opens that week. */
@Singleton
class SystemWrapNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permission: AlertNotifier,
    private val log: AppLogger,
) : WrapNotifier {

    private val manager = NotificationManagerCompat.from(context)

    /** Made at every launch, as the alert channels: Android keeps the user's own choices for it. */
    fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Weekly wrap")
                .setDescription("On Sunday evening, when your week in focus is ready to look at and share")
                .build(),
        )
    }

    // Shown only when Android allows notifications (checked first).
    @SuppressLint("MissingPermission")
    override fun show(notice: WrapNotice) {
        permission.refresh()
        if (!permission.permitted.value.allowed) return
        val intent = Intent(context, MainActivity::class.java)
            .setAction(MainActivity.ACTION_OPEN_WRAP)
            .putExtra(MainActivity.EXTRA_WEEK, notice.monday)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val open = PendingIntent.getActivity(context, REQUEST_CODE, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(NotificationColors.Accent.toArgb())
            .setContentTitle(notice.title)
            .setContentText(notice.body)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        manager.notify(TAG_WRAP, NOTIFICATION_ID, notification)
        log.info(WeeklyWrapWorker.TAG, "weekly wrap notification shown")
    }

    override fun cancel() {
        manager.cancel(TAG_WRAP, NOTIFICATION_ID)
    }

    private companion object {
        const val CHANNEL_ID = "weekly_wrap"
        const val TAG_WRAP = "wrap"
        const val NOTIFICATION_ID = 19
        const val REQUEST_CODE = 19
    }
}
