package com.ayan.keepup.domain.usecase

import com.ayan.keepup.domain.model.ProductivitySession
import kotlin.math.roundToInt

/**
 * "Steady focus · 82": words with a 0–100 score (owner's answer 4), never shaming.
 * [cameraPercent] = recorded focus as a share of the time between start and end, breaks left out.
 */
data class FocusQualityScore(val score: Int, val words: String, val cameraPercent: Int = 100)

/**
 * How undisturbed a session was (Phase 4 T1, shown in T8). Starts at 100 and takes off:
 * - up to 40 for time between start and end (breaks left out) that wasn't recorded focus,
 * - up to 30 for pauses, 8 per pause per hour of focus (at least half an hour counted),
 * - 10 when something cut the session short (crash, camera, storage),
 * - up to 10 for sessions under 15 minutes (too short to say much).
 * Sessions under a minute get no score (null).
 */
object FocusQuality {

    fun score(session: ProductivitySession, stats: SessionStats): FocusQualityScore? {
        val credited = session.creditedSeconds
        val end = session.endTimeMillis ?: return null
        if (credited < MIN_SECONDS) return null

        val activeSeconds = ((end - session.startTimeMillis) / 1000.0 - stats.breakSeconds).coerceAtLeast(credited.toDouble())
        val share = credited / activeSeconds
        val focusHours = (credited / 3600.0).coerceAtLeast(0.5)

        var score = 100.0
        score -= 40 * (1 - share)
        score -= (8 * stats.pauses / focusHours).coerceAtMost(30.0)
        if (session.wasInterrupted) score -= 10
        val minutes = credited / 60.0
        if (minutes < 15) score -= 10 * (1 - minutes / 15)
        val result = score.roundToInt().coerceIn(0, 100)
        return FocusQualityScore(result, words(result), (share * 100).roundToInt().coerceIn(0, 100))
    }

    fun words(score: Int): String = when {
        score >= 85 -> "Deep focus"
        score >= 70 -> "Steady focus"
        score >= 50 -> "Good focus"
        else -> "Focus in short bursts"
    }

    private const val MIN_SECONDS = 60L
}
