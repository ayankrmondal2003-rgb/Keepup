package com.ayan.keepup.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.stoic.BadgeRing
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.HeroCard
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.MetricsRow
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PillBadgeColor
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeader
import com.ayan.keepup.core.designsystem.component.stoic.SessionRow
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.usecase.Trophies
import com.ayan.keepup.feature.studio.ClipState
import com.ayan.keepup.feature.studio.StudioClip

/** The Profile tab: Figma "06 · Profile", with Settings behind the gear (decision 10). */
@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onViewAllSessions: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenTrophies: () -> Unit,
    onOpenRecaps: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    var editingName by rememberSaveable { mutableStateOf(false) }
    ProfileContent(ui, groups, onOpenSettings, onEditName = { editingName = true }, onOpenSession, onViewAllSessions, onOpenGroups, onOpenJourney, onOpenTrophies, onOpenRecaps, viewModel::useFreeze)
    val current = ui
    if (editingName && current != null) {
        StoicTextInputDialog(
            title = "Your name",
            label = "Name",
            placeholder = "e.g. Ayan",
            confirmText = "Save",
            maxLength = UserSettings.MAX_DISPLAY_NAME_LENGTH,
            initial = if (current.nameIsSet) current.name else "",
            allowBlank = current.nameIsSet, // saving it empty removes the name
            onConfirm = { viewModel.setName(it); editingName = false },
            onDismiss = { editingName = false },
        )
    }
}

@Composable
private fun ProfileContent(
    ui: ProfileUi?,
    groups: ProfileGroupsUi,
    onOpenSettings: () -> Unit,
    onEditName: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onViewAllSessions: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenTrophies: () -> Unit,
    onOpenRecaps: () -> Unit,
    onUseFreeze: () -> Unit,
) {
    StoicTabPage(spacing = 21.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Profile", style = StoicType.ScreenTitle, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            // Not in Figma: the way into Settings (owner's decision 10). 48 dp touch area.
            Box(
                Modifier
                    .size(StoicSpacing.MinTouchTarget)
                    .clip(StoicShapes.Pill)
                    .clickable(role = Role.Button, onClickLabel = "Settings", onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(StoicIcons.Settings, contentDescription = "Settings", tint = StoicColors.Primary)
            }
        }
        if (ui == null) return@StoicTabPage

        // Figma "Personal account summary".
        HeroCard(shape = StoicShapes.ProfileCard, contentPadding = 16.dp, spacing = 16.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(ui.name, style = StoicType.Name, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(groups.nameNote, style = StoicType.BodySmall, color = StoicColors.Muted)
                }
                PillBadge(if (ui.nameIsSet) "Edit profile" else "Add your name", color = PillBadgeColor.OnTint, onClick = onEditName)
            }
            MetricsRow(ui.metrics)
        }

        // Figma "Current streak", with the weekly streak and the streak freeze under it (T7).
        StreakCard(ui, onUseFreeze)

        // Not in Figma (T4): the journey, "Day 47 of JEE prep · 32 days to go", or a way to start one.
        LinkCard(ui.journeyTitle, ui.journeySubtitle, onClick = onOpenJourney, icon = StoicIcons.Flag)

        // Not in Figma (T6): the trophy case, with the newest badges.
        ui.trophies?.let { TrophyCaseCard(it, onOpenTrophies) }

        // Not in Figma (T9): monthly recaps and the Year in Focus, as story cards.
        ui.recapsSubtitle?.let { LinkCard("Recaps", it, onClick = onOpenRecaps, icon = StoicIcons.Photo) }

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            SectionHeader("Recent sessions", action = "View all ›", onAction = onViewAllSessions)
            if (ui.recent.isEmpty()) {
                Text("No sessions yet. Record one and it shows up here.", style = StoicType.BodySmall, color = StoicColors.Muted)
            }
            ui.recent.forEachIndexed { i, clip ->
                if (i > 0) StoicDivider()
                SessionRow(clip.title, clip.subtitle, clip.focusTime, onClick = { onOpenSession(clip.sessionId) })
            }
        }

        // Figma "Group membership": groups need an account (Part C), so this opens Ranks (sign-in or "signed in").
        LinkCard("Study groups", groups.line, onClick = onOpenGroups)
    }
}

