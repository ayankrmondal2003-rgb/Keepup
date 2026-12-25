package com.ayan.keepup.feature.studio

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.HeadingNote
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeading
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.component.stoic.sageFill
import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import com.ayan.keepup.core.designsystem.theme.DarkLook
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/** A heading and its cards: "This week" · "3 time-lapses". */
data class StudioSection(val title: String, val caption: String, val clips: List<StudioClip>)

/** One session in the Studio grid. */
data class StudioClip(
    val sessionId: Long,
    /** "Evening study". */
    val title: String,
    /** "Dec 21 · Study". */
    val subtitle: String,
    /** "2h 00m". */
    val focusTime: String,
    val thumbnailPath: String?,
    val state: ClipState,
)

sealed interface ClipState {
    /** The time-lapse is made: "30s clip". */
    data class Ready(val clipLabel: String) : ClipState

    /** Being made: [percent] while the export runs, null while it waits to (re)start. */
    data class Making(val percent: Int?) : ClipState

    /** Never started (made when its studio is opened). */
    data object NotMade : ClipState

    data object Failed : ClipState

    /** Nothing was recorded that can be shown. */
    data object NoVideo : ClipState
}

/**
 * The Studio tab (drawings 04, 04a): the newest clip as the big "Latest" card (not repeated
 * below), then "This week" and "Earlier" with their clips two to a row. Clips that are being
 * made, failed or have no video show their state over the dimmed photo.
 */
@Composable
fun StudioGridContent(sections: List<StudioSection>?, onOpenSession: (Long) -> Unit, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 0.dp) {
        ScreenHeader("Studio", subtitle = "Your time-lapses, newest first.")
        when {
            sections == null -> Unit
            sections.isEmpty() -> {
                Spacer(Modifier.height(18.dp))
                ContentCard {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("No time-lapses yet", style = StoicType.RowTitle, color = StoicColors.Ink)
                        Text("Record a session and its time-lapse will appear here.", style = StoicType.Label, color = StoicColors.Soft)
                    }
                }
            }
            else -> {
                val page = studioPage(sections)
                page.latest?.let { latest ->
                    Spacer(Modifier.height(18.dp))
                    key(latest.sessionId) { LatestCard(latest) { onOpenSession(latest.sessionId) } }
                }
                page.sections.forEach { section ->
                    Spacer(Modifier.height(24.dp))
                    SectionHeading(section.title) { HeadingNote(section.caption) }
                    Spacer(Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        section.clips.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                // key(): each card keeps its own state when sessions are added or removed.
                                pair.forEach { clip -> key(clip.sessionId) { ClipCard(clip, { onOpenSession(clip.sessionId) }, Modifier.weight(1f)) } }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The newest clip (drawing 04): 300 tall, radius 28, its photo a little below the middle, the
 * "Latest" pill and the clip's length on top, a play mark, the title and date with the focus time
 * in sage at the bottom.
 */
@Composable
private fun LatestCard(clip: StudioClip, onClick: () -> Unit) {
    val shape = StoicShapes.StartCard
    val ready = clip.state as? ClipState.Ready
    Box(
        Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(shape)
            .background(DarkColorSet.TintStage)
            .clickable(role = Role.Button, onClickLabel = "Open", onClick = onClick),
    ) {
        // On the photo: the dark colours in both looks (light README 1: text and pills on photos never change).
        DarkLook {
            Box(Modifier.fillMaxSize()) {
                SessionPhoto(clip.thumbnailPath, Modifier.fillMaxSize(), showPlaceholder = false, alignment = BiasAlignment(0f, 0.16f))
                if (ready == null) Box(Modifier.fillMaxSize().background(StoicColors.MakingVeil))
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(*StoicColors.LatestShade.toTypedArray()))
                        .border(1.dp, StoicColors.PictureRing, shape),
                )
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Latest",
                        style = StoicType.LabelStrong,
                        color = StoicColors.OnPrimary,
                        modifier = Modifier.height(32.dp).sageFill(StoicShapes.Pill).wrapContentHeight().padding(horizontal = 14.dp),
                    )
                    if (ready != null) ClipPill(ready.clipLabel, large = true)
                }
                if (ready != null) {
                    PlayMark(Modifier.align(Alignment.TopCenter).padding(top = 104.dp))
                } else {
                    ClipStatus(clip.state, centred = true, modifier = Modifier.align(Alignment.Center).padding(horizontal = 40.dp))
                }
                Row(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(clip.title, style = StoicType.SectionTitle, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(clip.subtitle, style = StoicType.BodySmall, color = StoicColors.Soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(clip.focusTime, style = StoicType.PageTitle, color = StoicColors.Accent, softWrap = false)
                }
            }
        }
    }
}

/**
 * One clip in the grid (drawing 04): a 206 dp photo (radius 24) with the clip's length and the
 * focus time on it, then the title and date · category. The press shade shows on the photo.
 */
@Composable
private fun ClipCard(clip: StudioClip, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Column(modifier.clickable(interaction, indication = null, role = Role.Button, onClickLabel = "Open", onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(206.dp)
                .clip(StoicShapes.ClipCard)
                .background(DarkColorSet.TintStage)
                .indication(interaction, LocalIndication.current),
        ) {
            // On the photo: the dark colours in both looks, as on the Latest card.
            DarkLook {
                Box(Modifier.fillMaxSize()) {
                    SessionPhoto(clip.thumbnailPath, Modifier.fillMaxSize(), showPlaceholder = false)
                    when (val state = clip.state) {
                        is ClipState.Ready -> {
                            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(*StoicColors.ClipShade.toTypedArray())))
                            ClipPill(state.clipLabel, large = false, modifier = Modifier.align(Alignment.TopEnd).padding(10.dp))
                            Text(
                                clip.focusTime,
                                style = StoicType.ClipTime,
                                color = StoicColors.Ink,
                                softWrap = false,
                                modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 11.dp),
                            )
                        }
                        else -> {
                            Box(Modifier.fillMaxSize().background(StoicColors.MakingVeil))
                            ClipStatus(state, centred = false, modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 14.dp, bottom = 15.dp))
                        }
                    }
                    Box(Modifier.fillMaxSize().border(1.dp, StoicColors.ClipRing, StoicShapes.ClipCard))
                }
            }
        }
        Text(
            clip.title,
            style = StoicType.RowTitleStrong,
            color = StoicColors.Ink,
            // Two lines when a large system font needs them (README 8.13).
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 11.dp),
        )
        Text(
            clip.subtitle,
            style = StoicType.Label,
            color = StoicColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 2.dp),
        )
    }
}

