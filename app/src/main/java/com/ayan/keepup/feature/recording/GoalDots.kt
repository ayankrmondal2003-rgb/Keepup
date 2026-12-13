package com.ayan.keepup.feature.recording

import com.ayan.keepup.core.designsystem.component.DotState

/**
 * The four dots under the recording timer: quarters of today's goal
 * (decision log). A quarter that's been reached is filled; the one being worked
 * on is faded; the rest are empty rings. [progress] is today's time ÷ goal
 * (0.6 = 60 %); past 1 every dot is filled.
 */
fun goalDots(progress: Float, quarters: Int = 4): List<DotState> = List(quarters) { i ->
    val start = i.toFloat() / quarters
    val end = (i + 1).toFloat() / quarters
    when {
        progress >= end -> DotState.Done
        progress >= start -> DotState.Current
        else -> DotState.Upcoming
    }
}
