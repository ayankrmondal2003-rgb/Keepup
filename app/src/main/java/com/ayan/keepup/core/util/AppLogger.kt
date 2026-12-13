package com.ayan.keepup.core.util

import android.util.Log
import javax.inject.Inject

/** Logging behind an interface so pure-Kotlin classes (and their JVM tests) can log too. */
interface AppLogger {
    fun info(tag: String, message: String)
    fun warn(tag: String, message: String, error: Throwable? = null)
}

/** Writes to Logcat (filter by tag "Keepup…" in Android Studio). */
class LogcatLogger @Inject constructor() : AppLogger {
    override fun info(tag: String, message: String) {
        Log.i(tag, message)
    }

    override fun warn(tag: String, message: String, error: Throwable?) {
        Log.w(tag, message, error)
    }
}
