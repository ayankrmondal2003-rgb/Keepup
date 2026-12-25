package com.ayan.keepup.core.designsystem.component.stoic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicSurfaces
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * One place on the [Podium]: the name shown ("You" for the user), the time ("26h 35m"), the
 * place 1..3, the seconds (the block's height) and the sentence TalkBack reads.
 */
data class PodiumPlace(
    val uid: String,
    val name: String,
    /** The picture's letter; null = the person icon. */
    val initial: String?,
    val time: String,
    val rank: Int,
    val seconds: Long,
    val isMe: Boolean,
    val description: String,
)

/** The tallest block (first place) and the lowest a block may be, in dp. */
const val PODIUM_TALLEST = 159f
const val PODIUM_LOWEST = 96f

/** A block's height in dp: its share of the first place's time, never under [PODIUM_LOWEST]. */
fun podiumBlockHeight(seconds: Long, firstSeconds: Long): Float {
    if (firstSeconds <= 0) return PODIUM_LOWEST
    return (PODIUM_TALLEST * seconds / firstSeconds).coerceIn(PODIUM_LOWEST, PODIUM_TALLEST)
}

/**
 * The week's top three (README 6): second, first and third from left to right, each with its
 * picture, name and time over a block 84 wide (radius 28) with its place. Yours is the sage
 * best-day tube with a glow and a sage ring round your picture; the others a darker sage.
 * [onOpen] is called for the others' places (the member card); null = not tappable.
 */
@Composable
fun Podium(places: List<PodiumPlace>, modifier: Modifier = Modifier, onOpen: ((PodiumPlace) -> Unit)? = null) {
    val first = places.firstOrNull { it.rank == 1 }?.seconds ?: 0L
    // Second, first, third.
    val order = listOfNotNull(places.firstOrNull { it.rank == 2 }, places.firstOrNull { it.rank == 1 }, places.firstOrNull { it.rank == 3 })
    Row(modifier.fillMaxWidth()) {
        order.forEach { place ->
            PodiumColumn(
                place,
                heightDp = podiumBlockHeight(place.seconds, first),
                onClick = if (place.isMe || onOpen == null) null else ({ onOpen(place) }),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PodiumColumn(place: PodiumPlace, heightDp: Float, onClick: (() -> Unit)?, modifier: Modifier) {
    val block = RoundedCornerShape(28.dp)
    Column(
        modifier
            .height(268.dp)
            .clip(RoundedCornerShape(20.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = "Cheer or nudge", onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = place.description
                if (onClick != null) {
                    role = Role.Button
                    onClick(label = "Cheer or nudge") { onClick(); true }
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        StoicAvatar(
            place.initial,
            size = 44.dp,
            colors = avatarColors(place.uid, place.isMe),
            ring = if (place.isMe) StoicColors.Accent else null,
        )
        Text(
            place.name,
            style = if (place.isMe) StoicType.BodySmallStrong else StoicType.ListValue,
            color = StoicColors.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 9.dp, start = 4.dp, end = 4.dp),
        )
        Text(
            place.time,
            style = StoicType.LabelMedium,
            color = if (place.isMe) StoicColors.Accent else StoicColors.Soft,
            maxLines = 1,
            modifier = Modifier.padding(top = 1.dp, bottom = 10.dp),
        )
        Box(
            Modifier
                .size(84.dp, heightDp.dp)
                .then(
                    if (place.isMe) {
                        Modifier
                            .dropShadow(block, Shadow(radius = 26.dp, color = StoicSurfaces.PodiumYouGlow))
                            .background(Brush.verticalGradient(*StoicSurfaces.TubeBest.toTypedArray()), block)
                            .innerShadow(block, Shadow(radius = 14.dp, color = StoicSurfaces.TubeBestInnerGlow, spread = 3.dp))
                    } else {
                        Modifier
                            .background(Brush.verticalGradient(*StoicSurfaces.PodiumOthers.toTypedArray()), block)
                            .innerShadow(block, Shadow(radius = 14.dp, color = StoicSurfaces.PodiumShade, spread = 2.dp))
                            .border(1.dp, StoicSurfaces.PodiumRing, block)
                    },
                )
                .padding(top = 14.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                place.rank.toString(),
                style = StoicType.PodiumRank,
                color = if (place.isMe) StoicColors.OnPrimary else StoicColors.Ink,
            )
        }
    }
}

@Preview(widthDp = 390)
@Composable
private fun PodiumPreview() = StoicPreview {
    // Preview only: made-up people.
    Podium(
        listOf(
            PodiumPlace("a", "Ana", "A", "31h 20m", 1, 112_800, false, "Ana, first"),
            PodiumPlace("me", "You", "B", "26h 35m", 2, 95_700, true, "You, second"),
            PodiumPlace("c", "Cal", "C", "24h 05m", 3, 86_700, false, "Cal, third"),
        ),
    )
}
