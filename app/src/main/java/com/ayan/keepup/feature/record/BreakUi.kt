package com.ayan.keepup.feature.record

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.component.stoic.CloseButton
import com.ayan.keepup.core.designsystem.component.stoic.OptionTile
import com.ayan.keepup.core.designsystem.component.stoic.StoicButton
import com.ayan.keepup.core.designsystem.component.stoic.StoicButtonColor
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicCameraColors
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * "02b · Choose a break": a floating menu over a scrim, with a small pointer at the
 * bottom aimed at the Pause button ([pointerCenterX] from the menu's left edge).
 * Placed by the caller so the pointer's tip sits just above Pause.
 */
@Composable
fun BreakMenu(
    selectedMinutes: Int,
    onPick: (minutes: Int) -> Unit,
    onClose: () -> Unit,
    pointerCenterX: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        // The pointer: a 15 dp square with 2 dp corners turned 45°, half under the menu.
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .offset(x = pointerCenterX - 7.5.dp, y = 7.5.dp)
                .size(15.dp)
                .rotate(45f)
                .clip(StoicShapes.PointerTip)
                .background(StoicColors.Background),
        )
        Column(
            Modifier
                .fillMaxWidth()
                .clip(StoicShapes.Menu)
                .background(StoicColors.Background)
                .padding(start = 18.dp, end = 18.dp, top = 13.dp, bottom = 22.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("Take a break", style = StoicType.MenuTitle, color = StoicColors.Ink)
                    Text("Choose how long to pause recording.", style = StoicType.Body, color = StoicColors.MutedForm)
                }
                CloseButton(onClick = onClose, small = true)
            }
            Row(Modifier.padding(top = 35.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BREAK_CHOICES_MINUTES.forEach { minutes ->
                    OptionTile(
                        "$minutes min",
                        selected = minutes == selectedMinutes,
                        onClick = { onPick(minutes) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * "02c · Break countdown" and "02e · Break complete": a shade over the camera with a
 * 60 dp icon circle, the title, and the countdown or "Resume whenever you're ready."
 * The icon sits where Figma puts it on both screens: 252 dp from the top of an 846 dp
 * frame, scaled to this screen's height. [dimmed]: the screen is resting; only the
 * countdown stays (no buttons).
 */
@Composable
fun BreakOverlay(screen: BreakScreen, onResume: () -> Unit, dimmed: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize().background(if (dimmed) StoicCameraColors.Dimmed else StoicCameraColors.BreakShade)) {
        Column(
            Modifier.fillMaxSize().padding(top = maxHeight * ICON_TOP_FRACTION),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (screen) {
                is BreakScreen.Countdown -> {
                    IconCircle(StoicIcons.Clock)
                    Text("On a break", style = StoicType.BreakTitle, color = StoicCameraColors.BreakText, modifier = Modifier.padding(top = 20.dp))
                    // Fixed widths, as in Figma, so the digits don't shift as they change.
                    Row(Modifier.padding(top = 29.dp), verticalAlignment = Alignment.CenterVertically) {
                        Digits(screen.minutes)
                        Text(":", style = StoicType.BreakTimerColon, color = StoicCameraColors.BreakText, textAlign = TextAlign.Center, modifier = Modifier.width(20.dp))
                        Digits(screen.seconds)
                    }
                    Text(
                        screen.line,
                        style = StoicType.BodyMedium,
                        color = StoicCameraColors.BreakText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 21.dp, start = 32.dp, end = 32.dp),
                    )
                }
                BreakScreen.Complete -> {
                    IconCircle(StoicIcons.CheckLarge)
                    Text("Break complete", style = StoicType.BreakTitle, color = StoicCameraColors.BreakText, modifier = Modifier.padding(top = 20.dp))
                    Text(
                        "Resume whenever you’re ready.",
                        style = StoicType.BodyLarge,
                        color = StoicCameraColors.BreakText,
                        modifier = Modifier.padding(top = 27.dp),
                    )
                }
            }
        }

        if (!dimmed) {
            // Figma: "Resume recording", 52 tall, 26 dp from the sides, 70 dp above the
            // frame's bottom edge (≈46 dp above the navigation bar). The countdown's
            // "Resume now" (ending a break early) is our addition, in the same place.
            val label = when (screen) {
                is BreakScreen.Countdown -> screen.resumeLabel
                BreakScreen.Complete -> "Resume recording"
            }
            StoicButton(
                label,
                onClick = onResume,
                color = StoicButtonColor.Soft,
                height = 52.dp,
                textStyle = StoicType.OptionTile,
                shape = StoicShapes.ButtonLarge,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 26.dp, end = 26.dp, bottom = 46.dp),
            )
        }
    }
}

@Composable
private fun IconCircle(icon: ImageVector) {
    Box(Modifier.size(60.dp).clip(StoicShapes.Pill).background(StoicColors.Tint), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = StoicColors.PrimaryDark, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun Digits(text: String) {
    Text(text, style = StoicType.BreakTimer, color = StoicCameraColors.BreakText, textAlign = TextAlign.Center, modifier = Modifier.width(88.dp))
}

/** Scrim behind the break menu; a tap on it closes the menu. */
@Composable
fun BreakMenuScrim(onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(StoicColors.ScrimMenu)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
    )
}

/** Figma: the break icon's top is 252 dp down an 846 dp frame. */
private const val ICON_TOP_FRACTION = 252f / 846f
