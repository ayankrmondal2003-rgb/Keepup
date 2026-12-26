package com.ayan.keepup.core.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/*
 * Every colour of the "Momentum" look in Sage, in two sets (light Momentum, step L1): dark
 * (ui design/momentum/README.md, section 3, Stoic's own look and the default) and light
 * (ui design/momentum/light/README.md, section 2). Screens keep reading the same names,
 * StoicColors.Ink, StoicSurfaces.PageGlow…; those now come from the set in use there,
 * provided by StoicTheme (StoicLook) and turned back to dark round everything over the camera
 * (DarkLook). Drawing code that runs outside a composable takes StoicColors.current /
 * StoicSurfaces.current first and reads the same names from it.
 * What people save or share keeps its own frozen colours (ShareColors; the widget and
 * notifications have WidgetColors, NotificationColors), so these sets never reach them.
 */

/** One look's colours, by the names [StoicColors] gives them. */
@Immutable
class StoicColorSet internal constructor(
    /** True for the light set. */
    val isLight: Boolean,
    val Background: Color,
    val Surface: Color,
    val Sheet: Color,
    val Raised: Color,
    val RaisedRing: Color,
    val InputFill: Color,
    val Ink: Color,
    val Soft: Color,
    val Muted: Color,
    val OnCamera: Color,
    val Accent: Color,
    val AccentPale: Color,
    val OnPrimary: Color,
    val OnPale: Color,
    val Logo: Color,
    val TextFaint: Color,
    val Border: Color,
    val Rim: Color,
    val BorderForm: Color,
    val BorderSelected: Color,
    val TemplateRing: Color,
    val DividerSoft: Color,
    val PillFill: Color,
    val RoundButton: Color,
    val Tint: Color,
    val TintTile: Color,
    val TintStage: Color,
    val ToggleOff: Color,
    val OnboardingDot: Color,
    val FutureDay: Color,
    val FutureDayMonth: Color,
    val FutureDayStreak: Color,
    val Grabber: Color,
    val ScrimSheet: Color,
    val ScrimShare: Color,
    val ScrimCamera: Color,
    val ActivityLevels: List<Color>,
    val ActivityText: List<Color>,
    val ActivityTodayRing: Color,
    val Categories: List<Color>,
    val CategoryRest: Color,
    val AvatarYou: List<Color>,
    val AvatarOthers: List<List<Color>>,
    /** The made-up "A" in drawings (sign-in's sample group card, kit `AV.A`); never a real person. */
    val AvatarSample: List<Color>,
    val GoalShares: List<Color>,
    val GoalShareOthers: Color,
    val LiveDot: Color,
    val LiveDotRing: Color,
    val LiveDotIdle: Color,
    val BadgeFill: Color,
    val BadgeRingOff: Color,
    val ClipShade: List<Pair<Float, Color>>,
    val LatestShade: List<Pair<Float, Color>>,
    val ClipRing: Color,
    val PictureRing: Color,
    val ClipPill: Color,
    val PlayFill: Color,
    val PlayRing: Color,
    val MakingVeil: Color,
    val MakingTrack: Color,
    val ChipRing: Color,
    val ScoreTrack: Color,
    val ShareTile: Color,
    val ChoiceFill: Color,
    val ChoiceRing: Color,
    val StreakTubeOff: Color,
    val SegmentOff: Color,
    val OnGlass: Color,
    val ToggleThumbOff: Color,
)

/** One look's light and surfaces, by the names [StoicSurfaces] gives them. */
@Immutable
class StoicSurfaceSet internal constructor(
    /** True for the light set. */
    val isLight: Boolean,
    val PageGlow: List<Pair<Float, Color>>,
    val FirstLaunchGlow: List<Pair<Float, Color>>,
    val SplashGlow: List<Pair<Float, Color>>,
    val FirstLaunchLight: List<Pair<Float, Color>>,
    val FirstLaunchScene: List<Pair<Float, Color>>,
    val FirstLaunchLamp: List<Pair<Float, Color>>,
    val TintedCard: List<Pair<Float, Color>>,
    val CardEdge: Color,
    val Speck: Color,
    val PaleCard: List<Pair<Float, Color>>,
    val SageButton: List<Pair<Float, Color>>,
    val SageButtonEdge: Color,
    val SageButtonGlow: Color,
    val SheetTop: Color,
    val SheetMiddle: Color,
    val SheetBottom: Color,
    val SheetEdge: Color,
    val TabFill: Color,
    val TabRing: Color,
    val TabShade: Color,
    val Glass: Color,
    val GlassRing: Color,
    val GlassShade: Color,
    val NavSelectedTop: Color,
    val NavSelectedBottom: Color,
    val NavSelectedEdge: Color,
    val NavBarTop: Color,
    val NavBarBottom: Color,
    val NavBarRing: Color,
    val NavBarEdge: Color,
    val NavBarShadow: Color,
    val NavFade: List<Pair<Float, Color>>,
    val RoundSage: List<Pair<Float, Color>>,
    val RoundSageRing: Color,
    val RoundSageHalo: Color,
    val RoundSageGlow: Color,
    val TubeBest: List<Pair<Float, Color>>,
    val TubeHigh: List<Pair<Float, Color>>,
    val TubeMid: List<Pair<Float, Color>>,
    val TubeLow: List<Pair<Float, Color>>,
    val TubeGlass: Color,
    val TubeOutlineTop: Color,
    val TubeOutlineBottom: Color,
    val TubeShade: Color,
    val TubeBestInnerGlow: Color,
    val TubeBestGlow: Color,
    val MonthBarTrack: Color,
    val MonthBarBestGlow: Color,
    val TubeKey: List<Color>,
    val GoalTube: List<Pair<Float, Color>>,
    val GoalTubeInnerGlow: Color,
    val GoalTubeRing: Color,
    val GoalTubeGlow: Color,
    val HatchLine: Color,
    val HatchBase: Color,
    val HatchRing: Color,
    val StartCardRing: Color,
    val StartButtonShadow: Color,
    val Headline: List<Color>,
    val RaisedHalfEdge: Color,
    val PodiumOthers: List<Pair<Float, Color>>,
    val PodiumRing: Color,
    val PodiumShade: Color,
    val PodiumYouGlow: Color,
    /** Sign-in's sample group card (06c): a soft sage glow under it (blur 50, 18 down). */
    val SampleCardGlow: Color,
    val AvatarRingGap: Color,
    val PlayerShadow: Color,
    val CreatingLineGlow: Color,
    val PictureShadow: Color,
    val CelebrationBase: Color,
    val CelebrationLight: List<Pair<Float, Color>>,
    val CelebrationEdge: Color,
    val CelebrationShadow: Color,
    val StarHalo: Color,
    val StarGlow: Color,
    val JourneyCard: List<Pair<Float, Color>>,
    val JourneyCardRing: Color,
    val StreakTube: List<Pair<Float, Color>>,
    val StreakTubeGlow: Color,
    val RecapGlow: List<Pair<Float, Color>>,
    val GrainAlpha: Float,
)

