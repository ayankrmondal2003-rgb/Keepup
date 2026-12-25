package com.ayan.keepup.debug

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.ayan.keepup.core.designsystem.component.stoic.LocalTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.StoicNavBar
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabs
import com.ayan.keepup.core.designsystem.component.stoic.rememberTabBarSpace
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.domain.model.Goal
import com.ayan.keepup.domain.model.GoalPeriod
import com.ayan.keepup.domain.model.ProductivitySession
import com.ayan.keepup.domain.model.TimerMode
import com.ayan.keepup.domain.model.TimerSettings
import com.ayan.keepup.domain.usecase.FocusHeatmapCalculator
import com.ayan.keepup.domain.usecase.PeriodTotals
import com.ayan.keepup.domain.usecase.ProductivityCalculator
import com.ayan.keepup.domain.usecase.ProductivityRange
import com.ayan.keepup.domain.usecase.StreakCalculator
import com.ayan.keepup.feature.progress.ProductivityContent
import com.ayan.keepup.feature.progress.ProgressPrefs
import com.ayan.keepup.feature.progress.WrapOfferUi
import com.ayan.keepup.feature.progress.goalRow
import com.ayan.keepup.feature.progress.toUi
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Debug builds only (Momentum M2): Progress drawn from made-up sessions, for stills of the states
 * the drawings don't show (goal reached, less than last week, a name's letter, the weekly wrap,
 * more than four categories). The sample sessions exist only on this screen, never in the app.
 *   adb shell am start -n com.ayan.keepup/.debug.ProgressStillActivity [--es range WEEK|MONTH|ALL_TIME]
 */
class ProgressStillActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val range = ProductivityRange.valueOf(intent.getStringExtra("range") ?: "WEEK")
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val sessions = sampleSessions(today, zone)
        val summary = ProductivityCalculator(StreakCalculator()).summarize(sessions, range, today, zone)
        val prefs = ProgressPrefs(360, displayName = "Sample", timer = TimerSettings(mode = TimerMode.Countdown, countdownMinutes = 90))
        val goals = listOf(Goal(1, GoalPeriod.WEEK, null, 30 * 60), Goal(2, GoalPeriod.MONTH, "Reading", 20 * 60))
        val ui = summary.toUi(today, prefs).copy(
            goals = goals.map { goalRow(PeriodTotals.progress(it, sessions, today, zone), today) },
            heatmap = FocusHeatmapCalculator.of(sessions, summary.firstDay, summary.lastDay, zone).toUi(),
        )
        val wrap = WrapOfferUi(0, "Your week in focus", "16h 00m of focus · see your story cards")
        setContent {
            StoicTheme(uiScale = stillUiScale()) {
                val space = rememberTabBarSpace()
                Box(Modifier.fillMaxSize().stoicPage()) {
                    CompositionLocalProvider(LocalTabBarSpace provides space.pageSpace) {
                        ProductivityContent(ui, onSelectRange = {}, wrap = wrap)
                    }
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(space.fadeHeight)
                            .background(Brush.verticalGradient(*StoicSurfaces.NavFade.toTypedArray())),
                    )
                    StoicNavBar(StoicTabs, 0, {}, Modifier.align(Alignment.BottomCenter), bottom = space.bottom)
                }
            }
        }
    }

    /** Last week 4 h a day, this week less so far, today past the 6 h goal; five categories. */
    private fun sampleSessions(today: LocalDate, zone: ZoneId): List<ProductivitySession> {
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val subjects = listOf("Study", "Reading", "Deep work", "Physics", "Other")
        fun at(day: LocalDate, hour: Int, hours: Double, subject: String): ProductivitySession {
            val start = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
            val seconds = (hours * 3600).toLong()
            return ProductivitySession(subject = subject, startTimeMillis = start, endTimeMillis = start + seconds * 1000, creditedSeconds = seconds)
        }
        val lastWeek = (0L..6L).map { i -> at(monday.minusWeeks(1).plusDays(i), 19, 4.0, subjects[(i % 5).toInt()]) }
        val thisWeek = generateSequence(monday) { it.plusDays(1) }.takeWhile { it < today }
            .mapIndexed { i, day -> at(day, 18, 1.5 + i * 0.5, subjects[i % 5]) }.toList()
        return lastWeek + thisWeek + at(today, 9, 6.5, "Study") + at(today, 17, 0.5, "Other")
    }
}
