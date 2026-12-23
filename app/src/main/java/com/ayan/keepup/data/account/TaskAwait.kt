package com.ayan.keepup.data.account

import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Waits for a Google Play services / Firebase [Task] without blocking a thread: the coroutine
 * sleeps until the task's listener fires. (A few lines instead of another library.)
 */
internal suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        when {
            task.isSuccessful -> continuation.resume(task.result)
            task.isCanceled -> continuation.cancel(CancellationException("Task was cancelled"))
            else -> continuation.resumeWithException(task.exception ?: IllegalStateException("Task failed"))
        }
    }
}
