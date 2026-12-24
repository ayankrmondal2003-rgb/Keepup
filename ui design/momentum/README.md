# Stoic "Momentum": the new look

Design and build notes, 24 December 2026. Drawn for the owner from their own reference pictures (the two dark green
ones they ticked are the base), in the colour they picked: **Sage, `#AAD6AE`** on near-black.

**Status: approved by the owner on 24 December 2026.** Start only when C19 (Sunday wrap) is finished and committed. From
then on this folder replaces Figma (and the older tokens in `CLAUDE.md`) as the source of truth for how the app looks.
What the app *does* does not change, except for the small additions listed under "New behaviour".

## 1. What is in this folder

| Path | What it is |
|---|---|
| `overview.jpg` | All 25 screens on one sheet. Look at this first. |
| `pictures/` | Every screen at 2 px per dp (780 × 1688): the intended result. |
| `html/` | Every screen as a page, 390 × 844, **1 px = 1 dp** (font px = sp). Source of truth for sizes, colours, spacing. |
| `assets/` | The glass "S", the grain, and sample pictures. |
| `source/` | What draws the pages: `node build.mjs` → `html/`, `python render.py` → `pictures/`, `python check.py` → checks. |

A clickable version is in the owner's own Claude account: the design "Stoic in the Momentum look".

Everything shown is sample content: "Jamie Chen", the friends, all times and dates. Never ship it.

| File in `assets/` | In the app? |
|---|---|
| `hourglass.png` (1084 × 736, see-through) | Yes, `drawable-nodpi`, as WebP. A 3D render of Stoic's own symbol, made for this design. Decoration only: it is **not** the logo. |
| `grain.png` (160 px tile) | Yes, `drawable-nodpi`, drawn as a repeating `ImageShader` at 50 %. |
| `desk-*.jpg` | No. Stand-ins for the user's own session photos. |
| `camera.jpg` | No, never. The sample picture from the Figma file; the app shows the live camera there. |

## 2. What stays exactly as it is

- The logo: the symbol, the "Stoic" wordmark in **Inter Medium** with its spacing, always `#F8F8F2` (the owner's
  explicit wish). The app icon too.
- Everything people save or share: video templates, photo posts, stickers, recap cards. They keep today's colours and
  Inter. Recap cards may follow in M8, with stills first.
- All features and data, the navigation, the five tabs. Words and places too, except where a drawing shows something
  else (on Progress: a new headline, and Today sits above the chart).
- `domain/`, Room, Firestore, the rules. This is a UI change only; in `data/` nothing but the colour names of 8.1 and 8.2
  changes.

## 3. Colours

The app becomes **dark only**. No light version for now.

### 3.1 Base

| Name (new or existing) | Value | Use |
|---|---|---|
| `Background` | `#0A0C0A` | Every page, under the glow (3.4) |
| `Surface` | `#141714` | Cards |
| `FormSheet` → `Sheet` | `#101410` | Bottom sheets, the raised lower half of Progress, the sign-in sheet |
| `Raised` (new) | `#202720` + 1 dp white 7 % ring | Dark buttons ("Skip", "Nice", "Invite", "Clean up now") |
| `InputFill` | `#0D110D` | Text fields, 1 dp white 12 % border, sage border when focused |
| `Ink` | `#F3F9F3` | Titles, values |
| `Soft` (new, takes over from `MutedForm`) | `#C2C8C1` | Subtitles, second values, unselected tabs |
| `Muted` | `#9CA39C` | Captions, labels, dates |
| `OnCamera` (new) | `#D2E2D1` | Secondary text over the camera, bottom bar labels, the streak pill |
| `Accent` (`Primary`, `PrimaryDark`, `Link` all become this) | `#AAD6AE` | Buttons, selected things, links, live dots |
| `AccentPale` (new) | `#E6F1E5` | End of the headline gradient, focus outline |
| `OnPrimary` | `#162319` | Text and icons on sage and on the pale card |
| `OnPale` (new) | `#39473A` | Second text on the pale card |
| `Logo` (new; `OnMasthead` today) | `#F8F8F2` | The logo only. Today it reads `Primary`: give it its own name first |

### 3.2 Lines and see-through colours (Compose values)

