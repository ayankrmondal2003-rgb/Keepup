package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import com.ayan.keepup.core.designsystem.theme.UnscaledUi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.StoicIcons
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * The hourglass-S symbol in a square box of [size]. Figma insets the drawing by
 * 16.67% left/right and 14.44% top/bottom of the box, so we do the same.
 */
@Composable
fun StoicSymbol(size: Dp, modifier: Modifier = Modifier, color: Color = StoicColors.Logo) {
    Box(modifier.size(size)) {
        Icon(
            imageVector = StoicIcons.StoicSymbol,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = size * 0.1667f, vertical = size * 0.1444f),
        )
    }
}

/** Sizes of the logo lockup used in Figma: symbol box, wordmark size and the gap between them. */
enum class StoicLogoSize(val symbol: Dp, val textSp: Float, val gap: Dp) {
    /** The "Stoic logo" frame (splash). */
    Large(90.dp, 92f, 17.dp),

    /** Header of Log in / Sign up. */
    Header(29.dp, 23.46f, 5.dp),

    /** Onboarding header (symbol 30, "Stoic" Medium 22, gap 5). */
    Onboarding(30.dp, 22f, 5.dp),

    /** Corner of a video template (replaces "made with Keepup"). */
    Template(16.571.dp, 16.94f, 3.13.dp),
}

/** Symbol + "Stoic" wordmark, both in the logo colour (#F8F8F2, the owner's wish) unless set otherwise. */
@Composable
fun StoicLogo(
    modifier: Modifier = Modifier,
    size: StoicLogoSize = StoicLogoSize.Header,
    color: Color = StoicColors.Logo,
    textColor: Color = StoicColors.Logo,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        // The logo never changes, so it keeps its size whatever the interface's scale (UI_SCALE).
        UnscaledUi {
            StoicSymbol(size.symbol, color = color)
            Spacer(Modifier.width(size.gap))
            Text("Stoic", style = StoicType.wordmark(size.textSp), color = textColor)
        }
    }
}

@Preview(widthDp = 470)
@Composable
private fun StoicLogoPreview() = StoicPreview {
    Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
        StoicLogo(size = StoicLogoSize.Large)
        StoicLogo(size = StoicLogoSize.Header)
        StoicLogo(size = StoicLogoSize.Template)
    }
}
