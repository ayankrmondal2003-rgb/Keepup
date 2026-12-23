package com.ayan.keepup.core.designsystem.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Corner radii of the Stoic Figma frames (1 px = 1 dp). */
object StoicShapes {
    /** Main buttons "Log in", "Share video", "Done" (12). */
    val Button = RoundedCornerShape(12.dp)
    /** "Resume recording" on Break complete. */
    val ButtonLarge = RoundedCornerShape(13.dp)
    /** The break menu's pointer (a 15 dp square turned 45°). */
    val PointerTip = RoundedCornerShape(2.dp)
    /** Content cards with a border (12). */
    val Card = RoundedCornerShape(12.dp)
    /** Light green hero card "FOCUS TIME" (16); the Profile summary card uses 17. */
    val HeroCard = RoundedCornerShape(16.dp)
    val ProfileCard = RoundedCornerShape(17.dp)
    /** The light green group card on the Leaderboard (15). */
    val GroupCard = RoundedCornerShape(15.dp)
    /** A leaderboard row ("05 Jamie Chen You 24h 40m"). */
    val LeaderRow = RoundedCornerShape(9.dp)
    /** Week / Month / All time chips and bottom bar items (11). */
    val Chip = RoundedCornerShape(11.dp)
    /** Text fields (11). */
    val Input = RoundedCornerShape(11.dp)
    /** Studio tabs "Video / Photo post" and break tiles (10). */
    val Tab = RoundedCornerShape(10.dp)
    /** Template thumbnails (9). */
    val Thumbnail = RoundedCornerShape(9.dp)
    /** Studio grid cards and their 4:5 thumbnails (not in Figma; the studio's preview radius). */
    val ClipCard = RoundedCornerShape(14.dp)
    /** Film icon tile in session rows (8); the stop square on the camera (8). */
    val IconTile = RoundedCornerShape(8.dp)
    /** Activity day cells (6). */
    val DayCell = RoundedCornerShape(6.dp)
    /** Studio preview stage (19). */
    val Stage = RoundedCornerShape(19.dp)
    /** Onboarding illustration panel. */
    val Illustration = RoundedCornerShape(22.dp)
    /** Inner picture of an illustration card (story, viewfinder). */
    val IllustrationInner = RoundedCornerShape(13.dp)
    /** Onboarding step dots. */
    val StepDot = RoundedCornerShape(4.dp)
    /** Floating menu "Take a break" (20). */
    val Menu = RoundedCornerShape(20.dp)
    /** Bottom sheets: top corners 26. */
    val Sheet = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    /** Log in / Sign up form sheet: top corners 24. */
    val FormSheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    /** Badges, close buttons, recording pill, toggles. */
    val Pill = CircleShape
}

/** Spacing shared by the Stoic screens. */
object StoicSpacing {
    /** Side padding of tab screens and the studio (26). */
    val ScreenHorizontal = 26.dp
    /** Side padding of the Log in / Sign up form and masthead (28). */
    val FormHorizontal = 28.dp
    /** Side padding inside bottom sheets and menus (24). */
    val SheetHorizontal = 24.dp
    /** Space between the status bar and a tab screen's title (16). */
    val ScreenTop = 16.dp
    /** Minimum touch target (Figma draws some controls smaller). */
    val MinTouchTarget = 48.dp
}