internal val DarkColorSet: StoicColorSet = run {
    val Background = Color(0xFF0A0C0A)
    val Surface = Color(0xFF141714)
    val Sheet = Color(0xFF101410)
    val Raised = Color(0xFF202720)
    val RaisedRing = Color(0x12FFFFFF) // white 7%
    val InputFill = Color(0xFF0D110D)
    val Ink = Color(0xFFF3F9F3)
    val Soft = Color(0xFFC2C8C1)
    val Muted = Color(0xFF9CA39C)
    val OnCamera = Color(0xFFD2E2D1)
    val Accent = Color(0xFFAAD6AE)
    val AccentPale = Color(0xFFE6F1E5)
    val OnPrimary = Color(0xFF162319)
    val OnPale = Color(0xFF39473A)
    val Logo = Color(0xFFF8F8F2)
    val TextFaint = Color(0x61F3F9F3)
    val Border = Color(0x0EFFFFFF)
    val Rim = Color(0x3DB4D4B5)
    val BorderForm = Color(0x1FFFFFFF)
    val BorderSelected = Accent
    val TemplateRing = Color(0x24AAD6AE)
    val DividerSoft = Color(0x14FFFFFF)
    val PillFill = Color(0x13FFFFFF)
    val RoundButton = Color(0x14FFFFFF)
    val Tint = Color(0x21AAD6AE)
    val TintTile = Color(0x21AAD6AE)
    val TintStage = Color(0xFF141714)
    val ToggleOff = Color(0x26FFFFFF)
    val OnboardingDot = Color(0x3DFFFFFF)
    val FutureDay = Color(0x4DC8DCC7)
    val FutureDayMonth = Color(0x33C8DCC7)
    val FutureDayStreak = Color(0x6BC8DCC7)
    val Grabber = Color(0x57E6EEE6)
    val ScrimSheet = Color(0xA8050705)
    val ScrimShare = Color(0xA8050705)
    val ScrimCamera = Color(0x8F050705)
    val ActivityLevels = listOf(
            Color(0x0DFFFFFF),
            Color(0xFF293E2E),
            Color(0xFF4C6E52),
            Color(0xFF7EA482),
            Color(0xFFB6DDB7),
        )
    val ActivityText = listOf(Muted, OnCamera, Ink, OnPrimary, OnPrimary)
    val ActivityTodayRing = Ink
    val Categories = listOf(Color(0xFFB1DBB3), Color(0xFF7EA482), Color(0xFF4C6E52), Color(0xFFCFDDCF))
    val CategoryRest = Color(0xFF6A776B)
    val AvatarYou = listOf(Color(0xFFE6F1E5), Color(0xFFAAD6AE))
    val AvatarOthers = listOf(
            listOf(Color(0xFFCADBC9), Color(0xFF80A081)),
            listOf(Color(0xFFACBCB1), Color(0xFF597264)),
            listOf(Color(0xFFCBD5C4), Color(0xFF818F73)),
            listOf(Color(0xFFB2C4B9), Color(0xFF6B746F)),
            listOf(Color(0xFFCAD5CD), Color(0xFF738C7B)),
        )
    val AvatarSample = listOf(Color(0xFFD2DCD3), Color(0xFF869A88))
    val GoalShares = listOf(Color(0xFFB6DDB7), Color(0xFF7EA482), Color(0xFF4C6E52), Color(0xFFCFDDCF))
    val GoalShareOthers = Color(0xFF6A776B)
    val LiveDot = Accent
    val LiveDotRing = Color(0x2EAAD6AE)
    val LiveDotIdle = Muted
    val BadgeFill = Color(0x1AAAD6AE)
    val BadgeRingOff = Color(0x26FFFFFF)
    val ClipShade = listOf(0.34f to Color(0x1A0A0C0A), 1.00f to Color(0xE00A0C0A))
    val LatestShade = listOf(
            0.00f to Color(0x6B0A0C0A),
            0.30f to Color(0x000A0C0A),
            0.48f to Color(0x1F0A0C0A),
            1.00f to Color(0xED0A0C0A),
        )
    val ClipRing = Color(0x29E4F0E4)
    val PictureRing = Color(0x33E4F0E4)
    val ClipPill = Color(0xA80A0C0A)
    val PlayFill = Color(0x940C150D)
    val PlayRing = Color(0x99E4F0E4)
    val MakingVeil = Color(0x9E0A0C0A)
    val MakingTrack = Color(0x2EFFFFFF)
    val ChipRing = Color(0x17FFFFFF)
    val ScoreTrack = Color(0x1AFFFFFF)
    val ShareTile = Color(0x1FAAD6AE)
    val ChoiceFill = Color(0x0FFFFFFF)
    val ChoiceRing = Color(0x0DFFFFFF)
    val StreakTubeOff = Color(0x6BC8DCC7)
    val SegmentOff = Color(0x1FFFFFFF)
    val OnGlass = Color(0xFFD2E2D1)
    val ToggleThumbOff = Color(0xFFD2E2D1)
    StoicColorSet(
        isLight = false,
        Background = Background,
        Surface = Surface,
        Sheet = Sheet,
        Raised = Raised,
        RaisedRing = RaisedRing,
        InputFill = InputFill,
        Ink = Ink,
        Soft = Soft,
        Muted = Muted,
        OnCamera = OnCamera,
        Accent = Accent,
        AccentPale = AccentPale,
        OnPrimary = OnPrimary,
        OnPale = OnPale,
        Logo = Logo,
        TextFaint = TextFaint,
        Border = Border,
        Rim = Rim,
        BorderForm = BorderForm,
        BorderSelected = BorderSelected,
        TemplateRing = TemplateRing,
        DividerSoft = DividerSoft,
        PillFill = PillFill,
        RoundButton = RoundButton,
        Tint = Tint,
        TintTile = TintTile,
        TintStage = TintStage,
        ToggleOff = ToggleOff,
        OnboardingDot = OnboardingDot,
        FutureDay = FutureDay,
        FutureDayMonth = FutureDayMonth,
        FutureDayStreak = FutureDayStreak,
        Grabber = Grabber,
        ScrimSheet = ScrimSheet,
        ScrimShare = ScrimShare,
        ScrimCamera = ScrimCamera,
        ActivityLevels = ActivityLevels,
        ActivityText = ActivityText,
        ActivityTodayRing = ActivityTodayRing,
        Categories = Categories,
        CategoryRest = CategoryRest,
        AvatarYou = AvatarYou,
        AvatarOthers = AvatarOthers,
        AvatarSample = AvatarSample,
        GoalShares = GoalShares,
        GoalShareOthers = GoalShareOthers,
        LiveDot = LiveDot,
        LiveDotRing = LiveDotRing,
        LiveDotIdle = LiveDotIdle,
        BadgeFill = BadgeFill,
        BadgeRingOff = BadgeRingOff,
        ClipShade = ClipShade,
        LatestShade = LatestShade,
        ClipRing = ClipRing,
        PictureRing = PictureRing,
        ClipPill = ClipPill,
        PlayFill = PlayFill,
        PlayRing = PlayRing,
        MakingVeil = MakingVeil,
        MakingTrack = MakingTrack,
        ChipRing = ChipRing,
        ScoreTrack = ScoreTrack,
        ShareTile = ShareTile,
        ChoiceFill = ChoiceFill,
        ChoiceRing = ChoiceRing,
        StreakTubeOff = StreakTubeOff,
        SegmentOff = SegmentOff,
        OnGlass = OnGlass,
        ToggleThumbOff = ToggleThumbOff,
    )
}

internal val LightColorSet: StoicColorSet = run {
    val Background = Color(0xFFF2F6F0)
    val Surface = Color(0xFFFFFFFF)
    val Sheet = Color(0xFFF8FAF6)
    val Raised = Color(0xFFE7EEE5)
    val RaisedRing = Color(0x16265836)
    val InputFill = Color(0xFFEEF4EE)
    val Ink = Color(0xFF1E221E)
    val Soft = Color(0xFF444F46)
    val Muted = Color(0xFF566258)
    val OnCamera = Color(0xFFD2E2D1)
    val Accent = Color(0xFF35623B)
    val AccentPale = Color(0xFF4E8359)
    val OnPrimary = Color(0xFFDDF1E1)
    val OnPale = Color(0xFFE8F3E8)
    val Logo = Color(0xFF3E5846)
    val TextFaint = Color(0x611E221E)
    val Border = Color(0x12265836)
    val Rim = Color(0x3D3E5E40)
    val BorderForm = Color(0x27265836)
    val BorderSelected = Accent
    val TemplateRing = Color(0x2435623B)
    val DividerSoft = Color(0x19265836)
    val PillFill = Color(0x18265836)
    val RoundButton = Color(0x19265836)
    val Tint = Color(0x2135623B)
    val TintTile = Color(0x2135623B)
    val TintStage = Color(0xFFE7EEE5)
    val ToggleOff = Color(0x2F265836)
    val OnboardingDot = Color(0x4C265836)
    val FutureDay = Color(0x4D394C39)
    val FutureDayMonth = Color(0x33394C39)
    val FutureDayStreak = Color(0x6B394C39)
    val Grabber = Color(0x57282E28)
    val ScrimSheet = Color(0xA8050705)
    val ScrimShare = Color(0xA8050705)
    val ScrimCamera = Color(0x8F050705)
    // Level 3 is a step darker than the drawing's #5C8661: on that the pale digits read only 3.5:1 (now 4.6:1).
    val ActivityLevels = listOf(Color(0x10265836), Color(0xFFC1DEC7), Color(0xFF92BB99), Color(0xFF4A734E), Color(0xFF305732))
    // Digits per level as drawn (light 01c): level 1 in the bar's text green #334233 (7.4:1).
    val ActivityText = listOf(Muted, Color(0xFF334233), Ink, OnPrimary, OnPrimary)
    val ActivityTodayRing = Ink
    val Categories = listOf(Color(0xFF305B34), Color(0xFF5C8661), Color(0xFF92BB99), Color(0xFF3A473A))
    val CategoryRest = Color(0xFF94A495)
    val AvatarYou = listOf(Color(0xFFE6F1E5), Color(0xFFAAD6AE))
    val AvatarOthers = listOf(
            listOf(Color(0xFFCADBC9), Color(0xFF80A081)),
            listOf(Color(0xFFACBCB1), Color(0xFF597264)),
            listOf(Color(0xFFCBD5C4), Color(0xFF818F73)),
            listOf(Color(0xFFB2C4B9), Color(0xFF6B746F)),
            listOf(Color(0xFFCAD5CD), Color(0xFF738C7B)),
        )
    val AvatarSample = listOf(Color(0xFFD2DCD3), Color(0xFF869A88))
    val GoalShares = listOf(Color(0xFF305732), Color(0xFF5C8661), Color(0xFF92BB99), Color(0xFF3A473A))
    val GoalShareOthers = Color(0xFF94A495)
    val LiveDot = Accent
    val LiveDotRing = Color(0x2E35623B)
    val LiveDotIdle = Muted
    val BadgeFill = Color(0x1A35623B)
    val BadgeRingOff = Color(0x2F265836)
    val ClipShade = listOf(0.34f to Color(0x1A0A0C0A), 1.00f to Color(0xE00A0C0A))
    val LatestShade = listOf(
            0.00f to Color(0x6B0A0C0A),
            0.30f to Color(0x000A0C0A),
            0.48f to Color(0x1F0A0C0A),
            1.00f to Color(0xED0A0C0A),
        )
    val ClipRing = Color(0x29E4F0E4)
    val PictureRing = Color(0x33E4F0E4)
    val ClipPill = Color(0xA80A0C0A)
    val PlayFill = Color(0x940C150D)
    val PlayRing = Color(0x99E4F0E4)
    val MakingVeil = Color(0x9E0A0C0A)
    val MakingTrack = Color(0x2EFFFFFF)
    val ChipRing = Color(0x1D265836)
    val ScoreTrack = Color(0x21265836)
    val ShareTile = Color(0x1F35623B)
    val ChoiceFill = Color(0x13265836)
    val ChoiceRing = Color(0x10265836)
    val StreakTubeOff = Color(0x6B394C39)
    val SegmentOff = Color(0x27265836)
    val OnGlass = Color(0xFF334233)
    val ToggleThumbOff = Color(0xFFFFFFFF)
    StoicColorSet(
        isLight = true,
        Background = Background,
        Surface = Surface,
        Sheet = Sheet,
        Raised = Raised,
        RaisedRing = RaisedRing,
        InputFill = InputFill,
        Ink = Ink,
        Soft = Soft,
        Muted = Muted,
        OnCamera = OnCamera,
        Accent = Accent,
        AccentPale = AccentPale,
        OnPrimary = OnPrimary,
        OnPale = OnPale,
        Logo = Logo,
        TextFaint = TextFaint,
        Border = Border,
        Rim = Rim,
        BorderForm = BorderForm,
        BorderSelected = BorderSelected,
        TemplateRing = TemplateRing,
        DividerSoft = DividerSoft,
        PillFill = PillFill,
        RoundButton = RoundButton,
        Tint = Tint,
        TintTile = TintTile,
        TintStage = TintStage,
        ToggleOff = ToggleOff,
        OnboardingDot = OnboardingDot,
        FutureDay = FutureDay,
        FutureDayMonth = FutureDayMonth,
        FutureDayStreak = FutureDayStreak,
        Grabber = Grabber,
        ScrimSheet = ScrimSheet,
        ScrimShare = ScrimShare,
        ScrimCamera = ScrimCamera,
        ActivityLevels = ActivityLevels,
        ActivityText = ActivityText,
        ActivityTodayRing = ActivityTodayRing,
        Categories = Categories,
        CategoryRest = CategoryRest,
        AvatarYou = AvatarYou,
        AvatarOthers = AvatarOthers,
        AvatarSample = AvatarSample,
        GoalShares = GoalShares,
        GoalShareOthers = GoalShareOthers,
        LiveDot = LiveDot,
        LiveDotRing = LiveDotRing,
        LiveDotIdle = LiveDotIdle,
        BadgeFill = BadgeFill,
        BadgeRingOff = BadgeRingOff,
        ClipShade = ClipShade,
        LatestShade = LatestShade,
        ClipRing = ClipRing,
        PictureRing = PictureRing,
        ClipPill = ClipPill,
        PlayFill = PlayFill,
        PlayRing = PlayRing,
        MakingVeil = MakingVeil,
        MakingTrack = MakingTrack,
        ChipRing = ChipRing,
        ScoreTrack = ScoreTrack,
        ShareTile = ShareTile,
        ChoiceFill = ChoiceFill,
        ChoiceRing = ChoiceRing,
        StreakTubeOff = StreakTubeOff,
        SegmentOff = SegmentOff,
        OnGlass = OnGlass,
        ToggleThumbOff = ToggleThumbOff,
    )
}

internal val DarkSurfaceSet: StoicSurfaceSet = run {
    val PageGlow = listOf(
            0.00f to Color(0xFF405642),
            0.24f to Color(0xFF334334),
            0.46f to Color(0xDB212C22),
            0.64f to Color(0x80121E13),
            0.86f to Color(0x000A0C0A),
        )
    val FirstLaunchGlow = listOf(
            0.00f to Color(0xFF405642),
            0.34f to Color(0xFF334334),
            0.68f to Color(0x660E160F),
            0.90f to Color(0x000A0C0A),
        )
    val SplashGlow = listOf(
            0.00f to Color(0xFF405642),
            0.34f to Color(0xB8334334),
            0.68f to Color(0x38334334),
            1.00f to Color(0x000A0C0A),
        )
    val FirstLaunchLight = listOf(0f to Color(0x4DAAD6AE), 1f to Color(0x00AAD6AE))
    val FirstLaunchScene = listOf(0f to Color(0xFF55785A), 0.42f to Color(0xFF2E4834), 1f to Color(0xFF121B13))
    val FirstLaunchLamp = listOf(0f to Color(0x8CE6F1E5), 0.45f to Color(0x26B1DBB3), 1f to Color(0x00B1DBB3))
    val TintedCard = listOf(
            0.00f to Color(0x6B435A45),
            0.38f to Color(0x3D232E24),
            0.78f to Color(0x00141714),
        )
    val CardEdge = Color(0xCCECF7EC)
    val Speck = Color(0xFFE3F1E2)
    val PaleCard = listOf(
            0.00f to Color(0xFFEEF6EE),
            0.40f to Color(0xFFE4EFE3),
            0.66f to Color(0xFFB3CCB3),
            1.00f to Color(0xFF7D9D7F),
        )
    val SageButton = listOf(
            0.00f to Color(0xFF9EC7A2),
            0.58f to Color(0xFFB1DBB3),
            1.00f to Color(0xFFAAD6AE),
        )
    val SageButtonEdge = Color(0x73FFFFFF)
    val SageButtonGlow = Color(0x29AAD6AE)
    val SheetTop = Color(0xFF202B21)
    val SheetMiddle = Color(0xFF131B14)
    val SheetBottom = Color(0xFF101410)
    val SheetEdge = Color(0x4DE8F3E7)
    val TabFill = Color(0x70060C07)
    val TabRing = Color(0x0FFFFFFF)
    val TabShade = Color(0x57000000)
    val Glass = Color(0x6B0C150D)
    val GlassRing = Color(0x38C6DDC6)
    val GlassShade = Color(0x47000000)
    val NavSelectedTop = Color(0x2BFFFFFF)
    val NavSelectedBottom = Color(0x13FFFFFF)
    val NavSelectedEdge = Color(0x33FFFFFF)
    val NavBarTop = Color(0xED2F3A2F)
    val NavBarBottom = Color(0xF7141914)
    val NavBarRing = Color(0x21FFFFFF)
    val NavBarEdge = Color(0x3DFFFFFF)
    val NavBarShadow = Color(0x99000000)
    val NavFade = listOf(
            0.00f to Color(0x000A0C0A),
            0.44f to Color(0xCC0A0C0A),
            0.78f to Color(0xFF0A0C0A),
        )
    val RoundSage = listOf(
            0.00f to Color(0xFFDBEFDB),
            0.48f to Color(0xFFB3DBB5),
            1.00f to Color(0xFF97C29C),
        )
    val RoundSageRing = Color(0x80FFFFFF)
    val RoundSageHalo = Color(0x8C0A0C0A)
    val RoundSageGlow = Color(0x57AAD6AE)
    val TubeBest = listOf(0.00f to Color(0xFFB0D8AF), 0.34f to Color(0xFF8DB38F), 0.72f to Color(0xFF557759), 1.00f to Color(0xFF314E38))
    val TubeHigh = listOf(0.00f to Color(0xFF8EB590), 0.42f to Color(0xFF55785A), 1.00f to Color(0xFF2E4834))
    val TubeMid = listOf(0.00f to Color(0xFF719775), 0.46f to Color(0xFF416148), 1.00f to Color(0xFF263C2C))
    val TubeLow = listOf(0.00f to Color(0xFF47684E), 0.50f to Color(0xFF2E4935), 1.00f to Color(0xFF1E3123))
    val TubeGlass = Color(0xFF181C18)
    val TubeOutlineTop = Color(0x9EAAD6AE)
    val TubeOutlineBottom = Color(0x2BFFFFFF)
    val TubeShade = Color(0xE6142117)
    val TubeBestInnerGlow = Color(0xFFA0CBA3)
    val TubeBestGlow = Color(0x59AAD6AE)
    val MonthBarTrack = Color(0x13FFFFFF)
    val MonthBarBestGlow = Color(0x8CAAD6AE)
    val TubeKey = listOf(Color(0xFFB0D8AF), Color(0xFF557759))
    val GoalTube = listOf(0.00f to Color(0xFFA4C8A5), 0.50f to Color(0xFFC2DEC3), 1.00f to Color(0xFF9FC3A0))
    val GoalTubeInnerGlow = Color(0xFF729876)
    val GoalTubeRing = Color(0xFF7EA482)
    val GoalTubeGlow = Color(0x38AAD6AE)
    val HatchLine = Color(0x57E6EEE6)
    val HatchBase = Color(0x09FFFFFF)
    val HatchRing = Color(0x0DFFFFFF)
    val StartCardRing = Color(0x80FFFFFF)
    val StartButtonShadow = Color(0x47162319)
    val Headline = listOf(Color(0xFFAAD6AE), Color(0xFFE6F1E5))
    val RaisedHalfEdge = Color(0x17FFFFFF)
    val PodiumOthers = listOf(0.00f to Color(0xFF719073), 0.42f to Color(0xFF456149), 1.00f to Color(0xFF223426))
    val PodiumRing = Color(0x33BBDCBC)
    val PodiumShade = Color(0xB3131F16)
    val PodiumYouGlow = Color(0x42AAD6AE)
    val SampleCardGlow = Color(0x21AAD6AE)
    val AvatarRingGap = DarkColorSet.Background
    val PlayerShadow = Color(0x8C000000)
    val CreatingLineGlow = Color(0x80AAD6AE)
    val PictureShadow = Color(0x80000000)
    val CelebrationBase = Color(0xFF131B14)
    val CelebrationLight = listOf(
            0.00f to Color(0x6B86AB89),
            0.60f to Color(0x33374B39),
            1.00f to Color(0x00131B14),
        )
    val CelebrationEdge = Color(0xF2ECF7EC)
    val CelebrationShadow = Color(0x99000000)
    val StarHalo = Color(0x21AAD6AE)
    val StarGlow = Color(0x6BAAD6AE)
    val JourneyCard = listOf(
            0.00f to Color(0xFFEEF6EE),
            0.34f to Color(0xFFE4EFE3),
            0.70f to Color(0xFFB3CCB3),
            1.00f to Color(0xFF7D9D7F),
        )
    val JourneyCardRing = Color(0x80FFFFFF)
    val StreakTube = listOf(0.00f to Color(0xFFB0D8AF), 0.36f to Color(0xFF8DB38F), 1.00f to Color(0xFF557759))
    val StreakTubeGlow = Color(0xFFA0CBA3)
    val RecapGlow = listOf(0.00f to Color(0x5CAAD6AE), 0.70f to Color(0x00AAD6AE))
    val GrainAlpha = 0.5f
    StoicSurfaceSet(
        isLight = false,
        PageGlow = PageGlow,
        FirstLaunchGlow = FirstLaunchGlow,
        SplashGlow = SplashGlow,
        FirstLaunchLight = FirstLaunchLight,
        FirstLaunchScene = FirstLaunchScene,
        FirstLaunchLamp = FirstLaunchLamp,
        TintedCard = TintedCard,
        CardEdge = CardEdge,
        Speck = Speck,
        PaleCard = PaleCard,
        SageButton = SageButton,
        SageButtonEdge = SageButtonEdge,
        SageButtonGlow = SageButtonGlow,
        SheetTop = SheetTop,
        SheetMiddle = SheetMiddle,
        SheetBottom = SheetBottom,
        SheetEdge = SheetEdge,
        TabFill = TabFill,
        TabRing = TabRing,
        TabShade = TabShade,
        Glass = Glass,
        GlassRing = GlassRing,
        GlassShade = GlassShade,
        NavSelectedTop = NavSelectedTop,
        NavSelectedBottom = NavSelectedBottom,
        NavSelectedEdge = NavSelectedEdge,
        NavBarTop = NavBarTop,
        NavBarBottom = NavBarBottom,
        NavBarRing = NavBarRing,
        NavBarEdge = NavBarEdge,
        NavBarShadow = NavBarShadow,
        NavFade = NavFade,
        RoundSage = RoundSage,
        RoundSageRing = RoundSageRing,
        RoundSageHalo = RoundSageHalo,
        RoundSageGlow = RoundSageGlow,
        TubeBest = TubeBest,
        TubeHigh = TubeHigh,
        TubeMid = TubeMid,
        TubeLow = TubeLow,
        TubeGlass = TubeGlass,
        TubeOutlineTop = TubeOutlineTop,
        TubeOutlineBottom = TubeOutlineBottom,
        TubeShade = TubeShade,
        TubeBestInnerGlow = TubeBestInnerGlow,
        TubeBestGlow = TubeBestGlow,
        MonthBarTrack = MonthBarTrack,
        MonthBarBestGlow = MonthBarBestGlow,
        TubeKey = TubeKey,
        GoalTube = GoalTube,
        GoalTubeInnerGlow = GoalTubeInnerGlow,
        GoalTubeRing = GoalTubeRing,
        GoalTubeGlow = GoalTubeGlow,
        HatchLine = HatchLine,
        HatchBase = HatchBase,
        HatchRing = HatchRing,
        StartCardRing = StartCardRing,
        StartButtonShadow = StartButtonShadow,
        Headline = Headline,
        RaisedHalfEdge = RaisedHalfEdge,
        PodiumOthers = PodiumOthers,
        PodiumRing = PodiumRing,
        PodiumShade = PodiumShade,
        PodiumYouGlow = PodiumYouGlow,
        SampleCardGlow = SampleCardGlow,
        AvatarRingGap = AvatarRingGap,
        PlayerShadow = PlayerShadow,
        CreatingLineGlow = CreatingLineGlow,
        PictureShadow = PictureShadow,
        CelebrationBase = CelebrationBase,
        CelebrationLight = CelebrationLight,
        CelebrationEdge = CelebrationEdge,
        CelebrationShadow = CelebrationShadow,
        StarHalo = StarHalo,
        StarGlow = StarGlow,
        JourneyCard = JourneyCard,
        JourneyCardRing = JourneyCardRing,
        StreakTube = StreakTube,
        StreakTubeGlow = StreakTubeGlow,
        RecapGlow = RecapGlow,
        GrainAlpha = GrainAlpha,
    )
}

