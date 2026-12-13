package com.ayan.keepup.feature.circle

import androidx.compose.ui.graphics.Color
import com.ayan.keepup.core.designsystem.theme.FocusColors

/*
 * What the Study circle screen shows. For now it is FAKE data copied from
 * 06_StudyCircle.html (no accounts or backend in this phase). Plain classes, so real
 * data can replace [FakeCircle] later without touching the layout.
 */

data class CircleData(
    /** "jee crew · 12 friends". */
    val groupLine: String,
    val goalDoneHours: Int,
    val goalHours: Int,
    /** Each friend's share of the goal bar (fraction of the whole bar) and colour. */
    val goalParts: List<Pair<Float, Color>>,
    /** "24 more hours and everyone unlocks the sunday wrap". */
    val goalNote: String,
    val studyingNow: List<CircleFriend>,
    val post: CirclePost,
    val nudge: CircleNudge,
)

/** A friend in "in the library now": initial, name, how long they've been studying. */
data class CircleFriend(val initial: String, val name: String, val studyingFor: String, val color: Color)

/** A finished session someone shared ("riya · physics · 1h ago"). */
data class CirclePost(
    val author: String,
    val subject: String,
    val whenText: String,
    val title: String,
    /** Polaroid caption: the session's credited time. */
    val duration: String,
    val cheers: Int,
    val notes: Int,
)

/** The butter card: someone who hasn't studied yet today. */
data class CircleNudge(val initial: String, val text: String)

object FakeCircle {
    val data = CircleData(
        groupLine = "jee crew · 12 friends",
        goalDoneHours = 96,
        goalHours = 120,
        goalParts = listOf(
            0.20f to FocusColors.LilacSelectedBorder, 0.18f to FocusColors.Terracotta, 0.15f to FocusColors.Sage,
            0.13f to FocusColors.Mustard, 0.14f to FocusColors.LilacMid,
        ),
        goalNote = "24 more hours and everyone unlocks the sunday wrap",
        studyingNow = listOf(
            CircleFriend("r", "riya", "2h 05m", FocusColors.Blush),
            CircleFriend("a", "arjun", "1h 32m", FocusColors.SageLight),
            CircleFriend("k", "kabir", "18m", FocusColors.Butter),
        ),
        post = CirclePost(
            author = "riya", subject = "physics", whenText = "1h ago",
            title = "rotational mechanics, done and dusted", duration = "3h 15m", cheers = 14, notes = 3,
        ),
        nudge = CircleNudge("m", "meera hasn't opened her books yet today"),
    )
}
