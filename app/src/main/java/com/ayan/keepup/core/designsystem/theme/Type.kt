package com.ayan.keepup.core.designsystem.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.ayan.keepup.R

/*
 * Fonts are *variable* fonts bundled in res/font (one file holds every weight).
 *
 * Two non-obvious details, both needed to match the HTML mockups exactly:
 *
 * 1. Fraunces has an optical-size axis ("opsz", 9..144). Browsers set it to the
 *    font size automatically, which makes big numbers look finer and small text
 *    sturdier. Android does not, so each Fraunces size gets its own FontFamily
 *    with opsz = that size.
 * 2. The Fraunces file's *default* weight is 900 (Black). We always pass the weight
 *    explicitly through FontVariation so text never falls back to Black.
 *
 * Caveat: the mockups load only weights 500 and 600, so the browser renders
 * "normal" Caveat text at 500. We therefore default Caveat to Medium (500).
 */

private val frauncesWeights = listOf(FontWeight.Light, FontWeight.Normal, FontWeight.Medium)

/** Cache so every style with the same size shares one FontFamily (and one loaded typeface). */
private val frauncesFamilies = mutableMapOf<Float, FontFamily>()

private fun frauncesFamily(opticalSize: Float): FontFamily =
    frauncesFamilies.getOrPut(opticalSize) {
        val fonts = frauncesWeights.flatMap { weight ->
            listOf(false, true).map { italic ->
                Font(
                    resId = if (italic) R.font.fraunces_italic else R.font.fraunces,
                    weight = weight,
                    style = if (italic) FontStyle.Italic else FontStyle.Normal,
                    variationSettings = FontVariation.Settings(
                        FontVariation.weight(weight.weight),
                        FontVariation.Setting("opsz", opticalSize.coerceIn(9f, 144f)),
                    ),
                )
            }
        }
        FontFamily(fonts)
    }

val InterFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold).map { weight ->
        Font(
            resId = R.font.inter,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

val CaveatFamily = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold).map { weight ->
        Font(
            resId = R.font.caveat,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/** Fraunces style at an exact size. Italic accent words can be applied with a SpanStyle. */
fun fraunces(
    sizeSp: Float,
    weight: FontWeight = FontWeight.Normal,
    italic: Boolean = false,
    lineHeightEm: Float? = null,
    letterSpacingSp: Float = 0f,
) = TextStyle(
    fontFamily = frauncesFamily(sizeSp),
    fontSize = sizeSp.sp,
    fontWeight = weight,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    lineHeight = lineHeightEm?.em ?: TextStyle.Default.lineHeight,
    letterSpacing = letterSpacingSp.sp,
)

private fun inter(sizeSp: Float, weight: FontWeight = FontWeight.Normal, lineHeightEm: Float? = null) =
    TextStyle(
        fontFamily = InterFamily,
        fontSize = sizeSp.sp,
        fontWeight = weight,
        lineHeight = lineHeightEm?.em ?: TextStyle.Default.lineHeight,
    )

private fun caveat(sizeSp: Float, weight: FontWeight = FontWeight.Medium, lineHeightEm: Float? = null) =
    TextStyle(
        fontFamily = CaveatFamily,
        fontSize = sizeSp.sp,
        fontWeight = weight,
        lineHeight = lineHeightEm?.em ?: TextStyle.Default.lineHeight,
    )

/**
 * Named text styles. The comment on each says where the mockup uses it.
 * Colours are not baked in; components/screens choose them from FocusColors.
 */
object FocusType {
    // ---- Fraunces: headings & numbers ---------------------------------------
    /** Home "Good afternoon, you" (30 / 1.1). Journal & Circle titles use the same size. */
    val TitleHome = fraunces(30f, lineHeightEm = 1.1f)
    /** Recap "A lovely two hours". */
    val TitleRecap = fraunces(28f)
    /** Setup "Set the mood". */
    val TitleSetup = fraunces(26f)
    /** Home hero "4h 32m" (34 / 1.1). */
    val HeroNumber = fraunces(34f, lineHeightEm = 1.1f)
    /** Percentage inside the progress ring. */
    val RingLabel = fraunces(22f)
    /** "today's pages" section header (italic 19). */
    val SectionTitle = fraunces(19f, italic = true)
    /** Setup timer explanation, e.g. "open-ended, stop when you feel done" (italic 16). */
    val TimerDetail = fraunces(16f, italic = true)
    /** Avatar initial ("u") in the Home header. */
    val AvatarInitial = fraunces(18f)
    /** Journal stat tiles "18h 20m" (21). */
    val StatValue = fraunces(21f)
    /** Card titles inside cream cards: Journal "this week", "december" (italic 18). */
    val CardTitle = fraunces(18f, italic = true)
    /** Circle "in the library now" (italic 17). */
    val CardTitleSmall = fraunces(17f, italic = true)
    /** Circle goal "96h" (36). */
    val GoalNumber = fraunces(36f)
    /** Circle "of 120h together" (italic 18). */
    val GoalSuffix = fraunces(18f, italic = true)
    /** Circle feed post title "rotational mechanics, done and dusted" (16 / 1.3). */
    val PostTitle = fraunces(16f, lineHeightEm = 1.3f)
    /** Home "3 friends studying now" (15 / 1.2); nudge avatar initial. */
    val CardText = fraunces(15f, lineHeightEm = 1.2f)
    /** Recap "Minimal" overlay "2h 00m" (26, white). */
    val OverlayNumber = fraunces(26f)
    /** Recap "Clock" overlay "3:52 pm" (15). */
    val OverlayClock = fraunces(15f)
    /** Recording screen timer: Fraunces Light 84, letter-spacing −2, line-height 1. */
    val RecordingTimer = fraunces(84f, weight = FontWeight.Light, lineHeightEm = 1f, letterSpacingSp = -2f)

    // ---- Inter: body & UI ----------------------------------------------------
    /** "Saturday · 12 December" (12, letter-spacing 0.4). */
    val DateLine = inter(12f).copy(letterSpacing = 0.4.sp)
    /** Small field labels: "timer", "style", "today you've studied", links. */
    val Label = inter(12f)
    /** Chip / toggle text. */
    val Chip = inter(13f)
    /** Body text, to-do items. */
    val Body = inter(13f)
    /** Tiny chips ("goal 6h"). */
    val Caption = inter(11f)
    /** Primary pill button (58 dp tall). */
    val ButtonLarge = inter(16f, FontWeight.Medium)
    /** Secondary / 54 dp buttons ("Save video"). */
    val Button = inter(14f)
    val ButtonEmphasis = inter(14f, FontWeight.Medium)
    /** Warning banner copy (12 / 1.4). */
    val Banner = inter(12f, lineHeightEm = 1.4f)
    /** Dark status pill on the recording screen. */
    val StatusPill = inter(12f)
    /** Selected bottom-nav tab label. */
    val NavLabel = inter(13f, FontWeight.SemiBold)
    /** Chart axis labels, calendar weekday letters (10). */
    val Micro = inter(10f)
    /** Calendar day numbers (11). */
    val CalendarDay = inter(11f)
    /** Circle nudge text "meera hasn't opened her books…" (13 / 1.35). */
    val BodyRelaxed = inter(13f, lineHeightEm = 1.35f)
    /** Bold name in the Circle feed ("riya"). */
    val LabelStrong = inter(12f, FontWeight.SemiBold)

    // ---- Caveat: handwriting -------------------------------------------------
    /** Home tagline "one page at a time". */
    val HandTagline = caveat(21f)
    /** Small polaroid captions on Home ("chem · 2h 10m"). */
    val HandCaptionSmall = caveat(17f)
    /** Setup polaroid caption "frame your desk, then breathe". */
    val HandCaption = caveat(20f)
    /** Recap polaroid caption, sticky labels. */
    val HandCaptionLarge = caveat(22f)
    /** Dark sticky note on the recording screen (22 / 1.2). */
    val HandNote = caveat(22f, lineHeightEm = 1.2f)
    /** Recording screen line above the timer ("round 2 of 4" → subject). */
    val HandRecording = caveat(24f)
    /** Tiny polaroid caption in the Circle feed ("3h 15m", 15). */
    val HandCaptionTiny = caveat(15f)
    /** Journal "3h more than last week" (18). */
    val HandAside = caveat(18f)
    /** Circle goal note "24 more hours and everyone unlocks…" (19). */
    val HandNoteLight = caveat(19f)
    /** Butter sticky-note heading ("to-do today"), weight 600. */
    val HandHeading = caveat(22f, FontWeight.SemiBold)
}
