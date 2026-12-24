package com.ayan.keepup.core.util

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether Stoic is on screen (Part C step 16): MainActivity is the only activity, so it is visible
 * between its onStart and onStop. While visible, group news shows as banners inside the app; while
 * hidden, the background check shows it as notifications.
 */
@Singleton
class AppVisibility @Inject constructor() {
    private val state = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = state.asStateFlow()

    fun set(visible: Boolean) {
        state.value = visible
    }
}