| Use | Value |
|---|---|
| Card outline (`Border`, `BorderStudio`) | white 5.5 % = `0x0EFFFFFF` |
| Outline of a tinted card (3.4) with `rim` | `0x3DB4D4B5` |
| Dividers in cards (`DividerSoft`) | white 8 % = `0x14FFFFFF` |
| Text field border (`BorderForm`) | white 12 % = `0x1FFFFFFF` |
| Selected tile border (`BorderSelected`, `TemplateSelected`) | `Accent`, 1.5 dp (template: 2 dp + a 5 dp ring `0x24AAD6AE`) |
| Small pill ("1h 50m to go") | white 7.5 % = `0x13FFFFFF`, text `Soft` |
| Round button on a sheet or card | white 8 % = `0x14FFFFFF` |
| Icon tile, selected sound tile | sage 13 % = `0x21AAD6AE`, icon `Accent` |
| Toggle off (`ToggleOff`) | white 15 % = `0x26FFFFFF`, thumb `OnCamera`; on: `Accent`, thumb `OnPrimary` |
| Empty part of a segment bar | white 12 % = `0x1FFFFFFF` |
| Page dots, not current (`OnboardingDot`) | white 24 % = `0x3DFFFFFF` |
| Days still to come | 1 dp dashed `0x4DC8DCC7` (month: `0x33C8DCC7`, week of the streak: `0x6BC8DCC7`) |
| Sheet grabber (`Grabber`) | `0x57E6EEE6`, 42 × 5 |
| Dim behind a sheet or dialog | `0x8F050705` over the camera, `0xA8050705` over a page (`ScrimSheet`, `ScrimMenu`, `ScrimShare`) |

### 3.3 Charts and people

| Use | Value |
|---|---|
| Tube fill, best day | `#B0D8AF → #8DB38F 34 % → #557759 72 % → #314E38`, inner glow `#A0CBA3` (blur 9, spread 2), outer glow `0x59AAD6AE` (blur 22) |
| Tube fill, ≥ 66 % of the goal | `#8EB590 → #55785A 42 % → #2E4834` |
| Tube fill, ≥ 45 % | `#719775 → #416148 46 % → #263C2C` |
| Tube fill, less | `#47684E → #2E4935 50 % → #1E3123` |
| Tube, the empty glass | `#181C18`, 1 dp outline `0x9EAAD6AE → 0x2BFFFFFF` (top to bottom); fills except the best get an inner shade `0xE6142117` (blur 9, spread 1) |
| Goal tube (Today, goals, storage) | `#A4C8A5 → #C2DEC3 50 % → #9FC3A0`, inner glow `#729876`, 1 dp ring `#7EA482` |
| Rest of the goal tube | hatch: 1 dp lines `0x57E6EEE6` every 5 dp at 104°, over white 3.5 % |
| `ActivityLevels`, heatmap | white 5 %, `#293E2E`, `#4C6E52`, `#7EA482`, `#B6DDB7` |
| Categories, in order | `#B1DBB3`, `#7EA482`, `#4C6E52`, `#CFDDCF`, everything else `#6A776B` |
| `GoalShares` | you `#B6DDB7`; others in turn `#7EA482`, `#4C6E52`, `#CFDDCF`; "N others" `#6A776B` |
| Podium, others | `#719073 → #456149 42 % → #223426`, ring `0x33BBDCBC`; you: the best-day tube |
| `LiveDot` / `LiveDotIdle` | `Accent` with a 4 dp ring `0x2EAAD6AE` / `Muted` |
| Avatar circles (145°), picked by the member's ID so they never change | `#E6F1E5→#AAD6AE` (always you), `#CADBC9→#80A081`, `#ACBCB1→#597264`, `#CBD5C4→#818F73`, `#B2C4B9→#6B746F`, `#CAD5CD→#738C7B` |

### 3.4 Light and surfaces

- **Page glow**: an ellipse of light in the top left corner, radii 150 % of the width and 70 % of the height, centred on
  the corner: `#405642 0 → #334334 24 % → 0xDB212C22 46 % → 0x80121E13 64 % → transparent 86 %`, over `Background`.
  Then the grain. It fills the whole window (behind the status bar) and stands still while the page scrolls.
