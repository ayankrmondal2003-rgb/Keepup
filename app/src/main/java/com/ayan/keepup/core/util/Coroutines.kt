package com.ayan.keepup.core.util

import javax.inject.Qualifier

/**
 * A CoroutineScope that lives as long as the app process (not tied to any screen).
 * The recording engine runs in it, so leaving a screen never cancels a recording
 * half-way through saving a segment.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Dispatcher for blocking work such as reading video files (Dispatchers.IO in the app). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher
