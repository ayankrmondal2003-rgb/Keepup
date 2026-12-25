package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.KitIcon
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/*
 * The parts drawn over the live camera (Momentum drawings 03, 03c, 03f): glass buttons, Start,
 * Pause and Stop, the live pill, the sound pill, "Options" and the viewfinder's corners.
 */

/** A shade over the full-screen camera so the white text stays readable. */
@Composable
fun CameraScrim(brush: Brush, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(brush))
}

/** Glass over the camera (README 3.4): a see-through fill, a faint ring, a light line on its top edge. */
fun Modifier.cameraGlass(shape: Shape): Modifier =
    this
        .clip(shape)
        .background(StoicCameraColors.Glass)
        .innerShadow(shape, Shadow(radius = 0.dp, color = StoicCameraColors.GlassEdge, offset = DpOffset(0.dp, 1.dp)))
        .border(1.dp, StoicCameraColors.GlassRing, shape)

/** A round glass button with an icon (close, switch camera): 48 dp, its TalkBack name is [label]. */
@Composable
fun CameraRoundButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Box(
        modifier
            .size(size)
            .cameraGlass(CircleShape)
            .clickable(role = Role.Button, onClickLabel = null, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onClick(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = StoicColors.Ink)
    }
}

/**
 * A glass circle (56) with its label 8 dp below, beside Start ("Rain", "Options"). [description]
 * is what TalkBack reads for the whole button.
 */
@Composable
fun CameraSideButton(
    icon: ImageVector,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = StoicColors.Ink,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            }
            // Room inside the rounded press shape, so a label wider than the circle (a large
            // system font) isn't cut by its corners.
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(56.dp).cameraGlass(CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = iconTint)
        }
        FitText(label, style = StoicType.LabelMedium, color = StoicColors.OnCamera)
    }
}

/** "Start": a 90 dp white ring (3 dp) round a 74 dp sage disc, with a sage glow; "Start" 8 dp below. */
@Composable
fun StartButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = "Start recording"
                role = Role.Button
                onClick { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .size(90.dp)
                .dropShadow(CircleShape, Shadow(radius = 34.dp, color = StoicCameraColors.StartGlow))
                .border(3.dp, StoicCameraColors.ShutterRing, CircleShape)
                .padding(8.dp)
                .clip(CircleShape)
                .roundSage(0.38f),
        )
        Text("Start", style = StoicType.ChipSelected, color = StoicColors.Ink)
    }
}

/** An 86 dp round control with its label 10 dp below (Pause / Resume, Stop). */
@Composable
private fun BigControl(label: String, description: String, onClick: () -> Unit, modifier: Modifier, face: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(86.dp).then(face), contentAlignment = Alignment.Center) { content() }
        Text(label, style = StoicType.ButtonSmall, color = StoicColors.Ink)
    }
}

/** "Pause" (glass, two bars) or, while paused, "Resume" (a play triangle; not drawn). */
@Composable
fun PauseButton(paused: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (paused) "Resume" else "Pause"
    BigControl(label, if (paused) "Resume recording" else "Pause", onClick, modifier, Modifier.cameraGlass(CircleShape)) {
        if (paused) {
            Icon(StoicIcons.Resume, contentDescription = null, tint = StoicColors.Ink, modifier = Modifier.size(34.dp))
        } else {
            Icon(StoicIcons.kit(KitIcon.Pause, 36f, 3.2f), contentDescription = null, tint = StoicColors.Ink)
        }
    }
}

/** "Stop": the round sage button with a glow and a dark 29 dp square (radius 8). */
@Composable
fun StopButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val face = Modifier
        .dropShadow(CircleShape, Shadow(radius = 34.dp, color = StoicCameraColors.StopGlow))
        .clip(CircleShape)
        .roundSage(0.38f)
    BigControl("Stop", "Stop recording", onClick, modifier, face) {
        Box(Modifier.size(29.dp).background(StoicColors.OnPrimary, StoicShapes.StopSquare))
    }
}

/**
 * "● Recording" at the top of the session (36 tall, glass); [live] false = a grey dot ("Paused").
 * A live dot breathes (README 9) unless [breathing] is false: the session stops it while the
 * resting screen covers everything, so nothing redraws under it.
 */