- **Tinted card** (hero cards: Today, Focus time, group, profile): `Surface`, over it a gradient from the top
  `0x6B435A45 → 0x3D232E24 38 % → transparent 78 %`, a 1 dp light line on the top edge (`0xCCECF7EC` in the middle,
  fading out 16 % from each side) and a few specks in the top 56 dp (`specks` in `source/kit.mjs`).
- **Pale card** (Ready to focus, the journey): `#EEF6EE 0 → #E4EFE3 40 % → #B3CCB3 66 % → #7D9D7F`, 103° (the journey:
  150°, stops 0 / 34 / 70 / 100). At most one or two on a page: they are the thing to look at.
- **Sage button**: 100° `#9EC7A2 → #B1DBB3 58 % → #AAD6AE`, a white 45 % line on the top edge, glow `0x29AAD6AE`
  (blur 26, 8 down).
- **Round sage button** (Record, Start, Stop, the star): radial from 38–42 % height `#DBEFDB → #B3DBB5 48 % → #97C29C`.
- **Glass** on a page: `0x6B0C150D`, 1 dp ring `0x38C6DDC6`, inner shade black 28 % (blur 14, 6 down).
- **Glass over the camera**: `0x9E141C14`, 1 dp ring `0x3DE4F0E4`, a white 12 % line on the top edge.
- **Unselected tab**: `0x70060C07`, 1 dp ring white 6 %, inner shade black 34 % (blur 12, 5 down).
- **Bottom sheet**: `#202B21 → #131B14 at 150 dp → #101410 at 300 dp`, light line on top `0x4DE8F3E7`.
- **Dialog**: the same as a sheet, radius 32, 20 from the sides; the celebration adds a radial light at its top
  (`0x6B86AB89 → 0x33374B39 60 % → transparent`).
- **Break screen**: over the camera, radial `0xE6304031 → 0xF20D150D 72 % → 0xF70A0C0A`.
- **Resting screen**: pure `#000000`. Digits `Muted` in Regular, dot and bar `#7EA482` (the bar at 50 %).

## 4. Text

**Figtree** (Google Fonts, SIL Open Font License) replaces Inter in the app's own text. One variable file in
`res/font/figtree.ttf`, weights 400 / 500 / 600. The owner's OK covers this download; keep the licence text with the
other credits in About. **Inter stays** for the wordmark, templates, posts, stickers and recap cards.

All numbers use tabular figures (`fontFeatureSettings = "tnum"`), so timers and totals don't jiggle.

| Size / line | Tracking | Weight | Use | Today's names that move here |
|---|---|---|---|---|
| 86 / 92 | −3 | 500 (resting: 400) | Session timer | the timer on Record |
| 72 / 76 | −2.5 | 500 | Break timer | `BreakTimer`, `BreakTimerColon` (one text now, no digit boxes) |
| 56 / 60 | −1.8 | 500 | "64%" on Creating, "47" on the journey | new |
| 42 / 46 | −1.2 | 500 | First launch, sign-in | `OnboardingTitle`, `Hero` |
| 38 / 43 | −1 | 500 | Headline on Progress, big totals, "2026" | `HeroNumber` |
| 34 / 40 | −0.8 | 500 | Tab titles, "On a break", break choices | `ScreenTitle`, `BreakTitle`, `OptionTile` |
| 28 / 34 | −0.6 | 500 | Titles of pushed pages, dialog titles | pushed-page titles, `BadgeLarge` |
| 24 / 30 | −0.4 | 500 | Sheet titles, "69%", podium numbers (600) | `SheetTitle`, `MenuTitle`, `StudioSheetTitle` |
| 22 / 27 | −0.3 | 500 | Section titles, metric values, names (600) | `SectionTitle`, `MetricValue`, `StatValue`, `Name` |
| 20 / 25 | 0 | 600 | "New session", "Time-lapse studio" | `CameraTitle`, `StudioTitle` |
| 18 / 23 | 0 | 600 (or 500) | Card titles | `SectionTitleSmall` |
| 16 / 22 | 0 | 500 / 400 | Row titles, body text on open pages, text fields | `RowTitle`, `RowTitleSmall`, `RowName`, `ShareRowTitle`, `Input`, `BodyLarge`, `OnboardingBody` |
| 16 / 20 | 0 | 600 | Buttons | `Button` |
| 15 / 20 | 0 | 400 / 500 / 600 | Page subtitles, list values, tabs, small buttons | `Body`, `BodyTight`, `BodySmallStrong`, `Tab`, `TabUnselected`, `ButtonSmall`, `CameraLabel` |
| 14 / 19 | 0 | 400 / 500 / 600 | Notes beside a title, links, chips | `BodyMedium`, `BodySmall`, `BodySmallMedium`, `LinkSmall`, `Chip`, `ChipSelected`, `StepCounter` |
| 13 / 17 | 0 | 400 / 500 / 600 | Captions, metric labels, pills, chart letters | `Label…`, `Caption…`, `Axis` |
| 12 / 16 | 0 | 500 / 600 | Bottom bar, weekday letters, hours of the heatmap | `Nav`, `NavSelected`, `AxisMedium`, `AxisTall` |

