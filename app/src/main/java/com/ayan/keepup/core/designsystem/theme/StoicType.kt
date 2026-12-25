package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.ayan.keepup.R

/*
 * Two fonts, both variable (one file holds every weight, axis "wght"):
 *
 * - Figtree (res/font/figtree.ttf, SIL OFL, licence in licenses/fonts) for the app's own text
 *   (Momentum, ui design/momentum/README.md section 4). Every style uses tabular figures ("tnum"),
 *   so timers and totals don't jiggle.
 * - Inter (res/font/inter.ttf) only for the "Stoic" wordmark ([StoicType.wordmark]) and for what
 *   people save or share (the painters in data/timelapse load it themselves). Inter has a second
 *   axis, "opsz" 14..32; Figma draws it with the plain text shapes at every size, so it is pinned
 *   to 14. Always passing both axes also keeps the file's own defaults out.
 *
 * Line heights are fixed sp values with the text centred in the line (like CSS), so every style
 * sets lineHeight and centres the text in it ([FigmaLineHeight]).
 */

private const val TEXT_OPTICAL_SIZE = 14f

/** Inter: the wordmark and the shared pictures only. Never for the app's own text. */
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

/** Figtree: all of the app's own text (Momentum uses 400 / 500 / 600). */
val StoicFigtreeFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.figtree,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

private val FigmaLineHeight = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None,
)

/** Tabular figures: every digit is equally wide. */
private const val TABULAR_FIGURES = "tnum"

/**
 * A Figtree style as the designs specify it: size, weight, line height and letter spacing all
 * in px (= sp). Colours are not baked in.
 */
fun stoic(
    sizeSp: Float,
    weight: FontWeight = FontWeight.Normal,
    lineHeightSp: Float,
    letterSpacingSp: Float = 0f,
) = TextStyle(
    fontFamily = StoicFigtreeFamily,
    fontSize = sizeSp.sp,
    fontWeight = weight,
    lineHeight = lineHeightSp.sp,
    lineHeightStyle = FigmaLineHeight,
    letterSpacing = letterSpacingSp.sp,
    fontFeatureSettings = TABULAR_FIGURES,
)

/**
 * Named Stoic text styles, sized by the Momentum table (README section 4: size / line height,
 * tracking, weight). Nothing is smaller than 12, except inside the onboarding drawings (M7).
 */
object StoicType {
    // ---- Titles (42, 34, 28, 24, 20) ------------------------------------------
    /** Sign-in title (42/46, −1.2). */
    val Hero = stoic(42f, FontWeight.Medium, 46f, -1.2f)
    /** First-launch titles ("Record at your own pace."), 42/46, −1.2. */
    val OnboardingTitle = stoic(42f, FontWeight.Medium, 46f, -1.2f)
    /** Tab titles "Progress", "Profile" (34/40, −0.8). */
    val ScreenTitle = stoic(34f, FontWeight.Medium, 40f, -0.8f)
    /** "On a break", "Break complete" (34/40, −0.8). */
    val BreakTitle = stoic(34f, FontWeight.Medium, 40f, -0.8f)
    /** Titles of pushed pages ("Settings", "Trophy case") and dialog titles (28/34, −0.6). */
    val PageTitle = stoic(28f, FontWeight.Medium, 34f, -0.6f)
    /** "Time-lapse studio" (20/25, 600). */
    val StudioTitle = stoic(20f, FontWeight.SemiBold, 25f)
    /** "New session" over the camera (20/25, 600). */
    val CameraTitle = stoic(20f, FontWeight.SemiBold, 25f)
    /** Bottom sheet titles "Recording preferences" (24/30, −0.4). */
    val SheetTitle = stoic(24f, FontWeight.Medium, 30f, -0.4f)
    /** "Take a break" (24/30, −0.4). */
    val MenuTitle = stoic(24f, FontWeight.Medium, 30f, -0.4f)
    /** "Creating your time-lapse", "Share your time-lapse" (24/30, −0.4). */
    val StudioSheetTitle = stoic(24f, FontWeight.Medium, 30f, -0.4f)
    /** The break countdown, "04:32": one 72/76 Medium text. */
    val BreakTimer = stoic(72f, FontWeight.Medium, 76f, -2.5f)
    /** The session timer on Record, "37:24": 86/92 Medium; on the resting screen Regular. */
    val SessionTimer = stoic(86f, FontWeight.Medium, 92f, -3f)
    val RestingTimer = stoic(86f, FontWeight.Normal, 92f, -3f)
    /** "Resume whenever you're ready.", body text on open pages (16/22). */
    val BodyLarge = stoic(16f, lineHeightSp = 22f)
    /** First-launch text under the title (16/22). */
    val OnboardingBody = stoic(16f, lineHeightSp = 22f)
    /** Spaced capitals above a first-launch title; sentence case comes with M7 (13/17). */
    val OverlineWide = stoic(13f, FontWeight.SemiBold, 17f, 1f)
    /** "01 / 04" (14/19). */
    val StepCounter = stoic(14f, FontWeight.Medium, 19f)
    // The onboarding drawings are small pictures of the app with their own fixed layout; they keep
    // their sizes until M7 redraws them.
    val IllustrationNumber = stoic(29f, FontWeight.Medium, 38f, -1.015f)
    val IllustrationValue = stoic(16f, FontWeight.SemiBold, 21f)
    val IllustrationRow = stoic(12f, FontWeight.SemiBold, 16f)
    val IllustrationRowMedium = stoic(12f, FontWeight.Medium, 16f)
    val IllustrationOverline = stoic(9f, FontWeight.SemiBold, 12f, 1.2f)
    /** "Recording is paused.", notes beside a title (14/19). */
    val BodyMedium = stoic(14f, lineHeightSp = 19f)

