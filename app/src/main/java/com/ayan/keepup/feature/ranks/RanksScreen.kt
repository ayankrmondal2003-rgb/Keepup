package com.ayan.keepup.feature.ranks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Ranks tab until accounts exist (Part C): Figma's "Leaderboard" title and subtitle, then a
 * friendly card in the style of the group card (light green, radius 15, padding 14) saying
 * that comparing needs an account. No made-up people (owner's rule).
 */
@Composable
fun RanksScreen(modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 17.dp) {
        ScreenHeader("Leaderboard", subtitle = "Compare focus time with your group.")
        HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(StoicIcons.Group, contentDescription = null, tint = StoicColors.Primary)
                Text("Sign in to compare with friends", style = StoicType.RowTitle, color = StoicColors.Ink)
            }
            Text(
                "Groups and the weekly leaderboard need an account. They're coming soon. " +
                    "Recording, time-lapses and your own stats already work without one.",
                style = StoicType.BodySmall,
                color = StoicColors.Muted,
            )
        }
        Text("Ranked by focus time. Resets every Monday.", style = StoicType.Label, color = StoicColors.Muted)
    }
}

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksPreview() = StoicTheme { RanksScreen() }
