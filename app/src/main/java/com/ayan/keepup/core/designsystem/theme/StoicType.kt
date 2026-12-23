package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.ayan.keepup.R

/*
 * The Stoic look uses Inter only. res/font/inter.ttf is a *variable* font with two axes:
 *
 * - "wght" 100..900: one file holds every weight, including Bold (700) for the templates.
 * - "opsz" 14..32 (optical size). Figma draws Inter with the plain text shapes at every size
 *   (checked on the F62: "Display" shapes at 35 sp came out tighter and heavier than Figma), so
 *   we pin opsz to 14. Always passing both axes also keeps the file's own defaults out.
 *
 * Figma line heights are fixed px values with the text centred in the line (like CSS), so
 * every style sets lineHeight in sp and centres the text in it ([FigmaLineHeight]).
 */

private const val TEXT_OPTICAL_SIZE = 14f

val StoicInterFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.inter,
            weight = weight,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.Setting("opsz", TEXT_OPTICAL_SIZE),
            ),
        )
    },
)

private val FigmaLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

/**
 * An Inter style exactly as Figma specifies it: size, weight, line height and letter
 * spacing all in px (= sp). Colours are not baked in.
 */
fun stoic(
    sizeSp: Float,
    weight: FontWeight = FontWeight.Normal,
    lineHeightSp: Float,
    letterSpacingSp: Float = 0f,
) = TextStyle(
    fontFamily = StoicInterFamily,
    fontSize = sizeSp.sp,
    fontWeight = weight,
    lineHeight = lineHeightSp.sp,
    lineHeightStyle = FigmaLineHeight,
    letterSpacing = letterSpacingSp.sp,
)

/** Named Stoic text styles; the comment on each says where Figma uses it. */
object StoicType {
    // ---- Titles ---------------------------------------------------------------
    /** "Welcome back" on Log in / Sign up (42/46, −1.764). */
    val Hero = stoic(42f, FontWeight.Medium, 46f, -1.764f)
    /** Tab screen titles "Productivity", "Profile" (35/44, −1.225). */
    val ScreenTitle = stoic(35f, FontWeight.Medium, 44f, -1.225f)
    /** "Time-lapse studio" (29/32, −1.16). */
    val StudioTitle = stoic(29f, FontWeight.Medium, 32f, -1.16f)
    /** Bottom sheet title "Recording preferences" (25/31). */
    val SheetTitle = stoic(25f, FontWeight.Medium, 31f)
    /** Floating menu title "Take a break" (23/26). */
    val MenuTitle = stoic(23f, FontWeight.Medium, 26f)
    /** "Creating your time-lapse", "Share your time-lapse" (Medium 25/31, −0.75). */
    val StudioSheetTitle = stoic(25f, FontWeight.Medium, 31f, -0.75f)
    /** "On a break", "Break complete" (Medium 32/37, −4%). */
    val BreakTitle = stoic(32f, FontWeight.Medium, 37f, -1.28f)
    /** Break countdown digits (SemiBold 64/74, −4%); the colon between them is Medium. */
    val BreakTimer = stoic(64f, FontWeight.SemiBold, 74f, -2.56f)
    val BreakTimerColon = stoic(64f, FontWeight.Medium, 74f, -2.56f)
    /** "Resume whenever you're ready." (Regular 15/17). */
    val BodyLarge = stoic(15f, lineHeightSp = 17f)
    /** Onboarding title ("Record at your own pace.") Medium 42/45, −1.47. */
    val OnboardingTitle = stoic(42f, FontWeight.Medium, 45f, -1.47f)
    /** Onboarding text under the title, Regular 15/20. */
    val OnboardingBody = stoic(15f, lineHeightSp = 20f)
    /** "RECORDING" above the onboarding title: SemiBold 10/13, +1.55. */
    val OverlineWide = stoic(10f, FontWeight.SemiBold, 13f, 1.55f)
    /** "01 / 04": Medium 11/14, +1. */
    val StepCounter = stoic(11f, FontWeight.Medium, 14f, 1f)
    /** Onboarding 04's example total ("24h 40m"): Medium 29/38, −1.015. */
    val IllustrationNumber = stoic(29f, FontWeight.Medium, 38f, -1.015f)
    /** The story card's time (02): SemiBold 16/21. */
    val IllustrationValue = stoic(16f, FontWeight.SemiBold, 21f)
    /** Leaderboard rows in onboarding 03: SemiBold / Medium 12/16. */
    val IllustrationRow = stoic(12f, FontWeight.SemiBold, 16f)
    val IllustrationRowMedium = stoic(12f, FontWeight.Medium, 16f)
    /** "FOCUS TIME" in onboarding 04: SemiBold 9/12, +1.2. */
    val IllustrationOverline = stoic(9f, FontWeight.SemiBold, 12f, 1.2f)
    /** "Recording is paused." (Regular 14/16). */
    val BodyMedium = stoic(14f, lineHeightSp = 16f)
    /** "New session" over the camera (22/28). */
    val CameraTitle = stoic(22f, FontWeight.Medium, 28f)

    // ---- Numbers --------------------------------------------------------------
    /** "24h 40m" focus total (34/43, −1.19). */
    val HeroNumber = stoic(34f, FontWeight.Medium, 43f, -1.19f)
    /** The badge in a celebration's big ring: "1st", "100h" (T6, not in Figma). */
    val BadgeLarge = stoic(28f, FontWeight.Medium, 34f, -0.84f)
    /** Summary metrics "6", "12", "108h 25m" (20/25). */
    val MetricValue = stoic(20f, FontWeight.Medium, 25f)
    /** Studio session stats "2h 00m" (SemiBold 15/19). */
    val StatValue = stoic(15f, FontWeight.SemiBold, 19f)

