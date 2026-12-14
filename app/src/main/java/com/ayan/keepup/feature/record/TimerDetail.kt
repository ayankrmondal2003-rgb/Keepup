package com.ayan.keepup.feature.record

import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings

/** The numbers in the timer line that can be tapped to change them. */
enum class TimerField { COUNTDOWN, FOCUS, REST, ROUNDS }

/** One piece of the timer line; [field] is set on the tappable numbers. */
data class DetailPart(val text: String, val field: TimerField? = null)

/**
 * The line under the timer chips, as in the mockup ("25 min focus, 5 min rest, 4 rounds",
 * "3 hours, gently"), split so the numbers can be tapped.
 */
fun timerDetailParts(timer: TimerSettings): List<DetailPart> = when (timer.mode) {
    TimerMode.Stopwatch -> listOf(DetailPart("open-ended, stop when you feel done"))
    TimerMode.Countdown -> listOf(
        DetailPart(countdownLength(timer.countdownMinutes), TimerField.COUNTDOWN),
        DetailPart(", gently"),
    )
    TimerMode.Pomodoro -> listOf(
        DetailPart("${timer.focusMinutes} min", TimerField.FOCUS),
        DetailPart(" focus, "),
        DetailPart("${timer.restMinutes} min", TimerField.REST),
        DetailPart(" rest, "),
        DetailPart("${timer.rounds} rounds", TimerField.ROUNDS),
    )
}

/** "45 min", "1 hour", "1½ hours", "3 hours". */
fun countdownLength(minutes: Int): String {
    if (minutes < 60) return "$minutes min"
    val hours = minutes / 60
    val half = minutes % 60 >= 30
    return when {
        hours == 1 && !half -> "1 hour"
        half -> "$hours½ hours"
        else -> "$hours hours"
    }
}
