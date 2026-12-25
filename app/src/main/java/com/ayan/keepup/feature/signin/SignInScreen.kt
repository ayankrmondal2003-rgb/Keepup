package com.ayan.keepup.feature.signin

import com.ayan.keepup.core.designsystem.component.stoic.TopThenRest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.FormLink
import com.ayan.keepup.core.designsystem.component.stoic.SheetPoint
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
import com.ayan.keepup.core.designsystem.component.stoic.PageGlow
import com.ayan.keepup.core.designsystem.component.stoic.sheetSurface
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.GoogleBrandColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.feature.about.PRIVACY_POLICY_URL

/**
 * Sign in (Part C step 13; Momentum M7, not drawn): Google only (owner, 23 Dec). First launch's
 * header, a sage label and the title on the glow, then the raised sheet. The tabs, email and password
 * fields are left out; the sheet says what an account is for, then "Continue with Google" and
 * "Continue without an account" (owner's rule: the app works fully without one).
 *
 * Shown once after onboarding on a first launch, and from Ranks and Settings. [onDone] runs after
 * signing in and on "Continue without an account"; Back runs [onBack].
 */
@Composable
fun SignInScreen(onDone: () -> Unit, onBack: () -> Unit = onDone, viewModel: SignInViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val uri = LocalUriHandler.current
    BackHandler(onBack = onBack)
    LaunchedEffect(state.signedIn) { if (state.signedIn) onDone() }
    SignInContent(
        state,
        onGoogle = { activity?.let(viewModel::continueWithGoogle) },
        onWithoutAccount = onDone,
        onPrivacyPolicy = { runCatching { uri.openUri(PRIVACY_POLICY_URL) } },
    )
}

@Composable
internal fun SignInContent(
    state: SignInUiState,
    onGoogle: () -> Unit,
    onWithoutAccount: () -> Unit,
    onPrivacyPolicy: () -> Unit,
) {
    // The whole page scrolls (below the status bar) on short phones and with a large system font, so
    // the buttons never sit under Android's own buttons (README 8.13); otherwise the sheet reaches
    // the bottom of the screen.
    BoxWithConstraints(Modifier.fillMaxSize().stoicPage(PageGlow.FirstLaunch).windowInsetsPadding(WindowInsets.statusBars)) {
        val screenHeight = maxHeight
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopThenRest(
                minHeight = screenHeight,
                top = { SignInHeader() },
                rest = { SignInSheet(state, onGoogle, onWithoutAccount, onPrivacyPolicy) },
            )
        }
    }
}

/** Not drawn: first launch's header and title (06b) over the raised sheet (README 3.1), at least 190 tall under the status bar. */
@Composable
private fun SignInHeader() {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 190.dp)
            .padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, top = StoicSpacing.ScreenTop, bottom = 30.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        StoicLogo(size = StoicLogoSize.Onboarding, modifier = Modifier.heightIn(min = 30.dp))
        Column(Modifier.padding(top = 24.dp)) {
            Text(SIGN_IN_LABEL, style = StoicType.RowTitleStrong, color = StoicColors.Accent)
            Text(
                SIGN_IN_TITLE,
                style = StoicType.OnboardingTitle,
                color = StoicColors.Ink,
                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
            )
        }
    }
}

/**
 * The sheet: the bottom sheets' light from the top, radius 32, reaching the bottom edge (it leaves
 * Android's buttons free); the intro and points at the top, the buttons at its bottom.
 */
@Composable
private fun SignInSheet(
    state: SignInUiState,
    onGoogle: () -> Unit,
    onWithoutAccount: () -> Unit,
    onPrivacyPolicy: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .sheetSurface(StoicShapes.Sheet)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = StoicSpacing.FormHorizontal)
            .padding(top = 24.dp, bottom = 8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(SIGN_IN_INTRO, style = StoicType.OnboardingBody, color = StoicColors.Soft)
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SIGN_IN_POINTS.forEach { (title, text) -> SheetPoint(title, text) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Spacer(Modifier.weight(1f))
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.problem?.let {
                Text(
                    signInProblemText(it),
                    style = StoicType.BodySmallMedium,
                    color = StoicColors.Ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                )
            }
            StoicButton(
                if (state.busy) "Signing in…" else "Continue with Google",
                onClick = onGoogle,
                height = 56.dp,
                enabled = state.available && !state.busy,
                leading = { GoogleMark() },
            )
            StoicButton("Continue without an account", onClick = onWithoutAccount, height = 56.dp, color = StoicButtonColor.Dark)
            FormLink("Privacy policy", onClick = onPrivacyPolicy, modifier = Modifier.minimumInteractiveComponentSize())
        }
    }
}

/** Google's "G" on a white disc, as Google's branding asks, on the dark button. */
@Composable
private fun GoogleMark() {
    Box(
        Modifier.size(24.dp).clip(StoicShapes.Pill).background(GoogleBrandColors.MarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        Image(StoicIcons.GoogleG, contentDescription = null, modifier = Modifier.size(15.dp))
    }
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun SignInPreview() = StoicTheme {
    SignInContent(SignInUiState(), onGoogle = {}, onWithoutAccount = {}, onPrivacyPolicy = {})
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun SignInProblemPreview() = StoicTheme {
    SignInContent(SignInUiState(problem = SignInProblem.OFFLINE), onGoogle = {}, onWithoutAccount = {}, onPrivacyPolicy = {})
}