internal val LightSurfaceSet: StoicSurfaceSet = run {
    val PageGlow = listOf(0.00f to Color(0xFFC4DDC3), 0.24f to Color(0xFFD8E8D6), 0.46f to Color(0xDBE6F0E4), 0.64f to Color(0x80E2F4E3), 0.86f to Color(0x00F2F6F0))
    val FirstLaunchGlow = listOf(0.00f to Color(0xFFC4DDC3), 0.34f to Color(0xFFD8E8D6), 0.68f to Color(0x66E9F4EA), 0.90f to Color(0x00F2F6F0))
    val SplashGlow = listOf(0.00f to Color(0xFFC4DDC3), 0.34f to Color(0xB8D8E8D6), 0.68f to Color(0x38D8E8D6), 1.00f to Color(0x00F2F6F0))
    val FirstLaunchLight = listOf(0f to Color(0x4D35623B), 1f to Color(0x0035623B))
    val FirstLaunchScene = listOf(0f to Color(0xFF55785A), 0.42f to Color(0xFF2E4834), 1f to Color(0xFF121B13))
    val FirstLaunchLamp = listOf(0f to Color(0x8CE6F1E5), 0.45f to Color(0x26B1DBB3), 1f to Color(0x00B1DBB3))
    val TintedCard = listOf(0.00f to Color(0x8CCBE1CA), 0.38f to Color(0x5CE6F1E4), 0.78f to Color(0x00FFFFFF))
    val CardEdge = Color(0xCCFFFFFF)
    val Speck = Color(0x00FFFFFF)
    val PaleCard = listOf(0.00f to Color(0xFF2B4B35), 0.40f to Color(0xFF30543C), 0.66f to Color(0xFF446D50), 1.00f to Color(0xFF4F7A58))
    val SageButton = listOf(0.00f to Color(0xFF426D48), 0.58f to Color(0xFF305B34), 1.00f to Color(0xFF35623B))
    val SageButtonEdge = Color(0x38FFFFFF)
    val SageButtonGlow = Color(0x2935623B)
    val SheetTop = Color(0xFFEEF5EC)
    val SheetMiddle = Color(0xFFF6FAF4)
    val SheetBottom = Color(0xFFF8FAF6)
    val SheetEdge = Color(0xCCFFFFFF)
    val TabFill = Color(0x70EDF7EE)
    val TabRing = Color(0x13265836)
    val TabShade = Color(0x1C183020)
    val Glass = Color(0x6BE7F6E8)
    val GlassRing = Color(0x38374D37)
    val GlassShade = Color(0x17183020)
    val NavSelectedTop = Color(0x36265836)
    val NavSelectedBottom = Color(0x18265836)
    val NavSelectedEdge = Color(0x00FFFFFF)
    val NavBarTop = Color(0xF0FFFFFF)
    val NavBarBottom = Color(0xF7F6FAF5)
    val NavBarRing = Color(0x29265836)
    val NavBarEdge = Color(0x99FFFFFF)
    val NavBarShadow = Color(0x31183020)
    val NavFade = listOf(0.00f to Color(0x00F2F6F0), 0.44f to Color(0xCCF2F6F0), 0.78f to Color(0xFFF2F6F0))
    val RoundSage = listOf(0.00f to Color(0xFF233524), 0.48f to Color(0xFF315A35), 1.00f to Color(0xFF44714B))
    val RoundSageRing = Color(0x38FFFFFF)
    val RoundSageHalo = Color(0x8CF2F6F0)
    val RoundSageGlow = Color(0x5735623B)
    val TubeBest = listOf(0.00f to Color(0xFF365E36), 0.34f to Color(0xFF527B55), 0.72f to Color(0xFF88B18D), 1.00f to Color(0xFFB0D6B8))
    val TubeHigh = listOf(0.00f to Color(0xFF507A53), 0.42f to Color(0xFF87B08C), 1.00f to Color(0xFFB7D9BD))
    val TubeMid = listOf(0.00f to Color(0xFF68936D), 0.46f to Color(0xFFA2CAA9), 1.00f to Color(0xFFC2E0C9))
    val TubeLow = listOf(0.00f to Color(0xFF99C2A1), 0.50f to Color(0xFFB5D9BD), 1.00f to Color(0xFFCDE8D3))
    val TubeGlass = Color(0xFFEDF2EB)
    val TubeOutlineTop = Color(0x9E35623B)
    val TubeOutlineBottom = Color(0x36265836)
    val TubeShade = Color(0xE6DFF2E2)
    val TubeBestInnerGlow = Color(0xFF3E6B43)
    val TubeBestGlow = Color(0x5935623B)
    val MonthBarTrack = Color(0x18265836)
    val MonthBarBestGlow = Color(0x8C35623B)
    val TubeKey = listOf(Color(0xFF365E36), Color(0xFF88B18D))
    val GoalTube = listOf(0.00f to Color(0xFF4E8159), 0.50f to Color(0xFF5F9469), 1.00f to Color(0xFF4B7D56))
    val GoalTubeInnerGlow = Color(0xFF3C6C48)
    val GoalTubeRing = Color(0xFF5C8661)
    val GoalTubeGlow = Color(0x3835623B)
    val HatchLine = Color(0x57282E28)
    val HatchBase = Color(0x0B265836)
    val HatchRing = Color(0x10265836)
    val StartCardRing = Color(0x38FFFFFF)
    val StartButtonShadow = Color(0x33183020)
    val Headline = listOf(Color(0xFF35623B), Color(0xFF4E8359))
    val RaisedHalfEdge = Color(0x1D265836)
    val PodiumOthers = listOf(0.00f to Color(0xFF739675), 0.42f to Color(0xFFA4C7A9), 1.00f to Color(0xFFCCE5D0))
    val PodiumRing = Color(0x33345436)
    val PodiumShade = Color(0xB3E1F3E5)
    val PodiumYouGlow = Color(0x4235623B)
    val SampleCardGlow = Color(0x2135623B)
    val AvatarRingGap = LightColorSet.Background
    val PlayerShadow = Color(0x2D183020)
    val CreatingLineGlow = Color(0x80AAD6AE)
    val PictureShadow = Color(0x29183020)
    val CelebrationBase = Color(0xFFF6FAF4)
    val CelebrationLight = listOf(0.00f to Color(0x6B58805C), 0.60f to Color(0x33B9D4BB), 1.00f to Color(0x00F6FAF4))
    val CelebrationEdge = Color(0xCCFFFFFF)
    val CelebrationShadow = Color(0x31183020)
    val StarHalo = Color(0x2135623B)
    val StarGlow = Color(0x6B35623B)
    val JourneyCard = listOf(0.00f to Color(0xFF2B4B35), 0.34f to Color(0xFF30543C), 0.70f to Color(0xFF446D50), 1.00f to Color(0xFF4F7A58))
    val JourneyCardRing = Color(0x38FFFFFF)
    val StreakTube = listOf(0.00f to Color(0xFF365E36), 0.36f to Color(0xFF527B55), 1.00f to Color(0xFF88B18D))
    val StreakTubeGlow = Color(0xFF3E6B43)
    val RecapGlow = listOf(0.00f to Color(0x5C35623B), 0.70f to Color(0x0035623B))
    val GrainAlpha = 0.22f
    StoicSurfaceSet(
        isLight = true,
        PageGlow = PageGlow,
        FirstLaunchGlow = FirstLaunchGlow,
        SplashGlow = SplashGlow,
        FirstLaunchLight = FirstLaunchLight,
        FirstLaunchScene = FirstLaunchScene,
        FirstLaunchLamp = FirstLaunchLamp,
        TintedCard = TintedCard,
        CardEdge = CardEdge,
        Speck = Speck,
        PaleCard = PaleCard,
        SageButton = SageButton,
        SageButtonEdge = SageButtonEdge,
        SageButtonGlow = SageButtonGlow,
        SheetTop = SheetTop,
        SheetMiddle = SheetMiddle,
        SheetBottom = SheetBottom,
        SheetEdge = SheetEdge,
        TabFill = TabFill,
        TabRing = TabRing,
        TabShade = TabShade,
        Glass = Glass,
        GlassRing = GlassRing,
        GlassShade = GlassShade,
        NavSelectedTop = NavSelectedTop,
        NavSelectedBottom = NavSelectedBottom,
        NavSelectedEdge = NavSelectedEdge,
        NavBarTop = NavBarTop,
        NavBarBottom = NavBarBottom,
        NavBarRing = NavBarRing,
        NavBarEdge = NavBarEdge,
        NavBarShadow = NavBarShadow,
        NavFade = NavFade,
        RoundSage = RoundSage,
        RoundSageRing = RoundSageRing,
        RoundSageHalo = RoundSageHalo,
        RoundSageGlow = RoundSageGlow,
        TubeBest = TubeBest,
        TubeHigh = TubeHigh,
        TubeMid = TubeMid,
        TubeLow = TubeLow,
        TubeGlass = TubeGlass,
        TubeOutlineTop = TubeOutlineTop,
        TubeOutlineBottom = TubeOutlineBottom,
        TubeShade = TubeShade,
        TubeBestInnerGlow = TubeBestInnerGlow,
        TubeBestGlow = TubeBestGlow,
        MonthBarTrack = MonthBarTrack,
        MonthBarBestGlow = MonthBarBestGlow,
        TubeKey = TubeKey,
        GoalTube = GoalTube,
        GoalTubeInnerGlow = GoalTubeInnerGlow,
        GoalTubeRing = GoalTubeRing,
        GoalTubeGlow = GoalTubeGlow,
        HatchLine = HatchLine,
        HatchBase = HatchBase,
        HatchRing = HatchRing,
        StartCardRing = StartCardRing,
        StartButtonShadow = StartButtonShadow,
        Headline = Headline,
        RaisedHalfEdge = RaisedHalfEdge,
        PodiumOthers = PodiumOthers,
        PodiumRing = PodiumRing,
        PodiumShade = PodiumShade,
        PodiumYouGlow = PodiumYouGlow,
        SampleCardGlow = SampleCardGlow,
        AvatarRingGap = AvatarRingGap,
        PlayerShadow = PlayerShadow,
        CreatingLineGlow = CreatingLineGlow,
        PictureShadow = PictureShadow,
        CelebrationBase = CelebrationBase,
        CelebrationLight = CelebrationLight,
        CelebrationEdge = CelebrationEdge,
        CelebrationShadow = CelebrationShadow,
        StarHalo = StarHalo,
        StarGlow = StarGlow,
        JourneyCard = JourneyCard,
        JourneyCardRing = JourneyCardRing,
        StreakTube = StreakTube,
        StreakTubeGlow = StreakTubeGlow,
        RecapGlow = RecapGlow,
        GrainAlpha = GrainAlpha,
    )
}

