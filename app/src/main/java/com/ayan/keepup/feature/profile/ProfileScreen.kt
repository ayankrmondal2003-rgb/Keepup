package com.ayan.keepup.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import com.ayan.keepup.core.designsystem.component.SoftPressIndication
import com.ayan.keepup.core.designsystem.component.stoic.BadgeRing
import com.ayan.keepup.core.designsystem.component.stoic.HeadingLink
import com.ayan.keepup.core.designsystem.component.stoic.LinkCard
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.RoundIconButton
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.SegmentBar
import com.ayan.keepup.core.designsystem.component.stoic.SessionRow
import com.ayan.keepup.core.designsystem.component.stoic.StoicAvatar
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicDivider
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.StoicTextInputDialog
import com.ayan.keepup.core.designsystem.component.stoic.cssLinearGradient
import com.ayan.keepup.core.designsystem.component.stoic.dashedOutline
import com.ayan.keepup.core.designsystem.component.stoic.rememberTubeGrowth
import com.ayan.keepup.core.designsystem.component.stoic.riseInto
import com.ayan.keepup.core.designsystem.component.stoic.stoicCard
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSpacing
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType
import com.ayan.keepup.domain.model.UserSettings
import com.ayan.keepup.domain.usecase.Trophies

/** The Profile tab (drawings 05 and 05b), with Settings behind the gear (decision 10). */
@Composable
fun ProfileScreen(
    onOpenSettings: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onViewAllSessions: () -> Unit,
    onOpenGroups: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenTrophies: () -> Unit,
    onOpenRecaps: () -> Unit,
    onOpenPeople: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    var editingName by rememberSaveable { mutableStateOf(false) }
    val actions = ProfileActions(
        onOpenSettings = onOpenSettings,
        onEditName = { editingName = true },
        onOpenSession = onOpenSession,
        onViewAllSessions = onViewAllSessions,
        onOpenGroups = onOpenGroups,
        onOpenJourney = onOpenJourney,
        onOpenTrophies = onOpenTrophies,
        onOpenRecaps = onOpenRecaps,
        onUseFreeze = viewModel::useFreeze,
        onOpenPeople = onOpenPeople,
    )
    ProfileContent(ui, groups, actions, people)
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

/** Everything Profile can do, passed down in one piece (also used by the debug stills). */
internal class ProfileActions(
    val onOpenSettings: () -> Unit = {},
    val onEditName: () -> Unit = {},
    val onOpenSession: (Long) -> Unit = {},
    val onViewAllSessions: () -> Unit = {},
    val onOpenGroups: () -> Unit = {},
    val onOpenJourney: () -> Unit = {},
    val onOpenTrophies: () -> Unit = {},
    val onOpenRecaps: () -> Unit = {},
    val onUseFreeze: () -> Unit = {},
    val onOpenPeople: () -> Unit = {},
)

/** Tier 2 S1: "12 followers · 8 following" and the requests waiting; null hides the row (signed out). */
data class ProfilePeopleUi(val line: String, val requests: Int)

/**
 * Profile, top to bottom (drawings 05, 05b): the title and the gear; the tinted card (picture, name,
 * where it shows, edit; all-time totals); the daily streak and the journey side by side; the weekly
 * streak with this month's freeze; the trophy case and the recap side by side; recent sessions;
 * study groups.
 */
@Composable
internal fun ProfileContent(ui: ProfileUi?, groups: ProfileGroupsUi, actions: ProfileActions, people: ProfilePeopleUi? = null) {
    StoicTabPage(spacing = 0.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Profile", style = StoicType.ScreenTitle, color = StoicColors.Ink, modifier = Modifier.weight(1f).semantics { heading() })
            RoundIconButton(StoicIcons.kit(KitIcon.Gear, 23f, 1.6f), "Settings", actions.onOpenSettings)
        }
        if (ui == null) return@StoicTabPage
        ProfileCard(ui, groups.nameNote, actions.onEditName, Modifier.padding(top = 16.dp), people, actions.onOpenPeople)
        // Each pair of boxes shares one height: the drawn 184 / 136, or more when a large system
        // font needs it (README 8.13).
        Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StreakBox(ui, Modifier.weight(1f).fillMaxHeight())
            JourneyBox(ui.journey, actions.onOpenJourney, Modifier.weight(1f).fillMaxHeight())
        }
        WeeklyCard(ui, actions.onUseFreeze, Modifier.padding(top = 10.dp))
        Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val recap = ui.recapBox
            TrophyBox(ui.trophies, wide = recap == null, onClick = actions.onOpenTrophies, modifier = Modifier.weight(1f).fillMaxHeight())
            if (recap != null) RecapBox(recap, actions.onOpenRecaps, Modifier.weight(1f).fillMaxHeight())
        }
        SectionHeading("Recent sessions", Modifier.padding(top = 20.dp)) {
            if (ui.recent.isNotEmpty()) HeadingLink("View all", onClick = actions.onViewAllSessions)
        }
        if (ui.recent.isEmpty()) {
            Text(
                "No sessions yet. Record one and it shows up here.",
                style = StoicType.BodySmall,
                color = StoicColors.Soft,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            Column(Modifier.padding(top = 4.dp).fillMaxWidth().stoicCard(StoicShapes.Card).padding(horizontal = 16.dp)) {
                ui.recent.forEachIndexed { i, clip ->
                    if (i > 0) StoicDivider()
                    SessionRow(
                        clip.title,
                        clip.subtitle,
                        clip.focusTime,
                        onClick = { actions.onOpenSession(clip.sessionId) },
                        leading = clip.thumbnailPath?.let { path -> { SessionPhoto(path, Modifier.fillMaxSize(), showPlaceholder = false) } },
                    )
                }
            }
        }
        LinkCard("Study groups", groups.line, onClick = actions.onOpenGroups, modifier = Modifier.padding(top = 10.dp), icon = StoicIcons.GroupTile)
    }
}

