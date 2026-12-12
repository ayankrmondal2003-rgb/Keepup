package com.ayan.keepup.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.icon.FocusIcons
import com.ayan.keepup.core.designsystem.theme.FocusColors
import com.ayan.keepup.core.designsystem.theme.FocusShapes
import com.ayan.keepup.core.designsystem.theme.FocusType

/** Cream content card with a hairline border (24 dp radius, 16 dp padding by default). */
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.Card)
            .background(FocusColors.Card)
            .border(1.dp, FocusColors.Border, FocusShapes.Card)
            .padding(contentPadding),
        content = content,
    )
}

/** Borderless pastel card, e.g. Home's sage hero card or Circle's lilac goal card (26 dp radius). */
@Composable
fun TintedCard(
    color: Color,
    modifier: Modifier = Modifier,
    shape: Shape = FocusShapes.HeroCard,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
            .padding(contentPadding),
    ) { content() }
}

/**
 * Journal stat tile: pastel background, 20 dp radius, 12 dp padding,
 * Inter 11 label over a Fraunces 21 value ("this week / 18h 20m").
 */
@Composable
fun PastelStatCard(
    label: String,
    value: String,
    background: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(FocusShapes.CardSmall)
            .background(background)
            .padding(12.dp),
    ) {
        Text(label, style = FocusType.Caption, color = labelColor, maxLines = 1)
        Text(value, style = FocusType.StatValue, color = FocusColors.Ink, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Soft blush warning card ("Your phone got warm, so we paused…").
 * 16 dp radius, 10/14 padding, 18 dp icon, Inter 12/1.4.
 */
@Composable
fun WarningCard(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = FocusIcons.Info,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(FocusShapes.Banner)
            .background(FocusColors.Blush)
            .padding(vertical = 10.dp, horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = FocusColors.BlushIcon, modifier = Modifier.size(18.dp))
        Text(text, style = FocusType.Banner, color = FocusColors.BlushInk)
    }
}

@Preview(widthDp = 390)
@Composable
private fun CardsPreview() = PreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PastelStatCard("this week", "18h 20m", FocusColors.SageLight, FocusColors.SageCardInkStrong, Modifier.weight(1f))
            PastelStatCard("daily avg", "3h 03m", FocusColors.Blush, FocusColors.BlushInk, Modifier.weight(1f))
            PastelStatCard("longest", "5h 40m", FocusColors.Lilac, FocusColors.LilacInk, Modifier.weight(1f))
        }
        WarningCard("Your phone got warm, so we paused at 2:00. Every saved minute still counts.", icon = FocusIcons.Thermometer)
        FocusCard { Text("this week", style = FocusType.CardTitle) }
        TintedCard(FocusColors.Lilac, Modifier.fillMaxWidth()) { Text("our goal this week", style = FocusType.Label, color = FocusColors.LilacInk) }
    }
}