    // ---- Headings and rows ------------------------------------------------------
    /** Profile name "Jamie Chen" (SemiBold 21/27). */
    val Name = stoic(21f, FontWeight.SemiBold, 27f)
    /** "Focus by category", "Recent sessions" (SemiBold 17/22). */
    val SectionTitle = stoic(17f, FontWeight.SemiBold, 22f)
    /** "Video templates" (SemiBold 16/20). */
    val SectionTitleSmall = stoic(16f, FontWeight.SemiBold, 20f)
    /** Preference titles, "6-day streak" (SemiBold 14/18). */
    val RowTitle = stoic(14f, FontWeight.SemiBold, 18f)
    /** List rows "Evening study", field labels "Email", "Activity" (SemiBold 13/17). */
    val RowTitleSmall = stoic(13f, FontWeight.SemiBold, 17f)
    /** Names on the leaderboard ("Leo"): Medium 13/17. */
    val RowName = stoic(13f, FontWeight.Medium, 17f)
    /** Share sheet destinations ("Instagram Story"): SemiBold 13/16. */
    val ShareRowTitle = stoic(13f, FontWeight.SemiBold, 16f)

    // ---- Body -----------------------------------------------------------------
    /** Text field input and placeholder (14/18). */
    val Input = stoic(14f, lineHeightSp = 18f)
    /** Subtitles "A look at the time you made for focus." (13/17). */
    val Body = stoic(13f, lineHeightSp = 17f)
    /** "Evening study · 2h 00m focus" on the Creating screen (13/16). */
    val BodyTight = stoic(13f, lineHeightSp = 16f)
    /** Preference descriptions, "@jamiefocus", category names (12/15). */
    val BodySmall = stoic(12f, lineHeightSp = 15f)
    /** Same size, Medium: "View all ›", "Swipe up for preferences". */
    val BodySmallMedium = stoic(12f, FontWeight.Medium, 15f)
    /** Same size, SemiBold: values in lists "2h 00m", "18h 10m". */
    val BodySmallStrong = stoic(12f, FontWeight.SemiBold, 15f)
    /** Metric labels "Active days", row subtitles "May 24 · Study" (11/14). */
    val Label = stoic(11f, lineHeightSp = 14f)
    val LabelMedium = stoic(11f, FontWeight.Medium, 14f)
    /** Badges "Edit profile", "6 / 7"; template names (SemiBold 11/14). */
    val LabelStrong = stoic(11f, FontWeight.SemiBold, 14f)
    /** Small captions "Best day: Friday · 8h", "Focus time" under stats (10/13). */
    val Caption = stoic(10f, lineHeightSp = 13f)
    val CaptionMedium = stoic(10f, FontWeight.Medium, 13f)
    val CaptionStrong = stoic(10f, FontWeight.SemiBold, 13f)
    /** "FOCUS TIME" small caps over a card (SemiBold 10/13, +1.45). */
    val Overline = stoic(10f, FontWeight.SemiBold, 13f, 1.45f)
    /** Smaller small caps over a photo: "FOCUS TIME" on a Studio card (SemiBold 9/11, +1.3; not in Figma). */
    val OverlineSmall = stoic(9f, FontWeight.SemiBold, 11f, 1.3f)
    /** Chart axis "8h", day letters "M" (9/11). */
    val Axis = stoic(9f, lineHeightSp = 11f)
    /** Week letters in onboarding 04: Medium 9/12. */
    val AxisTall = stoic(9f, FontWeight.Medium, 12f)
    val AxisMedium = stoic(9f, FontWeight.Medium, 11f)

    // ---- Controls -------------------------------------------------------------
    /** Main buttons "Log in", "Done" (SemiBold 15/19; Log in is 15/20, the same to the eye). */
    val Button = stoic(15f, FontWeight.SemiBold, 19f)
    /** Break tiles "5 min" (SemiBold 15/17). */
    val OptionTile = stoic(15f, FontWeight.SemiBold, 17f)
    /** "Share video", "Start recording", tabs "Log in" (SemiBold 14/18). */
    val ButtonSmall = stoic(14f, FontWeight.SemiBold, 18f)
    /** Unselected "Sign up" tab (Medium 14/18). */
    val TabUnselected = stoic(14f, FontWeight.Medium, 18f)
    /** Studio tabs "Video" (SemiBold 13/16); camera labels "Pause" (13/17). */
    val Tab = stoic(13f, FontWeight.SemiBold, 16f)
    val CameraLabel = stoic(13f, FontWeight.SemiBold, 17f)
    /** Selected chip "Week" (SemiBold 12/15). */
    val ChipSelected = stoic(12f, FontWeight.SemiBold, 15f)
    /** Unselected chip "Month" (Medium 12/15). */
    val Chip = stoic(12f, FontWeight.Medium, 15f)
    /** Form link "Show" (SemiBold 12/16). */
    val LinkSmall = stoic(12f, FontWeight.SemiBold, 16f)
    /** Bottom bar label: SemiBold when selected, Medium otherwise (10/13). */
    val NavSelected = stoic(10f, FontWeight.SemiBold, 13f)
    val Nav = stoic(10f, FontWeight.Medium, 13f)

    /**
     * The "Stoic" wordmark at any size: Inter Medium, letter spacing −4.35% and a line
     * height of 1.087 × size (from the 92 px logo and the 23.46 px Log in header).
     */
    fun wordmark(sizeSp: Float) = stoic(sizeSp, FontWeight.Medium, sizeSp * 1.087f, sizeSp * -0.0435f)
}
