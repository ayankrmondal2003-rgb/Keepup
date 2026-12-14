package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.SoftPressIndication
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/** The top/bottom shade laid over the full-screen camera so white text stays readable. */
@Composable
fun CameraScrim(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(StoicCameraColors.ControlsScrim))
}

/**
 * A round camera control with its label 10 dp below (label SemiBold 13–14, white).
 * [face] draws inside a 72 dp box (the shutter ring's size).
 */
@Composable
private fun CameraControl(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    largeLabel: Boolean = false,
    face: @Composable BoxScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clickable(
                interactionSource = null,
                indication = SoftPressIndication.OnDark,
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center, content = face)
        Text(
            label,
            style = if (largeLabel) StoicType.ButtonSmall else StoicType.CameraLabel,
            color = if (largeLabel) StoicCameraColors.Text else StoicCameraColors.PauseInk,
        )
    }
}

/** 72 dp white ring (2 dp line, drawn inside the box like the Figma SVG). */
@Composable
private fun ShutterRing() {
    Canvas(Modifier.size(72.dp)) {
        val stroke = 2.dp.toPx()
        drawCircle(StoicCameraColors.ShutterRing, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
    }
}

/** "Start recording": white ring around a 58 dp sage disc. */
@Composable
fun StartRecordingButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "Start recording") {
    CameraControl(label, onClick, modifier, largeLabel = true) {
        ShutterRing()
        Box(Modifier.size(58.dp).clip(StoicShapes.Pill).background(StoicCameraColors.RecordFill))
    }
}

/** "Stop recording": white ring around a 34 dp sage square with radius 8. */
@Composable
fun StopRecordingButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "Stop recording") {
    CameraControl(label, onClick, modifier) {
        ShutterRing()
        Box(Modifier.size(34.dp).clip(StoicShapes.IconTile).background(StoicCameraColors.RecordFill))
    }
}

/**
 * "Pause": a 68 dp dark green disc with a 1.5 dp pale ring and the 28 dp pause bars.
 * With [resume] it shows a play triangle instead (the paused state; not in Figma).
 */
@Composable
fun PauseRecordingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    resume: Boolean = false,
    label: String = if (resume) "Resume" else "Pause",
) {
    CameraControl(label, onClick, modifier) {
        Box(
            Modifier
                .size(68.dp)
                .clip(StoicShapes.Pill)
                .background(StoicCameraColors.PauseFill)
                .border(1.5.dp, StoicCameraColors.PauseRing, StoicShapes.Pill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (resume) StoicIcons.Resume else StoicIcons.Pause, contentDescription = null, tint = StoicCameraColors.PauseInk)
        }
    }
}

/**
 * "● Recording" pill at the top of the In session screen (32 tall, at least 114 wide).
 * [dotColor] lets the paused state show a grey dot.
 */
@Composable
fun RecordingPill(
    modifier: Modifier = Modifier,
    text: String = "Recording",
    dotColor: Color = StoicCameraColors.RecordingDot,
) {
    Row(
        modifier = modifier
            .height(32.dp)
            .widthIn(min = 114.dp)
            .clip(StoicShapes.Pill)
            .background(StoicCameraColors.RecordingPill)
            .padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(8.dp).clip(StoicShapes.Pill).background(dotColor))
        Text(text, style = StoicType.BodySmallStrong, color = StoicCameraColors.Text)
    }
}

/** "^ Swipe up for preferences" under the camera controls; tapping it opens them too. */
@Composable
fun SwipeUpHint(onClick: () -> Unit, modifier: Modifier = Modifier, text: String = "Swipe up for preferences") {
    Column(
        modifier = modifier
            .heightIn(min = 47.dp)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(StoicIcons.Up, contentDescription = null, tint = StoicCameraColors.Text)
        Text(text, style = StoicType.BodySmallMedium, color = StoicCameraColors.Text)
    }
}

@Preview(widthDp = 390, heightDp = 360)
@Composable
private fun CameraControlsPreview() = StoicPreview(background = StoicCameraColors.Frame, padding = 0.dp) {
    Box(Modifier.fillMaxSize()) {
        CameraScrim()
        Column(
            Modifier.fillMaxWidth().padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            RecordingPill()
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                StartRecordingButton(onClick = {})
                PauseRecordingButton(onClick = {})
                StopRecordingButton(onClick = {})
            }
            SwipeUpHint(onClick = {})
        }
    }
}
