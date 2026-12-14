package com.ayan.keepup.feature.profile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicTheme

/**
 * Profile tab, interim (R2): the title and a way into Settings. R8 builds Figma's profile
 * (summary card, streak, recent sessions) and moves Settings behind a gear at the top right.
 */
@Composable
fun ProfileScreen(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 21.dp) {
        ScreenHeader("Profile")
        LinkCard(
            title = "Settings",
            subtitle = "Full recordings, storage",
            onClick = onOpenSettings,
            icon = StoicIcons.Settings,
        )
    }
}

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun ProfilePreview() = StoicTheme { ProfileScreen(onOpenSettings = {}) }
