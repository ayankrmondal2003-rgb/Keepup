package com.ayan.keepup

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application entry point. @HiltAndroidApp makes Hilt generate the app-wide
 * dependency container that every @AndroidEntryPoint (activity, etc.) draws from.
 */
@HiltAndroidApp
class KeepupApplication : Application()
