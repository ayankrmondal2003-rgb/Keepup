package com.ayan.keepup.feature.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SessionRow
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/** Studio tab: the sessions list (interim until R7); tapping a row opens its recap. */
@Composable
fun StudioScreen(onOpenSession: (Long) -> Unit, viewModel: StudioViewModel = hiltViewModel()) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    StudioContent(rows, onOpenSession)
}

@Composable
private fun StudioContent(rows: List<StudioRow>?, onOpenSession: (Long) -> Unit, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 17.dp) {
        ScreenHeader("Studio", subtitle = "Your sessions and their time-lapses.")
        when {
            rows == null -> Unit
            rows.isEmpty() -> ContentCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("No sessions yet", style = StoicType.RowTitle, color = StoicColors.Ink)
                    Text(
                        "Record a session and its time-lapse will be made here.",
                        style = StoicType.Label,
                        color = StoicColors.Muted,
                    )
                }
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                rows.forEachIndexed { index, row ->
                    if (index > 0) StoicDivider()
                    SessionRow(row.title, row.subtitle, row.value, onClick = { onOpenSession(row.sessionId) })
                }
            }
        }
    }
}

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun StudioPreview() = StoicTheme {
    StudioContent(
        rows = listOf(
            StudioRow(1, "Evening session", "Dec 14 · physics", "2h 00m"),
            StudioRow(2, "Morning session", "Dec 13 · exam prep", "45m"),
        ),
        onOpenSession = {},
    )
}
