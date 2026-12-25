package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Composable
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corner radii of the Momentum look (ui design/momentum/README.md, section 5; 1 px = 1 dp). */
object StoicShapes {
    /** Fully round: buttons, tabs, chips, small pills, badges, close buttons, toggles, the bottom bar. */
    val Pill = CircleShape
    val Button = CircleShape
    val Chip = CircleShape
    val Tab = CircleShape
    val StepDot = CircleShape
    /** Bottom sheets and the sign-in sheet: top corners 32. */
    val Sheet = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    /** Dialogs (32). */
    val Dialog = RoundedCornerShape(32.dp)
    /** The start card, the "Latest" clip, podium blocks (28). */
    val StartCard = RoundedCornerShape(28.dp)
    /** Cards, clips in the grid, the studio's stage (24). */
    val Card = RoundedCornerShape(24.dp)
    val ClipCard = RoundedCornerShape(24.dp)
    /** Small tiles (metrics, sounds, timer numbers) and text fields (20). */
    val SmallTile = RoundedCornerShape(20.dp)
    val Input = RoundedCornerShape(20.dp)
    /** Icon tiles (44–46) and share tiles (16). */
    val IconTile = RoundedCornerShape(16.dp)
    /** Small photos in rows and template thumbnails (14). */
    val Thumbnail = RoundedCornerShape(14.dp)
    /** Calendar and activity days (12). */
    val DayCell = RoundedCornerShape(12.dp)
    /** The stop square on the camera (8): restyled with the camera in M4. */
    val StopSquare = RoundedCornerShape(8.dp)
}

/** Spacing shared by the Stoic screens (README section 5). */
object StoicSpacing {
    /** Side padding of tab screens and the studio (20). */
    val ScreenHorizontal = 20.dp
    /** Side padding of the first launch and sign-in (24). */
    val FormHorizontal = 24.dp
    /** Side padding inside bottom sheets, dialogs and menus (20). */
    val SheetHorizontal = 20.dp
    /** Space between the status bar and a tab screen's title (16). */
    val ScreenTop = 16.dp
    /**
     * Minimum touch target, also where 44 is drawn: 48 dp on the screen itself, whatever
     * [UI_SCALE] is (about 53 of the app's scaled dp), so a touch area never shrinks with the scale.
     */
    val MinTouchTarget: Dp
        @Composable @ReadOnlyComposable
        get() = LocalMinimumInteractiveComponentSize.current
}
