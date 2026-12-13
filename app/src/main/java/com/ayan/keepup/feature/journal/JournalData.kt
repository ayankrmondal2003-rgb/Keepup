package com.ayan.keepup.feature.journal

import androidx.compose.ui.graphics.Color
import com.ayan.keepup.core.designsystem.component.DayLevel

/*
 * What the Journal screen draws: ready-made strings and colours. [JournalViewModel]
 * builds it from Room via [com.ayan.keepup.domain.usecase.JournalCalculator].
 */

sealed interface JournalUiState {
    data object Loading : JournalUiState

    /** No sessions yet: a gentle "your first page is waiting". */
    data object Empty : JournalUiState

    data class Ready(val data: JournalData) : JournalUiState
}

data class JournalData(
    /** Under the title: "128 hours of showing up". */
    val tagline: String,
    val stats: List<JournalStat>,
    /** "3h more than last week"; null when there's no last week to compare with. */
    val weekComparison: String?,
    val week: List<JournalDay>,
    /** Bar heights are hours / this × 76 dp (at least 5 h, so short days stay short). */
    val weekScaleHours: Float,
    val month: JournalMonth,
    val subjects: List<JournalSubject>,
)

/** One of the three pastel cards ("this week · 18h 20m"). */
data class JournalStat(val label: String, val value: String, val background: Color, val labelColor: Color)

/** One bar of "this week": [hours] studied that day. */
data class JournalDay(val letter: String, val hours: Float, val color: Color)

/**
 * The month grid. [firstWeekday] is where day 1 falls (0 = Monday … 6 = Sunday);
 * [levels] holds one entry per day up to [today]; later days are drawn as "future".
 */
data class JournalMonth(
    val name: String,
    val firstWeekday: Int,
    val daysInMonth: Int,
    val today: Int,
    val levels: List<DayLevel>,
    /** "11 of 12 days". */
    val summary: String,
)

/** A subject tag ("chemistry · 8h 10m"). */
data class JournalSubject(val text: String, val background: Color, val textColor: Color)