Nothing smaller than 12. The spaced capitals (`Overline…`, "FOCUS TIME", "RECORDING") go away in the app: normal
sentence case instead. They stay inside the templates.

## 5. Shapes and spacing

| Radius | Use | Today's names |
|---|---|---|
| Pill | Buttons, tabs, chips, small pills, the bottom bar | `Button`, `ButtonLarge`, `Chip`, `Tab`, `Pill`, `StepDot` |
| 32 | Sheets (top corners), dialogs, the raised lower half of Progress | `Sheet`, `FormSheet`, `Menu` |
| 28 | The start card, the "Latest" clip, podium blocks | new |
| 24 | Cards, clips in the grid, break choices | `Card`, `HeroCard`, `ProfileCard`, `GroupCard`, `ClipCard` |
| 20 | Small tiles (metrics, sounds, timer numbers), text fields (56 tall) | `Input` |
| 16 | Icon tiles (44–46) | `IconTile` |
| 14 | Small photos in rows (46 × 54) | `Thumbnail` |
| 12 | Calendar days (36 tall) | `DayCell` |

- Page sides 20 (`ScreenHorizontal`), first launch and sign-in 24, inside cards 16–18, sheets 20.
- 10 between cards of one section, 28 above a section title, 10–12 below it.
- Buttons 52–56 tall, small ones 44–48. Round buttons 48 (44 on sheets, 56 on Record, 86–90 for Pause / Stop / Start).
- Touch areas stay at least 48, also where 44 is drawn (`MinTouchTarget`).

## 6. Shared parts (in `core/designsystem/component/stoic/`)

- **`StoicPage`** (new): background, glow, grain. Every page sits on it, so pages never paint a background.
- **`StoicNavBar`**: a floating glass pill, 66 tall, 16 from the sides, radius 33, padding 5. Fill `0xED2F3A2F → 0xF7141914`,
  1 dp ring white 13 %, light line on top white 24 %, shadow black 60 % (blur 36, 16 down). Icons 22, labels 12. Selected:
  a pill white 17 % → 7.5 % with a sage icon and label. Record: a 58 round sage button raised 25 above the bar, with a
  5 dp dark ring and a glow. Under the bar the page fades to `Background` (132 tall: 0 → 80 % at 44 % → 100 % at 78 %).
- **`Tube`** (new, in `FocusCharts.kt`, replaces `FocusBarChart`): week 36 wide, 156 tall, fully round; all time 44 wide;
  month 31 thin bars (radius 4, 3 apart, `0x13FFFFFF` behind). The fill sits 2 dp inside. Today: white SemiBold letter and
  a 4 dp sage dot under it. The picked day has a sage bubble (29 tall, pointer 6) with its time.
- **`GoalTube`** (new, replaces `StoicProgressBar`): 32 tall (goals and storage 14), a 4 dp sage tick after the fill, then the
  hatched rest. At 100 % only the full tube. Under 5 % the fill stays a circle.
- **`SegmentBar`** (new): rounds on Record, weekly streak. 7–9 tall, 5–6 apart.
- **`StoicCard(tinted, rim)`**, `PaleCard`: replace `HeroCard`, `ContentCard`, `SectionCard`.
- **`StoicButton`**: `Dark` and `Green` become **Sage** (one per page or sheet: the main thing to do), `Soft` and `Outline`
  become **Dark**. Over the camera: glass.
