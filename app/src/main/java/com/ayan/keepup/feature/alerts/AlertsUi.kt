package com.ayan.keepup.feature.alerts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.LocalPage
import com.ayan.keepup.core.designsystem.component.stoic.SheetPoint
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.theme.KeepUiScale
import com.ayan.keepup.core.designsystem.theme.LightBarIconsWhileShown
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.AlertKind
import com.ayan.keepup.domain.model.GroupAlert
import com.ayan.keepup.domain.usecase.AlertBanners
import com.ayan.keepup.domain.usecase.AlertTexts
import com.ayan.keepup.domain.usecase.PendingGroupOpen
import com.ayan.keepup.feature.ranks.Initial
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay

/** How long a banner stays before it slides away by itself. */
private const val BANNER_MS = 4_500L

/** Group news waiting inside the open app (Part C step 16), for the tab pages' banner. */
@HiltViewModel
class AlertBannerViewModel @Inject constructor(
    private val banners: AlertBanners,
    private val pendingGroup: PendingGroupOpen,
) : ViewModel() {
    val queue = banners.queue

    fun showNext() = banners.showNext()

    fun finished(alert: GroupAlert) = banners.finished(alert)

    /** A tapped banner: Ranks on its group. */
    fun open(alert: GroupAlert) {
        pendingGroup.offer(alert.groupId)
        banners.finished(alert)
    }

    /** Ranks shows cheers, nudges, members and the goal itself. */
    fun clear() = banners.clear()
}

/**
 * The banner over Progress, Studio and Profile (step 16): waiting news slides in at the top one at
 * a time, oldest first, stays [BANNER_MS] and slides away before the next one comes; a tap opens
 * Ranks on its group. On Ranks nothing shows (it has the news already) and what waits is cleared.
 * Never during a session: the camera, breaks and the time-lapse studio are not tab pages.
 */
