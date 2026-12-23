package com.ayan.keepup.data.sync

import android.content.Context
import com.ayan.keepup.core.util.AppLogger
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app's one Cloud Firestore instance (sync, groups), set up on first use. Null without
 * google-services.json (no Firebase app). The memory cache keeps no copy of documents on the
 * phone between runs: the sessions live in Stoic's own database, and groups are read live.
 */
@Singleton
class FirestoreProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val log: AppLogger,
) {
    val available: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    val firestore: FirebaseFirestore? by lazy {
        if (!available) return@lazy null
        FirebaseFirestore.getInstance().apply {
            try {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                    .build()
            } catch (e: IllegalStateException) {
                // Already in use in this process (the debug rules probe): keep its settings.
                log.warn("KeepupSync", "Firestore settings already set", e)
            }
        }
    }

    companion object {
        /** No connection, or the server took too long: try again later. */
        fun isOffline(e: FirebaseFirestoreException) =
            e.code == FirebaseFirestoreException.Code.UNAVAILABLE || e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
    }
}
