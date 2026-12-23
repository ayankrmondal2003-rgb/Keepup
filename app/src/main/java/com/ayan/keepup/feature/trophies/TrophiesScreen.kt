package com.ayan.keepup.feature.trophies

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.BadgeRing
import com.ayan.keepup.core.designsystem.component.stoic.SectionCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicPushedPage
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.usecase.Badge
import com.ayan.keepup.domain.usecase.Milestone
import com.ayan.keepup.domain.usecase.RecordKind
import com.ayan.keepup.domain.usecase.RecordRow
import com.ayan.keepup.domain.usecase.Trophies

/**
 * The trophy case (Phase 4 T6; not in Figma, shown to the owner as a phone still), opened from
 * Profile: the badges in rows of four (earned with their date, the rest faint with how far along
 * they are), then the personal records. A badge or record that belongs to a session opens it.
 */
@Composable
fun TrophiesScreen(onBack: () -> Unit, onOpenSession: (Long) -> Unit, viewModel: TrophiesViewModel = hiltViewModel()) {
    val trophies by viewModel.state.collectAsStateWithLifecycle()
    StoicPushedPage("Trophy case", onBack) {
        trophies?.let { TrophiesContent(it, onOpenSession) }
    }
}

@Composable
private fun ColumnScope.TrophiesContent(trophies: Trophies, onOpenSession: (Long) -> Unit) {
    Text(
        "Badges for the hours and streaks you reach, and your personal bests. Tap one to open the session behind it.",
        style = StoicType.Body,
        color = StoicColors.Muted,
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Badges", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
        Text("${trophies.earnedCount} of ${trophies.badges.size}", style = StoicType.CaptionMedium, color = StoicColors.MutedForm)
    }
    SectionCard(spacing = 16.dp) {
        trophies.badges.chunked(BADGES_PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { badge -> BadgeCell(badge, onOpenSession, Modifier.weight(1f)) }
                repeat(BADGES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Text("Records", style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.padding(top = 4.dp))
    SectionCard(spacing = 0.dp) {
        trophies.records.forEachIndexed { i, record ->
            if (i > 0) StoicDivider()
            RecordLine(record, onOpenSession)
        }
    }
}

@Composable
private fun BadgeCell(badge: Badge, onOpenSession: (Long) -> Unit, modifier: Modifier = Modifier) {
    val session = badge.sessionId
    Column(
        modifier.then(
            if (session != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open the session that earned ${badge.name}") { onOpenSession(session) }
            else Modifier,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        BadgeRing(badge.badge, 54.dp, earned = badge.earned, ring = 2.dp, textStyle = StoicType.RowTitle)
        Spacer(Modifier.padding(top = 2.dp))
        Text(
            badge.name,
            style = StoicType.LabelStrong,
            color = if (badge.earned) StoicColors.Ink else StoicColors.MutedForm,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(badge.note, style = StoicType.Caption, color = StoicColors.MutedForm, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun RecordLine(record: RecordRow, onOpenSession: (Long) -> Unit) {
    val session = record.sessionId
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (session != null) Modifier.clickable(role = Role.Button, onClickLabel = "Open the session") { onOpenSession(session) } else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(record.name, style = StoicType.RowTitleSmall, color = StoicColors.Ink)
            Text(record.detail, style = StoicType.Caption, color = StoicColors.MutedForm)
        }
        Text(record.value ?: "–", style = StoicType.StatValue, color = if (record.value != null) StoicColors.PrimaryDark else StoicColors.TextFaint)
    }
}

private const val BADGES_PER_ROW = 4

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun TrophiesPreview() = StoicTheme {
    val badges = listOf(
        Badge(Milestone.FIRST_SESSION, "1st", "First session", 1L, 1, "Dec 1"),
        Badge(Milestone.FIRST_TWO_HOUR_SESSION, "2h", "2-hour session", 2L, 2, "Dec 4"),
        Badge(Milestone.HOURS_10, "10h", "10 hours", 3L, 3, "Dec 9"),
        Badge(Milestone.HOURS_100, "100h", "100 hours", null, null, "24h 10m so far"),
        Badge(Milestone.HOURS_500, "500h", "500 hours", null, null, "24h 10m so far"),
        Badge(Milestone.STREAK_7, "7", "7-day streak", 4L, 4, "Dec 12"),
        Badge(Milestone.STREAK_30, "30", "30-day streak", null, null, "Best 12 days"),
        Badge(Milestone.STREAK_100, "100", "100-day streak", null, null, "Best 12 days"),
    )
    val records = listOf(
        RecordRow(RecordKind.LONGEST_SESSION, "Longest session", "2h 40m", "Dec 13", 1),
        RecordRow(RecordKind.BEST_DAY, "Best day", "4h 10m", "Dec 13", null),
        RecordRow(RecordKind.BEST_WEEK, "Best week", "12h 40m", "Week of Dec 7", null),
        RecordRow(RecordKind.LONGEST_STREAK, "Longest streak", "12 days", "Days of focus in a row", null),
        RecordRow(RecordKind.EARLIEST_START, "Earliest start", "5:40 am", "Dec 10", 2),
        RecordRow(RecordKind.MOST_SESSIONS_IN_WEEK, "Most sessions in a week", null, "Not set yet", null),
    )
    StoicPushedPage("Trophy case", onBack = {}) { TrophiesContent(Trophies(badges, records), onOpenSession = {}) }
}