@Preview(widthDp = 390, heightDp = 846)
@Composable
private fun ProfilePreview() = StoicTheme {
    ProfileContent(
        ProfileUi(
            name = "Jamie Chen",
            nameIsSet = true,
            metrics = listOf("108h 25m" to "Focused", "42" to "Sessions", "24" to "Active days"),
            streakTitle = streakTitle(6),
            streakSubtitle = streakSubtitle(6, studiedToday = true),
            streakPill = streakPill(6),
            weeklyTitle = weeklyStreakTitle(4),
            weeklySubtitle = weeklyStreakSubtitle(4, daysThisWeek = 2, target = 3, daysStillPossible = 3),
            weeklyPill = weeklyStreakPill(2, 3),
            freezeStatus = freezeStatus(null, java.time.LocalDate.of(2026, 12, 23)),
            recent = listOf(
                StudioClip(1, "Evening study", "May 24 · Study", "2h 00m", null, ClipState.NotMade),
                StudioClip(2, "Afternoon deep work", "May 23 · Deep work", "2h 40m", null, ClipState.NotMade),
                StudioClip(3, "Morning study", "May 22 · Study", "8h 00m", null, ClipState.NotMade),
            ),
        ),
        ProfileGroupsUi("Night Owls · 6 members", profileNameNote(inGroups = true)),
        {}, {}, {}, {}, {}, {}, {}, {}, {},
    )
}

@Preview(widthDp = 390, heightDp = 400)
@Composable
private fun StreakCardFreezePreview() = StoicTheme {
    androidx.compose.foundation.layout.Box(Modifier.background(StoicColors.Background).padding(26.dp)) {
        StreakCard(
            ProfileUi(
                name = "Your profile", nameIsSet = false, metrics = emptyList(),
                streakTitle = streakTitle(0), streakSubtitle = streakSubtitle(0, false), streakPill = streakPill(0), recent = emptyList(),
                weeklyTitle = weeklyStreakTitle(2),
                weeklySubtitle = weeklyStreakSubtitle(2, daysThisWeek = 1, target = 3, daysStillPossible = 5),
                weeklyPill = weeklyStreakPill(1, 3),
                freezeOffer = java.time.LocalDate.of(2026, 12, 22).let { FreezeOfferUi(it, freezeOfferTitle(5), freezeOfferBody(it)) },
                freezeStatus = freezeStatus(null, java.time.LocalDate.of(2026, 12, 23)),
            ),
            onUseFreeze = {},
        )
    }
}

/**
 * Figma's "Current streak" card, grown in T7 (not in Figma): the daily streak (or, while yesterday
 * can still be saved, the freeze offer with its button), the weekly streak, and this month's freeze.
 */
@Composable
private fun StreakCard(ui: ProfileUi, onUseFreeze: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.Border, StoicShapes.Card)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val offer = ui.freezeOffer
        if (offer != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(offer.title, style = StoicType.RowTitle, color = StoicColors.Ink)
                Text(offer.body, style = StoicType.Label, color = StoicColors.Muted)
            }
            StoicButton("Use streak freeze", onUseFreeze, Modifier.fillMaxWidth(), color = StoicButtonColor.Soft)
        } else {
            StreakRow(ui.streakTitle, ui.streakSubtitle, ui.streakPill)
        }
        StoicDivider()
        StreakRow(ui.weeklyTitle, ui.weeklySubtitle, ui.weeklyPill)
        if (offer == null) {
            StoicDivider()
            Text(ui.freezeStatus, style = StoicType.Label, color = StoicColors.MutedForm)
        }
    }
}

/** A streak line: title + subtitle on the left, the "6 / 7" pill on the right (Figma's streak card). */
@Composable
private fun StreakRow(title: String, subtitle: String, pill: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = StoicType.RowTitle, color = StoicColors.Ink)
            Text(subtitle, style = StoicType.Label, color = StoicColors.Muted)
        }
        PillBadge(pill)
    }
}

/**
 * Profile's way into the trophy case (T6; not in Figma): the link card's look with the newest
 * badges under it once there are any.
 */
@Composable
private fun TrophyCaseCard(trophies: Trophies, onOpen: () -> Unit) {
    val latest = trophies.latest
    Column(
        Modifier
            .fillMaxWidth()
            .clip(StoicShapes.Card)
            .background(StoicColors.Surface)
            .border(1.dp, StoicColors.Border, StoicShapes.Card)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(StoicIcons.Trophy, contentDescription = null, tint = StoicColors.Primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Trophy case", style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1)
                Text(
                    if (trophies.earnedCount == 0 && trophies.recordCount == 0) "Badges for your first session, hours and streaks"
                    else "${trophies.earnedCount} of ${trophies.badges.size} badges · ${trophies.recordCount} ${if (trophies.recordCount == 1) "record" else "records"}",
                    style = StoicType.Label,
                    color = StoicColors.Muted,
                    maxLines = 1,
                )
            }
            Icon(StoicIcons.Next, contentDescription = null, tint = StoicColors.Primary)
        }
        if (latest.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                latest.take(LATEST_BADGES).forEach { BadgeRing(it.badge, 36.dp, textStyle = StoicType.LabelStrong) }
            }
        }
    }
}

private const val LATEST_BADGES = 6