    // ---- Numbers --------------------------------------------------------------
    /** Big totals, "2026" (38/43, −1). */
    val HeroNumber = stoic(38f, FontWeight.Medium, 43f, -1f)
    /** The badge in a celebration's big ring: "1st", "100h" (28/34, −0.6). */
    val BadgeLarge = stoic(28f, FontWeight.Medium, 34f, -0.6f)
    /** Metric values "6", "12", "108h 25m" (22/27, −0.3). */
    val MetricValue = stoic(22f, FontWeight.Medium, 27f, -0.3f)
    /** Studio session stats "2h 00m" (22/27, −0.3). */
    val StatValue = stoic(22f, FontWeight.Medium, 27f, -0.3f)

    // ---- Headings and rows ------------------------------------------------------
    /** The Profile name (22/27, −0.3, 600). */
    val Name = stoic(22f, FontWeight.SemiBold, 27f, -0.3f)
    /** Section titles "Focus by category" (22/27, −0.3). */
    val SectionTitle = stoic(22f, FontWeight.Medium, 27f, -0.3f)
    /** Card titles "Video templates" (18/23, 600). */
    val SectionTitleSmall = stoic(18f, FontWeight.SemiBold, 23f)
    /** Row titles: preferences, "6-day streak" (16/22, 500). */
    val RowTitle = stoic(16f, FontWeight.Medium, 22f)
    /** Your own line on the Ranks board: 16/22 SemiBold. */
    val RowTitleStrong = stoic(16f, FontWeight.SemiBold, 22f)
    /** List rows "Evening study", field labels "Email" (16/22, 500). */
    val RowTitleSmall = stoic(16f, FontWeight.Medium, 22f)
    /** Names on the leaderboard (16/22, 500). */
    val RowName = stoic(16f, FontWeight.Medium, 22f)
    /** Share sheet destinations "Instagram Story" (16/22, 500). */
    val ShareRowTitle = stoic(16f, FontWeight.Medium, 22f)

    // ---- Body -----------------------------------------------------------------
    /** Text field input and placeholder (16/22). */
    val Input = stoic(16f, lineHeightSp = 22f)
    /** Page subtitles (15/20). */
    val Body = stoic(15f, lineHeightSp = 20f)
    /** "Evening study · 2h 00m focus" on the Creating screen (15/20). */
    val BodyTight = stoic(15f, lineHeightSp = 20f)
    /** Preference descriptions, category names (14/19). */
    val BodySmall = stoic(14f, lineHeightSp = 19f)
    /** Same size, 500: "View all ›", "Swipe up for preferences". */
    val BodySmallMedium = stoic(14f, FontWeight.Medium, 19f)
    /** List values "2h 00m", "18h 10m" (15/20, 600). */
    val BodySmallStrong = stoic(15f, FontWeight.SemiBold, 20f)
    /** Captions, metric labels, row subtitles "May 24 · Study" (13/17). */
    val Label = stoic(13f, lineHeightSp = 17f)
    val LabelMedium = stoic(13f, FontWeight.Medium, 17f)
    /** Pills "Edit profile", "6 / 7"; template names (13/17, 600). */
    val LabelStrong = stoic(13f, FontWeight.SemiBold, 17f)
    /** Small captions "Best day: Friday · 8h" (13/17). */
    val Caption = stoic(13f, lineHeightSp = 17f)
    val CaptionMedium = stoic(13f, FontWeight.Medium, 17f)
    val CaptionStrong = stoic(13f, FontWeight.SemiBold, 17f)
    /** Spaced capitals over a card; their screens move to sentence case in M2–M7 (13/17). */
    val Overline = stoic(13f, FontWeight.SemiBold, 17f, 0.6f)
    /** Smaller spaced capitals over a photo: "FOCUS TIME" on a Studio card (12/16). */
    val OverlineSmall = stoic(12f, FontWeight.SemiBold, 16f, 0.5f)
    /** Chart letters "8h", "M" (13/17). */
    val Axis = stoic(13f, lineHeightSp = 17f)
    /** Weekday letters, hours of the heatmap (12/16, 500). */
    val AxisTall = stoic(12f, FontWeight.Medium, 16f)
    val AxisMedium = stoic(12f, FontWeight.Medium, 16f)

    // ---- Controls -------------------------------------------------------------
    /** Main buttons "Continue", "Done" (16/20, 600). */
    val Button = stoic(16f, FontWeight.SemiBold, 20f)
    /** Break tiles' number "5" in the "Take a break" sheet (34/40, −0.8). */
    val OptionTile = stoic(34f, FontWeight.Medium, 40f, -0.8f)
    /** " min" after a break tile's number, "of 5 min" under the break timer, the timer line on Record (15/20 Medium). */
    val TimerLine = stoic(15f, FontWeight.Medium, 20f)
    /** Small buttons "Share video", "Start recording" (15/20, 600). */
    val ButtonSmall = stoic(15f, FontWeight.SemiBold, 20f)
    /** Unselected tab (15/20, 500). */
    val TabUnselected = stoic(15f, FontWeight.Medium, 20f)
    /** Tabs "Video" (15/20, 600); camera labels "Pause". */
    val Tab = stoic(15f, FontWeight.SemiBold, 20f)
    val CameraLabel = stoic(15f, FontWeight.SemiBold, 20f)
    /** Selected chip "Week" (14/19, 600). */
    val ChipSelected = stoic(14f, FontWeight.SemiBold, 19f)
    /** Unselected chip "Month" (14/19, 500). */
    val Chip = stoic(14f, FontWeight.Medium, 19f)
    /** Links "Show", "Change" (14/19, 600). */
    val LinkSmall = stoic(14f, FontWeight.SemiBold, 19f)
    /** Bottom bar label: 600 when selected, 500 otherwise (12/16). */
    val NavSelected = stoic(12f, FontWeight.SemiBold, 16f)
    /** The hours under the heatmap: 12/16 Regular. */
    val AxisSmall = stoic(12f, lineHeightSp = 16f)
    /** A card's title in Medium ("Today"): 18/23. */
    val CardTitle = stoic(18f, FontWeight.Medium, 23f)
    /** List values, the streak pill, a goal's title: 15/20 Medium. */
    val ListValue = stoic(15f, FontWeight.Medium, 20f)
    /** "69%" on Today: 24/30 Medium. */
    val Percent = stoic(24f, FontWeight.Medium, 30f, -0.4f)
    /** "64%" on Creating (56/60, −1.8). */
    val BigPercent = stoic(56f, FontWeight.Medium, 60f, -1.8f)
    /** The focus time on a clip in Studio, "2h 00m" (24/30, −0.4). */
    val ClipTime = stoic(24f, FontWeight.Medium, 30f, -0.4f)
    /** "30s clip" on a clip in Studio (12/16, 600). */
    val PillSmall = stoic(12f, FontWeight.SemiBold, 16f)
    /** "Making… 42%" on a clip, "New record" in the celebration (14/19, 600). */
    val StatusStrong = stoic(14f, FontWeight.SemiBold, 19f)
    /** The first letter in a 48 dp picture: 19/24 SemiBold. */
    val AvatarLetter = stoic(19f, FontWeight.SemiBold, 24f)
    /** The place on a podium block, "1": 24/30 SemiBold. */
    val PodiumRank = stoic(24f, FontWeight.SemiBold, 30f, -0.4f)

    /** A picture's letter at any size: 40% of it, line 50%, SemiBold (the drawings' rule). */
    fun avatarLetter(size: Dp): TextStyle =
        stoic(Math.round(size.value * 0.4f).toFloat(), FontWeight.SemiBold, Math.round(size.value * 0.5f).toFloat())
    val Nav = stoic(12f, FontWeight.Medium, 16f)

    /**
     * The "Stoic" wordmark at any size, exactly as before Momentum: Inter Medium (never Figtree),
     * letter spacing −4.35% and a line height of 1.087 × size (from the 92 px logo and the
     * 23.46 px Log in header). Built here, not with [stoic], so the logo never follows the app font.
     */
    fun wordmark(sizeSp: Float) = TextStyle(
        fontFamily = StoicInterFamily,
        fontSize = sizeSp.sp,
        fontWeight = FontWeight.Medium,
        lineHeight = (sizeSp * 1.087f).sp,
        lineHeightStyle = FigmaLineHeight,
        letterSpacing = (sizeSp * -0.0435f).sp,
    )
}
