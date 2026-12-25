# Stoic "Momentum" in light Sage

Approved by the owner on 25 December 2026. The same UI as the dark one in `../`: same layouts, sizes, text styles, shapes
and words. **Only colours change.** Start after M9 is finished and committed. The dark look must not change at all.

`overview.jpg` = all 19 light screens. `pictures/` = each one (780 × 1688). `html/` = the source of truth (1 px = 1 dp), same
file names as the dark pages. `source/light.py` makes them from the dark pages. Sample names, numbers and photos never go
into the app.

## 1. Rules

- **Settings → "Appearance"**: Dark (default) / Light / Same as phone, three pills like the other choices. Stored like the
  other settings. It changes at once, without a restart. Not drawn: show the owner a still first.
- **Always dark, also in light mode:** everything over the camera (Record, options sheet, in session, breaks, resting screen,
  their sheets and dialogs). They use the dark values, so wrap that route in the dark colours.
- **Never changes:** what people save or share (`ShareColors`), the app icon, notifications, the glass "S" picture, text and
  pills on photos, people's picture circles.
- **Logo:** same shape and font. On light pages it is forest green `#3E5846`; on dark pages and on photos `#F8F8F2` as today.
- Sage `#AAD6AE` is too pale for text on white, so in light mode `Accent` is deep green `#35623B` with pale text on it.
- The start card and the journey card turn from pale to deep green. More focus = darker green in every chart.
- No specks on cards. Grain at 22 % instead of 50 %.
- The widget stays as it is until the owner decides.

## 2. Light values

Made from `StoicColors.kt` as it was during M9. Names that are missing here keep their dark value or point to another name
(`ScrimSheet`, `ScrimShare`, `ScrimCamera`, `AvatarYou`, `AvatarOthers`, `ClipShade`, `LatestShade`, `ClipRing`, `PictureRing`, `ClipPill`, `PlayFill`, `PlayRing`, `MakingVeil`, `MakingTrack`, `FirstLaunchScene`, `FirstLaunchLamp`, `CreatingLineGlow`). If M9 renamed or added a colour, take its light value from the page in `html/`.

### StoicColors

```
Background = Color(0xFFF2F6F0)
Surface = Color(0xFFFFFFFF)
Sheet = Color(0xFFF8FAF6)
Raised = Color(0xFFE7EEE5)
RaisedRing = Color(0x16265836)
InputFill = Color(0xFFEEF4EE)
Ink = Color(0xFF1E221E)
Soft = Color(0xFF444F46)
Muted = Color(0xFF566258)
OnCamera = Color(0xFF334233)
Accent = Color(0xFF35623B)
AccentPale = Color(0xFF4E8359)
OnPrimary = Color(0xFFDDF1E1)
OnPale = Color(0xFFE8F3E8)
Logo = Color(0xFF3E5846)
TextFaint = Color(0x611E221E)
Border = Color(0x12265836)
Rim = Color(0x3D3E5E40)
BorderForm = Color(0x27265836)
TemplateRing = Color(0x2435623B)
DividerSoft = Color(0x19265836)
PillFill = Color(0x18265836)
RoundButton = Color(0x19265836)
Tint = Color(0x2135623B)
TintTile = Color(0x2135623B)
TintStage = Color(0xFFE7EEE5)
ToggleOff = Color(0x2F265836)
OnboardingDot = Color(0x4C265836)
FutureDay = Color(0x4D394C39)
FutureDayMonth = Color(0x33394C39)
FutureDayStreak = Color(0x6B394C39)
Grabber = Color(0x57282E28)
ActivityLevels = listOf(Color(0x10265836), Color(0xFFC1DEC7), Color(0xFF92BB99), Color(0xFF5C8661), Color(0xFF305732))
Categories = listOf(Color(0xFF305B34), Color(0xFF5C8661), Color(0xFF92BB99), Color(0xFF3A473A))
CategoryRest = Color(0xFF94A495)
GoalShares = listOf(Color(0xFF305732), Color(0xFF5C8661), Color(0xFF92BB99), Color(0xFF3A473A))
GoalShareOthers = Color(0xFF94A495)
LiveDotRing = Color(0x2E35623B)
BadgeFill = Color(0x1A35623B)
BadgeRingOff = Color(0x2F265836)
ChipRing = Color(0x1D265836)
ScoreTrack = Color(0x21265836)
ShareTile = Color(0x1F35623B)
ChoiceFill = Color(0x13265836)
ChoiceRing = Color(0x10265836)
StreakTubeOff = Color(0x6B394C39)
SegmentOff = Color(0x27265836)
```