/** The colour set in use: dark unless StoicTheme says otherwise (previews, parts drawn outside the theme). */
val LocalStoicColors = staticCompositionLocalOf { DarkColorSet }

/** The surface set in use, always the one that belongs with [LocalStoicColors]. */
val LocalStoicSurfaces = staticCompositionLocalOf { DarkSurfaceSet }

/**
 * Every colour of the "Momentum" look in Sage (ui design/momentum/README.md, section 3), from the set in use ([LocalStoicColors]).
 * Screens use these names, never raw hex values. What people save or share keeps its own frozen
 * colours (ShareColors; the widget and notifications have WidgetColors, NotificationColors), so these can change freely.
 */
object StoicColors {
    /** The whole set in use here, for drawing code that runs outside a composable. */
    val current: StoicColorSet
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current


    // ---- Base (3.1) ------------------------------------------------------------------------------
    /** Every page, under the glow ([StoicSurfaces.PageGlow]). */
    val Background: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Background
    /** Cards. */
    val Surface: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Surface
    /** Bottom sheets, the sign-in sheet, the raised lower half of Progress. */
    val Sheet: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Sheet
    /** Dark buttons ("Skip", "Invite", "Clean up now"), with a 1 dp [RaisedRing]. */
    val Raised: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Raised
    val RaisedRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.RaisedRing
    /** Text fields: 1 dp [BorderForm], [Accent] when focused. */
    val InputFill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.InputFill
    /** Titles, values. */
    val Ink: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Ink
    /** Subtitles, second values, unselected tabs. */
    val Soft: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Soft
    /** Captions, labels, dates. */
    val Muted: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Muted
    /** Secondary text over the camera (dark in both looks: the camera screens are always dark). */
    val OnCamera: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.OnCamera
    /** Sage: buttons, selected things, links, live dots. */
    val Accent: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Accent
    /** End of the headline gradient, focus outline. */
    val AccentPale: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.AccentPale
    /** Text and icons on sage and on the pale card. */
    val OnPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.OnPrimary
    /** Second text on the pale card. */
    val OnPale: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.OnPale
    /** The logo only (symbol and wordmark), always this colour (the owner's wish). */
    val Logo: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Logo
    /** Disabled or empty values ("–"), white 38%: never for text that must be read. */
    val TextFaint: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.TextFaint

