package com.ayan.keepup.core.designsystem.component.stoic

import com.ayan.keepup.core.designsystem.theme.DarkColorSet
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A person's picture (README 3.3): a circle in two colours at 145° with the first letter of their
 * name, or a person when there is none. Yours is pale to sage ([StoicColors.AvatarYou]); other
 * people's come from [avatarColors]. [ring] draws a 2 dp ring 3 dp outside the circle (someone
 * focusing, you on the podium), with the page colour in the gap. Decoration: callers give it its
 * TalkBack name when it is a button.
 */
@Composable
fun StoicAvatar(
    initial: String?,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    colors: List<Color> = StoicColors.AvatarYou,
    ring: Color? = null,
) {
    // The page colour between the ring and the picture (light or dark, like the page).
    val ringGap = StoicSurfaces.AvatarRingGap
    Box(
        modifier
            .size(size)
            .drawBehind {
                val radius = this.size.minDimension / 2
                if (ring != null) {
                    drawCircle(ring, radius = radius + 5.dp.toPx())
                    drawCircle(ringGap, radius = radius + 3.dp.toPx())
                }
                val stops = listOf(0f to colors[0], 1f to colors[1])
                drawCircle(cssLinearGradient(stops, 145f, this.size), radius = radius)
            },
        contentAlignment = Alignment.Center,
    ) {
        if (initial != null) {
            // The circle looks the same in both looks (light README 1), so its letter does too.
            Text(initial, style = StoicType.avatarLetter(size), color = DarkColorSet.OnPrimary)
        } else {
            Icon(StoicIcons.NavProfile, contentDescription = null, tint = DarkColorSet.OnPrimary)
        }
    }
}

/** Someone's picture colours, picked by their user ID so they never change; yours are always the same pair. */
fun avatarColors(uid: String, isMe: Boolean): List<Color> {
    // People's picture circles look the same in both looks (light README 1).
    val c = DarkColorSet
    return if (isMe) c.AvatarYou else c.AvatarOthers[Math.floorMod(uid.hashCode(), c.AvatarOthers.size)]
}