@Composable
fun LivePill(text: String, live: Boolean, modifier: Modifier = Modifier, breathing: Boolean = true) {
    val colors = StoicColors.current
    Row(
        modifier
            .height(36.dp)
            .cameraGlass(CircleShape)
            .padding(start = 14.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (live && breathing) {
            val breath = rememberBreath()
            // Between 55% and full; read while drawing, so a breath never recomposes the pill.
            Box(Modifier.size(9.dp).graphicsLayer().drawBehind { drawCircle(colors.LiveDot, alpha = 0.55f + 0.45f * breath.value) })
        } else {
            Box(Modifier.size(9.dp).background(if (live) StoicColors.LiveDot else StoicColors.LiveDotIdle, CircleShape))
        }
        Text(text, style = StoicType.ChipSelected, color = StoicColors.Ink, maxLines = 1)
    }
}

/**
 * "Rain sounds" in session (44 tall, glass): tap turns the sound off for the session and on
 * again. [description] is TalkBack's "Rain sounds, turn off".
 */
@Composable
fun SoundPill(icon: ImageVector, text: String, on: Boolean, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(44.dp)
            .cameraGlass(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { onClick(); true }
            }
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (on) StoicColors.Accent else StoicColors.Soft)
        Text(text, style = StoicType.BodySmallMedium, color = if (on) StoicColors.Ink else StoicColors.Soft)
    }
}

/** "^ Options" under the controls (46 tall): opens the preferences, as swiping up does. */
@Composable
fun OptionsLink(onClick: () -> Unit, modifier: Modifier = Modifier, text: String = "Options") {
    Row(
        modifier
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(StoicIcons.kit(KitIcon.Up, 17f, 1.9f), contentDescription = null, tint = StoicColors.Soft)
        Text(text, style = StoicType.BodySmallMedium, color = StoicColors.OnCamera)
    }
}

/**
 * The viewfinder's four corners (drawing 03): arms 32 dp long round a 22 dp curve, a 2.5 dp
 * line. Decoration only.
 */
@Composable
fun ViewfinderCorners(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val line = 2.5.dp.toPx()
        val inset = line / 2 + 0.75.dp.toPx()
        val arm = 32.dp.toPx()
        val r = 22.dp.toPx()
        val w = size.width
        val h = size.height
        val stroke = Stroke(line, cap = StrokeCap.Round)
        fun corner(x: Float, y: Float, sx: Float, sy: Float) {
            // From the end of the vertical arm, round the corner, to the end of the horizontal arm.
            val path = Path().apply {
                moveTo(x, y + sy * arm)
                lineTo(x, y + sy * r)
                arcTo(
                    Rect(
                        left = if (sx > 0) x else x - 2 * r,
                        top = if (sy > 0) y else y - 2 * r,
                        right = if (sx > 0) x + 2 * r else x,
                        bottom = if (sy > 0) y + 2 * r else y,
                    ),
                    startAngleDegrees = when {
                        sx > 0 && sy > 0 -> 180f
                        sx < 0 && sy > 0 -> 0f
                        sx < 0 && sy < 0 -> 0f
                        else -> 180f
                    },
                    sweepAngleDegrees = if (sx * sy > 0) 90f else -90f,
                    forceMoveTo = false,
                )
                lineTo(x + sx * arm, y)
            }
            drawPath(path, StoicCameraColors.Corners, style = stroke)
        }
        corner(inset, inset, 1f, 1f)
        corner(w - inset, inset, -1f, 1f)
        corner(w - inset, h - inset, -1f, -1f)
        corner(inset, h - inset, 1f, -1f)
    }
}

@Preview(widthDp = 390, heightDp = 420)
@Composable
private fun CameraControlsPreview() = StoicPreview(background = StoicColors.Background, padding = 0.dp) {
    Column(
        Modifier.fillMaxWidth().padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        LivePill("Recording", live = true)
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Bottom) {
            CameraSideButton(StoicIcons.kit(KitIcon.Rain, 24f, 1.7f), "Rain", "Sound: Rain", {}, iconTint = StoicColors.Accent)
            StartButton(onClick = {})
            CameraSideButton(StoicIcons.kit(KitIcon.Sliders, 24f, 1.7f), "Options", "Options", {})
        }
        Row(horizontalArrangement = Arrangement.spacedBy(38.dp)) {
            PauseButton(paused = false, onClick = {})
            StopButton(onClick = {})
        }
        OptionsLink(onClick = {})
    }
}
