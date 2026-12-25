package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * A milestone's badge (T4/T6; README 6: 42 dp, sage 10% fill, a 2 dp sage ring): the badge's text
 * ("1st", "10h", "7") in white, or a sage star for a record ([badge] empty). Not earned yet: a
 * faint white ring, muted text.
 */
@Composable
fun BadgeRing(
    badge: String,
    size: Dp,
    modifier: Modifier = Modifier,
    earned: Boolean = true,
    ring: Dp = 2.dp,
    textStyle: TextStyle = StoicType.RowTitleSmall,
) {
    Box(
        modifier
            .size(size)
            .clip(StoicShapes.Pill)
            .background(if (earned) StoicColors.BadgeFill else StoicColors.Surface)
            .border(ring, if (earned) StoicColors.Accent else StoicColors.BadgeRingOff, StoicShapes.Pill),
        contentAlignment = Alignment.Center,
    ) {
        if (badge.isEmpty()) {
            Icon(StoicIcons.Star, contentDescription = null, tint = if (earned) StoicColors.Accent else StoicColors.Muted, modifier = Modifier.size(size * 0.43f))
        } else {
            Text(badge, style = textStyle, color = if (earned) StoicColors.Ink else StoicColors.Muted, maxLines = 1, softWrap = false)
        }
    }
}

@Preview
@Composable
private fun BadgeRingPreview() = StoicPreview {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BadgeRing("1st", 42.dp)
        BadgeRing("", 42.dp)
        BadgeRing("100h", 56.dp, ring = 2.dp, textStyle = StoicType.RowTitle)
        BadgeRing("30", 56.dp, earned = false, ring = 2.dp, textStyle = StoicType.RowTitle)
    }
}
