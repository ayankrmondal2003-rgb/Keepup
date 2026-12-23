package com.ayan.keepup.feature.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.SessionPhoto
import com.ayan.keepup.core.designsystem.component.stoic.ContentCard
import com.ayan.keepup.core.designsystem.component.stoic.PillBadge
import com.ayan.keepup.core.designsystem.component.stoic.ScreenHeader
import com.ayan.keepup.core.designsystem.component.stoic.SectionHeader
import com.ayan.keepup.core.designsystem.component.stoic.StoicTabPage
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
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

/** The Studio tab (no Figma frame; approved from a phone still): sections of time-lapse cards, two per row. */
@Composable
fun StudioGridContent(sections: List<StudioSection>?, onOpenSession: (Long) -> Unit, modifier: Modifier = Modifier) {
    StoicTabPage(modifier, spacing = 17.dp) {
        ScreenHeader("Studio", subtitle = "Your time-lapses, newest first.")
        when {
            sections == null -> Unit
            sections.isEmpty() -> ContentCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("No time-lapses yet", style = StoicType.RowTitle, color = StoicColors.Ink)
                    Text("Record a session and its time-lapse will appear here.", style = StoicType.Label, color = StoicColors.Muted)
                }
            }
            else -> sections.forEach { section ->
                SectionHeader(section.title, action = section.caption)
                section.clips.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        // key(): each card keeps its own state when sessions are added or removed.
                        pair.forEach { clip -> key(clip.sessionId) { ClipCard(clip, { onOpenSession(clip.sessionId) }, Modifier.weight(1f)) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** 4:5 thumbnail (radius 14) with the clip length and focus time, then title and date · category. */
@Composable
private fun ClipCard(clip: StudioClip, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(StoicShapes.ClipCard)
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 5f)
                .clip(StoicShapes.ClipCard)
                .background(if (clip.state is ClipState.Ready) StoicCameraColors.TemplateBase else StoicColors.TintStage),
        ) {
            when (val state = clip.state) {
                is ClipState.Ready -> ReadyThumbnail(clip, state)
                is ClipState.Making -> StatusThumbnail(
                    if (state.percent == null) "Making…" else "Making… ${state.percent}%",
                    "Keep Stoic open",
                    progress = (state.percent ?: 0) / 100f,
                )
                ClipState.NotMade -> StatusThumbnail("Not made yet", "Open to make it", progress = null)
                ClipState.Failed -> StatusThumbnail("Couldn't make it", "Open to try again", progress = null)
                ClipState.NoVideo -> StatusThumbnail("No video", "Nothing was recorded", progress = null)
            }
        }
        Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(clip.title, style = StoicType.RowTitleSmall, color = StoicColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(clip.subtitle, style = StoicType.Label, color = StoicColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ReadyThumbnail(clip: StudioClip, state: ClipState.Ready) {
    Box(Modifier.fillMaxSize()) {
        SessionPhoto(clip.thumbnailPath, Modifier.fillMaxSize(), showPlaceholder = false)
        if (clip.thumbnailPath == null) {
            Icon(StoicIcons.Film, null, tint = StoicCameraColors.TemplateCaps, modifier = Modifier.align(Alignment.Center))
        }
        // Darkens the lower part of the photo so the white numbers stay readable.
        Box(Modifier.fillMaxSize().background(ThumbnailShade))
        PillBadge(state.clipLabel, Modifier.padding(10.dp), compact = true)
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("FOCUS TIME", style = StoicType.OverlineSmall, color = StoicCameraColors.TemplateCaps)
            Text(clip.focusTime, style = StoicType.MetricValue, color = StoicCameraColors.Text, softWrap = false)
        }
    }
}

/** Making / failed / no video: the studio's stage colour with a line of text (and the progress line). */
@Composable
private fun StatusThumbnail(title: String, note: String, progress: Float?) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
        Text(title, style = StoicType.BodySmallStrong, color = StoicColors.PrimaryDark)
        if (progress != null) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(StoicShapes.Pill).background(StoicColors.ProgressTrack)) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(4.dp).clip(StoicShapes.Pill).background(StoicColors.ProgressFill))
            }
        }
        Text(note, style = StoicType.Caption, color = StoicColors.MutedForm)
    }
}

private val ThumbnailShade = Brush.verticalGradient(
    0.45f to Color.Transparent,
    1f to StoicCameraColors.TemplateBase.copy(alpha = 0.78f),
)

/** Sample cards for the preview and the debug still (paths filled in by the debug activity). */
fun sampleStudioSections(thumbnails: List<String?> = emptyList()): List<StudioSection> {
    fun photo(i: Int) = thumbnails.getOrNull(i % thumbnails.size.coerceAtLeast(1))
    return listOf(
        StudioSection(
            "This week", "3 sessions",
            listOf(
                StudioClip(1, "Night deep work", "Dec 22 · Deep work", "1h 40m", null, ClipState.Making(42)),
                StudioClip(2, "Evening study", "Dec 21 · Study", "2h 00m", photo(0), ClipState.Ready("30s clip")),
                StudioClip(3, "Morning reading", "Dec 21 · Reading", "45m", photo(1), ClipState.Ready("15s clip")),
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
