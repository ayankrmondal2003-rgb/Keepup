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
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicShapes

/** Figma's onboarding progress (also the recap's cards, T9): 7×6 dots, the current one 21 wide, 7 apart. */
@Composable
fun StepDots(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 21.dp else 7.dp, label = "dot")
            Box(
                Modifier.size(width, 6.dp).clip(StoicShapes.StepDot)
                    .background(if (i == current) StoicColors.Primary else StoicColors.OnboardingDot),
            )
        }
    }
}
