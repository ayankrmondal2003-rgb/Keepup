package com.ayan.keepup.feature.journal

import androidx.compose.ui.graphics.Color
import com.ayan.keepup.core.designsystem.component.DayLevel
import com.ayan.keepup.core.designsystem.theme.FocusColors

/*
 * What the Journal screen shows. For now it is FAKE data copied from 05_Journal.html
 * (owner's decision: real journal stats come in a later phase). Keeping it in plain
 * classes means the real numbers can replace [FakeJournal] without touching the layout.
 */

data class JournalData(
    /** Under the title: "128 hours of showing up". */
    val tagline: String,
    val stats: List<JournalStat>,
    /** "3h more than last week". */
    val weekComparison: String,
    val week: List<JournalDay>,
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

object FakeJournal {
    private val lv = listOf(2, 3, 1, 0, 2, 3, 3, 1, 2, 3, 3, 3).map { DayLevel.entries[it] }

    val data = JournalData(
        tagline = "128 hours of showing up",
        stats = listOf(
            JournalStat("this week", "18h 20m", FocusColors.SageLight, FocusColors.SageCardInkStrong),
            JournalStat("daily avg", "3h 03m", FocusColors.Blush, FocusColors.BlushInk),
            JournalStat("longest", "5h 40m", FocusColors.Lilac, FocusColors.LilacInk),
        ),
        weekComparison = "3h more than last week",
        week = listOf(
            JournalDay("M", 2.5f, FocusColors.SageLight), JournalDay("T", 1.2f, FocusColors.Lilac),
            JournalDay("W", 3.8f, FocusColors.Blush), JournalDay("T", 2.6f, FocusColors.Butter),
            JournalDay("F", 3.7f, FocusColors.SageLight), JournalDay("S", 4.53f, FocusColors.Sage),
            JournalDay("S", 0f, FocusColors.Track),
        ),
        // December 2026 starts on a Tuesday.
        month = JournalMonth(name = "december", firstWeekday = 1, daysInMonth = 31, today = 12, levels = lv, summary = "11 of 12 days"),
        subjects = listOf(
            JournalSubject("chemistry · 8h 10m", FocusColors.SageLight, FocusColors.SageInk),
            JournalSubject("coding · 6h 30m", FocusColors.Lilac, FocusColors.LilacInk),
            JournalSubject("reading · 3h 40m", FocusColors.Butter, FocusColors.ButterInkSoft),
        ),
    )
}
