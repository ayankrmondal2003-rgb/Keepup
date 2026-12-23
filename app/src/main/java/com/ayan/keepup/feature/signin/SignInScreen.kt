package com.ayan.keepup.feature.signin

import android.app.Activity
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.FormLink
import com.ayan.keepup.core.designsystem.component.stoic.SheetPoint
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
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
 * Sign in (Part C step 13): Figma's "01 · Log in" frame (15:2) with Google only (owner, 23 Dec):
 * the dark masthead with the logo and a title, then the form sheet. The tabs, email and password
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
    LightStatusBarIcons(activity)
    SignInContent(
        state,
        onGoogle = { activity?.let(viewModel::continueWithGoogle) },
        onWithoutAccount = onDone,
        onPrivacyPolicy = { runCatching { uri.openUri(PRIVACY_POLICY_URL) } },
    )
}

@Composable
private fun SignInContent(
    state: SignInUiState,
    onGoogle: () -> Unit,
    onWithoutAccount: () -> Unit,
    onPrivacyPolicy: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(StoicColors.PrimaryDark)) {
        // Figma "Account masthead": 211 tall under the status bar, logo at the top, title at the bottom.
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .height(211.dp)
                .padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, top = 26.dp, bottom = 44.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            StoicLogo(size = StoicLogoSize.Header, color = StoicColors.OnMasthead, textColor = StoicColors.OnMasthead)
            Text(SIGN_IN_TITLE, style = StoicType.Hero, color = StoicColors.OnMasthead)
        }

        // Figma "Account form sheet": top corners 24, its own light colour. Scrolls on small phones;
        // otherwise the buttons sit at the bottom, as Figma's "Log in" button does.
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(StoicShapes.FormSheet)
                .background(StoicColors.FormSheet),
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = StoicSpacing.FormHorizontal)
                    .padding(top = 28.dp, bottom = 16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Text(SIGN_IN_INTRO, style = StoicType.OnboardingBody, color = StoicColors.Ink)
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        SIGN_IN_POINTS.forEach { (title, text) -> SheetPoint(title, text) }
                    }
                }
                Spacer(Modifier.height(28.dp))
                Spacer(Modifier.weight(1f))
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    state.problem?.let {
                        Text(
                            signInProblemText(it),
                            style = StoicType.BodySmallMedium,
                            color = StoicColors.Ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    StoicButton(
                        if (state.busy) "Signing in…" else "Continue with Google",
                        onClick = onGoogle,
                        height = 54.dp,
                        enabled = state.available && !state.busy,
                        leading = { GoogleMark() },
                    )
                    StoicButton("Continue without an account", onClick = onWithoutAccount, height = 54.dp, color = StoicButtonColor.Outline)
                    FormLink("Privacy policy", onClick = onPrivacyPolicy, modifier = Modifier.minimumInteractiveComponentSize())
                }
            }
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

/** Light status bar icons over the dark masthead while this screen is open (the app's default is dark). */
@Composable
private fun LightStatusBarIcons(activity: Activity?) {
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = false
        onDispose { bars.isAppearanceLightStatusBars = before }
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
