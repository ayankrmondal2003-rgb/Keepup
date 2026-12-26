package com.ayan.keepup.feature.signin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.LiveDot
import com.ayan.keepup.core.designsystem.component.stoic.PageGlow
import com.ayan.keepup.core.designsystem.component.stoic.StoicAvatar
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogo
import com.ayan.keepup.core.designsystem.component.stoic.StoicLogoSize
import com.ayan.keepup.core.designsystem.component.stoic.TopThenRest
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
import com.ayan.keepup.core.designsystem.component.stoic.stoicPage
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import com.ayan.keepup.core.designsystem.theme.GoogleBrandColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.SignInProblem
import com.ayan.keepup.feature.about.PRIVACY_POLICY_URL

/**
 * Sign in (Part C step 13; drawing 06c since 26 Dec 2026): Google only (owner, 23 Dec). First
 * launch's header with "Optional" beside the logo, the title and one line, a made-up group card
 * that shows what groups look like, two small cards (what syncs, what friends see), one line, then
 * "Continue with Google", "Continue without an account" (owner's rule: the app works fully without
 * one) and the privacy policy.
 *
 * Shown once after onboarding on a first launch, and from Ranks, Settings and People. [onDone]
 * runs after signing in and on "Continue without an account"; Back runs [onBack].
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
    // The whole page scrolls (below the status bar) on short phones and with a large system font,
    // so nothing is cut off and the buttons never sit under Android's own buttons (README 8.13);
    // when it fits, the buttons stand at the bottom of the screen as drawn.
    BoxWithConstraints(Modifier.fillMaxSize().stoicPage(PageGlow.FirstLaunch).windowInsetsPadding(WindowInsets.statusBars)) {
        val screenHeight = maxHeight
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TopThenRest(
                minHeight = screenHeight,
                top = { SignInTop() },
                rest = { SignInActions(state, onGoogle, onWithoutAccount, onPrivacyPolicy) },
            )
        }
    }
}

/** The header, title, line, the sample group card, the two small cards and the line under them. */
@Composable
private fun SignInTop() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, top = StoicSpacing.ScreenTop),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 30.dp), // the logo keeps its own size (it isn't scaled)
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StoicLogo(size = StoicLogoSize.Onboarding, modifier = Modifier.weight(1f))
            Text(SIGN_IN_LABEL, style = StoicType.StepCounter, color = StoicColors.Soft)
        }
        Text(
            SIGN_IN_TITLE,
            style = StoicType.OnboardingTitle,
            color = StoicColors.Ink,
            modifier = Modifier.padding(top = 22.dp).semantics { heading() },
        )
        Text(SIGN_IN_INTRO, style = StoicType.OnboardingBody, color = StoicColors.Soft, modifier = Modifier.padding(top = 8.dp))
        SampleGroupCard(Modifier.padding(top = 32.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 30.dp).height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val (videos, friends) = SIGN_IN_POINTS
            PointCard(KitIcon.Camera, videos.first, videos.second, Modifier.weight(1f).fillMaxHeight())
            PointCard(KitIcon.People, friends.first, friends.second, Modifier.weight(1f).fillMaxHeight())
        }
        Text(
            SIGN_IN_WITHOUT_ACCOUNT,
            style = StoicType.BodySmall,
            color = StoicColors.Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
    }
}

/**
 * A picture of a study group (06c), like first launch's pictures: Ana, Ben and every number are
 * made up and never mixed with real data. Hidden from TalkBack and not tappable; only the live dot
 * moves (it rests when Android's animations are off).
 */
