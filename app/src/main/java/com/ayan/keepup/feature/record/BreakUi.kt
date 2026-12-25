package com.ayan.keepup.feature.record

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.OptionTile
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.component.stoic.StoicSheet
import com.ayan.keepup.core.designsystem.component.stoic.TickRing
import com.ayan.keepup.core.designsystem.component.stoic.cameraGlass
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * "On a break" (drawing 03f) over the camera: the title and line, the tick ring with the time
 * left, a tip, and "Resume now" (glass). "Break complete" is the same page with every tick sage,
 * "Resume whenever you're ready." and a sage "Resume recording".
 */
@Composable
fun BreakPage(screen: BreakScreen, onResume: () -> Unit) {
    val countdown = screen as? BreakScreen.Countdown
    Box(Modifier.fillMaxSize().drawBehind { drawBreakShade() })
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 68.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (countdown != null) "On a break" else "Break complete", style = StoicType.BreakTitle, color = StoicColors.Ink)
        Text(
            countdown?.line ?: "Resume whenever you're ready.",
            style = StoicType.BodyLarge,
            color = StoicColors.Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp, start = 40.dp, end = 40.dp),
        )
        Spacer(Modifier.height(46.dp))
        TickRing(ticksLeft = countdown?.ticksLeft ?: BREAK_TICKS) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Text(countdown?.time ?: "00:00", style = StoicType.BreakTimer, color = StoicColors.Ink, maxLines = 1)
                val length = countdown?.lengthLine ?: (screen as BreakScreen.Complete).lengthLine
                Text(length, style = StoicType.TimerLine, color = StoicColors.Soft, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Spacer(Modifier.height(40.dp))
        Text(
            "Stretch, drink some water, look far away.",
            style = StoicType.Body,
            color = StoicColors.Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp),
        )
        Spacer(Modifier.weight(1f))
        Box(Modifier.padding(horizontal = 20.dp)) {
            if (countdown != null) {
                GlassButton(countdown.resumeLabel, onClick = onResume)
            } else {
                StoicButton("Resume recording", onClick = onResume, height = 56.dp, color = StoicButtonColor.Sage)
            }
        }
    }
}

/** The break page's shade: an ellipse 90% wide and 60% tall round a point 42% down (the CSS radial). */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBreakShade() {
    val centre = Offset(size.width / 2f, size.height * 0.42f)
    val rx = size.width * 0.9f
    val ry = size.height * 0.6f
    val k = ry / rx
    // Draw a circle's gradient squashed into the ellipse; the rectangle covers the screen after the squash.
    scale(scaleX = 1f, scaleY = k, pivot = centre) {
        drawRect(
            Brush.radialGradient(*StoicCameraColors.BreakShade.toTypedArray(), center = centre, radius = rx),
            topLeft = Offset(0f, centre.y - centre.y / k),
            size = androidx.compose.ui.geometry.Size(size.width, size.height / k),
        )
    }
}

/** A 56 dp glass button over the camera, white text ("Resume now", "Keep going"). */
@Composable
private fun GlassButton(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .cameraGlass(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = StoicType.Button, color = StoicColors.Ink)
    }
}

/**
 * "Take a break" (drawing 03e): a bottom sheet over the session with three lengths, the last
 * one taken picked. Open while [selectedMinutes] is set; a tap on the scrim closes it.
 */
@Composable
fun BreakSheet(selectedMinutes: Int?, onPick: (Int) -> Unit, onClose: () -> Unit) {
    // Keeps the last value while the sheet slides away.
    var shown by remember { mutableIntStateOf(BREAK_CHOICES_MINUTES.first()) }
    if (selectedMinutes != null) shown = selectedMinutes
    val open = selectedMinutes != null
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(open, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(StoicColors.ScrimCamera)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                    .semantics { contentDescription = "Close" },
            )
        }
        AnimatedVisibility(
            open,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
        ) {
            StoicSheet("Take a break", onClose = onClose, subtitle = "Choose how long to pause recording.") {
                Row(Modifier.padding(top = 4.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BREAK_CHOICES_MINUTES.forEach { minutes ->
                        OptionTile(minutes, selected = minutes == shown, onClick = { onPick(minutes) }, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