@Composable
fun BoxScope.AlertBannerHost(onRanks: Boolean, onOpenRanks: () -> Unit, viewModel: AlertBannerViewModel = hiltViewModel()) {
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    if (onRanks) {
        LaunchedEffect(queue) { if (!queue.isEmpty) viewModel.clear() }
        return
    }
    // The spot is free and news waits: this page takes the oldest. Each tab page has its own host and
    // two of them are on screen while the pages cross-fade, so a page shows only the banner it took.
    var mine by remember { mutableStateOf<GroupAlert?>(null) }
    LaunchedEffect(queue) {
        if (queue.current == null && queue.waiting.isNotEmpty()) viewModel.showNext()?.let { mine = it }
    }
    // Null once it has finished, or when Ranks cleared everything: then it slides away.
    val current = mine?.takeIf { it == queue.current }
    var shown by remember { mutableStateOf<GroupAlert?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(current) {
        if (current == null) {
            visible = false
            return@LaunchedEffect
        }
        shown = current
        visible = true
        delay(BANNER_MS)
        visible = false
        delay(400) // the slide out, before the next one slides in
        viewModel.finished(current)
    }
    // Leaving the page with a banner on screen (Ranks, a session) counts as seen: it never comes back.
    DisposableEffect(current) {
        onDispose { if (current != null) viewModel.finished(current) }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
    ) {
        shown?.let { alert ->
            AlertBanner(
                alert,
                onClick = {
                    visible = false
                    viewModel.open(alert)
                    onOpenRanks()
                },
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

/** "Maya cheered you on / In Night Owls · View": the Ranks inbox card's look, floating. */
@Composable
fun AlertBanner(alert: GroupAlert, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ContentCard(
        modifier = modifier.shadow(10.dp, StoicShapes.Card, clip = false),
        spacing = Arrangement.spacedBy(10.dp),
        border = StoicColors.BorderSelected,
        contentPadding = PaddingValues(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        onClick = onClick,
    ) {
        Initial(AlertTexts.initialOf(alert), 36.dp, ring = StoicColors.LiveDot)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(AlertTexts.title(alert), style = StoicType.BodySmallMedium, color = StoicColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(AlertTexts.body(alert), style = StoicType.Label, color = StoicColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(AlertTexts.VIEW, style = StoicType.LabelStrong, color = StoicColors.Accent)
    }
}

/**
 * Asked once, after making or joining a group (step 16; not in Figma, the Do Not Disturb sheet's
 * style): what the notifications are, before Android's own dialog. "Not now" leaves them off until
 * Settings → Notifications.
 */
@Composable
fun NotificationsSheet(onAllow: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier, kudos: Boolean = false) {
    // S3: offered too when sessions are first shared (Settings → Privacy), with the kudos wording.
    StoicSheet(if (kudos) "Know when you get kudos" else "Get cheers and nudges", onClose = onNotNow, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                if (kudos) {
                    "Stoic can tell you as a notification when someone who follows you gives kudos to a session you shared."
                } else {
                    "Stoic can tell you as notifications when friends cheer you on or nudge you, when someone joins your " +
                        "group and when it reaches its weekly goal."
                },
                style = StoicType.BodyLarge,
                color = StoicColors.Ink,
            )
            SheetPoint(
                "About every 15 minutes",
                "Stoic looks for news while you're online, never during your quiet hours (10 pm to 7 am at first).",
            )
            SheetPoint("Yours to change", "Pick what you get, and when, in Profile → Settings → Notifications.")
            Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StoicButton("Allow notifications", onClick = onAllow, color = StoicButtonColor.Sage)
                StoicButton("Not now", onClick = onNotNow, color = StoicButtonColor.Dark)
            }
        }
    }
}

/**
 * A [StoicSheet] over the whole screen, tab bar included: its own window (a dialog) with the
 * sheet scrim instead of Android's darker dialog dim. Tapping the scrim is [onDismiss].
 */
@Composable
fun SheetDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    // Its own window: on a tab page that is kept built but not on screen, it waits.
    if (!LocalPage.current.shown.value) return
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val lightSheet = StoicColors.current.isLight
        SideEffect {
            window?.setDimAmount(0f)
            // This window covers the bars (and so decides their icons): light over the scrim; under the
            // navigation bar lies the sheet itself, so dark icons on the light look's sheet.
            window?.let { WindowCompat.getInsetsController(it, it.decorView).apply { isAppearanceLightStatusBars = false; isAppearanceLightNavigationBars = lightSheet } }
        }
        LightBarIconsWhileShown(bottomSheet = true)
        KeepUiScale {
            val shown = remember { MutableTransitionState(false).apply { targetState = true } }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimSheet)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
                contentAlignment = Alignment.BottomCenter,
            ) {
                AnimatedVisibility(shown, enter = slideInVertically { it }) {
                    // Taps on the sheet itself stay on it.
                    Box(Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) { content() }
                }
            }
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun AlertBannerPreview() = StoicTheme {
    Column(Modifier.background(StoicColors.Background).padding(StoicSpacing.ScreenTop), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AlertBanner(GroupAlert(AlertKind.CHEER, "g1", "Sample Group", listOf("Ana", "Ben")), {})
        AlertBanner(GroupAlert(AlertKind.NUDGE, "g1", "Sample Group", listOf("Ben")), {})
        AlertBanner(GroupAlert(AlertKind.JOINED, "g1", "Sample Group", listOf("Cleo"), memberCount = 4), {})
        AlertBanner(GroupAlert(AlertKind.GOAL, "g1", "Sample Group", goalHours = 60), {})
        AlertBanner(GroupAlert(AlertKind.KUDOS, "c1", "Evening Physics", listOf("Ana", "Ben")), {})
    }
}

@Preview(widthDp = 390)
@Composable
private fun NotificationsSheetPreview() = StoicTheme {
    Box(Modifier.background(StoicColors.ScrimSheet)) { NotificationsSheet({}, {}) }
}
