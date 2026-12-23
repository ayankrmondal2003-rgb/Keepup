package com.ayan.keepup.feature.ranks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.Account
import com.ayan.keepup.domain.repository.AccountRepository
import com.ayan.keepup.feature.signin.ranksSignedInText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class RanksViewModel @Inject constructor(accounts: AccountRepository) : ViewModel() {
    val account: StateFlow<Account?> = accounts.account
}

/**
 * Ranks tab until study groups exist (Part C step 15): Figma's "Leaderboard" title and subtitle,
 * then a card in the style of the group card (light green, radius 15, padding 14). Signed out it
 * offers sign-in (step 13); signed in it says groups are on their way. No made-up people (owner's rule).
 */
@Composable
fun RanksScreen(onSignIn: () -> Unit, modifier: Modifier = Modifier, viewModel: RanksViewModel = hiltViewModel()) {
    val account by viewModel.account.collectAsStateWithLifecycle()
    RanksContent(account, onSignIn, modifier)
}

@Composable
private fun RanksContent(account: Account?, onSignIn: () -> Unit, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 17.dp) {
        ScreenHeader("Leaderboard", subtitle = "Compare focus time with your group.")
        HeroCard(shape = StoicShapes.GroupCard, spacing = 12.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(StoicIcons.Group, contentDescription = null, tint = StoicColors.Primary)
                Text(
                    if (account == null) "Sign in to compare with friends" else "You're signed in",
                    style = StoicType.RowTitle,
                    color = StoicColors.Ink,
                )
            }
            if (account == null) {
                Text(
                    "Groups and the weekly leaderboard need an account. " +
                        "Recording, time-lapses and your own stats work without one.",
                    style = StoicType.BodySmall,
                    color = StoicColors.Muted,
                )
                StoicButton("Sign in", onClick = onSignIn)
            } else {
                Text(ranksSignedInText(account), style = StoicType.BodySmall, color = StoicColors.Muted)
            }
        }
        Text("Ranked by focus time. Resets every Monday.", style = StoicType.Label, color = StoicColors.Muted)
    }
}

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksPreview() = StoicTheme { RanksContent(account = null, onSignIn = {}) }

@Preview(widthDp = 390, heightDp = 760)
@Composable
private fun RanksSignedInPreview() = StoicTheme { RanksContent(Account("uid", "Jamie Chen", "jamie@example.com"), onSignIn = {}) }