@Composable
private fun SampleGroupCard(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .dropShadow(StoicShapes.Card, Shadow(radius = 50.dp, color = StoicSurfaces.SampleCardGlow, offset = DpOffset(0.dp, 18.dp)))
            .clearAndSetSemantics {},
    ) {
        StoicCard(tinted = true, rim = true, spacing = 0.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LiveDot(Modifier.padding(start = 4.dp))
                Text(SAMPLE_FOCUSING, style = StoicType.ChipSelected, color = StoicColors.Accent)
            }
            Row(Modifier.fillMaxWidth().padding(start = 5.dp, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SampleFace("A", "Ana", "1h 20m today", DarkColorSet.AvatarSample, Modifier.weight(1f))
                SampleFace("B", "Ben", "45m today", DarkColorSet.AvatarOthers[1], Modifier.weight(1f))
            }
            StoicDivider(Modifier.padding(top = 18.dp))
            Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Group goal", style = StoicType.ListValue, color = StoicColors.Ink, modifier = Modifier.weight(1f).alignByBaseline())
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = StoicColors.Ink, fontWeight = FontWeight.SemiBold)) { append("21h") }
                        append(" of 30h")
                    },
                    style = StoicType.BodySmall,
                    color = StoicColors.Soft,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            GoalTube(SAMPLE_GOAL_SHARE, Modifier.padding(top = 11.dp), height = 26.dp)
        }
    }
}

private const val SAMPLE_FOCUSING = "2 focusing now"
private const val SAMPLE_GOAL_SHARE = 0.7f

/** A made-up face: the picture with the sage "focusing" ring, the name and today's time. */
@Composable
private fun SampleFace(initial: String, name: String, today: String, colors: List<Color>, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
        StoicAvatar(initial, size = 38.dp, colors = colors, ring = StoicColors.Accent)
        Column {
            Text(name, style = StoicType.ListValue, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(today, style = StoicType.Label, color = StoicColors.Soft)
        }
    }
}

/** One of the two small cards: a sage icon tile, a title and a line (read by TalkBack as one). */
@Composable
private fun PointCard(icon: KitIcon, title: String, text: String, modifier: Modifier) {
    Column(
        modifier
            .stoicCard(StoicShapes.SmallTile)
            .padding(14.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(StoicColors.TintTile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(StoicIcons.kit(icon, 20f, 1.7f), contentDescription = null, tint = StoicColors.Accent)
        }
        Text(title, style = StoicType.BodySmallStrong, color = StoicColors.Ink, modifier = Modifier.padding(top = 12.dp))
        Text(text, style = StoicType.Label, color = StoicColors.Soft, modifier = Modifier.padding(top = 3.dp))
    }
}

/**
 * The bottom: a problem just above "Continue with Google" ("Signing in…" while busy; off with the
 * reason when this build can't sign in), "Continue without an account", the privacy policy.
 */
@Composable
private fun SignInActions(
    state: SignInUiState,
    onGoogle: () -> Unit,
    onWithoutAccount: () -> Unit,
    onPrivacyPolicy: () -> Unit,
) {
    // 16 from the bottom in the drawing (under the 48-tall link); with Android's buttons, just above them.
    val bottom = max(16.dp, WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 4.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = StoicSpacing.FormHorizontal, end = StoicSpacing.FormHorizontal, top = 28.dp, bottom = bottom),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        state.problem?.let {
            Text(
                signInProblemText(it),
                style = StoicType.BodySmallMedium,
                color = StoicColors.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            )
        }
        StoicButton(
            if (state.busy) "Signing in…" else "Continue with Google",
            onClick = onGoogle,
            height = 56.dp,
            enabled = state.available && !state.busy,
            leading = { GoogleMark() },
        )
        Spacer(Modifier.height(10.dp))
        StoicButton("Continue without an account", onClick = onWithoutAccount, height = 56.dp, color = StoicButtonColor.Dark)
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = StoicSpacing.MinTouchTarget)
                .clip(StoicShapes.Pill)
                .clickable(role = Role.Button, onClick = onPrivacyPolicy),
            contentAlignment = Alignment.Center,
        ) {
            Text("Privacy policy", style = StoicType.BodySmallMedium, color = StoicColors.Accent, textAlign = TextAlign.Center)
        }
    }
}

/** Google's "G" (its own colours) on a white disc, as Google's branding asks, on the sage button. */
@Composable
private fun GoogleMark() {
    Box(
        Modifier.padding(end = 3.dp).size(26.dp).clip(StoicShapes.Pill).background(GoogleBrandColors.MarkBackground),
        contentAlignment = Alignment.Center,
    ) {
        Image(StoicIcons.GoogleG, contentDescription = null, modifier = Modifier.size(16.dp))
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