/** The tinted card: picture (62), name (22/27) over where it shows, the round edit button; then the all-time totals. */
@Composable
private fun ProfileCard(
    ui: ProfileUi,
    nameNote: String,
    onEditName: () -> Unit,
    modifier: Modifier = Modifier,
    people: ProfilePeopleUi? = null,
    onOpenPeople: () -> Unit = {},
) {
    StoicCard(modifier, tinted = true, rim = true, spacing = 0.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            StoicAvatar(profileInitial(ui.name, ui.nameIsSet), size = 62.dp)
            Column(Modifier.weight(1f)) {
                Text(ui.name, style = StoicType.Name, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(nameNote, style = StoicType.BodySmall, color = StoicColors.Soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(
                Modifier
                    .size(48.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.RoundButton)
                    .clickable(role = Role.Button, onClick = onEditName)
                    .semantics { contentDescription = if (ui.nameIsSet) "Edit profile" else "Add your name" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(StoicIcons.kit(KitIcon.Pencil, 21f, 1.6f), contentDescription = null, tint = StoicColors.Ink)
            }
        }
        Box(Modifier.padding(top = 18.dp)) { StoicDivider() }
        // Three columns 1.28 : 0.86 : 1 (the drawing), a line before the second and the third.
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 16.dp)) {
            ui.metrics.forEachIndexed { i, (value, label) ->
                if (i > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(StoicColors.DividerSoft))
                Column(Modifier.weight(METRIC_WEIGHTS.getOrElse(i) { 1f }).padding(start = if (i > 0) 16.dp else 0.dp)) {
                    Text(value, style = StoicType.MetricValue, color = StoicColors.Ink, softWrap = false, maxLines = 1)
                    Text(label, style = StoicType.Label, color = StoicColors.Soft, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        if (people != null) {
            Box(Modifier.padding(top = 16.dp)) { StoicDivider() }
            // Followers and following (Tier 2 S1): the whole row opens People.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onOpenPeople)
                    .heightIn(min = StoicSpacing.MinTouchTarget)
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(people.line, style = StoicType.BodySmallMedium, color = StoicColors.Ink, modifier = Modifier.weight(1f), maxLines = 2)
                if (people.requests > 0) PillBadge(if (people.requests == 1) "1 request" else "${people.requests} requests")
                Icon(StoicIcons.RowNext, contentDescription = null, tint = StoicColors.Muted)
            }
        }
    }
}

private val METRIC_WEIGHTS = listOf(1.28f, 0.86f, 1f)

/** The daily streak: seven small tubes (the current 7-day stretch), the streak and what's next. 184 tall. */
@Composable
private fun StreakBox(ui: ProfileUi, modifier: Modifier = Modifier) {
    Column(
        modifier.heightIn(min = 184.dp).stoicCard(StoicShapes.Card).padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // The lit days fill from the bottom when Profile opens, 40 ms apart (README 9).
        val growth = rememberTubeGrowth(7)
        Row(
            Modifier.fillMaxWidth().height(StreakTubeHeight).then(growth.startWhenSeen).clearAndSetSemantics { contentDescription = "${ui.streakDays} of 7 days" },
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            repeat(7) { i -> StreakTube(on = i < ui.streakDays, growth = { growth.of(i) }, modifier = Modifier.weight(1f).fillMaxHeight()) }
        }
        Column {
            Text(ui.streakTitle, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(ui.streakSubtitle, style = StoicType.Label, color = StoicColors.Muted, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

private val StreakTubeHeight = 74.dp

/** One day of the streak: a glowing sage tube when done, a dashed outline when not (radius 9). */
@Composable
private fun StreakTube(on: Boolean, growth: () -> Float, modifier: Modifier = Modifier) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)
    if (!on) {
        Box(modifier.dashedOutline(StoicColors.StreakTubeOff, cornerRadius = 9.dp))
        return
    }
    Box(modifier) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(StreakTubeHeight)
                .riseInto(shape, growth)
                .clip(shape)
                .background(Brush.verticalGradient(*StoicSurfaces.StreakTube.toTypedArray()))
                .innerShadow(shape, Shadow(radius = 5.dp, color = StoicSurfaces.StreakTubeGlow, spread = 1.dp)),
        )
    }
}

/**
 * The journey (the pale card, 150°): "Day" / "47" and a dark round arrow, then "of JEE prep" / "36
 * days to go". No journey yet: "Start a journey". Opens the journey page.
 */
@Composable
private fun JourneyBox(journey: JourneyBoxUi?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val surfaces = StoicSurfaces.current
    val shape = StoicShapes.Card
    Column(
        modifier
            .heightIn(min = 184.dp)
            .clip(shape)
            .drawBehind {
                drawRect(cssLinearGradient(surfaces.JourneyCard, 150f, size))
                drawRect(surfaces.JourneyCardRing, size = Size(size.width, 1.dp.toPx()))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = SoftPressIndication.OnLight,
                role = Role.Button,
                onClickLabel = if (journey == null) "Start a journey" else "Open your journey",
                onClick = onClick,
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                val day = journey?.day
                if (day != null) {
                    Text("Day", style = StoicType.BodySmallMedium, color = StoicColors.OnPale)
                    Text(day.toString(), style = if (day < 1000) StoicType.BigNumber else StoicType.HeroNumber, color = StoicColors.OnPrimary, softWrap = false)
                } else {
                    Icon(StoicIcons.kit(KitIcon.Flag, 26f, 1.7f), contentDescription = null, tint = StoicColors.OnPrimary, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Box(Modifier.size(36.dp).clip(StoicShapes.Pill).background(StoicColors.OnPrimary), contentAlignment = Alignment.Center) {
                Icon(StoicIcons.kit(KitIcon.Arrow, 18f, 1.9f), contentDescription = null, tint = StoicColors.Accent)
            }
        }
        Column {
            val title = when {
                journey == null -> "Start a journey"
                journey.day != null -> "of ${journey.name}"
                else -> journey.name
            }
            Text(title, style = StoicType.SectionTitleSmall, color = StoicColors.OnPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(
                journey?.line ?: "Count the days to an exam or goal",
                style = StoicType.LabelMedium,
                color = StoicColors.OnPale,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

/**
 * The weekly streak (T7): "4-week streak" + "3 / 3" in a sage pill, how the week stands, a bar of the
 * week's focus days; under a line this month's streak freeze, or the offer to use it on yesterday.
 */
@Composable
private fun WeeklyCard(ui: ProfileUi, onUseFreeze: () -> Unit, modifier: Modifier = Modifier) {
    StoicCard(modifier, contentPadding = 16.dp, spacing = 0.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(ui.weeklyTitle, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, modifier = Modifier.weight(1f))
            Text(
                ui.weeklyPill,
                style = StoicType.LabelStrong,
                color = StoicColors.OnPrimary,
                softWrap = false,
                modifier = Modifier
                    .height(30.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.Accent)
                    .padding(horizontal = 12.dp)
                    .wrapContentHeight(),
            )
        }
        Text(ui.weeklySubtitle, style = StoicType.BodySmall, color = StoicColors.Soft, modifier = Modifier.padding(top = 3.dp))
        SegmentBar(
            count = ui.weeklyTarget,
            done = ui.weeklyDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 13.dp)
                .clearAndSetSemantics { contentDescription = "${ui.weeklyDone} of ${ui.weeklyTarget} focus days this week" },
            height = 9.dp,
            gap = 6.dp,
            empty = StoicColors.SegmentOff,
        )
        Box(Modifier.padding(top = 15.dp)) { StoicDivider() }
        val offer = ui.freezeOffer
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.Top) {
            Icon(StoicIcons.kit(KitIcon.Freeze, 22f, 1.6f), contentDescription = null, tint = StoicColors.Accent, modifier = Modifier.padding(top = 2.dp))
            Column(Modifier.weight(1f)) {
                Text(offer?.title ?: ui.freezeStatus.first, style = StoicType.BodySmallMedium, color = StoicColors.Ink)
                Text(offer?.body ?: ui.freezeStatus.second, style = StoicType.Label, color = StoicColors.Muted, modifier = Modifier.padding(top = 1.dp))
            }
        }
        if (offer != null) {
            StoicButton("Use streak freeze", onUseFreeze, Modifier.fillMaxWidth().padding(top = 14.dp), color = StoicButtonColor.Sage, height = 48.dp)
        }
    }
}

/** The trophy case: the newest badges (then the ones still to earn, faint), "Trophy case" and the count. 136 tall. */
@Composable
private fun TrophyBox(trophies: Trophies?, wide: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .heightIn(min = 136.dp)
            .stoicCard(StoicShapes.Card)
            .clickable(role = Role.Button, onClickLabel = "Open the trophy case", onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val shown = trophies?.let { (it.latest + it.badges.filterNot { b -> b.earned }).take(if (wide) 6 else 3) }.orEmpty()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            shown.forEach { BadgeRing(it.badge, 42.dp, earned = it.earned, textStyle = StoicType.BadgeSmall) }
        }
        Column {
            Text("Trophy case", style = StoicType.SectionTitleSmall, color = StoicColors.Ink)
            Text(
                trophyLine(trophies?.earnedCount ?: 0, trophies?.recordCount ?: 0),
                style = StoicType.Label,
                color = StoicColors.Muted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** The newest recap: "2026" in sage with a soft light behind it, "Year in Focus", "Your recap is ready". 136 tall. */
@Composable
private fun RecapBox(recap: RecapBoxUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val surfaces = StoicSurfaces.current
    Column(
        modifier
            .heightIn(min = 136.dp)
            .stoicCard(StoicShapes.Card)
            .drawBehind {
                // A circle of light 112 dp across, 20 dp past the right edge and 16 above the top.
                val radius = 56.dp.toPx()
                val centre = Offset(size.width + 20.dp.toPx() - radius, radius - 16.dp.toPx())
                drawCircle(Brush.radialGradient(*surfaces.RecapGlow.toTypedArray(), center = centre, radius = radius), radius = radius, center = centre)
            }
            .clickable(role = Role.Button, onClickLabel = "Open your recaps", onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(recap.big, style = StoicType.HeroNumber, color = StoicColors.Accent, softWrap = false)
        Column {
            Text(recap.title, style = StoicType.SectionTitleSmall, color = StoicColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(recap.line, style = StoicType.Label, color = StoicColors.Muted, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** The letter in Profile's picture: the name's first letter; none (a person) without a name. */
internal fun profileInitial(name: String, nameIsSet: Boolean): String? =
    if (!nameIsSet) null else name.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString()