/** "30s clip" on a photo: a dark pill, 32 tall on the Latest card ([large]), 28 in the grid. */
@Composable
private fun ClipPill(text: String, large: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        style = if (large) StoicType.LabelStrong else StoicType.PillSmall,
        color = StoicColors.Ink,
        softWrap = false,
        modifier = modifier
            .height(if (large) 32.dp else 28.dp)
            .clip(StoicShapes.Pill)
            .background(StoicColors.ClipPill)
            .wrapContentHeight()
            .padding(horizontal = if (large) 14.dp else 11.dp),
    )
}

/** A clip that can't play yet: "Making… 42%" with its progress line (drawing 04a), or what happened and what a tap does. */
@Composable
private fun ClipStatus(state: ClipState, centred: Boolean, modifier: Modifier = Modifier) {
    val (title, note) = when (state) {
        is ClipState.Making -> (if (state.percent == null) "Making…" else "Making… ${state.percent}%") to null
        ClipState.NotMade -> "Not made yet" to "Open to make it"
        ClipState.Failed -> "Couldn't make it" to "Open to try again"
        ClipState.NoVideo -> "No video" to "Nothing was recorded"
        is ClipState.Ready -> return
    }
    Column(modifier, horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start) {
        Text(title, style = StoicType.StatusStrong, color = StoicColors.Ink, textAlign = if (centred) TextAlign.Center else TextAlign.Start)
        if (note != null) {
            // Ink, not Soft: over a bright photo the veil leaves Soft at about 3.3:1 (Ink stays above 5:1).
            Text(note, style = StoicType.Label, color = StoicColors.Ink, textAlign = if (centred) TextAlign.Center else TextAlign.Start)
        }
        if (state is ClipState.Making) {
            val fraction = (state.percent ?: 0) / 100f
            Box(
                Modifier
                    .padding(top = 8.dp)
                    .then(if (centred) Modifier.width(180.dp) else Modifier.fillMaxWidth())
                    .height(8.dp)
                    .clip(StoicShapes.Pill)
                    .background(StoicColors.MakingTrack),
            ) {
                Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(8.dp).clip(StoicShapes.Pill).background(StoicColors.Accent))
            }
        }
    }
}

/** Sample cards for the preview and the debug still (paths filled in by the debug activity). */
fun sampleStudioSections(thumbnails: List<String?> = emptyList()): List<StudioSection> {
    fun photo(i: Int) = thumbnails.getOrNull(i % thumbnails.size.coerceAtLeast(1))
    return listOf(
        StudioSection(
            "This week", "4 sessions",
            listOf(
                StudioClip(2, "Evening study", "Dec 22 · Study", "1h 50m", photo(0), ClipState.Ready("45s clip")),
                StudioClip(3, "Morning reading", "Dec 22 · Reading", "45m", photo(1), ClipState.Ready("15s clip")),
                StudioClip(1, "Night deep work", "Dec 21 · Deep work", "1h 35m", photo(4), ClipState.Making(57)),
                StudioClip(7, "Afternoon study", "Dec 21 · Study", "1h 05m", photo(5), ClipState.Ready("60s clip")),
            ),
        ),
        StudioSection(
            "Earlier", "3 sessions",
            listOf(
                StudioClip(4, "Afternoon physics", "Dec 14 · physics", "17s", photo(2), ClipState.Ready("15s clip")),
                StudioClip(5, "Evening deep work", "Dec 13 · Deep work", "1h 20m", photo(3), ClipState.Ready("20s clip")),
                StudioClip(6, "Morning study", "Dec 12 · Study", "0m", null, ClipState.NoVideo),
            ),
        ),
    )
}

@Preview(widthDp = 390, heightDp = 1100)
@Composable
private fun StudioGridPreview() = StoicTheme { StudioGridContent(sampleStudioSections(), onOpenSession = {}) }