- **`SegmentedChips`**, `ChoiceChip`, `StoicToggle` (50 × 30, thumb 24), `StoicSheet`, `StoicDialog`, `StoicTextField`,
  `StoicStepper`, `StoicDatePickerDialog`, `PillBadge`, `CloseButton` (also for back, edit, settings): same behaviour,
  new clothes.
- **`TickRing`** (new): break countdown, 60 ticks (every fifth longer), 300 across, radii 126–144 / 148, 3.5 thick; the time
  that is left in sage, the rest `0x33E6EEE6`. It loses a tick every 1/60 of the break.
- **`ScoreRing`**: focus quality, 62 across, 6 thick. **`BadgeRing`**: 42, sage 10 % fill, 2 dp sage ring; not earned yet:
  white 15 % ring, `Muted` text.
- **`Podium`** (new): blocks 84 wide, up to 159 tall, second / first / third from left to right. Height = share of the first
  place, never under 96. You: the sage block, a sage ring round your picture, your time in sage.
- Icons: keep `StoicIcons`; the new ones are in `source/kit.mjs` (24 grid, stroke 1.6, round ends).
- Press feedback: `SoftPressIndication.OnDark`; on sage and the pale card `OnLight`.

## 7. Screens

`html/` has the exact layout. Notes on what is easy to miss:

| Screen | Files | Notes |
|---|---|---|
| Progress | `01`, `01b`–`01e` | Order: start card → Today → Focus time (range tabs, chart, three metrics) → Goals → Categories → When you focus best. Month adds the calendar, All time "Best day". The Sunday wrap card (C19) goes right under the start card, as a tinted card. |
| Record | `03`, `03b` | Swipe up still opens the options. The strip changes the stored timer at once. |
| In session | `03c`, `03d` | Camera problems and "Paused while you were away" keep their texts, in the line under the timer. |
| Breaks | `03e`, `03f` | "Take a break" is a bottom sheet now. Break complete: the same page, all ticks sage, "Resume whenever you're ready." and a sage "Resume recording". |
| Studio | `04`, `04a` | The newest clip is the big card and is not repeated in the grid. Clips that are being made, failed or have no video keep today's texts. |
| Creating | `04b` | The picture fills with colour from the bottom as the progress grows. |
| Time-lapse studio | `04c`, `04d` | Template carousel: **one** player in the middle, stills at the sides. Photo post and Sticker work the same way with their own shapes. |
| Share, new record | `04e`, `04f` | First row = the most likely choice, in sage. |
| Ranks | `02`, `02b` | Tap the group name for the group list; the invite code is shown there and sent by Invite. Order: news → group → board → nudge → group goal. |
| Profile | `05`, `05b` | No streak yet: seven empty tubes and today's text. No journey yet: the pale card says "Start a journey". Missing yesterday: the streak card offers the freeze. |
| Settings | `05c` | The pattern for every pushed page: round back button, title 28, cards 10 apart. Cards not drawn keep their place and texts. |
| Splash, first launch | `06`, `06b` | The splash is today's reveal with today's logo, on the glow. |

### New behaviour (small, all from data the app already has)

1. Progress: streak pill and picture (first letter of the Profile name, else a person icon) open Profile; the start card
   shows the stored timer and opens Record. It never starts recording by itself.
2. Focus chart: a full tube is the daily goal (more than the goal is also full); All time compares with the best month. Tapping
   a day shows its time in the bubble; at first the best day is picked.
3. Month: "Per active day" replaces the streak metric.
4. Record: buttons for close, switch camera and sound on the page itself. In session the rounds show as a bar.
5. Ranks: the podium needs three members with focus time this week. Otherwise only rows, as today.
6. Time-lapse studio: a small button next to Share saves the MP4 (or PNG) straight to the gallery.

### Not drawn: same parts, stills to the owner first

Sign-in, first launch pages 2–4 (use the tubes, the podium and a clip instead of new pictures), About, goal page, journey page,
Trophy case, Recaps and the Sunday wrap pages, the Do Not Disturb / Lock mode / notifications sheets, all dialogs, photo
post and sticker tabs, the sticker editor, banners, every empty, loading and error state, the widget, the time picker.

## 8. Watch out in the code

1. **Shared pictures must not change.** `data/timelapse/RecapPainter`, `StickerPainter` and `TemplatePainter` read `StoicColors`
   and `StoicCameraColors`. Before touching any token, copy the values they use into an object of their own (for example
   `ShareColors`) and prove that the pictures are byte-identical before and after
   (debug stills; for recap cards, Save PNG).