### StoicSurfaces

```
PageGlow = listOf(0.00f to Color(0xFFC4DDC3), 0.24f to Color(0xFFD8E8D6), 0.46f to Color(0xDBE6F0E4), 0.64f to Color(0x80E2F4E3), 0.86f to Color(0x00F2F6F0))
FirstLaunchGlow = listOf(0.00f to Color(0xFFC4DDC3), 0.34f to Color(0xFFD8E8D6), 0.68f to Color(0x66E9F4EA), 0.90f to Color(0x00F2F6F0))
SplashGlow = listOf(0.00f to Color(0xFFC4DDC3), 0.34f to Color(0xB8D8E8D6), 0.68f to Color(0x38D8E8D6), 1.00f to Color(0x00F2F6F0))
FirstLaunchLight = listOf(0f to Color(0x4D35623B), 1f to Color(0x0035623B))
TintedCard = listOf(0.00f to Color(0x8CCBE1CA), 0.38f to Color(0x5CE6F1E4), 0.78f to Color(0x00FFFFFF))
CardEdge = Color(0xCCFFFFFF)
Speck = Color(0x00FFFFFF)
PaleCard = listOf(0.00f to Color(0xFF2B4B35), 0.40f to Color(0xFF30543C), 0.66f to Color(0xFF446D50), 1.00f to Color(0xFF4F7A58))
SageButton = listOf(0.00f to Color(0xFF426D48), 0.58f to Color(0xFF305B34), 1.00f to Color(0xFF35623B))
SageButtonEdge = Color(0x38FFFFFF)
SageButtonGlow = Color(0x2935623B)
SheetTop = Color(0xFFEEF5EC)
SheetMiddle = Color(0xFFF6FAF4)
SheetBottom = Color(0xFFF8FAF6)
SheetEdge = Color(0xCCFFFFFF)
TabFill = Color(0x70EDF7EE)
TabRing = Color(0x13265836)
TabShade = Color(0x1C183020)
Glass = Color(0x6BE7F6E8)
GlassRing = Color(0x38374D37)
GlassShade = Color(0x17183020)
NavSelectedTop = Color(0x36265836)
NavSelectedBottom = Color(0x18265836)
NavSelectedEdge = Color(0x00FFFFFF)
NavBarTop = Color(0xF0FFFFFF)
NavBarBottom = Color(0xF7F6FAF5)
NavBarRing = Color(0x29265836)
NavBarEdge = Color(0x99FFFFFF)
NavBarShadow = Color(0x31183020)
NavFade = listOf(0.00f to Color(0x00F2F6F0), 0.44f to Color(0xCCF2F6F0), 0.78f to Color(0xFFF2F6F0))
RoundSage = listOf(0.00f to Color(0xFF233524), 0.48f to Color(0xFF315A35), 1.00f to Color(0xFF44714B))
RoundSageRing = Color(0x38FFFFFF)
RoundSageHalo = Color(0x8CF2F6F0)
RoundSageGlow = Color(0x5735623B)
TubeBest = listOf(0.00f to Color(0xFF365E36), 0.34f to Color(0xFF527B55), 0.72f to Color(0xFF88B18D), 1.00f to Color(0xFFB0D6B8))
TubeHigh = listOf(0.00f to Color(0xFF507A53), 0.42f to Color(0xFF87B08C), 1.00f to Color(0xFFB7D9BD))
TubeMid = listOf(0.00f to Color(0xFF68936D), 0.46f to Color(0xFFA2CAA9), 1.00f to Color(0xFFC2E0C9))
TubeLow = listOf(0.00f to Color(0xFF99C2A1), 0.50f to Color(0xFFB5D9BD), 1.00f to Color(0xFFCDE8D3))
TubeGlass = Color(0xFFEDF2EB)
TubeOutlineTop = Color(0x9E35623B)
TubeOutlineBottom = Color(0x36265836)
TubeShade = Color(0xE6DFF2E2)
TubeBestInnerGlow = Color(0xFF3E6B43)
TubeBestGlow = Color(0x5935623B)
MonthBarTrack = Color(0x18265836)
MonthBarBestGlow = Color(0x8C35623B)
TubeKey = listOf(Color(0xFF365E36), Color(0xFF88B18D))
GoalTube = listOf(0.00f to Color(0xFF4E8159), 0.50f to Color(0xFF5F9469), 1.00f to Color(0xFF4B7D56))
GoalTubeInnerGlow = Color(0xFF3C6C48)
GoalTubeRing = Color(0xFF5C8661)
GoalTubeGlow = Color(0x3835623B)
HatchLine = Color(0x57282E28)
HatchBase = Color(0x0B265836)
HatchRing = Color(0x10265836)
StartCardRing = Color(0x38FFFFFF)
StartButtonShadow = Color(0x33183020)
Headline = listOf(Color(0xFF35623B), Color(0xFF4E8359))
RaisedHalfEdge = Color(0x1D265836)
PodiumOthers = listOf(0.00f to Color(0xFF739675), 0.42f to Color(0xFFA4C7A9), 1.00f to Color(0xFFCCE5D0))
PodiumRing = Color(0x33345436)
PodiumShade = Color(0xB3E1F3E5)
PodiumYouGlow = Color(0x4235623B)
PlayerShadow = Color(0x2D183020)
PictureShadow = Color(0x29183020)
CelebrationBase = Color(0xFFF6FAF4)
CelebrationLight = listOf(0.00f to Color(0x6B58805C), 0.60f to Color(0x33B9D4BB), 1.00f to Color(0x00F6FAF4))
CelebrationEdge = Color(0xCCFFFFFF)
CelebrationShadow = Color(0x31183020)
StarHalo = Color(0x2135623B)
StarGlow = Color(0x6B35623B)
JourneyCard = listOf(0.00f to Color(0xFF2B4B35), 0.34f to Color(0xFF30543C), 0.70f to Color(0xFF446D50), 1.00f to Color(0xFF4F7A58))
JourneyCardRing = Color(0x38FFFFFF)
StreakTube = listOf(0.00f to Color(0xFF365E36), 0.36f to Color(0xFF527B55), 1.00f to Color(0xFF88B18D))
StreakTubeGlow = Color(0xFF3E6B43)
RecapGlow = listOf(0.00f to Color(0x5C35623B), 0.70f to Color(0x0035623B))
```