    // ---- Lines and see-through colours (3.2) -----------------------------------------------------
    /** Card outline, white 5.5%. */
    val Border: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Border
    /** Outline of a tinted card with a rim. */
    val Rim: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Rim
    /** Text field border, white 12%. */
    val BorderForm: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.BorderForm
    /** Selected tile border (1.5 dp) and selected template (2 dp + a 5 dp [TemplateRing]). */
    val BorderSelected: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.BorderSelected
    val TemplateRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.TemplateRing
    /** Dividers in cards, white 8%. */
    val DividerSoft: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.DividerSoft
    /** Small pill ("1h 50m to go"), white 7.5%, with [Soft] text. */
    val PillFill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.PillFill
    /** Round button on a sheet or card (close, back), white 8%. */
    val RoundButton: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.RoundButton
    /** Sage 13%: icon tiles, a selected chip or sound tile, small sage-tinted fills (icon in [Accent]). */
    val Tint: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Tint
    val TintTile: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.TintTile
    /** Behind a photo or clip that is still loading. */
    val TintStage: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.TintStage
    /** Switch off: track white 15%, thumb [ToggleThumbOff]; on: [Accent] track, [OnPrimary] thumb. */
    val ToggleOff: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ToggleOff
    /** Page dots, not current, white 24%. */
    val OnboardingDot: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.OnboardingDot
    /** Days still to come: a 1 dp dashed line (month: [FutureDayMonth], the streak's week: [FutureDayStreak]). */
    val FutureDay: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.FutureDay
    val FutureDayMonth: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.FutureDayMonth
    val FutureDayStreak: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.FutureDayStreak
    /** Sheet grabber, 42 × 5. */
    val Grabber: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Grabber
    /** Dim behind a sheet or dialog over a page, and over the camera ([ScrimCamera]). */
    val ScrimSheet: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ScrimSheet
    val ScrimShare: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ScrimShare
    val ScrimCamera: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ScrimCamera

    // ---- Charts and people (3.3) -----------------------------------------------------------------
    /** Activity days and the heatmap, from no focus to the most focus. */
    val ActivityLevels: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ActivityLevels
    /** The date on each activity level: light levels get dark text. */
    val ActivityText: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ActivityText
    /** Today in the month calendar: a ring 2 dp outside the cell. */
    val ActivityTodayRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ActivityTodayRing
    /** Categories in order; everything after them gets [CategoryRest]. */
    val Categories: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.Categories
    val CategoryRest: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.CategoryRest
    /** Your own picture (145°): pale to sage. */
    val AvatarYou: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.AvatarYou
    /** Other people's pictures (145°), one pair picked by their user ID so it never changes. */
    val AvatarOthers: List<List<Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.AvatarOthers
    /** Shares of the group goal: you first, then the others in turn; "N others" in [GoalShareOthers]. */
    val GoalShares: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.GoalShares
    val GoalShareOthers: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.GoalShareOthers
    /** Someone focusing now: a sage dot with a 4 dp [LiveDotRing]; nobody: [LiveDotIdle]. */
    val LiveDot: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.LiveDot
    val LiveDotRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.LiveDotRing
    val LiveDotIdle: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.LiveDotIdle
    /** A badge: sage 10% inside a sage ring; not earned yet: no fill, a white 15% ring and [Muted] text. */
    val BadgeFill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.BadgeFill
    val BadgeRingOff: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.BadgeRingOff

    // ---- Studio, Creating, Time-lapse studio, share (drawings 04–04e) ----------------------------
    /** Over a clip's photo: nearly clear at the top, dark at the bottom where its white text sits. */
    val ClipShade: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ClipShade
    /** The Latest card's shade: a little dark at the top (for the pills), dark at the bottom (for the title). */
    val LatestShade: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.LatestShade
    /** The faint light ring inside a clip; the Latest card's and the big pictures' a little stronger. */
    val ClipRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ClipRing
    val PictureRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.PictureRing
    /** A dark pill on a photo ("30s clip"), with [Ink] text. */
    val ClipPill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ClipPill
    /** The play button on a clip: dark glass, a light ring, a sage play mark. */
    val PlayFill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.PlayFill
    val PlayRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.PlayRing
    /** A clip being made (or one that can't play): its photo dimmed; the progress line's track. */
    val MakingVeil: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.MakingVeil
    val MakingTrack: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.MakingTrack
    /** An unselected chip on a page (template looks, categories): [Surface] with a white 9% ring. */
    val ChipRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ChipRing
    /** The empty part of a score ring (focus quality), white 10%. */
    val ScoreTrack: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ScoreTrack
    /** The share sheet's icon tiles after the first (which is sage): sage 12%, icon in [Accent]. */
    val ShareTile: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ShareTile

    // ---- Profile, Settings and the pushed pages (drawings 05–05c) --------------------------------
    /** An unselected choice in Settings (daily goal, full recordings): white 6% with a white 5% ring. */
    val ChoiceFill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ChoiceFill
    val ChoiceRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ChoiceRing
    /** Profile's streak card: a day not yet done is a dashed outline (light sage 42%). */
    val StreakTubeOff: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.StreakTubeOff
    /** A part of a page's segment bar not done yet (the weekly streak): white 12%. */
    val SegmentOff: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.SegmentOff


    /** Labels on the glass: the bottom bar, the streak pill (was [OnCamera] until the light look). */
    val OnGlass: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.OnGlass

    /** A switch's thumb when it is off (white in the light look). */
    val ToggleThumbOff: Color
        @Composable @ReadOnlyComposable get() = LocalStoicColors.current.ToggleThumbOff
}

/**
 * Light and surfaces (README 3.4): gradients and glows, as colour stops. The shared parts draw
 * them (StoicPage, the cards, the buttons, the sheet).
 */
object StoicSurfaces {
    /** The whole set in use here, for drawing code that runs outside a composable. */
    val current: StoicSurfaceSet
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current


    /** The page glow: an ellipse of light centred on the top left corner (radii 150% × 70%). */
    val PageGlow: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PageGlow
    /** The grain tile over the glow, drawn at this alpha. */
    /** The grain over every page: 50% in the dark look, 22% in the light one (light README 1). */
    val GrainAlpha: Float
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GrainAlpha

    /** First launch and sign-in (06b): the corner glow a little smaller and brighter (radii 120% × 60%). */
    val FirstLaunchGlow: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.FirstLaunchGlow
    /** The splash (06): the glow round the middle of the screen (radii 110% × 62%). */
    val SplashGlow: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SplashGlow
    /** First launch: the sage light behind each page's picture (an ellipse 52% × 46% of its 400 dp box). */
    val FirstLaunchLight: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.FirstLaunchLight
    /**
     * First launch page 2 (not drawn): a made-up evening desk behind the template cards, so the
     * templates show without anyone's photo: dusk green from the top, a lamp's light, dark below.
     */
    val FirstLaunchScene: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.FirstLaunchScene
    val FirstLaunchLamp: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.FirstLaunchLamp

    /** Tinted card: over [StoicColors.Surface], from the top. */
    val TintedCard: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TintedCard
    /** The light line on a tinted card's top edge (fades out 16% from each side) and its specks. */
    val CardEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.CardEdge
    val Speck: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.Speck

    /** Pale card (Ready to focus): 103°. */
    val PaleCard: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PaleCard

    /** Sage button: 100°, a white 45% line on the top edge, a soft sage glow (blur 26, 8 down). */
    val SageButton: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SageButton
    val SageButtonEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SageButtonEdge
    val SageButtonGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SageButtonGlow

    /** Bottom sheet and dialog: from the top, 0 → 150 dp → 300 dp ([SHEET_RAMP_DP]); a light line on top. */
    val SheetTop: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SheetTop
    val SheetMiddle: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SheetMiddle
    val SheetBottom: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SheetBottom
    val SheetEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SheetEdge
    const val SHEET_RAMP_DP = 300f

    /** Unselected tab: fill, a white 6% ring, an inner shade black 34% (blur 12, 5 down). */
    val TabFill: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TabFill
    val TabRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TabRing
    val TabShade: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TabShade

    /** Glass on a page: fill, a 1 dp ring, an inner shade black 28% (blur 14, 6 down). */
    val Glass: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.Glass
    val GlassRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GlassRing
    val GlassShade: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GlassShade

    /** The selected bottom bar item: a pill from white 17% to 7.5% with a white 20% top line, sage icon and label. */
    val NavSelectedTop: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavSelectedTop
    val NavSelectedBottom: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavSelectedBottom
    val NavSelectedEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavSelectedEdge

    /** The floating bottom bar (README 6): fill from the top, a white 13% ring, a white 24% top line, a deep shadow. */
    val NavBarTop: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavBarTop
    val NavBarBottom: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavBarBottom
    val NavBarRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavBarRing
    val NavBarEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavBarEdge
    val NavBarShadow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavBarShadow
    /** Under the bar the page fades into the background (132 dp: 0 → 80% at 44% → 100% at 78%). */
    val NavFade: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.NavFade

    /** The round sage button (Record, Start, Stop): radial from 42% of its height, a white ring, a dark halo, a glow. */
    val RoundSage: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.RoundSage
    val RoundSageRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.RoundSageRing
    val RoundSageHalo: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.RoundSageHalo
    val RoundSageGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.RoundSageGlow

    /** Focus tubes (README 3.3), from the top: the best day, ≥ 66% of the goal, ≥ 45%, less. */
    val TubeBest: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeBest
    val TubeHigh: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeHigh
    val TubeMid: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeMid
    val TubeLow: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeLow
    /** The empty glass, its 1 dp outline from the top, the shade inside the fills, the best day's glows. */
    val TubeGlass: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeGlass
    val TubeOutlineTop: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeOutlineTop
    val TubeOutlineBottom: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeOutlineBottom
    val TubeShade: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeShade
    val TubeBestInnerGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeBestInnerGlow
    val TubeBestGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeBestGlow
    /** The month's thin bars: what is behind them, and the best day's glow. */
    val MonthBarTrack: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.MonthBarTrack
    val MonthBarBestGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.MonthBarBestGlow
    /** The little key under a chart ("A full tube is your daily goal"). */
    val TubeKey: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.TubeKey

    /** The goal tube (Today, goals, storage): fill from the top, its inner glow and ring, the soft glow outside. */
    val GoalTube: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GoalTube
    val GoalTubeInnerGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GoalTubeInnerGlow
    val GoalTubeRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GoalTubeRing
    val GoalTubeGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.GoalTubeGlow
    /** What is still to go: 1 dp lines every 5 dp at 104° over white 3.5%, a white 5% ring. */
    val HatchLine: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.HatchLine
    val HatchBase: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.HatchBase
    val HatchRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.HatchRing

    /** The start card ("Ready to focus?"): a white 50% ring, and its dark button's shadow. */
    val StartCardRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.StartCardRing
    val StartButtonShadow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.StartButtonShadow
    /** The headline's coloured word: sage to pale, left to right. */
    val Headline: List<Color>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.Headline
    /** The raised lower half of Progress: [StoicColors.Sheet] with a white 9% line on top. */
    val RaisedHalfEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.RaisedHalfEdge

    /** Podium blocks of the others (Ranks): a darker sage from the top, a faint ring, a dark inner shade. */
    val PodiumOthers: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PodiumOthers
    val PodiumRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PodiumRing
    val PodiumShade: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PodiumShade
    /** Your podium block is the best-day tube ([TubeBest], [TubeBestInnerGlow]) with this glow around it. */
    val PodiumYouGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PodiumYouGlow
    /** The soft glow under sign-in's sample group card (06c). */
    val SampleCardGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.SampleCardGlow
    /** The ring round a picture sits 3 dp out, with the page colour in the gap. */
    val AvatarRingGap: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.AvatarRingGap

    /** The template carousel's player (04c): a deep shadow under it (blur 50, 20 down); the stills beside it see-through. */
    val PlayerShadow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PlayerShadow
    const val CAROUSEL_SIDE_ALPHA = 0.42f
    /** Creating (04b): the picture above the line dimmed and greyer; the line's sage glow; the picture's shadow. */
    const val CREATING_BRIGHTNESS = 0.42f
    const val CREATING_SATURATION = 0.7f
    val CreatingLineGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.CreatingLineGlow
    val PictureShadow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.PictureShadow
    /** The celebration (04f): a radial light at the top over a dark green, its top line, a deep shadow. */
    val CelebrationBase: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.CelebrationBase
    val CelebrationLight: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.CelebrationLight
    val CelebrationEdge: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.CelebrationEdge
    val CelebrationShadow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.CelebrationShadow
    /** The star's disc: the round sage with a 9 dp sage 13% ring and a wide sage glow. */
    val StarHalo: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.StarHalo
    val StarGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.StarGlow

    /** The journey's pale card (Profile, the journey page): 150°, stops 0 / 34 / 70 / 100; a white 50% ring. */
    val JourneyCard: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.JourneyCard
    val JourneyCardRing: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.JourneyCardRing
    /** Profile's streak card: a filled day is a small tube (from the top) with a light glow inside. */
    val StreakTube: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.StreakTube
    val StreakTubeGlow: Color
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.StreakTubeGlow
    /** The soft sage light behind "2026" on Profile's recap card (sage 36% → clear). */
    val RecapGlow: List<Pair<Float, Color>>
        @Composable @ReadOnlyComposable get() = LocalStoicSurfaces.current.RecapGlow

}

/**
 * Google's own colours, only for its "G" mark on "Continue with Google" (Part C). Google's sign-in
 * branding asks for the mark unchanged, in these colours, on white.
 */
object GoogleBrandColors {
    val Blue = Color(0xFF4285F4)
    val Green = Color(0xFF34A853)
    val Yellow = Color(0xFFFBBC05)
    val Red = Color(0xFFEA4335)
    val MarkBackground = Color(0xFFFFFFFF)
}

/** Colours drawn over the live camera (Record, In session, breaks, resting), since M4. */
object StoicCameraColors {
    // ---- Record, in session, breaks, resting (Momentum, README 3.4) ----------------------------
    /** Glass over the camera: a see-through fill, a faint ring and a white 12% line on its top edge. */
    val Glass = Color(0x9E141C14)
    val GlassRing = Color(0x3DE4F0E4)
    val GlassEdge = Color(0x1FFFFFFF)
    /** Shade over the camera before recording: dark at the top and the bottom, clear in the middle. */
    val ReadyShade: Brush = Brush.verticalGradient(
        0.00f to Color(0xB80A0C0A),
        0.20f to Color(0x330A0C0A),
        0.40f to Color(0x000A0C0A),
        0.64f to Color(0x6B0A0C0A),
        0.88f to Color(0xF20A0C0A),
        1.00f to Color(0xF20A0C0A),
    )
    /** Shade during a session: darker at the top, where the timer is. */
    val SessionShade: Brush = Brush.verticalGradient(
        0.00f to Color(0xE60A0C0A),
        0.28f to Color(0x990A0C0A),
        0.48f to Color(0x140A0C0A),
        0.66f to Color(0x800A0C0A),
        0.90f to Color(0xF50A0C0A),
        1.00f to Color(0xF50A0C0A),
    )
    /** The viewfinder's four corners. */
    val Corners = Color(0xDBF3F9F3)
    /** Start's white ring and its glow; Stop's glow. */
    val ShutterRing = Color(0xFFF3F9F3)
    val StartGlow = Color(0x4DAAD6AE)
    val StopGlow = Color(0x47AAD6AE)
    /** Rounds still to come in the segment bar. */
    val SegmentEmpty = Color(0x1FFFFFFF)
    /** The break page: a radial shade over the camera, centred 42% down; ticks of the time already gone. */
    val BreakShade = listOf(0.00f to Color(0xE6304031), 0.72f to Color(0xF20D150D), 1.00f to Color(0xF70A0C0A))
    val TickOff = Color(0x33E6EEE6)
    /** The resting screen: pure black; the time in [StoicColors.Muted], the dot and the bar a darker sage (the bar at 50%). */
    val Resting = Color(0xFF000000)
    val RestingAccent = Color(0xFF7EA482)
}
