package com.ayan.keepup.data.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ayan.keepup.core.util.AppLogger
import com.ayan.keepup.domain.repository.AlertScheduler
import com.ayan.keepup.domain.usecase.BackgroundAlerts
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
 * The background check (Part C step 16), run by WorkManager about every 15 minutes while online.
 * Android may run it later than that (Doze, battery saver); Stoic's process is started for it if
 * needed. WorkManager builds this class itself, so it takes what it needs from Hilt through
 * [Deps] instead of an @Inject constructor (that would need the hilt-work library).
 */
class GroupAlertWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun backgroundAlerts(): BackgroundAlerts
        fun logger(): AppLogger
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Deps::class.java)
        val said = try {
            deps.backgroundAlerts().run()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            deps.logger().warn(TAG, "background check failed", e)
            "failed"
        }
        deps.logger().info(TAG, "background check: $said")
        // Always "success": a missed check is simply done again 15 minutes later.
        return Result.success()
    }

    companion object {
        const val TAG = "KeepupAlerts"
        const val WORK_NAME = "group-alerts"
    }
}

/** [AlertScheduler] with WorkManager: one unique periodic job, kept as it is while wanted. */
@Singleton
class WorkManagerAlertScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val log: AppLogger,
) : AlertScheduler {
    override fun schedule(wanted: Boolean) {
        val work = WorkManager.getInstance(context)
        if (wanted) {
            val request = PeriodicWorkRequestBuilder<GroupAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            // KEEP: an already scheduled check keeps its timing (this runs at every app start).
            work.enqueueUniquePeriodicWork(GroupAlertWorker.WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            log.info(GroupAlertWorker.TAG, "background check on (every 15 min, online)")
        } else {
            work.cancelUniqueWork(GroupAlertWorker.WORK_NAME)
            log.info(GroupAlertWorker.TAG, "background check off")
        }
    }
}