2. The **widget** (`feature/widget`) and the notification accent (`SystemAlertNotifier`, `WeeklyWrapWorker`) read the same
   tokens. Give them their own copies in M1 as well; restyle them in M8.
3. The logo reads `Primary` today, and `StoicType.wordmark` uses the shared `stoic()` helper. Pin both (`Logo` colour,
   `StoicInterFamily`) before the font and the colours change.
4. `MainActivity`: `SystemBarStyle.light` → `SystemBarStyle.dark(Color.TRANSPARENT)` for both bars. If a grey band shows
   behind the three system buttons, look at `window.isNavigationBarContrastEnforced`. The white-icon switches in
   `RecordScreen` and `SignInScreen` are then unnecessary.
5. `StoicTheme`: `lightColorScheme` → `darkColorScheme`, `LocalIndication` → `OnDark`.
6. XML: `app_background` → `#0A0C0A` (window and the Android 12 splash), `Theme.Keepup` (both `values` and `values-v31`)
   and `Theme.Stoic.TimePicker` → dark Material parents, `picker_*` colours. `icon_background` and `icon_symbol` stay.
7. The bottom bar floats **over** the page now: `TabScaffold` becomes a `Box`. The bar handles the system inset itself, never
   both (owner, 23 Dec): 8 above the system buttons, 16 from the edge when there are none. Tab pages leave
   106 + that distance free at the bottom (122 in the drawings). The banner host stays on top.
8. The page still scrolls below the status bar (owner, R7b), but the glow now shows behind it.
9. No live blur anywhere: glass is a see-through fill plus a ring, so it looks the same on Android 8–11.
10. Glows and inner shades: `Modifier.dropShadow` / `innerShadow` (already in the app's Compose version, and they
    work on every Android version Stoic supports).
    Draw the page glow, the grain and the specks once with `drawWithCache`, not on every frame.
11. CSS angles: 0° is up, 90° is right. For a box `w × h` the gradient line is `|w·sin a| + |h·cos a|` long, through the centre,
    in the direction `(sin a, −cos a)`. Ellipse gradients: a circular `radialGradient`, scaled.
12. The start card's picture is 188 wide at 390: use card width − 162, so it never covers the title on narrow phones.
13. The new screens are drawn 390 wide; the F62 is 384. Widths stretch (check 360 and 430), **heights are minimums**: with a large
    system font nothing may be cut off.

## 9. Movement

- Tubes fill from the bottom in about 600 ms, 40 ms apart, once per visit. Numbers don't count up.
- The selected tab and the bottom bar's highlight slide in about 250 ms.
- The live dot breathes (1.8 s). Buttons react with the press shade only.
- Nothing moves on the resting screen except the time. Respect Android's "Remove animations".

## 10. Building it

Best between C19 and Tier 2, so the friends' screens (S1–S8) are built in the new look from the start. One step at a time, with
the usual rules: build and tests pass, check on the F62, stop for the owner's "next", never commit.

| Step | What | Done when |
|---|---|---|
| M1 | Freeze the shared colours (8.1–8.3), then tokens, Figtree, theme, window, `StoicPage` and the shared parts. Layouts stay. | Exports byte-identical, logo unchanged, the whole app dark and readable |
| M2 | Bottom bar and Progress | 3-button and gesture navigation; empty week; real data |
| M3 | Ranks | Debug stills with 1, 2, 3 and 6 members |
| M4 | Record, options, session, resting screen, breaks | A real session with a Pomodoro round; dims after 5 s |
| M5 | Studio, Creating, Time-lapse studio, share, celebration, sticker editor | One clip saved from every tab |
| M6 | Profile, Settings, all pushed pages, dialogs, time picker | Every page opened once |
| M7 | First launch, sign-in, splash | Fresh start on the Android 9 emulator |
| M8 | Widget, notification accent, recap cards | Stills first |
| M9 | Movement, large font, narrow and wide phones, Android 9; delete unused tokens and parts | A full round on the F62 |

Checks for every step: text contrast at least 4.5 : 1 (large text 3 : 1), touch areas at least 48 dp, TalkBack names on all
icon-only buttons and one sentence for each chart, no colour written outside the token files.
