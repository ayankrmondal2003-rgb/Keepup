package com.ayan.keepup.feature.journal

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ayan.keepup.core.designsystem.component.DayLevel
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.util.TimeSource
import com.ayan.keepup.core.util.formatStudyTime
import com.ayan.keepup.domain.model.CountedSessionStatuses
import com.ayan.keepup.domain.repository.SessionRepository
import com.ayan.keepup.domain.usecase.JournalCalculator
import com.ayan.keepup.domain.usecase.JournalSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/**
 * My journal, from real sessions: this week's bars, the month calendar, the three
 * stats, subjects and the comparison with last week. Updates when sessions change
 * and when the day changes.
 */
@HiltViewModel
class JournalViewModel @Inject constructor(
    sessions: SessionRepository,
    private val time: TimeSource,
    private val calculator: JournalCalculator,
) : ViewModel() {

    /** Today's date, checked once a minute so the journal rolls over at midnight. */
    private val today: Flow<ZonedDateTime> = flow {
        while (true) {
            emit(ZonedDateTime.ofInstant(Instant.ofEpochMilli(time.currentTimeMillis()), ZoneId.systemDefault()))
            delay(60_000)
        }
    }.distinctUntilChanged { a, b -> a.toLocalDate() == b.toLocalDate() && a.zone == b.zone }

    // Every counted session ever: the tagline and "longest" are all-time numbers.
    private val allSessions = sessions.observeSessionsStartedBetween(0, Long.MAX_VALUE, CountedSessionStatuses)

    val state: StateFlow<JournalUiState> = combine(today, allSessions) { now, list ->
        val summary = calculator.summarize(list, now.toLocalDate(), now.zone)
        if (summary == null) JournalUiState.Empty else JournalUiState.Ready(summary.toJournalData())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUiState.Loading)

    companion object {
        private val WEEKDAY_LETTERS = listOf("M", "T", "W", "T", "F", "S", "S")

        /** Bar colours by weekday, as in the mockup; today is always solid sage. */
        private val BAR_TINTS = listOf(
            FocusColors.SageLight, FocusColors.Lilac, FocusColors.Blush, FocusColors.Butter,
            FocusColors.SageLight, FocusColors.Lilac, FocusColors.Blush,
        )

        /** Subject tag colours, used in turn (background to text). */
        private val SUBJECT_TINTS: List<Pair<Color, Color>> = listOf(
            FocusColors.SageLight to FocusColors.SageInk,
            FocusColors.Lilac to FocusColors.LilacInk,
            FocusColors.Butter to FocusColors.ButterInkSoft,
            FocusColors.Blush to FocusColors.BlushInk,
        )

        /** Turns the numbers into what the screen draws. */
        fun JournalSummary.toJournalData(): JournalData {
            val week = weekDaySeconds.mapIndexed { i, seconds ->
                val color = when {
                    i == todayIndex -> FocusColors.Sage
                    i > todayIndex || seconds <= 0 -> FocusColors.Track
                    else -> BAR_TINTS[i]
                }
                JournalDay(WEEKDAY_LETTERS[i], seconds / 3600f, color)
            }
            return JournalData(
                tagline = journalTagline(totalSeconds),
                stats = listOf(
                    JournalStat("this week", formatStudyTime(weekSeconds), FocusColors.SageLight, FocusColors.SageCardInkStrong),
                    JournalStat("daily avg", formatStudyTime(dailyAverageSeconds), FocusColors.Blush, FocusColors.BlushInk),
                    JournalStat("longest", formatStudyTime(longestSessionSeconds), FocusColors.Lilac, FocusColors.LilacInk),
                ),
                weekComparison = vsLastWeekSeconds?.let(::weekComparisonText),
                week = week,
                weekScaleHours = maxOf(5f, week.maxOf { it.hours }),
                month = JournalMonth(
                    name = monthName(month),
                    firstWeekday = month.atDay(1).dayOfWeek.value - 1,
                    daysInMonth = month.lengthOfMonth(),
                    today = monthDaySeconds.size,
                    levels = monthDaySeconds.map { DayLevel.entries[JournalCalculator.intensity(it)] },
                    summary = studiedDaysText(studiedDaysThisMonth, monthDaySeconds.size),
                ),
                subjects = subjectsThisWeek.mapIndexed { i, (subject, seconds) ->
                    val (background, text) = SUBJECT_TINTS[i % SUBJECT_TINTS.size]
                    JournalSubject("$subject · ${formatStudyTime(seconds)}", background, text)
                },
            )
        }
    }
}
