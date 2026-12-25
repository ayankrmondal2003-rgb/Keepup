package com.ayan.keepup.feature.progress

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.component.stoic.GoalTube
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.PillBadgeColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicAvatar
import com.ayan.keepup.core.designsystem.component.stoic.StoicCard
import com.ayan.keepup.core.designsystem.component.stoic.StoicSymbol
import com.ayan.keepup.core.designsystem.component.stoic.glassFill
import com.ayan.keepup.core.designsystem.component.stoic.paleCard
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType

/*
 * The top half of Progress (Momentum `01_Progress`): the logo, streak and picture, the date and
 * headline, the start card, the weekly wrap (step 19) and Today.
 */

/** The top row: the logo in glass, the streak pill and the user's picture (both open Profile; README 7, new 1). */
@Composable
internal fun ProgressHeader(streak: String, initial: String?, onOpenProfile: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).glassFill(CircleShape), contentAlignment = Alignment.Center) {
            // The symbol's own box keeps Figma's insets: 31 dp draws it 22 dp tall.
            StoicSymbol(31.dp)
        }
        Row(
            Modifier
                .height(48.dp)
                .glassFill(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Open your profile", onClick = onOpenProfile)
                .padding(start = 14.dp, end = 17.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(StoicIcons.Flame, contentDescription = null, tint = StoicColors.Accent)
            Text(streak, style = StoicType.ListValue, color = StoicColors.OnGlass, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        StoicAvatar(
            initial,
            Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onOpenProfile)
                .semantics { contentDescription = "Your profile" },
        )
    }
}

/** "Saturday, Dec 19" and the headline, its middle word in a sage-to-pale gradient. */
@Composable
internal fun ProgressHeadline(dateLine: String) {
    Text(dateLine, style = StoicType.BodyLarge, color = StoicColors.Soft, modifier = Modifier.padding(top = 25.dp))
    val style = StoicType.HeroNumber
    // The gradient spans the word itself (it starts the second line, at x = 0).
    val measurer = rememberTextMeasurer()
    val wordWidth = remember(measurer, style) { measurer.measure(HEADLINE_WORD, style).size.width.toFloat() }
    val headlineColors = StoicSurfaces.Headline
    val headline = remember(wordWidth, headlineColors) {
        buildAnnotatedString {
            append("Let’s build\n")
            withStyle(SpanStyle(brush = Brush.horizontalGradient(headlineColors, startX = 0f, endX = wordWidth))) {
                append(HEADLINE_WORD)
            }
            append(" today")
        }
    }
    Text(headline, style = style, color = StoicColors.Ink, modifier = Modifier.padding(top = 6.dp).semantics { heading() })
}

private const val HEADLINE_WORD = "momentum"

/**
 * "Ready to focus?" (README 7, new 1): the pale card with the stored timer and "Start a session",
 * which opens Record (it never starts recording by itself). The hourglass picture is decoration,
 * card width − 162 wide so it never covers the title on a narrow phone (README 8.12).
 */
@Composable
internal fun StartCard(timerLine: String, onStart: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().height(152.dp)) {
        val pictureWidth = (maxWidth - 162.dp).coerceAtLeast(0.dp)
        Box(
            Modifier
                .matchParentSize()
                .paleCard(StoicShapes.StartCard, 103f)
                .border(1.dp, StoicSurfaces.StartCardRing, StoicShapes.StartCard),
        )
        Image(
            painterResource(R.drawable.progress_hourglass),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 15.dp, y = (-7).dp)
                .size(pictureWidth, pictureWidth * (128f / 188f)),
        )
        Column(Modifier.padding(20.dp)) {
            Text("Ready to focus?", style = StoicType.Name, color = StoicColors.OnPrimary)
            Text(timerLine, style = StoicType.BodySmallMedium, color = StoicColors.OnPale, modifier = Modifier.padding(top = 4.dp))
        }
        Row(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, bottom = 18.dp)
                .height(46.dp)
                .dropShadow(CircleShape, Shadow(radius = 16.dp, color = StoicSurfaces.StartButtonShadow, offset = DpOffset(0.dp, 6.dp)))
                .clip(CircleShape)
                .background(StoicColors.OnPrimary)
                .clickable(role = Role.Button, onClick = onStart)
                .padding(start = 15.dp, end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(18.dp).border(2.dp, StoicColors.Accent, CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).background(StoicColors.Accent, CircleShape))
            }
            Text("Start a session", style = StoicType.ButtonSmall, color = StoicColors.Ink, maxLines = 1)
        }
    }
}

/** The new weekly wrap (step 19), right under the start card as a tinted card (README 7). */
@Composable
internal fun WrapCard(wrap: WrapOfferUi, onOpen: () -> Unit) {
    StoicCard(
        Modifier
            .clip(StoicShapes.Card)
            .clickable(role = Role.Button, onClick = onOpen),
        tinted = true,
        contentPadding = 16.dp,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(StoicColors.TintTile, StoicShapes.IconTile), contentAlignment = Alignment.Center) {
                Icon(StoicIcons.Photo, contentDescription = null, tint = StoicColors.Accent)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(wrap.title, style = StoicType.RowTitle, color = StoicColors.Ink)
                Text(wrap.subtitle, style = StoicType.Label, color = StoicColors.Muted)
            }
            Icon(StoicIcons.Next, contentDescription = null, tint = StoicColors.Muted)
        }
    }
}

/** Today: the time against the daily goal, the percent, the goal tube and how much is left. */
@Composable
internal fun TodayCard(today: TodayUi) {
    StoicCard(tinted = true, spacing = 0.dp) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Today", style = StoicType.CardTitle, color = StoicColors.Ink)
            PillBadge(today.pill, color = PillBadgeColor.Tint)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 15.dp, bottom = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = StoicColors.Ink, fontWeight = FontWeight.Medium)) { append(today.done) }
                    append(" of ${today.goal}")
                },
                style = StoicType.Body,
                color = StoicColors.Muted,
            )
            Text(today.percent, style = StoicType.Percent, color = StoicColors.Ink)
        }
        GoalTube(today.fraction)
    }
}
