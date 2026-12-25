package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes

/** Figma's onboarding progress (also the recap's cards, T9): 7×6 dots, the current one 21 wide, 7 apart. */
@Composable
fun StepDots(count: Int, current: Int, modifier: Modifier = Modifier, currentWidth: Dp = 21.dp, height: Dp = 6.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) currentWidth else 7.dp, label = "dot")
            Box(
                Modifier.size(width, height).clip(StoicShapes.StepDot)
                    .background(if (i == current) StoicColors.Accent else StoicColors.OnboardingDot),
            )
        }
    }
}