`OnCamera` is used in three places: over the camera (stays dark mode's value), as bottom bar text (the value above) and as
the thumb of a switch that is off (white in light mode). Give them separate names first.

## 3. Watch out in the code

1. `StoicColors` and `StoicSurfaces` are fixed objects read in hundreds of places, some outside composables (top-level
   `val`s, `Brush`es, `StoicType`, canvas code). Turn them into two colour sets behind one theme value, keep the names, and
   look for every colour that is stored once at start: it would stay dark.
2. `StoicTheme`: a light Material colour scheme, and `SoftPressIndication` the other way round (`OnLight` on pages, `OnDark`
   on deep green).
3. System bar icons: dark icons on light pages, light icons on Record, on the studio's full-screen editor if it stays dark,
   and behind a dimmed sheet as Android allows. Update them when the setting or the phone's mode changes.
4. The window background, the Android 12+ start screen and the time picker come from XML and follow the phone, not
   Stoic's setting. Avoid a white or black flash at start when the two differ.
5. Changing the phone's mode must not restart a recording. Check it during a session.
6. `RecapPainter`, `StickerPainter`, `TemplatePainter`: exports stay byte-identical (the export check).
7. Debug still screens need a switch for light, so both looks can be compared.

## 4. Steps

| Step | What | Done when |
|---|---|---|
| L1 | Two colour sets, theme, system bars, the Appearance setting; dark stays the default | Dark screens identical before and after; exports byte-identical; switching works at once |
| L2 | Light for Progress, Ranks, Studio, Time-lapse studio, sheets, celebration | Compared with `pictures/` on the F62 |
| L3 | Profile, Settings, pushed pages, dialogs, date and time picker, first launch, sign-in, splash; every empty and error state | Every page opened once in both looks; Android 9; large font |

Every step: build and tests pass, text contrast at least 4.5 : 1 (large text 3 : 1) in **both** looks, install on the F62,
stop for the owner's "next", never commit.
