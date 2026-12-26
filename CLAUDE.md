# Keepup — project context for Claude

**Project folder (since 26 Dec 2026): `C:\Project Folder\Stoic`** (moved from `F:\Stoic` because drive F: is failing;
quote the path in commands: it has a space). Older notes below that mention F: describe that time.

"Strava for productivity": the user props their phone on a desk, starts a study
session, and the camera records it. The screen dims while recording to save
battery. Afterwards they get **credited study time** (only time actually captured
on camera counts), a playable recording, and (later) a shareable time-lapse.

- App name shown to users: **Keepup**. Package / applicationId / namespace: `com.ayan.keepup`.
  (Design-system code keeps the `Focus*` prefix: `FocusTheme`, `FocusColors`, `FocusType`.)
- The owner is learning Android: prefer clear, well-named code over clever code,
  and add short comments where Android lifecycle or CameraX behaviour is non-obvious.
- **Ask before adding any dependency not listed in "Tech stack" below.**
- **Do not commit; the user commits manually.** Never run `git commit`, `git push` or
  any other git command that changes history (enforced in `.claude/settings.json`).
- Work one plan step at a time. After each step, stop: say what changed, confirm the
  build passes, list exactly what to check on the phone, and wait for the user's "next".
- After every step: `./gradlew assembleDebug` and `./gradlew testDebugUnitTest`
  must pass; then tell the owner what to test manually on their real phone.

## Tech stack
- Kotlin, Jetpack Compose (Material 3), single activity, Navigation Compose
- MVVM + layered packages (ui / domain / data), Hilt for DI (KSP, not kapt)
- CameraX: Preview + VideoCapture with `Recorder`
- Media3 ExoPlayer for playback (segments played as a playlist)
- Media3 Transformer + Effect (1.11.1, approved for Phase 2) for the time-lapse and its overlays
- Jetpack Glance `glance-appwidget` (1.2.0, approved in the Phase 3 plan, added in A6) for the home-screen
  widget; it brings WorkManager in as its own dependency (Glance runs widget sessions on it)
- Firebase Crashlytics (BoM 35.3.0 → firebase-crashlytics 21.1.1) + the Google Services (4.6.0) and
  Crashlytics (3.0.8) Gradle plugins (approved for Part B step 12 on 23 Dec 2026); no Analytics, Sessions off
- Google sign-in (approved for Part C step 13 on 23 Dec 2026): firebase-auth (25.0.0 from the BoM),
  `androidx.credentials:credentials` + `credentials-play-services-auth` 1.6.0, `googleid` 1.2.1
- Session sync (approved for Part C step 14 on 23 Dec 2026): firebase-firestore (27.3.0 from the BoM),
  database `(default)` in asia-south1 (Mumbai)
- Notifications (approved for Part C step 16 on 24 Dec 2026): `androidx.work:work-runtime-ktx` 2.12.0 as a direct
  dependency (no hilt-work: the worker gets its objects through a Hilt EntryPoint)
- Rules tests (approved for Part C step 17 on 24 Dec 2026), development only, never in the app: `firestore-tests/`
  with npm `@firebase/rules-unit-testing` 6.0.0 + `firebase` 13.5.1, Node's built-in test runner
- Room (sessions, segments, events); DataStore for settings
- Coroutines + Flow
- Gradle version catalog (`gradle/libs.versions.toml`)
- minSdk 26; compile/target the latest stable SDK
- Latest stable, mutually compatible versions of everything

## Architecture
One `app` module for now, organised by package (may split into Gradle modules later):

```
com.ayan.keepup
├── core/
│   ├── designsystem/   theme, colours, type, shapes, shared components (cards, pill buttons)
│   └── util/           clock abstraction, storage checks, logging helpers
├── data/
│   ├── db/             Room database, entities, DAOs
│   └── repository/     SessionRepository, RecordingRepository (CameraX lives behind this)
├── domain/
│   ├── model/          plain Kotlin models (Session, Segment, SessionEvent, statuses)
│   └── usecase/        CreditCalculator, RecoverUnfinishedSessions, …
└── feature/
    ├── home/           today's credited time, start button, today's sessions
    ├── setup/          camera permission, preview, front/rear, timer mode, subject, Begin
    ├── recording/      dark dimmed screen, big timer, pause/resume/stop
    └── session/        summary: credited time, warnings, playback, note, save/discard
```

Rules:
- The UI only **observes state** (StateFlow) and sends intents; all recording logic
  lives in `SessionManager` / `RecordingRepository`, not in composables.
- `domain` is pure Kotlin (no Android imports) so it is unit-testable on the JVM.

## Recording engine (the most important part)
- Record in **segments** to app-specific storage: a new file every 5 minutes, and a
  new segment on every pause/resume. 720p by default (1080p as a choice since 26 Dec 2026, see "Video quality"). **No audio** (never request
  the microphone permission in this phase).
- Room entities:
  - `ProductivitySession(id, subject, startTime, endTime, status, interruptionReason, creditedSeconds, note)`
  - `RecordingSegment(id, sessionId, startElapsed, endElapsed, filePath, finalized, validDurationMs)`
  - `SessionEvent(sessionId, timestamp, type, reason)`
- Durations use `SystemClock.elapsedRealtime()`; wall-clock time only for display/history.
- App goes to background → pause capture, close the current segment, offer Resume
  on return. **No foreground service in this phase.**
- **Credited time** = sum of durations of finalized, valid segments, counted once
  (overlaps merged). Pauses never count. Exported clip length never matters.
- **Recovery on launch**: find unfinished sessions, check which segment files are
  playable, finalize with the recovered time, mark as interrupted, show on Home with
  a warning. No user confirmation needed for partial credit.
- Handle, log and show a friendly message for: permission revoked, camera
  unavailable / in use, CameraX recording errors, low storage (check before start;
  stop safely if it runs low during recording).
- Recording screen: after 5 s dim via `WindowManager.LayoutParams.screenBrightness`
  (~0.01f) **and** a dark UI; tap reveals controls temporarily; keep screen on
  (`FLAG_KEEP_SCREEN_ON`) while recording; restore previous brightness on leaving.
- Camera permission is requested on the Setup screen, **not** at app launch.

## Momentum look (owner approved 24 Dec 2026; one step at a time, wait for "next")
**Status (25 Dec 2026): M1–M6 done (M5 committed by the owner as d20a04c; M6's stills and step approved with "next"). M7 done (its stills and step approved with "next"). M8 done (its stills approved with "next"; recap cards kept as they are). M9 done (the 90% size and the step approved with "next"; M6–M9 committed by the owner as 329cdd3). Now: the light Momentum (`ui design/momentum/light/`, approved by the owner 25 Dec 2026; L1 done (committed by the owner as b03a817); the bottom bar fix done (the owner: "the bar is smooth now"); L2 done (phone check good, committed by the owner as 2493378; 0.6.0 (600) uploaded to App Distribution's "friends" the same day); L3 done (phone check good; L3 and the S1 screens committed by the owner as 599a3cd)), then Tier 2: S1 done (26 Dec; rules published by the owner, phone check good, committed by the owner as 59f2866). The new sign-in page (06c) done (phone check good, committed by the owner as 2c02ebb). S2 (friends' sessions) done (26 Dec; rules published by the owner, F62 check good, approved; committed by the owner as c34bcaa; version 0.7.0 (700) uploaded to App Distribution's "friends" the same day). S3 (kudos only; comments wait until block and report exist in S8) done (26 Dec; rules published by the owner, index and hosting deployed with the owner's OK, F62 check good, approved; committed and pushed by the owner as 66b0b89; giving and getting kudos with a real friend not tested yet). Now: video quality 720p / 1080p (the owner, 26 Dec; replaces redesign decision 5): stills and questions first, build only after the OK.**
The owner: "apply the new UI: the 'Momentum' look in Sage (#AAD6AE). I approve this design."
- **Source of truth for the UI: `ui design/momentum/`** (README.md, overview.jpg, pictures/, html/, assets/, source/).
  It replaces the Figma file and the old colours and tokens (the sections "UI designs", "Design tokens" and the
  redesign's Figma notes below are history). The HTML files are the source of truth (1 CSS px = 1 dp, font px = sp).
  Read the README completely before each step; look at the pictures and the HTML of the screens the step touches.
- The owner's rules:
  - The logo, the logo font (Inter) and the app icon never change.
  - Videos, photo posts, stickers and recap cards that people save or share look exactly as before (README section 8,
    points 1–3: their colours are frozen in `ShareColors.kt`). Prove it with the export check (below) in every step
    that could touch them.
  - All features and data stay. Only the look changes, plus the README's short "New behaviour" list (section 7).
  - Never put the designs' sample names, numbers or photos into the app.
  - Figtree and its licence from Google Fonts are approved. No other new dependency or permission without asking.
  - Screens that are not drawn: show the owner a still picture first and wait for the OK.
  - Never commit: the owner commits.
- Steps (README section 10), each with its own phone check and "next"; Tier 2 comes after M9:
  | Step | What | Check |
  |------|------|-------|
  | M1 | Freeze the shared colours, then tokens, Figtree, theme, window, `StoicPage` and the shared parts. Layouts stay. | Exports byte-identical, logo unchanged, the whole app dark and readable |
  | M2 | Bottom bar and Progress | 3-button and gesture navigation; empty week; real data |
  | M3 | Ranks | Debug stills with 1, 2, 3 and 6 members |
  | M4 | Record, options, session, resting screen, breaks | A real session with a Pomodoro round; dims after 5 s |
  | M5 | Studio, Creating, Time-lapse studio, share, celebration, sticker editor | One clip saved from every tab |
  | M6 | Profile, Settings, all pushed pages, dialogs, time picker | Every page opened once |
  | M7 | First launch, sign-in, splash | Fresh start on the Android 9 emulator |
  | M8 | Widget, notification accent, recap cards | Stills first |
  | M9 | Movement, large font, narrow and wide phones, Android 9; delete unused tokens and parts | A full round on the F62 |
- Export check (debug only): `adb shell am start -S -n com.ayan.keepup/.debug.ExportStillsActivity` draws all 103
  shared pictures (4 video templates, 4 photo posts, every sticker layout in both inks, every recap card of a week with
  a group, a month and a year, their totals stickers, the widget samples) from fixed sample data into
  `files/exportstills/` with `hashes.txt` (SHA-256 each); logcat `KeepupExportStills` "done: 103 pictures". Compare
  `hashes.txt` with the baseline made before M1: `C:\Users\ayank\stoic-db-backups\2026-12-24-M1-export-baseline\before.tar`
  (the whole `files/exportstills` folder; open it with `tar --force-local`). Delete `files/exportstills` on the phone
  afterwards (`run-as com.ayan.keepup rm -r files/exportstills`).
M1 (done 24 Dec 2026, approved with "next"):
- Frozen first (README 8.1–8.3): `theme/ShareColors.kt` = `ShareColors` (the old values `RecapPainter`,
  `StickerPainter` and `TemplatePainter` use; they import nothing else), `WidgetColors` (the widget keeps its light
  card until M8), `NotificationColors.Accent` #3E5846 (`SystemAlertNotifier`, `WeeklyWrapWorker`, until M8).
- Logo: `StoicColors.Logo` #F8F8F2 is the default of `StoicSymbol`/`StoicLogo`; `StoicType.wordmark(size)` is built
  straight in Inter (not through `stoic()`); the splash wordmark is pinned at 59.8 sp, line 65, spacing −2.6: unchanged.
- Font: `res/font/figtree.ttf` (variable, wght 300–900, has `tnum`; github google/fonts `ofl/figtree`, 62,712 bytes)
  + `licenses/fonts/OFL-Figtree.txt`. `StoicFigtreeFamily` (400–700); `stoic()` = Figtree with tabular numbers. About
  has a new "Font credits" card (Figtree by Erik Kennedy, Inter by Rasmus Andersson, SIL OFL 1.1, links to Google Fonts).
- Tokens: `StoicColors` = README section 3 (dark only: Background #0A0C0A, Surface #141714, Sheet #101410, Raised
  #202720, Ink #F3F9F3, Soft #C2C8C1, Muted #9CA39C, Accent #AAD6AE, AccentPale, OnPrimary #162319, OnPale, the
  see-through lines, charts, goal shares, badges, share tiles). Removed: FormSheet, MutedForm, Primary, PrimaryDark,
  Link, OnMasthead, StickerTrack, StickerBarSoft (163 uses renamed: FormSheet → Sheet, MutedForm → Soft,
  Primary/PrimaryDark/Link → Accent). `StoicSurfaces`: page glow, grain, tinted card, pale card, sage button, sheet
  ramp, tab, glass, nav pill. `StoicType` = README section 4 (new `PageTitle` 28; nothing below 12). `StoicShapes` /
  `StoicSpacing` = section 5 (pills, sheets/dialogs 32, cards 24, inputs 20; page sides 20, sign-in 24).
- Window and theme: `SystemBarStyle.dark` for both bars; `app_background` #0A0C0A; `Theme.Material.NoActionBar`
  parents (also values-v31); the time picker dark (`picker_*` in colors.xml, `Widget.Material.TimePicker`);
  `darkColorScheme` from the tokens; default press feedback `SoftPressIndication.OnDark`. The sign-in screen's and
  Record's light status-bar code is gone.
- `Modifier.stoicPage()` (`component/stoic/StoicPage.kt`): background, the radial glow from the top left, the grain
  tile (`drawable-nodpi/page_grain.png`, 320 px drawn as 160 dp, alpha 0.5). Used by the tab scaffold, pushed pages,
  splash, sign-in, onboarding, studio, recap, sticker editor and the showcase.
- `component/stoic/SurfaceModifiers.kt`: `stoicCard` (tinted: gradient, edge line and 12 specks), `paleCard`,
  `sageFill` (glow + top edge), `raisedFill`, `tabFill`, `sheetSurface` (sheets, dialogs, date picker, break menu,
  share sheet, celebration).
- Shared parts: `StoicButtonColor.Sage` (was Dark/Green) and `.Dark` (was Soft/Outline); SegmentedChips 46-dp pills;
  ChoiceChip; `PillBadgeColor.OnTint/Tint`; round close, stepper and back buttons; toggle 50×30 with a 24 thumb;
  text field 56 tall with an Accent ring when focused; nav bar selected pill (still full width: it floats in M2);
  BadgeRing earned / not earned; HeroCard tinted, ContentCard and SectionCard on `stoicCard`.
- Found on the phone: intro lines on the brightest part of the glow (Recaps, Trophy case, a recap page's subtitle) were
  Muted at 3.8:1; now Soft (≥5.7:1). Every other text colour is ≥5:1 on its background.
- Left for their steps: BreakTimer 64 and OptionTile sizes and `StoicCameraColors` (M4), the illustration styles
  (M7), the floating nav bar and Progress layout (M2), widget, notification accent and recap cards (M8). Every screen
  keeps its old layout until its step, so some text (now larger, in Figtree) may look tight until then.
- Checks: build + 414 unit tests. F62: export check 103 of 103 byte-identical after the token change and again on the
  final build, then `files/exportstills` deleted; splash, Progress, Ranks, Profile, Settings, About, Trophy case,
  Recaps, a week's wrap, the name dialog, the showcase; Studio only as a heavily blurred capture (thumbnails show the
  owner), deleted; Record opened and left without a crash (no screenshot: live camera).
M2 (done 24 Dec 2026, approved with "next"): the floating bottom bar and the Progress tab.
- Bar (`component/stoic/StoicNavBar.kt`): a glass pill 66 tall, 16 from the sides, padding 5, cells 2 | 72 | 2; selected
  item in the white pill with a top line (`NavSelectedEdge`), Accent icon + label; Record = a 58 dp round sage button
  (radial light at 42%, white ring, 5 dp dark halo, sage glow; inside, the owner's choice since 24 Dec: the kit's camera
  `StoicIcons.RecordCamera` 26 dp, line 2 dp, instead of the drawing's ring + dot) standing 20 dp above the glass, inside the
  bar's own box so it gets touches; the Record cell under it opens Record too (TalkBack reads the cell, the button is
  hidden from it). `rememberTabBarSpace()` = `TabBarSpace(bottom, pageSpace, fadeHeight)`: 8 dp above the system
  buttons, 16 dp from the edge without them; pages leave 106 + that free; the fade is 116 + that tall. Replaces B11's
  `union` inset rule (the bar still handles the inset itself).
- `navigation/TabScaffold.kt`: a Box: the page (full window, `LocalTabBarSpace` = the page space, also passed as
  padding), the fade (`StoicSurfaces.NavFade`), the bar, the banner host on top. `StoicTabPage` ends with
  `LocalTabBarSpace` (12 dp outside the scaffold), so Ranks, Studio and Profile end above the bar.
- Progress (`feature/progress`): `ProgressUi.kt` (the model, `ProgressPrefs` = daily goal, Profile name, stored timer;
  `ProductivitySummary.toUi(today, prefs)`, `todayUi`, `FocusHeatmap.toUi`), `ProgressTop.kt` (header: glass logo
  circle, streak pill `streakTitle` and `StoicAvatar` both open Profile; date line; headline with "momentum" in the
  Accent→AccentPale gradient; start card: pale card, `drawable-nodpi/progress_hourglass.webp` (from
  `ui design/momentum/assets/hourglass.png`, 34.7 kB, decoration) card width − 162 wide, the stored timer
  (`timerLine`: "Pomodoro · 4 × 25 min" / "Countdown · 1½ hours" / "Stopwatch · open-ended"), "Start a session" opens
  Record and never starts recording; the weekly wrap as a tinted card under it; Today with the pill, percent (keeps
  counting past 100) and `GoalTube`), `ProgressLower.kt` (the raised half: Focus time + dates, 44-dp tabs, the tinted
  card with total, change line (rise icon and Accent only when more; Soft otherwise), chart, `ChartKey`; 3 tiles;
  Month: Activity calendar + "15 of 19 days"; All time: Best day card; Goals with `GoalTube` 14 (GoalRowUi gained
  `done`/`target`); Focus by category: a bar of the first 4 categories + one rest segment (min 4% each) and a row per
  category; When you focus best: "Most focus on Fridays,\n7–9 pm" + heatmap). `ProductivityScreen.kt`: one scroll
  below the status bar; `TopThenLowerHalf` (a two-part Layout: the lower half is at least the screen's remaining height
  and grows past it; a `weight` squeezed it, found on the phone).
- Charts (`component/stoic/FocusCharts.kt`, replaces FocusBarChart/ActivityCells): `FocusTubes` (week 36 wide, all time
  44), `FocusMonthBars`, `GlassTube`, `GoalTube`, `ChartKey`, `MonthCalendar`, `FocusHeatmapGrid`. A full tube = the
  daily goal (week, month); all time = the best month; past empty days are empty glass, days to come and empty months
  dashed. The best one is picked at first (none without focus); a tap picks another (`rememberSaveable` per range),
  days to come can't be picked. Bubbles: week "6h 40m", month "Fri 18 · 6h 40m", all time "66h 08m".
- Texts (`ProductivityText.kt`): `todayLine`, `sinceText` ("Since September 14", year when not this year), `chartYears`
  (All time's header: "2026"), `bestDayDate`, `monthBubble`, `perActiveDay` (Month's third tile replaces the streak),
  `activeDaysOf`, `timerLine`, `weekdayPlural`, `dailyGoalKey`; `heatmapCaption` now "Most focus on Mondays, 5–7 pm".
  Removed: `chartTopHours`, `bestDayText`, `StoicProgressBar`, the old chart tokens. `SegmentedChips(height)`,
  `Modifier.glassFill`, `Modifier.dashedOutline`, icons `Flame`/`Rise`, Nav icons 22/1.6 (`navIcon`).
- Not drawn, shown to the owner as stills: the empty week and empty sections (real data on the F62), goal reached
  (117%, full tube), "19% less than last week", a name's letter, the wrap card, goal cards. Empty lines (Soft):
  "Set the hours you aim for…", "Nothing here yet. Record a session to see it.", "Record a few sessions to see the
  days and hours you focus most." Loading: the page stays empty for a moment.
- Debug: `adb shell am start -n com.ayan.keepup/.debug.ProgressStillActivity [--es range WEEK|MONTH|ALL_TIME]` draws
  Progress from made-up sessions (debug builds only; the app never shows them).
- Checks: build + 420 unit tests (new `ProgressUiTest` 5; ProductivityText/GoalText tests updated). Contrast: every
  new text pair ≥7:1 except the selected tab's Accent label, 7.4:1 where it sits (4.5 at the pill's very top). F62
  (3-button navigation, Android 13): bar 8 dp above the system buttons; Progress on real data (empty week: four empty
  tubes, three dashed; Month "Sun 13 · 2m" picked, day 8 tap → "Tue 8 · 0m", a future day ignored, calendar from
  Tuesday the 1st, "1 of 24 days", "Per active day 2m"; All time: December full, July–November dashed, "Since
  December 13", Best day); streak pill and picture → Profile; start card → Record (checked by its texts, no
  screenshot), Back → Progress; raised button's top edge → Record, Back → the tab it came from; Ranks, Profile and
  Studio (blurred capture only, deleted) end above the bar; export check 103 of 103 byte-identical, folder deleted.
  New tap points (px): bar cells y ≈ 2120 at x 153/343/540/736/926, the raised button (540, 2015–2080). Not tested:
  gesture navigation (the F62 stays on 3 buttons; the owner checks it).
M3 (done 24 Dec 2026, approved with "next"): Ranks (drawings 02, 02b).
- Order (README's screens table): news → group card → This week (podium + rows) → nudge → group goal → footer. Header
  34/40 + subtitle 4 dp under it (`ScreenHeader`, Studio too), tabs 18 dp below.
- Group card (tinted, rim): 46-dp tile (`StoicIcons.GroupTile`, `TintTile`), "Name ⌄" (`StoicIcons.Down`) over
  `groupLine` "6 members · Dec 21–27" (the whole block opens the group list), Raised Invite (`StoicButton(hug, sidePadding,
  contentColor = Accent)`); a line, then the live dot (8 dp + 4 dp `LiveDotRing`) "2 focusing now" (TalkBack adds the
  names) or the idle dot "Nobody focusing right now"; up to 4 faces two a row (avatar 38 with a sage ring, name, "2h 45m
  today"). The invite code moved into the group list dialog ("6 members · Invite code K7P 2QM" on each group).
- Board: `SectionHeading("This week")` + "Resets every Monday". **Podium** (`component/stoic/Podium.kt`, README 7.5) once
  three members have ≥1 min this week (`showsPodium`): second / first / third, blocks 84 wide, height = share of first ×
  159, never under 96 (`podiumBlockHeight`), radius 28; yours = the best-day tube + glow (`PodiumYouGlow`), a sage ring
  round your picture, time in Accent; others `PodiumOthers` + `PodiumRing` + `PodiumShade`. Rows card (62 tall,
  dividers): place "4" (`rankLabel` no longer pads), avatar 38, name 16/22, time Soft, chevron (`StoicIcons.RowNext`);
  your row: "You" SemiBold, time Accent, no chevron, not tappable. TalkBack: "Ben, 19h 50m this week. Place 4. Cheer or
  nudge" / "Ana, second place, 29h 05m this week".
- Nudge card (avatar 42, sage Nudge 44, before the goal). Group goal: `SectionHeading` + `HeadingLink("Change")`; tinted
  card: total 38/43 + "of 90h together" (baseline), a 32-tall bar of shares 3 dp apart (ends radius 16, inner 5) and the
  hatched rest (`drawHatch`, now internal), TalkBack "87 percent of the group goal" (`goalPercentText`); legend dots 9;
  line; "19h 15m to go · 4 days left" + "Set by Ana". Share colours: you `GoalShares[0]`, others the next three in turn,
  "N others" `GoalShareOthers`. No goal: the text + Dark "Set a goal". Footer "Tap a friend to cheer them on." (2+).
- Pictures: `StoicAvatar(initial, size, colors, ring)`: letter 40% of the size (`StoicType.avatarLetter`), ring 2 dp
  sitting 3 dp out with the page colour between; `avatarColors(uid, isMe)` = `AvatarYou` or one of the five
  `AvatarOthers` pairs by the ID's hash. Ranks' `Initial` (also the banner) draws it.
- Not drawn, restyled and shown as stills: news card (rim, avatar 42 + ring, close), message card, sign-in card (also
  the invite-waiting text), no-groups card, Global card (all tinted + rim with the tile), loading / offline lines (Body
  Soft), goal reached (shares fill the bar, "Goal reached together" Accent), no goal, nobody focusing, the member card
  (avatar by ID, live dot), goal dialog, group list. Signed out / no groups keep "Ranked by focus time. Resets every
  Monday." centred.
- Shared: `component/stoic/SectionHeading.kt` (`SectionHeading`, `HeadingNote`, `HeadingLink`; Progress's own
  heading moved here), `StoicType.RowTitleStrong` / `PodiumRank`, `StoicSurfaces.Podium*` / `AvatarRingGap`.
- Debug: `adb shell am start -S -n com.ayan.keepup/.debug.RanksStillActivity [--ei members 1|2|3|6] [--es show
  board|member|goal|groups|nogoal|reached|quiet|signedout|invite|nogroups|global|loading|failed|message]`: made-up
  people (Kim = you, Ana, Ben, Cleo, Dev, Eli; none from the drawings) run through the app's own board, goal, faces and
  nudge rules; dark bars and the floating bar.
- Checks: build + 424 unit tests (new `RanksBoardTest` 4: podium rule, block heights, board texts, picture colours;
  `rankLabel` test now "1"). Contrast: place numbers on the podium (large text) ≥3.8:1, every other new pair ≥7:1, the
  letters on pictures 5.2:1 at their centre. Touch: every new target ≥48 dp (uiautomator; the bar cells read smaller
  there only because Compose cuts the parts the raised button covers). F62: real data = signed in, no groups (the
  no-groups card), Global; stills 1 member (rows only, "Set by you", no footer), 2 (rows only, Ana focusing), 3 (podium,
  you second, nudge), 6 (podium, you third, rows 4–6, "1 other"), and every state above; export check 103 of 103
  byte-identical, `files/exportstills` deleted. Stills: scratchpad `m3-members-sheet.png`, `m3-sheet-a.png`,
  `m3-sheet-b.png` (may be cleared).
M4 (done 24 Dec 2026, approved with "next" on 25 Dec): Record, options, in session, resting screen, breaks (drawings 03–03f).
- Ready (`RecordUi.kt`): `ReadyShade`; top row = round glass Close (leaves Record) · "New session" + "Rear camera · 720p" ·
  round glass Switch camera (only with two cameras; the camera label is no longer a button); `ViewfinderCorners` 74 dp
  under the top row (≤318 tall, never into the controls); a glass strip with Stopwatch / Countdown / Pomodoro
  (`SegmentedChips(onCamera)`: 2 dp apart, unselected without a fill) that changes the stored timer at once
  (`selectTimer`); the timer line (`timerSummary`: "25 min focus · 5 min rest · 4 rounds", "1½ hours of focus · ends by
  itself", "Open-ended · stop when you feel done") with a down mark opens the options; side buttons the stored sound
  (its icon sage unless Silence, label its name, opens the options as in the drawing's link) and Options; `StartButton`
  (90 white ring, 74 sage radial, glow). Swipe up still opens the options.
- In session: `SessionShade`; `LivePill` (36, glass, sage dot; grey when paused or saving), the timer 86/92
  (`StoicType.SessionTimer`), the line (problems, "Paused while you were away" etc. unchanged, 16/22 OnCamera),
  Pomodoro's rounds as a `SegmentBar` 214 wide (`RecordHeading.rounds` = `RoundsBar(count, done, part)`: rounds done,
  then the share of the current one; full after all rounds; at a break the finished round is full); the sound pill
  (glass, "Rain sounds" / "Sound off", TalkBack "Rain sounds, turn off"), Pause (86 glass; Resume with a play mark when
  paused) and Stop (86 sage radial + glow, dark 29 dp square), "^ Options".
- Resting screen (replaces the old near-black overlay with pill + timer): pure black, "Recording" 14/19 Muted with an
  8 dp `RestingAccent` dot (grey when not recording), the time 86/92 Regular Muted (`RestingTimer`), the rounds bar 4 tall
  at 50%; on a break "On a break" + the break's time. TalkBack: "Recording, 37 minutes 24 seconds. Tap to wake"
  (`spokenClock`; its tap wakes the screen through `RecordActions.onWake`). Dimming rules unchanged (5 s, 0.01).
- Take a break: a bottom sheet now (`BreakSheet`, scrim `ScrimCamera`): "Take a break" + "Choose how long to pause
  recording." (`StoicSheet(subtitle)`), three `OptionTile`s (112 tall, "5" 34/40 + " min", arrow circle; the last
  length taken is sage with the glow). The old floating menu with its pointer is gone.
- Break page (`BreakPage`): the radial `BreakShade` (an ellipse 90% × 60% round 42% down), "On a break" + the line,
  `TickRing` (`RoundParts.kt`: 60 ticks from the top clockwise, radii 126–144/148, 3.5 dp; `BreakScreen.Countdown.ticksLeft`
  = the share of the break left × 60, rounded up, so a tick goes grey after each 1/60), "04:32" 72/76 (`BreakTimer`, one
  text, no digit boxes) + "of 5 min" (the picked length comes from `lastBreakMinutes`; Pomodoro's from the plan), "Stretch,
  drink some water, look far away.", glass "Resume now" / "Keep going" (long break). Break complete: the same page, every
  tick sage, "00:00", "Resume whenever you're ready.", sage "Resume recording".
- Options sheet (`RecordPreferences.kt`): Timer (tabs 44 + `timerSteppers`: Pomodoro Focus / Rest / Rounds tiles 74
  tall, "25" + "min", up-down mark, TalkBack "Focus: 25 min. Tap to change", a tap steps the value as before; Countdown one
  "Length" tile across the row; Stopwatch "Open-ended. Stop when you feel done."; hidden in session), Sound (four tiles 82
  tall, the chosen one sage 13% + a 1.5 dp Accent ring), a card with the three rows (`PreferenceRow(icon)`: moon, padlock,
  dim; 66 tall; 13/17 Muted detail; 8 dp before the switch so "Silence notifications while recording" fits one line on
  384 dp), Done. `StoicToggle` reserves only its drawn 50 dp when the row handles the tap (Settings' rows too, 3.5 dp).
- Not drawn, restyled (stills): Countdown / Stopwatch strip and steppers, the options in session and on Android 9, a
  Stopwatch / Countdown session (no sound = no pill), paused, away, camera problem, sound off, saving, resting on a break,
  Pomodoro short / long break, Do Not Disturb sheet (also pinned), Lock mode sheet, the camera permission and low-storage
  notices (Background, BodyLarge Ink, Sage + Dark buttons).
- Shared: `CameraControls.kt` rewritten (`CameraScrim(brush)`, `Modifier.cameraGlass`, `CameraRoundButton`,
  `CameraSideButton`, `StartButton`, `PauseButton`, `StopButton`, `LivePill`, `SoundPill`, `OptionsLink`,
  `ViewfinderCorners`; the old Start/Pause/Stop/RecordingPill/SwipeUpHint are gone); `RoundParts.kt` (`SegmentBar`,
  `TickRing`); kit icons through `StoicIcons.kit(KitIcon, size, stroke)` (paths copied from `kit.mjs`: Close, Flip,
  Sliders, Rain, Silence, LoFi, Cafe, Pause, Up, Down, Arrow, Moon, Padlock, Dim, UpDown); `StoicCameraColors` = Momentum's
  (glass, shades, corners, ring and glows, segment, break shade, ticks, resting) plus Frame / Text / PauseFill /
  TemplateBase / TemplateCaps that Studio still reads until M5; `StoicType.SessionTimer`, `RestingTimer`, `TimerLine`,
  `BreakTimer` 72/76, `OptionTile` 34/40; `StoicSheet` close 44 dp.
- Debug: `adb shell am start -S -n com.ayan.keepup/.debug.RecordStillActivity --es show <state>` draws Record over a plain
  placeholder (no camera): ready, readycountdown, readystopwatch, prefs, prefscountdown, prefsstopwatch, prefssession,
  prefsold, session, stopwatch, countdown, paused, away, problem, soundoff, saving, resting, restingbreak, breaksheet,
  break, shortbreak, longbreak, complete, dnd, dndpinned, lock, permission, lowstorage.
- Checks: build + 427 unit tests (`TimerDetailTest` for the strip line and steppers, `BreakScreenTest` ticks and lengths,
  `RecordHeadingTest` rounds bar and spoken time). Contrast: every new text pair ≥7:1 on known backgrounds (text over the
  live camera sits on the drawn shades). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-24-before-M4\app-data.tar`),
  checked by on-screen texts, window brightness and touch bounds only (no Record screenshots): Close and Switch camera
  48 dp, side buttons 56 dp; Switch camera → "Rear camera · 720p"; the strip → Countdown "3 hours of focus · ends by
  itself" → Pomodoro again; swipe up, the timer line and the sound button each open the options, Done closes; Start →
  "Recording", "Round 1 of 2 · 1 min left"; untouched 5 s → `sbrt=0.01` + "Recording, 13 seconds. Tap to wake"; a tap
  wakes it; Pause → the sheet (5 / 10 / 15 minutes) → its close; the round ended by itself → "On a break", "Recording is
  paused. Round 2 starts by itself.", "00:30", "of 1 min", "Resume now"; the break dimmed ("On a break, 14 seconds. Tap
  to wake"); round 2 began by itself; a tap on the dimmed screen only wakes it (Stop needed a second tap, as designed);
  Stop → the record celebration → studio → Discard session; Record's Close → Progress. Afterwards: settings file
  byte-identical (restored: camera lens and timer taps), every table identical (only `sqlite_sequence` moved), the same
  thumbnails and time-lapses, no recordings left; export check 103 of 103 byte-identical, `files/exportstills` deleted.
  Stills (scratchpad, may be cleared): `m4-cmp1.png`, `m4-cmp2.png` (drawings beside the phone), `m4-sheet-a.png` … `-d.png`.
M5 (done 25 Dec 2026, approved, committed as d20a04c): Studio, Creating, Time-lapse studio, share, celebration, sticker editor (drawings 04–04f).
- Studio tab (`StudioGrid.kt`): `studioPage(sections)` (`StudioText.kt`) takes the newest clip out as the Latest card and
  leaves it out of the grid (empty sections dropped; the captions still count every session). Latest: 300 tall, radius 28,
  photo at 50% / 58% (`SessionPhoto(alignment)`), `LatestShade` + `PictureRing`, "Latest" sage pill, clip pill 32, the 64 dp
  `PlayMark` (`StudioParts.kt`), title + "Dec 22 · Study", time 28/34 Accent. Sections: `SectionHeading` + `HeadingNote`;
  grid 2 columns, gaps 20 / 10; `ClipCard`: photo 206 tall, radius 24, `ClipShade`, `ClipRing`, length pill 28 (`PillSmall`),
  time 24/30 (`ClipTime`), title 16/22 SemiBold, date 13/17 Muted. Not ready: `MakingVeil` + `ClipStatus` (Making = "Making…
  N%" + an 8 dp bar, as drawn; Not made / Failed / No video keep today's texts; the second line is Ink, as Soft falls to
  3.3:1 over a bright photo). Empty: ContentCard "No time-lapses yet".
- Time-lapse studio (`TimelapseStudioScreen.kt`, `StudioParts.kt`): `StudioHead` (round glass back 48, "Time-lapse studio"
  + subtitle, clip pill 32); tabs 44; `TemplateCarousel` (372 tall; the middle 206×366 for video, 256×320 for post and
  sticker, 2 dp Accent ring + 7 dp `TemplateRing` + `PlayerShadow`; side stills at 168/206 scale and
  `CAROUSEL_SIDE_ALPHA` 0.42, tucked 2 dp under the middle, left = previous, right = next, going round
  (`carouselNeighbour`); 48 dp swipe; TalkBack "Previous" / "Next" actions, the sides hidden from it; only the middle one
  plays (`TemplatePreview`); the sides are `TemplateStill` / `PostPicture` / `StickerStage`). Under it: 4 equal
  `ChoiceChip(fillWidth)` (Video, Post); Sticker: the layout chips + "Ink" + Light / Dark ink. `StatsCard` (3 columns with
  lines, "Pause" for one: `pausesLabel`), `QualityCard` (`ScoreRing` 62, `scoreFraction`), `MilestonesCard` (not drawn: 66
  dp rows, badge in a sage ring, a star for a record, "Sticker"), `TitleNoteCard` (66 dp rows), the warning in a card,
  "Category" 18/23 + chips, "Discard session" 48 tall. Fixed bottom (`StudioActions`): a fade to the background over 58 dp,
  the share line, "Share video" / "Share post" / "Add to a photo or video" (sage 56) and a **round 56 dp Save button**
  (README "New behaviour" 6; TalkBack "Save MP4 / PNG / sticker PNG to your gallery"; the same `viewModel.save()` as the
  sheet's Save row). The "MP4 · 9:16 vertical" caption is gone. The page scrolls below the status bar.
- Creating (04b): `CreatingPage` (head without the pill) + `CreatingTimelapse(…, thumbnailPath, footer)`: picture at most
  206×366 (shrinks on short screens), dim above the part made (`CreatingDim` = saturation 0.7 × brightness 0.42), full
  colour below, a 3 dp Accent line with `CreatingLineGlow`; "57%" 56/60 (`BigPercent`), title, line; the note at the
  bottom with Discard under it. Failed / No video: the same page, no percent, "Try again" / "Done".
- Share sheet (04e): `Destination(title, description, KitIcon, target)`; 68 dp rows with dividers, 44 dp tiles (the first
  sage, the others `ShareTile`), chevron, close 44. Recap's card list uses it too (ShareInstagram*/WhatsApp*/Neutral* gone).
- Celebration (04f): `Modifier.celebrationSurface` (radial light over `CelebrationBase`, edge, specks, rim) +
  `CelebrationShadow`; 104 dp `roundSage` disc with a 9 dp `StarHalo` and `StarGlow`, a filled star for a record or the
  badge for a milestone; "New record" / "Milestone" (`StatusStrong` Accent), title 28/34, detail Soft; further cards as rows;
  "Make a sticker" (sage 54) over "Nice" (dark 54).
- Sticker editor (not drawn): `StudioHead` "Add your sticker" / "Over your own photo or video" (back closes it), Story /
  Post 44, frame radius 24 with `PictureRing`, hint Muted, Dark buttons 48 (the long one 1.3× wider), Share sage 56.
- Shared: `RoundIconButton`, `ScoreRing`, `ChoiceChip(fillWidth)` (48 dp touch, 44 drawn, ring `ChipRing`), `kitFilled(KitFill
  .Play/.Star)`, kit icons Back, Next, Share, More, Download, Camera, Clip, Chat, Photo, Plus; `SessionPhoto(alignment,
  colorFilter)`; `roundSage` is public in `SurfaceModifiers.kt`. Tokens: StoicColors ClipShade, LatestShade, ClipRing,
  PictureRing, ClipPill, PlayFill, PlayRing, MakingVeil, MakingTrack, ChipRing, ScoreTrack, ShareTile; StoicSurfaces
  PlayerShadow, CAROUSEL_SIDE_ALPHA, CREATING_BRIGHTNESS/SATURATION, CreatingLineGlow, PictureShadow, Celebration*, StarHalo,
  StarGlow; type BigPercent, ClipTime, PillSmall, StatusStrong. Removed: `StoicCameraColors` Frame / Text / PauseFill /
  TemplateBase / TemplateCaps, `TemplateTile`, the old share tile tokens.
- Debug: `adb shell am start -S -n com.ayan.keepup/.debug.StudioStillActivity --es show <state>` (grid, latestmaking, empty,
  creating, creatingstart, failed, novideo, video, post, sticker, stickerdark, saving, saved, warning, milestones, share,
  sharepost, celebration, milestone, twocards, editor, editorpost, editorempty): made-up sessions, pictures drawn from the
  tokens into `cache/studiostill` (delete it afterwards); the player gets a missing file, so it keeps the picture.
- Checks: build + 431 unit tests (4 new in `StudioTextTest`: `studioPage` twice, `carouselNeighbour`, `pausesLabel` /
  `scoreFraction`). Touch: every target ≥48 dp (uiautomator cuts the window at 2173 px, so the bottom row reads short
  there). Contrast: new text pairs ≥5:1 on known backgrounds; text over photos sits on the drawn shades (worst case, a
  white photo: pills 6.2:1, clip status lines 5.3:1). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-25-before-M5\app-data.tar`),
  checked by texts only on Record and the real studio: front → rear camera; a 1 m 17 s Pomodoro session (round 1, break,
  Resume now, Stop) → "New record · Longest session yet" → Nice → studio "15s clip"; swipe Halo → Film (chip and preview);
  Save MP4 (round button) → `Movies/Stoic/stoic_20261225_0139.mp4` 720×1280, 15.0 s, 8.0 MB; Photo post → Save PNG →
  1080×1350, 1.76 MB; Sticker → Save sticker PNG → `… (1).png` 1080×964, 121 kB; share sheet and editor opened and closed;
  Discard. The three files deleted from MediaStore by ID (folders empty again); every table identical (only
  `sqlite_sequence` moved); settings restored byte-identical; same thumbnails and time-lapses; no recordings left; real
  Studio tab: Latest = the newest, "Earlier · 5 sessions" with the other 4. Export check 103 of 103 byte-identical,
  `files/exportstills` deleted. Seen, not changed: the record line "1m · up from 1m" (old rounding in the record text).
  Stills (scratchpad, may be cleared): `m5/m5-drawn-sheet.png`, `m5/m5-notdrawn-a.png`, `m5/m5-notdrawn-b.png`.
M6 (done 25 Dec 2026; the stills and the nine not-drawn choices approved with "next"): Profile, Settings, every pushed page, dialogs, the
time picker (drawings 05, 05c; the pushed pages follow Settings' pattern, README 6). The owner had to leave mid-step ("complete
the project as much as possible"), so the not-drawn stills waited for the OK (given with "next") in `C:\Users\ayank\stoic-db-backups\2026-12-25-M6-stills\`
(`m6-1-profile.png` … `m6-5-dialogs.png`, labelled).
- Profile (`ProfileScreen.kt`, `ProfileContent(ui, groups, ProfileActions)`): "Profile" 34/40 + round glass gear; tinted card with
  `StoicAvatar` 62 (letter, or a person icon with no name: `profileInitial`), name 22/27, the note (2 lines) and a 48 dp pencil
  ("Edit profile" / "Add your name"), then Focused / Sessions / Active days between lines; two boxes 184 tall: the streak box
  (7 glass tubes, the days of the current streak lit, "N of 7 days") and the pale journey box ("Day 47" `BigNumber` 56/60,
  "of {name}", the countdown; no journey: a flag + "Start a journey"); the weekly card (title + "3 / 3" pill, line,
  `SegmentBar` of the target, the freeze line split in two by `freezeStatusLines`, or the freeze offer with a Sage "Use streak
  freeze"); two boxes 136 tall: Trophy case (earned badges newest first then the rest, 3, or 6 when alone, `trophyLine`) and the
  recap box (`profileRecapBox`: the fresh week, this year's Year in Focus, else the newest month "Dec / December so far"; hidden
  without a recap, the trophy box takes the row); "Recent sessions" + View all, rows in one card (`SessionRow` with the photo,
  no chevron); "Study groups" `LinkCard` with the group tile (not member faces: no extra reads). `ProfileUi`: `streakDays`,
  `journey: JourneyBoxUi?`, `recapBox: RecapBoxUi?`, `weeklyDone/Target`, `freezeStatus` pair.
- Settings: Account = tinted card: `AccountRow` (avatar 48, name, email, Dark "Sign out" 44), under it the sync line with a sage
  dot (it can be long), the privacy text, Delete account; signed out: heading + Dark "Sign in". Choices in the shared
  `ChoiceGrid` (46 dp pills, sage selected; daily goal / weekly streak 3 a row, full recordings 2). Storage: "Storage" + "3.4 GB
  used", a `GoalTube` 14 tall = Stoic's files / (files + free) (`storageShare`), four rows (the "Stoic in total" row went into the
  header), Dark "Clean up now" with Accent text. Cards: `SectionCard` = `stoicCard` (tinted for the account), headings 18/23.
  About's link: "Version, privacy and credits".
- Pushed pages: `StoicPushedPage` = round glass back 48 + title 28/34 (heading), 18 dp, cards 10 apart. About: tinted top card
  (logo unchanged, description, version pill), link rows 64 tall. Goal page: tinted hero with the stepper (round glass − / +,
  kit icons, also Ranks' goal dialog), a `GoalTube` of the time so far, pace line; sentence-case label ("All focus · this
  week"); Sage Save 56. Journey page: the pale journey card as hero ("Today · day", 56/60, "of {name}"); name placeholder now
  "e.g. Exam prep" (the old "JEE prep" is in the drawings). Trophy case: `SectionHeading` "Badges" + "N of 8", rings with Ink
  text, records rows 62 tall. Recaps: the week and the year as tinted cards with a go circle (the year in sage 38/43 with the
  recap glow, like Profile's box), lists in one card each. Recap page: Share 56, `SectionHeading` "Totals sticker", the two
  sticker buttons Dark (one sage button a page), card previews radius 20 with `PictureRing` (the cards themselves unchanged).
- Dialogs: `StoicDialogFrame` (20 from the sides, the page dimmed 66%: `DIALOG_DIM`) + `StoicDialogSurface` (sheet surface, radius
  32, padding 24/20); titles 28/34. Used by the confirm, text input and date picker dialogs (month arrows = round glass buttons,
  day cells 44 tall) and Ranks' member card, goal dialog and group list. Time picker (`Theme.Stoic.TimePicker`): window =
  `drawable/picker_dialog_background` (sheet colour, radius 32, 20 dp inset, edge `picker_edge`), dim 0.66, clock numbers
  `picker_soft` (Soft). A private button-bar style can't be used (aapt refuses it): Cancel / OK take the sage accent.
- Shared: `ChoiceGrid`, `GoCircle`, `LinkCard` (80 tall, 44 dp icon tile, go circle), `SessionRow(leading)` (76 tall, 46×54 tile),
  `SectionCard(tinted)`, `BadgeRing` (ring 2, Ink text); kit icons Minus, Gear, Pencil, Freeze, Flag, Trophy, Calendar, Clock, Bell,
  Target, Book; tokens `ChoiceFill`, `ChoiceRing`, `StreakTubeOff`, `SegmentOff`, `StoicSurfaces.JourneyCard/JourneyCardRing/
  StreakTube/StreakTubeGlow/RecapGlow`; type `BigNumber` 56/60, `BadgeSmall` 12/16.
- Not drawn, made as stills (waiting for the OK): Profile with no name / no streak / no journey / no recap, the freeze offer, an
  exam date passed, the month recap box; Settings signed out and the sync line; About; Goal (new, edit); Journey (running, new);
  Trophy case; Recaps; a recap page; the dialogs (name, delete account, date, group goal, time picker, member card, group list).
- Debug: `adb shell am start -S -n com.ayan.keepup/.debug.PagesStillActivity --es show <state>`: profile, profileempty,
  profilefreeze, profileover, settings, settingsout, about, goal, goaledit, journey, journeynew, trophies, recaps, name, confirm,
  date, groupgoal, timepicker (a made-up person, Kim; no names or numbers from the drawings).
- Checks: build + 435 unit tests (new: `freezeStatusLines`, `profileRecapBox`, `trophyLine` in `ProfileTextTest`; `storageShare` in
  `SettingsTextTest`). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-25-before-M6\app-data.tar`), real data, by texts only
  (Profile's real thumbnails may show the owner: no screenshots of it): Profile → Trophy case, Recaps → Year in Focus and December
  recaps, Start a journey → its date picker (Cancel) → Back, Add your name (Cancel), Settings → Delete account → "Keep it" (nothing
  deleted, still signed in), quiet hours From → the time picker (Cancel: still 10 pm–7 am), About, Progress → + Add goal → New
  goal → Back. Every tappable part ≥48 dp on Profile, Settings, About, Trophy case, Recaps and a recap. Settings file and every
  table identical to the backup, same thumbnails and time-lapses. Export check 103 of 103 byte-identical, `files/exportstills`
  deleted. Not opened on real data: Ranks' dialogs (the owner is in no group) and "Your goal" (no goals): stills only.
  Lesson: Back on Progress closes Stoic; the guard stopped the taps meant for the home screen. `phone.sh`'s dump now deletes the
  old `/sdcard/ui.xml` first (a failed dump read a stale screen).
M7 (done 25 Dec 2026; the stills and the step approved with "next"): splash, first launch, sign-in
(drawings 06, 06b). Stills: `C:\Users\ayank\stoic-db-backups\2026-12-25-M7-stills\` (`m7-1-first-launch.png`,
`m7-2-sign-in.png`, `m7-3-android9-fresh-start.png`).
- Page light: `Modifier.stoicPage(glow: PageGlow = Corner)`; `PageGlow` = Corner (every page, 150% × 70% at the top left),
  FirstLaunch (06b: 120% × 60% at the top left, `StoicSurfaces.FirstLaunchGlow`), Centre (06: 110% × 62% round the middle,
  `SplashGlow`). The splash only changed its background to Centre: symbol, wordmark (Inter 59.8/65, −2.6) and the reveal
  are untouched (README 7: "today's reveal with today's logo, on the glow"; measured within a few colour steps of 06).
- First launch (`OnboardingScreen.kt`, `OnboardingContent(onDone, firstPage)`): FirstLaunch glow; header 16 under the status
  bar, 24 sides: the logo (`StoicLogoSize.Onboarding`, unchanged) and "1 of 4" (StepCounter, Soft); the picture box 16 below
  (400 tall, shrinks to ≥300 on short screens) with the sage light (`FirstLaunchLight`, 52% × 46%); label 16/22 SemiBold
  Accent in sentence case ("Recording"), title 42/46, body 16/22 Soft; the page scrolls on short screens / large fonts;
  `StepDots(currentWidth = 26, height = 7)` (TalkBack "Page 1 of 4"), Skip (Dark, 104 × 56) + Next / "Get started" (Sage,
  56, kit arrow `KitIcon.Forward` 20/2.28), 10 apart, bottom max(28, nav bar + 12). Pictures (decoration, hidden from TalkBack):
  1 = `progress_hourglass.webp` as drawn; not drawn (README 7: "use the tubes, the podium and a clip"): 2 = the studio's
  carousel in small (Halo in the middle with the 2 + 5 dp rings and `PlayerShadow`, Film / Flip at 0.82 scale and
  `CAROUSEL_SIDE_ALPHA`), each drawn by the export's own `TemplateOverlay` over a made-up evening desk
  (`FirstLaunchScene` + `FirstLaunchLamp`) and a made-up session ("Evening Study", 2h 05m, Nov 14); 3 = `Podium` with
  made-up Ana (1st), You (2nd, the person icon: `PodiumPlace.initial` may now be null) and Ben (3rd) (Maya and Leo, R9's
  names, are in the Momentum Ranks drawings, so not used); 4 = a tinted card "Focus time · 24h 50m" with `FocusTubes` of a
  made-up week, Friday best and picked. Skip / Get started / Back as before (sign-in after it when the build can sign in).
- Sign-in (`SignInScreen.kt`, not drawn): FirstLaunch glow; first launch's header (logo, 16 under the status bar), then a
  sage label "Optional" (`SIGN_IN_LABEL`) over "Study together" 42/46 (heading), ≥190 tall; the sheet = `sheetSurface`
  (radius 32, the bottom sheets' light), 24 sides: intro 16/22 Soft, the three `SheetPoint`s 14 apart, the problem line
  (Ink, centred), Sage "Continue with Google" 56 with the G disc, Dark "Continue without an account" 56, "Privacy policy"
  (48 dp touch). Texts unchanged otherwise. `SignInContent` is internal (the debug still uses it).
- Removed (unused now): `StoicColors.Illustration*` / `Story*`, `StoicType.OverlineWide` / `Illustration*`,
  `StoicShapes.Illustration*`, `StoicIcons.Arrow/Crop/VideoCamera/Play/ShareSmall` (the old Figma onboarding drawings).
- Debug: `adb shell am start -S -n com.ayan.keepup/.debug.FirstLaunchStillActivity --es show <state> [--ei page 0..3]`:
  splash, pages, signin, signinproblem, signinbusy, signinoff.
- Checks: build + 435 unit tests (no new text logic). Contrast on the F62 stills: every new pair ≥6.4:1 (the lowest:
  "Optional" Accent on the brightest glow). Touch: Skip 104 × 56, Next 56 tall, sign-in buttons 56, Privacy policy 48.
  Android 9 emulator (`stoic_api28`, `-memory 1536`; app data backed up to
  `C:\Users\ayank\stoic-db-backups\2026-12-25-before-M7-emulator\app-data.tar`, then `pm clear`): fresh start → splash →
  "1 of 4" … "4 of 4" (Next) → Get started → sign-in → Back → "4 of 4" → Get started → sign-in → Continue with Google (no
  Google account and Play services crashing on that emulator → "Couldn't sign in…", the old mapping) → Continue without an
  account → Progress; relaunch → Progress (first launch not shown again; 0.99 s); no crash. Restored: all 36 files
  identical to the backup (`tar xf` from a pipe fails on Android 9's toybox: copy the tar to `/data/local/tmp`, unpack it
  with `run-as … tar xf <file>`, delete the copy), CAMERA + WRITE_EXTERNAL_STORAGE granted back (`pm clear` revokes them);
  emulator shut down. F62: stills only (debug activity), export check 103 of 103 byte-identical, `files/exportstills`
  deleted.
M8 (done 25 Dec 2026; the stills approved with "next", the owner: "keep the recap cards as today"): widget, notification accent, recap cards.
Stills: `C:\Users\ayank\stoic-db-backups\2026-12-25-M8-stills\` (`m8-1-widget.png` before / after on dark and light
wallpapers + live + picker preview, `m8-2-notification.png`, `m8-3-recap-week|month|year.png` today vs the proposal).
- Frozen colours: `WidgetColors` and `NotificationColors` left `ShareColors.kt` for `theme/WidgetColors.kt` (they are not
  shared pictures). `ShareColors` itself is unchanged.
- Widget (`feature/widget/StoicWidget.kt`, not drawn): dark card = `drawable/widget_card.xml` (Surface #141714, radius 24, the
  tinted card's light from the top, 1 dp rim, the top edge line; colours `widget_*` in `values/colors.xml`), the symbol in the logo
  colour (unchanged shape), "Today" Soft, the streak in a white-7.5% pill (`widget_round_pill`, colour `widget_pill`: Glance drops a
  tint's transparency) with the Accent flame (`drawable/widget_flame.xml`), time 28 Ink (small 24), the goal line 6 dp Accent on white
  12%, the line Muted 12, the sage pill button (`drawable/widget_sage_button.xml`, dark dot + label OnPrimary, 48 tall; 40 in the
  smallest 2×2, where 48 doesn't fit and the whole card opens Stoic too). Texts, sizes (buckets), actions and data unchanged.
  `widget_round_card` / `widget_round_button` deleted. The picker preview (`drawable-nodpi/widget_preview.png`) made again with
  `WidgetHostActivity --ez savePreview true`. Contrast (measured on the samples): Soft on the card top 8.1, the streak 6.6, the
  flame 7.0, the line 7.0, the time 16, the button label 8.5–10.6.
- Notification accent: `NotificationColors.Accent` #AAD6AE (was #3E5846), used by `SystemAlertNotifier` and the wrap's notifier.
  Android 9's light shade darkens it to #58805C (4.5:1, Android's own rule); dark shades keep it (≥8:1). Icon and texts unchanged.
- Recap cards: **kept as they are** (the owner, 25 Dec 2026). A Momentum proposal (page glow, grain, glass tubes; each PNG about
  10× bigger with the grain) was shown as stills next to today's cards (`m8-3-recap-*.png`); its code (`RecapLook`,
  `ShareMomentum`, `ExportStillsActivity --es look momentum`) was removed afterwards: `RecapPainter.kt` is as committed in M5.
- Debug: `AlertsProbeActivity` samples now use made-up names (Ana, Ben, Cleo, "Sample Group"): the old ones (Maya, Leo, Sam,
  Night Owls) are in the drawings.
- Checks: build + 435 unit tests (no new text logic). Export check on the F62 (final build): 103 pictures, 95 byte-identical to the
  M1 baseline, the 8 `widget_*` samples changed by design; the new hashes are in
  `C:\Users\ayank\stoic-db-backups\2026-12-25-M8-export-baseline\hashes.txt` (compare M9 with it while the widget stays as built).
  Live widget in the debug host on the F62 (real data "0m · 6h 00m to go"): Start session → Record ("New session"), Back → Progress;
  widget removed, binding revoked. Android 9 emulator: sample notifications posted with the probe (shade captured, made-up names),
  then cleared; app data restored from the M7 emulator backup (36 of 36 files identical), CAMERA + storage granted back; emulator
  shut down. No phone data changed; `files/exportstills` and `files/recaplook` deleted.
M9 (done 25 Dec 2026; the 90% size and the step approved with "next", committed as 329cdd3): movement, large font, narrow and wide phones, Android 9, clean-up; and, at the
owner's request during M9, "buttery smooth" screen and tab changes and a smaller UI ("the font size should fit… change the boxes too").
- Size: `UI_SCALE = 0.9f` (`theme/StoicTheme.kt`): `StoicTheme` scales `LocalDensity`, so every dp and sp shrinks together (text and
  its boxes keep the drawings' proportions; the phone's font size still applies on top). Not scaled: the splash (`UnscaledUi`), the logo
  (`StoicLogo` draws in `UnscaledUi`), shared pictures (pixels), the widget. Compose `Dialog` windows start again from the phone's
  density: `KeepUiScale` puts the app's back (`StoicDialogFrame`, the sheets in `AlertsUi`, `CelebrationDialog`). Touch areas stay 48
  real dp: `LocalMinimumInteractiveComponentSize` = 48 / scale, `LocalViewConfiguration.minimumTouchTargetSize` the same (Compose
  then takes touches round a smaller part without growing it; dialogs get it through `KeepUiScale`), and `StoicSpacing.MinTouchTarget`
  is now a composable value (48 real dp) used by every touch-only size (heading links, chips, quiet links, day cells, the timer line).
  Debug stills take `--ef uiScale 1.0` for the drawings' size (`StillScale.kt`). Before/after stills for the owner: scratchpad
  `m9/size/compare0.png`, `compare1.png` (may be cleared).
- Screen changes (`navigation/ScreenMotion.kt`): tab → tab = the new page fades in over the old one, 200 ms; a pushed page comes in
  from an eighth of the width to the right while fading in, 280 ms, Back sends it out the same way, 220 ms; Record fades, 220 ms. The
  page underneath holds still (a zero slide as long as the new page's fade; `KeepUntilTransitionsFinished` is internal). The bottom
  bar, its fade and the banners moved out of the pages into `TabChrome` (drawn once over the NavHost, fades away for pushed pages and
  Record); `TabScaffold` became `TabPage`. The bar's highlight slides from the old tab to the new one (`Animatable`, 250 ms).
- Smoothness (release build on the F62, `dumpsys gfxinfo framestats`): before, every frame of a change needed 13–15 ms of graphics
  work, so most came late. `stoicPage` now records its background (colour, glow, grain) once into a `GraphicsLayer` and only draws
  that picture afterwards (re-recorded when the size, density or glow changes; **the light theme must add the colours to that key**);
  pixel-identical to before. Tubes rise with `Modifier.riseInto(shape, progress)` (`Motion.kt`: the fill keeps its size and slides up
  inside its shape, drawing only) instead of a height that changed every frame (Compose made new shadow pictures for each new size).
  Now each change has at most one late frame, the one that builds the new page (Studio ~19 ms, Profile ~42 ms, Settings ~150 ms
  before Android has compiled it, ~65 ms after); the motion after it runs at 60 fps. Debug builds are much slower than release (no R8,
  debuggable): judge smoothness on a release build. A Baseline Profile would cut the first frame further but needs
  `androidx.profileinstaller` + the baselineprofile plugin + a benchmark module: not added (ask first).
- Movement (README 9, `component/stoic/Motion.kt`: `StoicMotion`, `animationsOn()` (Android's "Remove animations" = no movement),
  `rememberTubeGrowth`, `riseInto`, `rememberBreath`): week / month / all-time tubes and Profile's streak tubes fill from the bottom in
  600 ms, 40 ms apart, once per visit; `SegmentedChips`' pill slides between choices; the live dot breathes (1.8 s; Ranks, `LivePill`,
  never on the resting screen: `breathing = !ui.dimmed`).
- Large font (checked at font scale 1.3 on the F62): `FitText` (`component/stoic/FitText.kt`, Material3 `TextAutoSize.StepBased`,
  one line, shrinks to `minScale` then ends in "…") for button and chip labels, nav labels, Record's side labels, studio titles, stat
  values, the account email; more lines where text can wrap (goal titles, group line, clip titles, Profile's boxes, which now grow:
  `heightIn` + `IntrinsicSize.Max` rows); first launch's picture shrinks with the font; sign-in and Progress share `TopThenRest`
  (`component/stoic/TopThenRest.kt`: a top part, then a part at least the rest of the screen tall that grows past it, in one scroll).
- Clean-up: tokens and parts no screen used any more deleted; the showcase rewritten for what is left; 27 unused imports removed.
- Checks: build + 435 unit tests. Touch (uiautomator on 21 made-up screens at 0.9): every target ≥48 real dp except the week tubes
  (47 dp wide: seven fill the card) and the date picker's days (44 dp wide: seven share the dialog; 48 tall). Export check 103 of 103
  byte-identical to the M8 baseline, `files/exportstills` deleted. F62 real data (backup `C:\Users\ayank\stoic-db-backups\2026-12-25-before-M9\app-data.tar`),
  texts only on Record/Studio/Profile: every tab, Settings, Trophy case, Recaps; a session with the stored 1-min Pomodoro (dims to 0.01
  after 5 s, a tap wakes it, a dimmed tap only wakes, Stop → "New record" → studio → Discard); afterwards every table identical (only
  `sqlite_sequence` moved), the settings file put back byte-identical (copy through `/data/local/tmp`: piping binary into `run-as`
  through `adb shell` changes bytes), the same thumbnails and time-lapses, no recordings left. Android 9 emulator at 360 dp
  (`wm density 480`) and 430 dp (`402`): every made-up screen, nothing cut; density reset.
- Drive F: logged controller errors again on 25 Dec (11:46, 12:45); builds then took 20+ minutes and R8 hung on a file read for a
  while. A copy of the uncommitted M6–M9 work: `C:\Users\ayank\stoic-db-backups\2026-12-25-M9-work-copy\` (`git diff --binary` from
  d20a04c + a tar of the new files).

## Light Momentum (owner approved 25 Dec 2026; one step at a time, wait for "next")
Source of truth: `ui design/momentum/light/` (README.md, pictures/, html/). Steps (its README): L1 colour sets, theme, bars and
the Appearance setting (dark stays the default); L2 Progress, Ranks, Studio, Time-lapse studio, sheets, celebration; L3 the rest
(pushed pages, dialogs, pickers, first launch, sign-in, splash, empty/error states, Android 9, large font). Each step: contrast
≥4.5:1 (3:1 large text) in **both** looks, touch ≥48 dp, TalkBack names, colours only in the token files, the export check.
L1 (done 25 Dec 2026, phone check good, committed by the owner as b03a817; the Appearance card's still approved by the owner: `C:\Users\ayank\stoic-db-backups\2026-12-25-L1-appearance-still.png`):
- Setting: `domain/model/Appearance` DARK ("Dark", the default) / LIGHT / PHONE ("Same as phone", `isLight(phoneIsDark)`),
  DataStore `appearance` (by name, unknown → Dark). Settings: an "Appearance" card right after Account (signed in or not): "Dark is
  Stoic's own look. Same as phone follows your phone's dark mode. Recording always stays dark." + a 3-column `ChoiceGrid`
  (labels are `FitText` now, so "Same as phone" fits at font 1.3).
- Colours: `StoicColors.kt` = `class StoicColorSet` with `DarkColorSet` (the M1–M9 values, unchanged) and `LightColorSet` (light
  README section 3; `isLight`), `StoicSurfaceSet` with `DarkSurfaceSet` / `LightSurfaceSet` (`GrainAlpha` 0.5 / 0.22; light cards have
  no specks: `drawSpecks` skips alpha 0). `LocalStoicColors` / `LocalStoicSurfaces` (static, default dark). `StoicColors.X` and
  `StoicSurfaces.X` keep every name as `@Composable @ReadOnlyComposable` getters; drawing code (DrawScope, lambdas, Modifier.Node)
  takes `StoicColors.current` / `StoicSurfaces.current` into a local first (the surface modifiers are `@Composable @ReadOnlyComposable`
  now). Fixed objects, never in a set: `StoicCameraColors`, `GoogleBrandColors`, `ShareColors`, `WidgetColors`, `NotificationColors`;
  people's picture circles use `DarkColorSet` (`avatarColors`, and the letter in `StoicAvatar`); debug made-up photos too.
  `OnCamera` split by role: over the camera (unchanged), `OnGlass` (bottom bar labels, streak pill), `ToggleThumbOff` (white in
  light). `stoicPage`'s recorded background re-records when the colour or surface set changes. Light `ActivityText` (calendar digits)
  is a first guess: check in L2.
- Theme: `StoicTheme(uiScale, light)` → `StoicLook(light)` (both sets + Material light/dark scheme + press indication).
  `DarkLook {}` is always `StoicLook(false)` (**never an `if`**: a branch made Compose rebuild the camera screen when the look changed,
  which stopped a recording). `DarkScreen {}` (Record's route in `KeepupNavHost`) = DarkLook + counted in `LocalDarkScreens`, so the bar
  icons stay light over the camera.
- Window (`theme/StoicWindow.kt`): `StoicWindow(activity, light)` sets the bar icons (dark only on light pages without a DarkScreen)
  and the window colour, again after every configuration change (a night-mode change put Samsung's status icons back to white:
  found on the F62). `applyBarIcons` = `enableEdgeToEdge` with transparent `SystemBarStyle.light`/`.dark` (no grey band behind the 3
  buttons). `applyAppNightMode` (Android 12+: `UiModeManager.setApplicationNightMode` YES / NO / AUTO) so Android's start screen and
  resources follow the choice; `res/values-notnight-v31/colors.xml` `app_background` #F2F6F0. Android 8–11: the start window stays dark.
- `MainActivity`: `android:configChanges="uiMode"` (a phone dark-mode change no longer re-creates the activity, also mid-recording).
  The first frame waits for the stored appearance (`holdFirstFrameUntil`, an OnPreDrawListener, at most 1 s; Android's start screen
  shows meanwhile). **Not `runBlocking`**: that froze the start on the F62 (the read never finished). "Same as phone" reads
  `isSystemInDarkTheme()`, so it follows the phone at once.
- Debug stills: `--ez light true` on First/Pages/Progress/Ranks/Record/Studio/Sticker stills (`stillLight()`, `applyStillWindow()` in
  `StillScale.kt`); Record's still stays dark (DarkScreen). Pages' "settings" takes `--es appearance DARK|LIGHT|PHONE`.
- Checks: build + 437 unit tests (`AppearanceTest`, a DataStore round trip; `RanksBoardTest` reads `DarkColorSet`). Dark look: 37
  made-up screens (53 captures) pixel-identical to before the change, apart from the breathing live dots and Android's own navigation
  buttons (drawn a shade lighter after the `cmd uimode` switches: the committed build showed the same, so it is the phone's state);
  scrolled pages compared with a fixed slow drag (`capd`, a fling never stops at the same place). Export check 103 of 103
  byte-identical to the M8 baseline, folder deleted. Light tokens: Ink ≥13.6, Soft ≥7.2, Muted ≥5.4, Accent ≥6.0 on Background,
  Surface, Sheet and Raised; OnPrimary on the paler sage end 3.8 (measure the real buttons in L2). F62 real app (backup
  `C:\Users\ayank\stoic-db-backups\2026-12-25-before-L1\app-data.tar`, through `exec-out run-as … tar cf -`): Dark / Light / Same as
  phone switch at once in the same process, page and bar icons follow; Same as phone followed `cmd uimode night no/yes`; a recording
  with Same as phone kept recording through both switches, Record stayed dark with light icons (texts and brightness only); a cold
  start with Light on a dark phone fades straight to light (screen recording measured, not looked at); cold start 1.78–2.47 s
  (before: 1.73–2.45 s). Two test sessions discarded; settings file byte-identical again, every table identical (only
  `sqlite_sequence`), same thumbnails and time-lapses, no recordings left; the phone's dark mode back on. First light look (made-up
  data): `C:\Users\ayank\stoic-db-backups\2026-12-25-L1-light-first-look.png`.
- Left for L2/L3: every screen's light details against `pictures/` (calendar digits, the deep green start and journey cards' texts,
  sheets' bar icons, the time picker's light colours (`picker_*`), the dialogs' dim), Android 9, large font.
Bottom bar fix (done 25 Dec 2026, before L2, the owner: "the selected circle … stutters"; OK'd: "the bar is smooth now"):
- Cause (measured with `dumpsys gfxinfo framestats` on the F62): every tab change built the whole new page from scratch on the
  main thread during the highlight's 250 ms slide (release 38–124 ms, Progress the slowest; debug 85–279 ms). The slide is timed,
  so it stood still for those frames, then jumped (e.g. from 4.00 straight to 1.61). The bar itself was never the cost: 2–5 ms a
  frame, and the pill (`offset` + `clip`) has its own layer, so glass, glow and shadow are not redrawn while it slides.
- Fix: `navigation/TabPages.kt`. The four tab pages live in one `TabsRoute` (`TabState`: `selected`, saved by name; Record is never
  a tab page: it navigates) and are built once and kept (`SaveableStateHolder` per page). A tab change only fades the new page in
  over the old one (200 ms; "Remove animations" = no fade). All four are built under the splash (`KeepupNavHost(buildTabsAtOnce =
  showSplash)`); without the splash the others are built 1.2 s after the first, 0.3 s apart, never during a tab change. A hidden
  page: alpha 0 (kept in Android's drawing: taken out, Android dropped its drawing and the tap frame had to draw the whole page
  again; kept in, the render thread's work per frame measured the same), no touches, `clearAndSetSemantics` (TalkBack skips it),
  lifecycle capped at CREATED (`PageLifecycleOwner`: its flows pause as before), dialogs wait (`StoicDialogFrame`, `SheetDialog`).
  A page built ahead is "warmed" for 1 s (lifecycle on, drawn at alpha 0.003) so its data and drawing are ready before the first
  visit. `LocalPage` (`PageSignals(shown, visit)`, Motion.kt): tubes refill on every visit once 30% is on screen, endless motion
  (`rememberBreath`) rests while hidden. Back on another tab → Progress (BackHandler); `TabChrome` reads `tabs.selected` itself, so
  a tab change never recomposes the NavHost. ScreenMotion no longer has tab → tab transitions.
- Smaller: tubes (`riseInto`) and live dots (Ranks, `LivePill`) in their own layers (a draw-phase read re-records only them); the
  bar's labels take their colour while drawing (`FitText(color: ColorProducer)`, `BasicText`), the icon in its own `NavIcon`;
  `ThumbnailCache` calls `prepareToDraw()` on decoded photos. Tried and dropped: `CompositingStrategy.ModulateAlpha` for the fade
  (new GPU shaders: 109–179 ms render-thread frames on the first run after an install).
- Numbers (F62, release in the "verify" state a fresh install starts in; worst main-thread frame / longest pause of the highlight /
  ms from the tap to its first move): before 38–124 / 35–130 / 18–38 (freezes, then jumps); after (Dark, two runs) 5–30 / 18–32 /
  20–45, (Light) 6–28 / 18–32 / 29–44; one smooth 60 fps glide after the first move, also with quick taps (it glides on from where
  it is). Debug after: 50–78 / 20–64 / 53–99 (debug builds are slow; judge on release). Each change still has one ~25 ms frame (the
  tap: the page swap's composition + drawing). Removed animations: the highlight jumps in the next frame. No Baseline Profile
  (it needs `androidx.profileinstaller` + the baselineprofile plugin + a benchmark module; Android compiles the app by itself after
  a few days, which helped 30–40% in the measurements but did not fix the stutter alone).
- Checks: build + 440 unit tests (`TabPagesTest` 3, Robolectric: lifecycle cap, final destroy, `TabState`). Dark look: 53 stills
  identical to L1 (unscrolled) and 28 scrolled ones identical between the old and the new build captured back to back (only the
  breathing live dot); export check 103 of 103 identical to the M8 baseline, folder deleted; TalkBack tree per tab = that page + the
  bar. F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-25-before-bar\app-data.tar`): every table, the settings file (put back
  after the Light measurement), thumbnails, time-lapses identical; the clean release build installed over it (data kept).
  Scratchpad scripts (may be cleared): `bar/measure.sh` (`run <dir>`), `bar/analyse.py`, `bar/phases.py`, `bar/rtslices.py`.
L2 (done 25 Dec 2026, phone check good, committed by the owner as 2493378): light Progress, Ranks, Studio, Time-lapse studio, sheets, celebration,
compared with `ui design/momentum/light/pictures/` (made-up stills on the F62 beside 01–01e, 02/02b, 04–04f). Most matched already
after L1; fixed:
- Photos keep the dark colours (light README 1, "text and pills on photos never change"): the Studio tab's Latest card and clip cards
  draw everything on the photo (shade, ring, "Latest" pill, clip pills, play mark, title, date, focus time, "Making… 57%" and its bar,
  the status lines) inside `DarkLook`, their stage `DarkColorSet.TintStage`; in light they had turned dark ink on the dark shade
  (about 2:1). Same for the play mark (`PlayMark` reads `DarkColorSet`), the template player, template stills and post pictures'
  stage, Creating's picture and its line (`CreatingPicture` → `DarkLook`; only the shadow on the page follows the look), and the
  sticker carousel's backdrops (`StickerStage`: `DarkColorSet.TintStage` / `.AccentPale`, a preview of the sticker itself).
- Calendar (light only): level-1 digits #334233 (the drawing's, 7.4:1; were Soft); level 3 #4A734E instead of the drawing's
  #5C8661, where the pale digits read only 3.5:1 (now 4.6:1). Dark calendar unchanged (5.4–10.9:1).
- Bar icons stay light while a dim covers the page (light README 3.3): `LightBarIconsWhileShown()` (`StoicWindow.kt`, counted in
  `LocalDarkScreens` like the camera) in `StoicDialogFrame`, `CelebrationDialog`, the in-page share sheets' scrim (studio, recap);
  `SheetDialog` (the notifications sheet) also sets its own window's icons light (its window covers the bars).
- Contrast: `l2/contrast.sh` + `l2/contrast.py` (scratchpad) capture every made-up still (all of L1's set + L2's, 88 places with
  scrolls) with the accessibility tree and measure each text: per tile of its box, the most common colour against the farthest
  pixel (thin small text reads a little low, so a pass is a pass). Light, new build: nothing in L2's screens under 4.5 apart from
  text under a scrim or the bar's fade, disabled buttons (Save goal / Save changes before a change) and the logo. The "3.8:1 label"
  of L1 was a token estimate (OnPrimary on AccentPale #4E8359): no label sits on that colour. Real sage buttons: OnPrimary on the
  ramp 5.0–6.6 (lightest stop #426D48), the chart bubble 6.0, the start card's lines 7–8.5 (they sit on its dark part; its light
  corner #4F7A58 would be 4.3). L3 items seen in the measurement: the time picker's light colours.
- Version 0.6.0 / versionCode 600 (for the upload the owner asked for, after L2).
- Checks: build + 440 unit tests. Dark look: the 53 made-up stills and 28 slowly scrolled ones captured from the L2 build and the
  bar-fix build back to back: identical apart from the breathing live dots (two first captures of the old build came out early:
  recaptured, identical to L1's `dark-final`). Export check 103 of 103 identical to the M8 baseline, folder deleted. Light: the
  Studio, Creating and month pages beside the drawings after the fix. F62 data (tables, settings file, thumbnails, time-lapses)
  identical to `C:\Users\ayank\stoic-db-backups\2026-12-25-before-bar\app-data.tar` (only Firebase's heartbeat file moved);
  release 0.6.0 (600) installed over it (data kept, Progress in 1.2 s). The bar fix was not in git yet when L2 was built
  (`git log` still ended at b03a817).
L3 (done 25 Dec 2026, phone check good): light Profile, Settings, the pushed pages, dialogs, date and time
picker, first launch, sign-in, splash, every empty and error state; Android 9; large font. Compared with `pictures/` 05, 05b, 05c,
06, 06b: Profile, Settings, About, Goal, Journey, Trophy case, Recaps, first launch, sign-in, splash and the Compose dialogs matched
after L1/L2. Fixed:
- Time picker: Android's own dialog takes its colours from XML (they follow the phone, not Stoic's setting), so the light look has
  its own theme, picked in code: `timePickerTheme(light)` (`theme/TimePickerTheme.kt`) → `Theme.Stoic.TimePicker.Light`
  (`android:Theme.Material.Light.Dialog.Alert`; window `drawable/picker_dialog_background_light`, light Sheet, radius 32, RaisedRing
  edge; clock face InputFill; selector Accent #35623B with pale numbers `color/picker_light_numbers`; header deep green with
  `textColorPrimaryInverse` OnPrimary 6.0:1 and `textColorSecondaryInverse` #C9DECC 5.0:1 (apps can't set the header's text
  colour: `android:headerTextColor` is private); Cancel / OK Accent; `windowLightStatusBar` / `windowLightNavigationBar` false, so
  the bar icons stay light over the dim). Colours `picker_light_*` in `values/colors.xml`. The dark picker is unchanged
  (pixel-identical). Used by Settings' quiet hours and the debug still (`--es show timepicker --ez light true`).
- Bar icons over a dialog with the keyboard (the name dialog): its own window then decides them, so `StoicDialogFrame` sets that
  window's icons light too (as `SheetDialog`).
- Contrast (`l2/contrast.sh` + `contrast.py` over 30 more made-up states: Profile with a freeze offer / exam passed / empty,
  journey new, goal edit, group goal, signed-out Settings, sign-in problem / busy / off, first launch page 4, Studio empty / failed /
  no video / creating start / saving / saved / empty editor, Ranks loading / failed / message / no goal / reached / invite / Global /
  member card / group list / 1 and 2 members): nothing under 4.5 apart from disabled buttons (Save before a change, "Signing in…"),
  the logo, text under the bar's or the studio's bottom fade, and tile artefacts on readable text (the sign-in link measured by
  hand 6.8:1).
- Not changed: on Android 8–11 Android's start window stays dark (no app night mode there before Stoic's code runs; L1).
- Checks: build + 440 unit tests. F62, real data in Light (backup `C:\Users\ayank\stoic-db-backups\2026-12-25-before-L3\app-data.tar`):
  Settings (Appearance → Light), About ("Version 0.6.0 (600)"), Delete account → "Keep it" (nothing confirmed or deleted), Profile's
  name dialog (Cancel), Trophy case, Recaps → Year in Focus 2026, Your journey → its date picker (Cancel), Progress → New goal, Ranks
  (no groups), Studio (texts only); quiet hours are hidden while notifications aren't allowed, so the light time picker was checked on
  the still. Font scale 1.3 (back to 1.0 afterwards): 12 light stills, nothing cut. Android 9 emulator (`stoic_api28`): 12 light stills
  (Progress, Ranks, Studio, time-lapse studio, celebration, Profile, Settings, time picker, date picker, first launch, sign-in, splash);
  emulator shut down.

## UI designs — the UI must match these EXACTLY
**Replaced** (24 Dec 2026): the UI follows `ui design/momentum/` (see "Momentum look" above). Kept for history.
All designs live in **`ui design/`** (repo root, note the space):

| Screen                    | PNG (the look)           | HTML (source of truth) | Phase |
|---------------------------|--------------------------|------------------------|-------|
| Home                      | `Home.png`               | `01_Home.html`         | 1     |
| Set the mood (Setup)      | `Set the mood.png`       | `02_SetTheMood.html`   | 1     |
| Recording (dimmed)        | `Recording (dimmed).png` | `03_Recording.html`    | 1     |
| Recap and share (Summary) | `Recap and share.png`    | `04_Recap.html`        | 1     |
| Journal                   | `Journal.png`            | `05_Journal.html`      | later |
| Study circle              | `Study circle.png`       | `06_StudyCircle.html`  | later |

- Look at the PNG **and** read the HTML before building or changing any screen.
  The **HTML is the source of truth** for colours, font sizes, weights, spacing,
  corner radii, borders and rotations; the PNG shows the intended result.
- Mockups are 390×844 CSS px. Translate **1 CSS px = 1 dp** (font px = sp).
- `{{accent}}` in the HTML defaults to `#5E7A5F` (sage).
- CSS box model gotcha: the mockups use the default `content-box` sizing (except the
  root frame), so `width`/`max-width` exclude padding and border. Add padding and
  border *outside* those sizes in Compose (e.g. `StickyNote(maxContentWidth = 280.dp)`).
- Unspecified Caveat weight renders as 500 (only 500/600 are loaded). The Fraunces font
  file defaults to weight 900, so always pass the weight explicitly (`Type.kt` does this).
- Verify visually on the owner's phone (Samsung Galaxy F62, Android 13, 384 dp wide,
  adb serial `RZ8R903LKWR`): install, open the screen, run `adb exec-out screencap -p`,
  and compare with the PNG.
- Every colour must come from the HTML and live in the design-system tokens,
  never hard-coded in a screen.
- Fraunces in the browser uses automatic optical sizing (`opsz` axis 9..144 follows
  font size). In Compose, set the `opsz` font variation to match the text size so big
  numbers look like the mockup.

### Additional colours found in the HTML (beyond the core tokens below)
Light: sage dark / links `#4F6B52`, sage ink on sage chips `#3A523D`, ink on sage
card `#4A5A47` / `#3F4F3C`, sage border `#B9C9B2`, sage pale (calendar) `#E7EDE2`,
photo placeholder `#E9E2D6`, polaroid paper `#FFFFFF`, secondary body text `#4A453F`,
strong chip border `#D9CFBE`, dashed chip border `#CFC5B4`, lilac ink `#4D4570`,
lilac avatar ink `#5D5480`, lilac selected border `#8A80B0`, blush ink `#6E3A32`,
blush icon `#8A4A40`, butter ink `#6F5A2A` (checkbox) / `#5E4A1E`; washi tape = the
pastel tokens at 80% alpha (`…CC`). Circle accent (later phase) `#8A6A9E`.
Dark (recording): body text `#D8D1C4`, secondary text `#B8B0A2`, raised surface
`#2A2824`, outline `#3A3832`, inactive dot outline `#5A5850`, recording dot
`#C98577`, recording label `#D9A79C`, accent at 40% alpha `#A8B59F66`.

### Recurring components (from the HTML)
- **Polaroid**: white paper, 1 dp `#E5DDCF` border, padding 10/10/0 (small: 6/6/0),
  `#E9E2D6` photo, Caveat caption, slight rotation (−3°…+2°), washi-tape strip on top
  (60×18 or 42×14, pastel at 80% alpha, rotated ±3–5°).
- **Pill buttons**: primary 58 dp tall, sage fill, white Inter 16/500. Chips 38–40 dp
  with a 1 dp border. The bottom nav is a floating pill: 64 dp tall, inset 12 dp from the sides and 14 dp from the bottom.
- **Cards**: radius 20–26 dp (the hero card is 26). Content cards are `#FBF8F2` with a 1 dp `#E5DDCF` border and a 24 dp radius.
- **Sticky notes**: butter `#F4E6BF` or dark `#2A2824`, corner radius 4/4/14–16/4, rotated −1…−1.5°.
- Touch targets must be at least 48 dp even where the mockup draws 44 dp: enlarge the hit area and keep the drawn size.

## Design tokens ("study aesthetic")
**Replaced**: Momentum's tokens (`StoicColors.kt`, README section 3) since M1. Kept for history.
Light theme:

| Token        | Hex       |
|--------------|-----------|
| background   | `#F3EEE4` |
| card         | `#FBF8F2` |
| border       | `#E5DDCF` |
| ink (text)   | `#2D2A26` |
| muted text   | `#6F685F` |
| sage accent  | `#5E7A5F` |
| sage light   | `#DCE5D6` |
| blush        | `#F0D9D2` |
| lilac        | `#E3DEEE` |
| butter       | `#F4E6BF` |

Recording screen (dark):

| Token      | Hex       |
|------------|-----------|
| background | `#1C1B18` |
| text       | `#E6DFD2` |
| muted      | `#8F887C` |
| accent     | `#A8B59F` |

Typography (Google Fonts, bundled in `res/font`):
- **Fraunces** — headings and big numbers (timers, credited time). Weights 300/400/500,
  plus italic 400/500. Italic accent words are coloured (e.g. "Set the *mood*").
- **Inter** — body text, weights 400/500/600
- **Caveat** — small handwritten notes, weights 500/600

Key sizes from the HTML: H1 30 (Home/Journal), 26 (Setup), 28 (Recap); section
titles Fraunces italic 17–19; hero number 34; recording timer Fraunces 300, 84 sp,
letter-spacing −2; Caveat notes 17–24; Inter labels 11–13; button text 14–16.

Shapes: rounded cards 20–26 dp, pill-shaped buttons, minimum 48 dp touch targets.

## Plan (owner approved; one step at a time, wait for "next")
1. Project setup, version catalog, Hilt, Room, Navigation, theme (done)
2. Design system: every component with `@Preview`s, no default Material styling (done)
3. Domain/data: `intention` on sessions, `TodoItem` entity; credit, recovery and DAO tests (done)
4. Navigation + Home + Set the mood (done)
5. Segmented recording engine (+ persistence, recovery, error handling) (done)
6. Recording screen (portrait-locked) (done)
7. Recap screen (ExoPlayer playlist in the polaroid) (done)
8. Journal and Study circle with fake data, plus bottom-bar navigation (done)
8b. Journal on real data from Room (Study circle stays fake) (done)
9. Crash recovery and polish (done; Phase 1 complete, 13 Dec 2026)

## Phase 2 plan: time-lapse and sharing (owner approved 13 Dec 2026; one step at a time)
**Status (13 Dec 2026): steps 1–9 done; Phase 2 complete pending the owner's final phone check.** Stop after each step for the
owner to check on the phone; never commit.

1. Room v3 + settings groundwork (done): `domain/model/SessionMedia` on `ProductivitySession.media`
   (thumbnailPath, timelapseStatus NONE/MAKING/DONE/FAILED, timelapsePath, timelapseError,
   timelapseLength 30/45/60 (`TimelapseLength`), style `RecapStyle`, frame `RecapFrame` (both
   moved from the recap feature into the domain), fullVideoDeletedAtMillis). Room v2→v3
   AutoMigration with column defaults (tested with MigrationTest and on the phone with a real v2
   database). DAO: `updateCore` / `updateMedia` (separate writes), `getWithTimelapseStatus`,
   `getMissingThumbnail`, `getWithFullVideoEndedBefore`. DataStore: `KeepFullRecordings`
   (1/3/7 days/forever, default 3 days, `cutoffMillis(now)`).
2. Real thumbnails on Home polaroids and the Recap (Journal later) (done)
   `MakeThumbnails`: middle frame of the longest saved segment (MediaMetadataRetriever, nearest
   keyframe), JPEG ≤720 px (≈35 KB) in `files/thumbnails/session_<id>.jpg`, apart from the
   segments so step 8's cleanup keeps it. Runs at launch after recovery and when a recap opens;
   Discard deletes it. `SessionPhoto` shows it (placeholder until ready), also as the Recap
   player's shutter.
3. Time-lapse engine spike on the F62 (join + speed up vs. sampled frames; measure, then choose) (done)
   Measured at 6 Mbit/s (output 720×1280, 24 fps, H.264, Exynos encoder, battery +0.2 °C at most):
   | source → length | REENCODE_ALL (decode all, drop, speed up) | KEYFRAMES (copy keyframes, encode those) |
   | 12 min → 30 s   | 32 s                                       | 20 s (16 s copying + 3.5 s encoding)     |
   | 61 min → 60 s   | 151 s                                      | 27 s (20 s copying + 6.7 s encoding)     |
   | 61 min → 30 s   | –                                          | 15 s                                     |
   Same sharpness, every frame decodes. KEYFRAMES gives exact frame counts. At 6 Mbit/s: 22.5 MB
   per 30 s, 45 MB per 60 s; the owner then chose **4 Mbit/s** (`TimelapseRenderer.OUTPUT_BITRATE`,
   measured in step 4: 15.2 MB per 30 s, 22.5 MB per 45 s, 29.9 MB per 60 s). Chosen: `TimelapsePlanner` picks KEYFRAMES when there is a keyframe per
   output frame (CameraX: one per second → ≥12 min for 30 s, ≥24 min for 60 s), else REENCODE_ALL;
   sessions shorter than the length aren't sped up. Segment SPS/PPS are identical across segments
   and sessions; `KeyframeSampler` checks and throws `FormatMismatch` otherwise (fall back to
   REENCODE_ALL). Code: `data/timelapse/{KeyframeSampler,TransformerExporter,TimelapseRenderer}`.
   Debug-only timing screen: `src/debug/.../TimelapseSpikeActivity` (started over adb).
4. Time-lapse on the Recap: 30/45/60 s chips, progress, Retry; originals never touched (done)
   `domain/usecase/MakeTimelapse` (@Singleton, JVM-tested with a fake `TimelapseEngine`): state in
   `SessionMedia` (MAKING = wanted, not finished; DONE; FAILED + `timelapseError`). Opening a recap
   calls `ensure` (starts the first one, 30 s by default); a chip or "Try again" calls `request`.
   Runs only while `MainActivity` is started (`onAppVisible`/`onAppHidden`); leaving cancels the
   export (stays MAKING) and it restarts from scratch on return or after a crash/kill. One export
   at a time (Mutex). Refuses below 300 MB free (`LOW_STORAGE`). `data/timelapse/AndroidTimelapseEngine`
   writes `files/timelapses/session_<id>.mp4.tmp` and renames it when complete (an older
   time-lapse stays until then); falls back once from KEYFRAMES to REENCODE_ALL on error. Discard
   cancels the export and deletes the time-lapse too. Recap: "time-lapse" label + 30s/45s/60s Ink
   chips (not in the mockup, same style as "style"), a sage progress line with %, "keep Keepup open
   while your time-lapse is being made", "Try again" on failure. Once DONE the polaroid plays the
   time-lapse instead of the recording; the Clock style maps its position back onto the recording
   (`timelapseWallClock`). Checked on the F62: 80 s session → 30 s in ~6 s; 24-min session → 60 s
   (KEYFRAMES) in ~30 s, exactly 1,440 frames at 24 fps; leaving at 34% and `am crash` mid-export
   both resumed and finished. Known limit then: REENCODE_ALL gave ~21.4 fps at odd speeds;
   since step 5 (`setSpeed`) it gives ~24.5 fps (length exact).
5. Recap styles + polaroid frame drawn into the exported video (still frame approved first)
   Owner (13 Dec): add a "time-lapse" / "full video" switch (Ink chips, centred under the Recap
   polaroid), default time-lapse, shown only while both exist (hidden once cleanup deletes the
   full video) (done: `RecapUiState.Ready.canSwitchVideo/showFullVideo`, SavedStateHandle).
   Export look (approved 13 Dec with the owner's change): `data/timelapse/StoryCardPainter`, 720×1280,
   paper background, everything centred in Instagram's safe band y 170..1060 (top ~170 / bottom ~220 px
   are covered by Instagram's UI). Top to bottom: Recap date line (Inter 12 muted), title Fraunces 28 with
   the italic sage accent word, the 04_Recap.html polaroid (square photo, tape, Caveat caption, rotated
   1.5°, Minimal/Journal overlays, Clock pill per frame via `drawClock`), stats line (Inter 13,
   `storyStatsLine`: "2h 00m · exam prep · day 7 in a row", streak only if ≥2 days, as of the session's
   day) and "made with Keepup" (Caveat 18 muted). Scale 1.9 px per CSS px (2.2 no longer fits with the
   texts); a long two-line caption shrinks the whole card to stay in the band. `drawCard` = overlay with a
   see-through anti-aliased photo hole (video drawn 1 px larger under it); `drawStill` = preview from one
   frame (same code). Frame colours: `core/designsystem/theme/FramePaper.kt` (`RecapFrame.paperColor()`).
   `data/timelapse/StoryExporter` makes the story from a finished time-lapse: Presentation (crop to the
   photo) → `PlaceInCard` (MatrixTransformation, output 720×1280, tilt) → OverlayEffect (the card; Clock
   swaps between two bitmaps when the time text changes). 30 s story in 4–6 s on the F62, 15 MB, card
   pixel-identical to the still. Not wired to the UI yet: Save (step 6) and Share (step 7) call it.
   `TimelapseRenderer` now uses `EditedMediaItem.setSpeed` (the deprecated `SpeedChangeEffect` is gone);
   speed is applied before the effects, so the frame drop targets 24 fps directly (4-min → 30/60 s:
   735/1469 frames, lengths exact).
   Owner's changes (13 Dec, stills re-rendered, awaiting check): tape colour per frame, on screen and in
   the export (`RecapFrame.tapeColor()`: white→blush, blush→butter, sage→blush, lilac→sage border `#B9C9B2`, as sage light was too faint);
   Minimal time has a soft ink shadow (45%, blur 6 CSS px, 1 down), on screen too, and the Minimal story
   leaves the time out of the stats line (`storyStatsLine(showTime = false)`); scale 1.8 (polaroid 522 px)
   and the group is centred on the whole frame (y 227..1052), clamped into the safe band. Debug: spike screen `--es still spike/clip.mp4` (stills) and
   `--es story spike/clip.mp4 --es style Clock --es frame Sage --es out x.mp4` (export).
6. Save video → Movies/Keepup (done)
   `domain/usecase/SaveStoryVideo` (JVM-tested): `StoryMaker` (`data/timelapse/AndroidStoryMaker` →
   `StoryExporter`) renders the story into `cache/stories/session_<id>.mp4`, `Gallery`
   (`data/storage/AndroidGallery`) copies it into Movies/Keepup as `keepup_<yyyyMMdd_HHmm of the session
   start>.mp4`, then the temp file is deleted. API 29+: MediaStore with IS_PENDING (deleted again if the
   copy fails), no permission. API 26–28: WRITE_EXTERNAL_STORAGE (manifest `maxSdkVersion="28"`), asked
   by the Recap only when Save is tapped, file written to the public Movies/Keepup + media scan (not
   tested on a device: no Android 8–9 phone). The `StoryRequest` is built in `RecapViewModel`: Recap
   texts, `storyStatsLine` with the streak as of the session's day (`StreakCalculator` over 400 days of
   history), Clock times mapped through `timelapseWallClock`. Save is enabled once the time-lapse is DONE;
   a status line above the buttons shows "making your video… N% · keep Keepup open" / "saved to
   Movies/Keepup ✓" / errors. Style and frame picks are now stored in `SessionMedia` (the Recap reopens with
   them). F62: 16-s session saved in ~5 s, 720×1280, 24 fps, 8.7 MB.
   Owner polish (13 Dec, before step 7): the time-lapse (and so the story) leaves out the first 5 s
   (placing the phone) when there is ≥30 s of video (`TimelapsePlanner.skipMs` / `SKIP_START_MS` /
   `MIN_MS_FOR_SKIP`; KEYFRAMES samples after the skip, REENCODE_ALL clips with `clipStartsMs`, the Clock
   maps through `sourceTimeMs`). Credited time, thumbnails and the full video are unchanged. F62: a 40-s
   counter clip → time-lapse runs 5.0 s → 39.9 s; a 44-s session at 45 s → 39.7 s. Existing time-lapses
   are not remade. (The ~28 fps at small speed-ups seen here was fixed in step 9.)
7. Share to story → Instagram if installed, else the share sheet (done)
   `domain/usecase/ShareStoryVideo` (JVM-tested) makes the same story as Save via `StoryMaker` into
   `cache/shared/keepup_<yyyyMMdd_HHmm>.mp4`. Not deleted right away (the receiving app reads it later):
   shared files older than 1 h are deleted before each share and at launch (`KeepupApplication`).
   `data/share/StoryShareIntents`: FileProvider (`${applicationId}.files`, only `cache/shared`,
   `res/xml/shared_files.xml`) + ACTION_SEND video/mp4 with a read grant; `setPackage("com.instagram.android")`
   if it resolves (manifest `<queries>` for Instagram; no Meta app ID, Instagram then offers
   Story/Reels/Feed/Direct), else the Android share sheet ("Share your time-lapse"). The Recap screen
   starts the Intent from `RecapViewModel.shareRequests` (falls back to the sheet on
   ActivityNotFoundException). Save and Share share one job and the "making your video… N%" line.
   F62 (no Instagram installed): share sheet with the story preview; file 720×1280, 24 fps; launch
   cleanup keeps a new file and deletes a 2-h-old one. Instagram path not tested on a device.
8. Settings screen (Journal gear): keep full recordings 1/3/7 days/forever, storage used; cleanup (done)
   `feature/settings` (`SettingsRoute`, pushed screen, Setup-style back header "Your *settings*", no mockup):
   card "full recordings" (explainer + 1 day / 3 days / 7 days / forever Ink chips, 2×2 because four in a
   row cut the labels) and card "storage" (full recordings / time-lapses / photos, Keepup in total, free on
   the phone, decimal MB/GB via `storageSize`; "Clean up now" + result line). `domain/usecase/CleanUpRecordings`
   (@Singleton, Mutex, JVM-tested): deletes a session's segment files only when it ended before the
   setting's cutoff AND its time-lapse is DONE and plays (`SegmentFileStore.inspect`); then sets
   `fullVideoDeletedAtMillis`. Segment rows, thumbnail, time-lapse and credited time stay. Runs at launch
   (after thumbnails), when the setting is picked (applies at once) and from "Clean up now".
   `waitingForTimelapse()` counts old sessions kept only because their time-lapse isn't made (shown as a
   hint). `RecordingFiles.deleteFullRecordings` / `storageUsage`. Recap without the full video: no
   switch, only the made length's chip, "the full video was removed to save space". F62: test session
   903 backdated 2 days, "1 day" → removed 1 full video, 5 MB freed; session 18 and 902 untouched; a
   second run found nothing; setting set back to 3 days.
9. Full phone test, polish, CLAUDE.md (done)
   24 fps fix (owner's request): Media3's `FrameDropEffect` (default and simple) picks each next frame
   relative to the last one kept, so it keeps 1 in round(speed) frames: 1.2×/1.5× → every frame
   (28.6/35.4 fps), 2.8× → 1 in 3 (22 fps). Replaced by `data/timelapse/EvenFrameDropEffect`: a
   `PassthroughShaderProgram` that keeps the first frame in each 1/24 s slot of a fixed grid (dropped
   frames are handed straight back). F62, 25-s counter clip: 1.2× / 1.5× / 2.1× / 2.8× / 5× → 24.0 / 24.1 /
   24.1 / 24.2 / 24.3 fps with the planned frame counts (±1); 40-s two-segment clip with the skip →
   720 frames, 24.00 fps, 5.0 → 40.0 s; a real 47-s session → 720 frames, 24.02 fps.
   Polish: the hourly temp cleanup (`RecordingFiles.deleteTemporaryStoriesOlderThan`) now also clears
   `cache/stories` (a Save interrupted by a kill left its file there).
   End-to-end on the F62: record → automatic 30 s time-lapse (~4 s) → thumbnail → Save → Share sheet →
   Settings cleanup; no crashes. Not testable here: Instagram (not installed), Android 8–9 saving.

Phase 2 goals (owner): real thumbnails; automatic time-lapse (30/45/60 s chosen on the Recap,
Media3 Transformer, portrait 720p, pauses skipped, progress, Retry, the original video never lost
if it fails); Minimal/Journal/Clock overlays and the polaroid frame colour in the exported video as
in "Recap and share.png"; Save video → gallery Movies/Keepup; Share to story → share sheet with
Instagram Stories as the main target; storage setting "keep full recordings 1/3/7 days/forever"
(default 3) that deletes the full video but keeps time-lapse, thumbnail and credited time, and
shows storage used. No backend, no new permissions unless needed, everything on the phone.

The owner's 7 answers (13 Dec 2026):
1. Yes, add `media3-transformer` and `media3-effect` 1.11.1 (added in step 3).
2. Thumbnails on Home and Recap only for now; Journal later.
3. Make time-lapses only while Keepup is open, resuming when the owner returns (no foreground
   service, no WorkManager). During export show "keep Keepup open while your time-lapse is being made".
4. Yes to the polaroid (frame colour, caption, tape) on the paper background at 9:16, 720×1280
   portrait. Show the owner a still frame first (step 5).
5. Instagram via its share intent if installed, else the Android share sheet. No Meta app ID.
6. Settings screen in the existing card/chip style (no mockup), opened from the Journal gear.
7. Gallery saving: `WRITE_EXTERNAL_STORAGE` only for Android 8–9 (`maxSdkVersion="28"`), asked
   only when tapping Save. minSdk stays 26. No other new permissions.

Further Phase 2 decisions:
- Time-lapse export bitrate 4 Mbit/s (owner, after the spike).
- The full video is deleted only when the session is older than the setting AND its time-lapse
  is done and playable. Time-lapse, thumbnail and credited time always stay.
- Media columns are written only through `SessionRepository.updateMedia`; `updateSession` writes
  only the core columns, so an export and a recap save can't overwrite each other.
- Default time-lapse length 30 s; default recap style Journal, frame white.

Working notes for the phone tests (so work can resume after a context reset):
- adb: `~/AppData/Local/Android/Sdk/platform-tools/adb.exe -s RZ8R903LKWR`; in Git Bash set
  `MSYS_NO_PATHCONV=1`. App files: `adb exec-out run-as com.ayan.keepup cat <path>`; database
  `databases/focus.db` (+ -wal/-shm). Python (sqlite3, PIL, cv2) is available on the PC.
- Tap targets (px, 1080×2400): nav Progress/Ranks/Record/Studio/Profile (150/345/540/735/933, 2175),
  Record: Start (540,1870), Pause/Resume (396,1878) (Pause opens the break menu: 5 min (255,1605)), Stop
  (684,1878), break "Resume now"/"Resume recording" (540,2020); wake a dimmed screen with a tap at (540,1200)
  or (540,300) first; preferences: swipe 540,1500 → 540,900. Recap trash (990,243), discard dialog Discard
  (741,1297) / Keep it (338,1297).
- The phone's data: session 18 (physics, 17 s, 13 Dec) is the owner's own; keep it (session 16
  is gone; the owner removed it). Delete any test
  sessions you create (through the Recap trash). Back up the database before seeding test data.
- A first build after adding a Room version writes `schemas/<n>.json` too late for MigrationTest:
  just build again.
- Spike screen (debug only): `adb shell am start -S -n com.ayan.keepup/.debug.TimelapseSpikeActivity
  --es in spike/<dir> --ei length 30 --es method KEYFRAMES --es out x.mp4`; inputs are the .mp4
  files in `files/spike/<dir>`; results in logcat tag KeepupSpike and `files/spike/results.txt`.

## Phase 3 plan: all remaining features (owner approved 13 Dec 2026; one step at a time)
**Status (14 Dec 2026): A1 done; A2 built (awaiting the owner's listening check). Paused for the Stoic redesign (see below).** Phase 1 = v0.1, Phase 2 = v0.2 (tagged by
the owner). Part A → v0.3, Part B → v0.4 (first build for friends). Same rules: ask before any new
dependency or permission; screens without a mockup get a still/description first; after each step
build + tests, check on the F62, stop for the owner's "next"; never commit.

Part A: offline features
1. Timers: Countdown and Pomodoro work. Pomodoro 25/5 × 4 by default (adjustable), a 15-min long break
   after round 4, then the session ends. Breaks pause capture like Pause (segment closes; the camera stays
   bound so recording restarts at once), earn no credit, and end by themselves with a soft vibration.
   Recording dots = rounds ("round 2 of 4"). Countdown counts focus time (pauses/breaks extend it) and ends
   the session gently (vibration → Recap). Credit rules unchanged. Permission: VIBRATE (approved). (done)
   Built: `domain/model/TimerSettings` (mode + minutes, stored in DataStore, `toPlan()` → `TimerPlan`
   Stopwatch / Countdown / Pomodoro). `SessionManager.start(…, timer)` checks the timer once a second
   (`TIMER_TICK_MS`) on focus time (closed segments + the open one): Countdown done → `stop()`; a round
   done → `pause(BREAK)` with `breakEndsAt` (short, or long after the last round); break over → resume and
   next round, or after the long break → `stop()`. Resume during a break ends it early (after the long one:
   keep going, no more rounds, `allRoundsDone`). A break that ends while the app is in the background
   waits for the user (`away`, cleared by `appVisible()` on ON_START). `RecordingState.Active.timer:
   TimerStatus`; `SessionManager.cues` (BREAK_STARTED/BREAK_ENDED/SESSION_COMPLETE) → `core/util/Haptics`
   (two soft 60 ms taps, amplitude 90, VibrationAttributes usage MEDIA by default).
   Set the mood (no mockup for adjusting): the mockup's detail line, with its numbers underlined in sage
   dark; tapping one steps it (countdown 30/45/60/90/120/180/240 min, focus 15/20/25/30/45/50, rest
   3/5/10, rounds 2–6; debug builds add a 1-min choice first, via `BuildConfig.DEBUG`, now enabled).
   Recording: Caveat line "round 2 of 4 · 13 min left" / "short break · round 3 next" / "long break · all 4
   rounds done"; the big timer shows focus time, but counts down during a break and in Countdown (rounded
   up); `feature/recording/TimerDisplay`. F62: 1-min × 2 Pomodoro with 1-min rest → break, auto-resume,
   long break, three vibrations, 120 s credited; 1-min Countdown ended by itself into the Recap (60 s).
2. Background sounds Silence / Rain / Lo-fi / Café on Set the mood, quiet fixed volume, played only while
   recording (ExoPlayer, `res/raw`, not recorded: no microphone). "rain sounds" chip on Recording.
   Files: Claude finds Freesound CC0 candidates and gives links; the owner downloads them. Pixabay
   licence is fine for lo-fi. Keep a credits list in the About screen and here. (done)
   Credits (also `AmbientSound.credit`, for the About screen in B9):
   - Rain: "Soft Rain Loop" by _lynks, https://freesound.org/people/_lynks/sounds/595717/ (CC0)
   - Café: "coffee shop ambience" by waweee, https://freesound.org/people/waweee/sounds/370973/ (CC0)
   - Lo-fi: "Lofi Study" by Sub_Clair, https://pixabay.com/music/ambient-lofi-study-628178/ (Pixabay Content License)
   Originals in `sound effects/` (gitignored). Converted with ffmpeg (installed on the PC as a dev tool via
   winget, Gyan.FFmpeg; not part of the app) + a numpy script: equal-power blend of the last 4 s (café) /
   3 s (lo-fi, after trimming its fade-out) into the start; rain was already a loop. All evened out to
   -24 LUFS (rain -26, its peaks would clip), Ogg Vorbis (exact sample counts, gapless):
   `res/raw/ambient_rain.ogg` 22.5 s 0.25 MB, `ambient_cafe.ogg` 240 s mono 32 kHz 1.79 MB,
   `ambient_lofi.ogg` 171 s 1.26 MB.
   Code: `domain/model/AmbientSound` (label, pill label, credit), stored in DataStore (`UserSettings.ambientSound`,
   picked on Set the mood). `core/util/AmbientPlayer` → `data/sound/ExoAmbientPlayer` (ExoPlayer, REPEAT_MODE_ONE,
   volume 0.5 of media volume, USAGE_MEDIA with audio focus, pauses when headphones unplug; made on first
   play, released with the recording screen). `feature/recording/AmbientSoundRule.ambientSoundNow`: plays only
   while the phase is RECORDING (not in pauses, breaks, away, stopping). Recording screen: the mockup's pill top
   right ("rain sounds" / "lo-fi" / "café sounds" with the tile's icon); tapping it turns the sound off for the
   session ("sound off" in muted grey) and on again. F62: all three play (`dumpsys audio` state started),
   paused during Pause and when leaving the app, back on Resume; mute/unmute works.
3. Hush notifications: Do Not Disturb via an `AutomaticZenRule` ("Keepup session"); own explanation sheet
   before Android's DND-access screen; restored at the end and by launch recovery; if not granted, the
   chip stays off with a gentle note. Permission: ACCESS_NOTIFICATION_POLICY (approved).
   Built (23 Dec 2026, after Tier 1), no Figma frame for the explanation: phone stills approved by the owner ("next"),
   with these choices: on only while the camera records (like the sound: off in pauses, breaks, away, after Stop); Android 10+
   only (8–9 would need the deprecated ConditionProviderService: the row says "Needs Android 10 or newer", disabled);
   "Priority only" with no policy of its own, so the phone's own DND exceptions decide what comes through; the rule is
   deleted when the switch is turned off.
   - `core/util/DoNotDisturb` → `data/system/AndroidDoNotDisturb` (@Singleton): rule "Stoic session", condition id
     `condition://com.ayan.keepup/session`, configuration activity MainActivity (tapping the rule in Settings opens Stoic);
     Android 15+: `AutomaticZenRule.Builder` with `TYPE_OTHER` + trigger "While you record a session in Stoic"; made on the
     first activation, found again by its condition id; `setAutomaticZenRuleState(TRUE/FALSE)`; `removeRule()`. Never
     touches the user's own DND switch (Android combines all active rules).
   - `UserSettings.doNotDisturb` (DataStore `do_not_disturb`, default off). `feature/record/DoNotDisturbRule.kt` (JVM-tested,
     `DoNotDisturbRuleTest`): `doNotDisturbNow(state, wanted, granted)` = wanted && granted && phase RECORDING;
     `doNotDisturbRow`: "Silence notifications while recording" (Figma's text) / "Not allowed yet · tap to allow" (wanted,
     not granted: switch off) / "Needs Android 10 or newer". `RecordViewModel` drives the rule from the engine state (io,
     in order); the screen re-reads the access on ON_RESUME. `KeepupApplication` turns a rule left on by a crash/kill off at
     launch.
   - Explanation sheet (`DoNotDisturbSheet`, StoicSheet "Silence notifications"): what it does, "Allow it once" (find Stoic
     in the list), "Your exceptions still work", "Allow in settings" (Green → `ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`;
     no such page → stays off) + "Not now" (Soft). Shown when the switch is turned on without access; Back/scrim = Not now.
   - F62 (23 Dec, Android 13): the owner's phone already had DND on (priority, set by another app/routine via
     setNotificationPolicy), so Stoic's own rule was checked in `dumpsys notification` instead of `zen_mode`: Samsung's "Do not
     disturb permission" page → Back without allowing → "Not allowed yet"; allowed (Samsung's "Allow Stoic to access Do not
     disturb?") → switch on. 1-min × 2 Pomodoro: rule on in round 1, off in the break, on in round 2, off in the long break;
     Keep going → on; Home → off; back + Resume → on; `am force-stop` while on → stays on → relaunch → off; Stop → off. The
     owner's DND stayed on throughout. Switch off → rule deleted. Note: `cmd notification disallow_dnd` revokes the access but
     leaves the app's rules (Settings' own switch deletes them). Test sessions discarded, database restored (backup
     `C:\Users\ayank\stoic-db-backups\2026-12-23-before-A3\`), access revoked, setting off.
4. Lock phone: screen pinning (`startLockTask`) during a session, unpinned on Stop/Recap; explain limits
   (Android's own confirmation, Back+Recents exits, calls still ring, Samsung "Pin windows" setting).
   Built (23 Dec 2026), no Figma frame for the explanation: phone stills approved by the owner ("go ahead"), with these
   choices: pinned for the whole session, Start to the end (breaks and pauses included: pinning again would ask the
   user to confirm each time); an explanation sheet each time the switch is turned on; once the user leaves the pin,
   Stoic doesn't pin again in that session; no new permission (screen pinning needs none).
   - `UserSettings.lockMode` (DataStore `lock_mode`, default off). `feature/record/LockMode.kt`: `lockModeNow(state,
     wanted)` = wanted && Active (JVM-tested, `LockModeTest`); `ScreenPinning(activity, pin)` calls `startLockTask` when
     `pin` turns true and `stopLockTask` when it turns false or the screen closes; only undoes a pin Stoic made, never
     pins twice in one session (`pinnedByStoic`); `isScreenPinned()` reads `ActivityManager.lockTaskModeState`.
   - Row "Lock mode" / "Stay on the recording screen" (Figma's text). `LockModeSheet` (StoicSheet "Lock mode", not in
     Figma): what it does, "Android asks each time", "Leaving early" (Back + Recents; gestures: swipe up and hold),
     "Your phone may lock afterwards", "Calls still ring"; "Turn on" (Green) / "Not now" (Soft); Back/scrim = Not now.
     Turning the switch off needs no sheet. Shared `SheetPoint` (also in the DND sheet).
   - Android won't open its settings over a pinned screen (Samsung's settings log "Devices lock task mode pinned" and
     close), so while pinned the DND sheet says "Allow it after this session · Lock mode keeps Android's settings closed
     while you record. Stop the session, then turn this on again." with only "Got it" (`DoNotDisturbSheet(pinned)`).
   - Found on the F62: **every unpin locks the phone** (`lockNow` from the system), whether Android's Back+Recents/`am task
     lock stop` or Stoic's own `stopLockTask` (switch off mid-session; at Stop too, unlocked at once by face unlock the
     first time). That is Android's "Ask for PIN before unpinning" (`lock_to_app_exit_locked` unset → on when the phone
     has a secure lock). Apps can't avoid it; the sheet says so. After a lock the session shows "Paused while you were
     away" (the app left the screen), as for Home.
   - F62 (23 Dec, Android 13, 3-button navigation, "Pin windows" never set): the pin works with it unset. Start →
     Samsung's "App is pinned · To unpin this app, touch and hold the Recents and Back buttons at the same time · OK"
     (OK only; Back declines it: the session records unpinned, no second request) → PINNED: Home, Recents and the
     notification shade do nothing, the session keeps recording; stays pinned in a Pomodoro break; Back (= Stop) ends
     the session and unpins → studio. Unpinned by the system mid-session → phone locks → "Paused while you were away"
     → Resume records, not pinned again. Not tested: a real two-finger Back+Recents (adb has one finger), gesture
     navigation, calls. Four test sessions discarded, database restored (A3 backup, byte-identical), Lock mode off.
5. Journal thumbnails: layout (a), a "this week's pages" polaroid strip under the week card, tap → Recap.
   Show the owner a still first.
6. Home-screen widget (Jetpack Glance, approved): today's focus time, streak, "Start session"; system
   fonts (widgets can't use bundled fonts).
   Built (23 Dec 2026), no Figma frame: phone stills approved by the owner ("next"), with these choices: the
   symbol + "Today" header (no wordmark, to fit), today's time against the daily goal with a progress line,
   the daily streak as on Profile (hidden at 0), "Start session" opens Record directly (no splash), the rest
   of the card opens the app; while a session is open in the background it says "Your session is paused" /
   "Resume"; light only (the app has no dark theme).
   - `feature/widget`: `StoicWidget` (GlanceAppWidget) + `StoicWidgetReceiver`; `WidgetText.kt` (`widgetUi`,
     `widgetSession`, JVM-tested in `WidgetTextTest`): "2h 10m", "3h 50m to go" / "Daily goal reached" / "Your
     session is paused" / "Recording now", "5-day streak", buttons "Start session"/"Start", "Resume", "Open
     session"/"Open". Data through a Hilt `WidgetEntryPoint`: `ProductivityCalculator.summarize(ALL_TIME)` with
     frozen days (today + current streak), `dailyGoalMinutes`, `SessionManager.state`; a flow inside
     `provideContent` keeps a live Glance session current (incl. a minute date ticker).
   - Responsive buckets: SMALL 110×110 (time + button), SMALL_TALL 110×150 (+ streak line), WIDE 250×110
     ("Start"), WIDE_ROOMY 320×110 ("Start session"); each fits its bucket's smallest size (checked on the F62
     with "10h 30m"), the weighted spacer fills bigger widgets. Provider: default 4×2 (minWidth 250 /
     targetCell 4×2), resizable down to 2×2, `previewImage` = `drawable-nodpi/widget_preview.png` (sample
     numbers, made with the debug host), `updatePeriodMillis` 3 h as a safety net.
   - Colours are the Stoic tokens via `ColorProvider`; rounded shapes are white/black mask drawables
     (`widget_round_card/button/pill`, `widget_dot`, `widget_symbol`) tinted with `ColorFilter.tint`, so corners
     are round on every Android version (Glance's `cornerRadius` is 12+ only). Phone font, Medium/Normal.
   - Updates: `WidgetUpdater` (started by `KeepupApplication`) redraws on any change of the counted sessions,
     the goal, freezes or the session state (500 ms debounce, also once at launch); an inexact alarm
     (`setWindow` RTC, no permission, 00:00:30 + 10 min) redraws after midnight, re-armed on every draw,
     cancelled in `onDisabled`.
   - `MainActivity` is now `launchMode="singleTop"` and handles `ACTION_RECORD` ("com.ayan.keepup.action.RECORD")
     in onCreate (cold start: no splash) and onNewIntent → `KeepupNavHost(openRecord)` navigates to RecordRoute
     (single top). The widget's intent: NEW_TASK | CLEAR_TOP | SINGLE_TOP; the card's: MAIN/LAUNCHER like the icon.
   - Debug: `src/debug/.../WidgetHostActivity` (own task, like a launcher): samples (`GlanceRemoteViews.compose`,
     `--ez savePreview true` writes `files/widget_preview.png`), `--es mode live [--ei width --ei height]` binds
     the real widget (needs `adb shell appwidget grantbind --package com.ayan.keepup` first; removes the host's
     default padding), `--es mode remove` deletes it (then `appwidget revokebind`). Nothing touches the launcher.
   - F62 (23 Dec): samples in all states and the smallest sizes; live widget on real data ("0m · 6h 00m to go",
     no streak); "Start session" from a cold start → Record in ~1 s (own task, no splash); with the app open on
     Progress → the same MainActivity on Record; launcher icon afterwards → no second copy. Test session: after
     its first Pomodoro round + Home → "Your session is paused" / Resume → Resume opened it; Stop → "1m · 1-day
     streak · 5h 59m to go"; 160×160 → the 2×2 layout; Discard → "0m" again. Alarm set for 00:00:30 and gone
     after the widget was removed. Database restored (A3 backup, byte-identical), binding revoked. Left on the
     phone: the debug host's empty `shared_prefs/debug_widget_host.xml` (debug builds only; the safety check
     blocked its removal). Not tested: a real launcher (Claude doesn't place widgets on the owner's home screen),
     the midnight redraw itself, Android 8–11.

Part B: ready for friends
7. App icon (2–3 adaptive-icon options with a monochrome layer, previews first) and splash
   (`core-splashscreen`, approved).
   Done (23 Dec 2026, approved with "next"). Owner's answers: icon option **A "Forest"** (of A Forest / B Paper / C Night, previews
   rendered as a sheet); splash **kept as R2 built it, no `core-splashscreen`** (the Android 12+ system splash
   stays blank cream, then Compose plays Figma's reveal; the library would show the icon twice in a row).
   - `mipmap-anydpi/ic_launcher.xml` (adaptive, minSdk 26 so no PNG mipmaps): background `@color/icon_background`
     #3E5846 (`StoicColors.Primary`), foreground `drawable/ic_launcher_foreground` = the symbol's two paths
     (`StoicIcons.StoicSymbol`, viewBox 60×64) in `@color/icon_symbol` #F8F8F2, 42 dp tall in the middle of the
     108 dp canvas (scale 0.65625, translate 34.3125/33: corners ~29 dp from the centre, inside the 33 dp safe
     circle); monochrome layer `drawable/ic_launcher_monochrome` (same paths, black) for Android 13+ themed
     icons. The old placeholder ring and `sage_accent` are gone.
   - Play Store listing icon: `app/src/main/ic_launcher-playstore.png`, 512×512, full square (Play rounds it),
     same proportions; made with a Python script (not part of the build).
   - Debug: `adb shell am start -n com.ayan.keepup/.debug.IconPreviewActivity` draws the real `R.mipmap.ic_launcher`
     with the phone's own mask at 108/72/56/40 dp on light and dark backgrounds, plus themed light/dark from the
     monochrome layer. Nothing on the home screen is touched.
   - F62 (23 Dec): Samsung's squircle mask, symbol well inside it at every size; themed versions fine; cold start
     from the launcher intent → splash → Progress (1.2 s to the first frame). Not checked: the owner's own home
     screen (Claude doesn't look at it), Pixel's circle mask on a device (the preview sheet shows it).
8. First-launch onboarding: 3 screens (what Keepup does; privacy; daily goal). Stills first.
9. Privacy policy (hosted on GitHub Pages; covers what stays on the phone, what Part C syncs, Crashlytics)
   and an About screen (version, policy link, sound credits).
   Done (23 Dec 2026, approved with "next"). Owner's answers: contact **ayankr.mondal6296@gmail.com**; hosted from a **separate public
   repo `stoic-privacy`** (keeps the Keepup source private); **moved 24 Dec 2026** to Stoic's own Firebase Hosting site,
   https://stoic-9a515.web.app/privacy (source `hosting/public/privacy.html`, see "App Distribution" after C16);
   scope **as shipped in v0.4 + B12's crash reports** (accounts not in the app yet; before Part C ships the policy
   gets a sync section and a new date).
   - Source then (now `hosting/public/privacy.html`): `F:\stoic-privacy\index.html` (+ README.md), outside this repo; the owner creates the GitHub repo,
     pushes, and turns on Pages (main, root). One self-contained page in the Stoic colours: no scripts, no web
     fonts, no trackers. Sections: short version; what stays on the phone (recordings, time-lapses, session details,
     progress, settings; app backup is off, `allowBackup="false"`); camera and the photo picker; what leaves the
     phone (Save → gallery, Share → the chosen app, temp copies deleted after an hour, the Instagram/WhatsApp
     install check); crash reports (Firebase's own list: error + stack, time, app version, model, Android version,
     RAM/disk, background state, Crashlytics installation UUID + Firebase installation ID; kept 90 days; no Google
     Analytics, no advertising ID; off in Profile → Settings → Crash reports); every permission incl. the
     WorkManager ones Glance brings (network state, wake lock, boot completed, foreground service); the widget is
     visible on the home screen; deleting data; children (not directed at under-13s); future accounts; changes;
     contact. Dated 23 December 2026. **B12 must match it** (switch in Settings, on by default, Crashlytics only, no
     Analytics); Crashlytics adds INTERNET, which the policy already lists ("only to send crash reports").
   - App: `feature/about/AboutLinks.kt` (`PRIVACY_POLICY_URL`, `CONTACT_EMAIL`); About's "Your privacy" card has
     rows "Privacy policy · Read the full policy on the web" (browser) and "Contact · <email>" (mailto), shared
     `LinkRow` (also the sound credits). The card's summary still says "Nothing is uploaded": B12 must reword it
     when crash reports arrive.
10. Release build: R8 + keep rules (whole release build tested on the F62), signing from
    `keystore.properties` (gitignored), versionCode/versionName, `.aab`; step-by-step Play Console guide
    (internal testing; note the 12-testers/14-days closed test needed later for production).
    Done (23 Dec 2026, approved: "ok"):
    - `app/build.gradle.kts`: release `isMinifyEnabled` + `isShrinkResources` (R8 full mode, AGP default) with
      `proguard-android-optimize.txt`; no rules of our own were needed (`proguard-rules.pro` stays empty: the
      libraries' consumer rules cover Hilt, Room, Navigation's @Serializable routes, Media3, CameraX, Glance,
      DataStore). versionName **0.4.0**, versionCode **400** (major × 10000 + minor × 100 + patch). Signing
      config "upload" from `keystore.properties` at the project root (storeFile, storePassword, keyAlias,
      keyPassword; added to `.gitignore` with *.jks/*.keystore); without the file, release is signed with the
      debug key (installs over the debug app on the F62 and keeps its data; Play rejects it).
    - `docs/release-guide.md`: upload key with keytool (owner runs it, keeps the .jks + password outside the repo
      and backed up), `keystore.properties`, `bundleRelease` + signature check + keeping `mapping.txt`, Play
      Console account (personal; fee; identity), create app, every setup answer (privacy URL, no ads, no login,
      content rating, ages 13+, Data safety "no data collected" until B12 adds crash reports), store listing
      texts (short description 78 chars), internal testing (email list ≤100, Google-generated app signing key,
      tester link), later versions. Facts checked against Play Console Help (23 Dec): closed test ≥12 testers
      opted in 14 days in a row before production for personal accounts made after 13 Nov 2023; internal tests
      ≤100 testers, live within minutes; target API ≥36 since 31 Aug 2026 (Stoic: 37).
    - The Play build is signed with Google's key, so it can't install over the owner's debug build: trying it
      means uninstalling the debug app and losing its sessions (no export yet).
    - F62 (23 Dec), release APK (8.1 MB vs 29.6 MB debug; debug-signed; not debuggable, so `run-as` stops working
      until the debug build is reinstalled; settings backed up first to
      `C:\Users\ayank\stoic-db-backups\2026-12-23-before-B10\`): cold start 0.99 s → Progress with the real
      data; Record → 1-min Pomodoro round → break → Stop → time-lapse in ~10 s ("15s clip"); Save MP4 (720×1280,
      24.02 fps, 15.0 s), photo post PNG 1080×1350, sticker PNG 1080×964 see-through; Ranks, Studio grid → studio,
      Profile, Trophy case, Recaps (month + year), Journey, New goal, Settings, About "Version 0.4.0 (400)";
      Discard. No crash, no R8 errors in logcat. Gallery test files deleted.
    - Lesson (23 Dec): `adb install -r` closes the app and the home screen shows; taps meant for Stoic opened the
      owner's Clock app twice. Every adb input now goes through a guard that checks Stoic is focused (scratchpad
      `phone.sh`: `guard`, `tap`, `swipe`, `key`, `tapText`, `findTap`, `show`).
11. Android 9 (API 28) emulator: gallery saving with the storage permission + main flow (system image
    download approved).
    Done (23 Dec 2026, approved with "next"; no "Open settings" link for the "Don't ask again" case). No app bugs
    found on Android 9; one fix the owner asked for on the way (the tab bar gap, below).
    - Emulator: AVD `stoic_api28` (made by hand in `~/.android/avd/`: android-28 google_apis x86_64, 1080×2340 @420,
      4 cores, 3 GB, cameras "emulated", never the webcam, no audio input). Image 2.7 GB in the SDK
      (`system-images/android-28/google_apis/x86_64`), AVD folder 3.7 GB. On this PC (Intel Iris Xe) it only boots
      with `-gpu host`: `swiftshader_indirect` and `swangle_indirect` both die on an ANGLE d3d11 assert
      (`StateManager11.cpp:1197`). Start: `emulator -avd stoic_api28 -no-window -no-audio -no-boot-anim -no-snapshot
      -gpu host -port 5580`, then always `adb -s emulator-5580` (the F62 is connected too). Its Google Play services
      crash now and then ("keeps stopping" dialog over the app): an emulator issue, close it. uiautomator dumps
      stall while a video plays (studio): tap by position there. Scratchpad helpers: `emu.sh` (`etap`, `etapText`,
      `eclear` closes the Play services dialog, `eshot`).
    - Android 9 results: onboarding → Get started → Progress; Record asks the camera permission (Android 9's dialog)
      → preview with the emulated camera; preferences: Do Not Disturb "Needs Android 10 or newer" (disabled), Lock
      mode, timers; a 35-s session → Stop → time-lapse → studio ("15s clip"). Save MP4 → Android 9's storage dialog
      at that moment (not before). Deny → "Stoic needs storage access to save into your gallery.", nothing saved;
      Save again → the dialog again (now with "Don't ask again") → Allow → `Movies/Stoic/stoic_20261223_1921.mp4`
      (15.0 s, in MediaStore after the scan) and "Saved to Movies/Stoic ✓". Then without another prompt: photo post
      PNG 1080×1350, sticker PNG 1080×964 see-through saved as `… (1).png` (the name clash rule), the sticker editor
      (Android 9 has no Photo Picker: Android's file picker opens instead and works) → 1080×1920 PNG as `… (2).png`;
      a 77-s session → celebration dialog "Your first session" → Profile → Recaps → Year in Focus card → Save PNG
      `stoic_year_2026_1.png` 1080×1920. Studio grid, Profile, Settings, About fine. No Stoic crash in the log.
    - Not tested on Android 9: Lock mode, the widget, Share to other apps (none installed), "Don't ask again" ticked
      (then Save only shows the denied line; the only way back is Android's app settings: Stoic offers no link).
    - Tab bar gap (owner, 23 Dec, seen on the F62): `StoicNavBar` added its 10 dp bottom padding *on top of* the
      system navigation bar's inset, leaving an empty band above the system buttons. It now takes the larger of
      the two (`WindowInsets.navigationBars.union(WindowInsets(bottom = 10.dp))`) and handles the inset itself;
      `TabScaffold` and the showcase no longer add `navigationBarsPadding()`. F62: the tab items moved down 28 px
      (selected box y 2132..2264, centre ≈2198; the old tap y 2175 still hits); same on Android 9.
12. Firebase Crashlytics: on by default, switch in Settings, stated in the policy. The owner creates the
    Firebase project at this step (Claude writes the steps).
    Done (23 Dec 2026, approved with "next"), tested on the F62 with the owner's Firebase project. Owner's answers: add all three (Firebase BoM 35.3.0 → firebase-crashlytics 21.1.1,
    Google Services plugin 4.6.0, Crashlytics Gradle plugin 3.0.8, latest stable 23 Dec); **release builds
    only** send reports.
    - Build: both plugins declared at the root (`apply false`); `app/build.gradle.kts` applies them only
      when `app/google-services.json` exists (gitignored; `docs/firebase-setup.md` tells the owner how to
      make it). Without it the app builds and runs, no Firebase app is set up, crash reports stay off.
      Manifest placeholder `crashReportsByDefault` (debug "false", release "true") →
      `firebase_crashlytics_collection_enabled`. `firebase_sessions_enabled` = false (checked in
      firebase-sessions 4.0.3's `LocalOverrideSettings`): Sessions would report every app start, and the
      policy promises crash reports only. Crash reports and affected-phone counts still work; Firebase's
      "crash-free sessions" figure doesn't.
    - Code: `core/util/CrashReporter` (`available`, `setEnabled`) → `data/system/FirebaseCrashReporter`
      (@Singleton; no Firebase app → does nothing; `available` = Firebase set up && !DEBUG; `setEnabled`
      = `setCrashlyticsCollectionEnabled(enabled && available)`, and when off also `deleteUnsentReports()`,
      because Crashlytics keeps crashes recorded while off and would send them once it's on again).
      `UserSettings.crashReports` (DataStore `crash_reports`, default true). `KeepupApplication` follows the
      setting from launch (`distinctUntilChanged` → `setEnabled`): every launch re-applies it, so crashes
      kept from an "off" run are deleted. Crashlytics' own stored override applies "off" fully from the next
      launch (a crash later in the same run waits on the phone, then is deleted at that launch).
    - Settings (no Figma frame, Stoic card): "Crash reports" card after Storage: heading + "If Stoic crashes,
      send a report so the problem can be fixed. It holds technical details only: no videos, photos or
      session details." with a `StoicToggle`; the whole row toggles (Role.Switch). In builds that can't send
      (debug, or no Firebase project): "This build never sends crash reports." (`crashReportsNote`, tested).
    - About's privacy card no longer says "Nothing is uploaded": "…If Stoic crashes, it sends a crash report
      with technical details only. You can turn that off in Settings." The privacy policy (B9) already matches.
    - `docs/release-guide.md`: Data safety answers (Crash logs + Device or other IDs; collected, not shared,
      optional, encrypted in transit, Analytics; no deletion request). `docs/firebase-setup.md`: project
      "Stoic" with Analytics off, Android app `com.ayan.keepup`, `google-services.json` into `app/`, then the
      test plan (release build over debug, `am crash`, logcat, console; switch off → nothing sent).
    - Checked without the file (23 Dec): build + 278 unit tests pass; `assembleRelease` passes R8 (APK 8.3 MB,
      B10: 8.1 MB); flags debug false/false, release true/false; permissions = B10's + INTERNET. Policy fix:
      its "Background work" line now also says "run a task in the foreground" (FOREGROUND_SERVICE has come
      with WorkManager since A6; the B9 wording left it out). F62 (debug): Settings card with the note, the
      switch stored as `crash_reports` (off, then on again), About's new privacy text.
    - With the owner's file (23 Dec, Firebase project `stoic-9a515`, package `com.ayan.keepup`): debug + 278
      tests + release pass; `uploadCrashlyticsMappingFileRelease` runs in every release build (needs the
      network). F62, release APK over the debug build (backup `C:\Users\ayank\stoic-db-backups\2026-12-23-before-B12\`,
      DB identical to the A3 one), log levels raised with `setprop log.tag.FirebaseCrashlytics/Sessions/
      Installations VERBOSE` (reset afterwards):
      - Start: Crashlytics 21.1.1 on, "Sessions SDK disabled through settings API. Events will not be sent."
      - Switch on + `adb shell am crash com.ayan.keepup` → "Sending report through Google DataTransport" in
        the crashing process itself (Crashlytics now sends fatal crashes at once, `report_upload_variant` 2).
        No Analytics ("no Firebase Analytics"), no user ID. The owner checks the console.
      - Switch off (Settings card, release shows no note) + crash → "Completed exception processing", nothing
        sent; relaunch → "Automatic data collection is disabled. Waiting for send/deleteUnsentReports" →
        Stoic's delete; switching on again and a fresh launch → "No crash reports are available to be sent".
      - Off at launch: Sessions "No Sessions subscribers… Events will not be sent", no settings request, no
        installation-ID registration in the log.
      - Restored: reports on, debug build back (logs "crash reports off": debug never sends), database and
        settings byte-identical to the backup, thumbnails/time-lapses intact.
      - Phone quirks: after `am crash` Android brings the previous app forward (the owner's Clock app, in the
        task stack since B10; nothing tapped there) and, after a second crash, "Stoic keeps stopping" (Close app
        dismisses it). Plain `dumpsys window | grep -m1 mCurrentFocus` then kept listing the dismissed dialog:
        `phone.sh`'s guard now reads `dumpsys window displays` (display 0's real focus).

Part C: accounts and the real Study circle (Firebase, Spark plan, no Blaze for now)
13. Google sign-in (Firebase Auth + Credential Manager), only for the Study circle; the app stays fully
    usable offline without an account. `google-services.json` is NOT committed (gitignored); Claude says
    where to put it.
    Done (23 Dec 2026, approved with "next"; Claude's choices kept: title "Study together", sign-in once after
    onboarding, no sign-out confirmation, deletion by email within 30 days until step 18). Owner's answers: add all four (Firebase BoM 35.3.0 → firebase-auth 25.0.0,
    `androidx.credentials:credentials` + `credentials-play-services-auth` 1.6.0, `googleid` 1.2.1, latest stable
    23 Dec); **Google only for now** (no email/password, no Sign up tab; email can come later).
    - Build: `app/build.gradle.kts` reads the project's web OAuth client ID (google-services.json, `client_type` 3,
      present once Google sign-in is on in the console) into `BuildConfig.GOOGLE_WEB_CLIENT_ID`; empty = "this
      build can't sign in" (the app still builds without the file). Own `Task.awaitResult()` (data/account) instead
      of kotlinx-coroutines-play-services.
    - Code: `domain/model/Account` (uid, name, email, `shownName`), `SignInProblem` (NOT_AVAILABLE, NO_GOOGLE_ACCOUNT,
      OFFLINE, FAILED); `domain/repository/AccountRepository` (`available`, `account` StateFlow, `signInWithGoogle(idToken)`,
      `signOut`) → `data/account/FirebaseAccountRepository` (Firebase restores the user at launch; auth-state listener;
      never logs names/emails/tokens; tag `KeepupAccount`); `core/util/GoogleAccountPicker` (`pick(activity)` →
      `GooglePick` Token / Cancelled / Problem, `forget()`) → `data/account/CredentialManagerGooglePicker`
      (`GetSignInWithGoogleOption`, the button flow that always asks which account; sign-out calls
      `clearCredentialState`). No new permission.
    - Sign-in screen (`feature/signin`, `SignInRoute`): Figma's "01 · Log in" (15:2) with Google only: dark masthead
      (logo `StoicLogoSize.Header` + title "Study together" in `StoicType.Hero`, new token `StoicColors.OnMasthead`),
      light status-bar icons while open; form sheet (FormSheet colour, top radius 24) with the intro "Sign in to join
      study groups and compare focus time with friends." + three `SheetPoint`s (moved into `component/stoic`):
      everything else works without it / videos stay on this phone / your Google name and email; at the bottom a
      problem line, "Continue with Google" (Dark, 54, Google's "G" on a white disc: `StoicIcons.GoogleG`, colours in
      `GoogleBrandColors`, drawn with `Image`; `StoicButton(leading = …)`), "Continue without an account" (Outline, 54)
      and a "Privacy policy" link. `SignInViewModel` (JVM-tested with fakes + Robolectric for the Activity).
    - Where: first launch, once, after the onboarding pages when this build can sign in and nobody is signed in
      (Figma's prototype: onboarding → Log in; `onboardingDone` is set after it; Back returns to the last onboarding
      page, `OnboardingScreen(startOnLastPage)`); Ranks' card "Sign in to compare with friends" + Dark "Sign in" (signed
      in: "You're signed in" + "Study groups and the weekly leaderboard are on their way…"; `RanksViewModel`); Settings'
      new first card "Account" (signed out: text + Soft "Sign in"; signed in: initial badge, name, email, "Signed in with
      Google. Signing out keeps everything on this phone." + Soft "Sign out", no confirmation; no Firebase: "This build
      can't sign in."); Profile's Study groups card says "Signed in as Ayan".
    - Docs: `docs/firebase-setup.md` section 5 (turn on the Google provider with public name "Stoic", add the debug
      SHA-1, download the file again; later the upload key's and Play's app-signing SHA-1s). Privacy policy
      (`F:\stoic-privacy\index.html`): new "Your account (optional)" section (name, email, photo link, Google's account
      ID, Firebase user ID, created/last sign-in; sign out in Settings; deletion by email within 30 days until step 18),
      short version, network permission, deleting data, children; "Accounts in the future" removed. `docs/release-guide.md`:
      Data safety additions for the sign-in build (Name, Email address, User IDs; account creation via OAuth) and App access.
    - Permissions (owner: remove): the libraries brought USE_BIOMETRIC + USE_FINGERPRINT (androidx.biometric, via
      Credential Manager) and READ_GSERVICES (reCAPTCHA, via firebase-auth); all three are `tools:node="remove"` in the
      manifest, so the merged list is exactly B12's. Release APK 9.0 MB (B12: 8.3 MB).
    - Build fix: `gradle.properties` `ksp.incremental=false`. Since the new libraries, incremental KSP failed after every
      BuildConfig/manifest change ("Number of loaded files in snapshots differs", kspDebugKotlin/kspReleaseKotlin); clearing
      `app/build/kspCaches/<variant>` only helped once.
    - Checks: build + 286 unit tests (8 new: `SignInTextTest`, `SignInViewModelTest`; fakes `FakeAccountRepository`,
      `FakeGoogleAccountPicker`) + release with R8. F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-23-before-C13\`,
      identical to B12's): with the old google-services.json → "This build of Stoic can't sign in." (button off), Settings
      "This build can't sign in."; after the owner turned on the Google provider, added the debug SHA-1 and replaced the
      file (project `stoic-9a515`, OAuth clients type 1 with the debug key + type 3): "Continue with Google" → Google's
      "Choose an account · to continue to Stoic" (GMS `GoogleSignInActivity`; Claude never screenshots it) → Back = no
      message; the owner picked their account → screen closed, Ranks "You're signed in", Profile "Signed in as …", Settings
      card (badge, name, email, Sign out); Sign out → all three signed out again (log `KeepupAccount: signed out`).
      First launch (onboarding_done flipped false in the settings file, restored by the flow itself, byte-identical
      afterwards): 01/04 → Skip → sign-in → Back → 04/04 → Get started → sign-in → Continue without an account → Progress.
      Release build (not debuggable): sheet opens, owner signed in → Ranks signed in; debug build back, still signed in
      (Firebase keeps the user in `shared_prefs/com.google.firebase.auth.api.*`, app-private, no backup). Database,
      settings, thumbnails and time-lapses unchanged.
14. Sync session metadata only (never video): deterministic session IDs (idempotent retries), one
    document per user per day; security rules check each write adds one valid session, raises the total
    by exactly its credit, total ≤ 24 h, no overlap (starts after the day's last end). Room v4 sync state.
    Past sessions are synced too on first sign-in.
    Done (23 Dec 2026, approved: "ok"; Claude's four choices kept: a session counts on its start day, sync only while
    Stoic runs, a discard removes it from the account (empty days stay), another account on the phone gets the sessions
    too). Owner's answers: add Firestore (27.3.0 via the
    BoM); sync **times, focus time and category only** (titles and notes stay on the phone until a feed needs them);
    database in **asia-south1 (Mumbai)**; rules **pasted in the console now** (`firestore.rules` at the repo root), emulator
    tests stay in C17. Sync state is Room **v5** (v4 was taken by T1).
    - Firestore: `stats/{uid}/days/{yyyymmdd}` = `totalSeconds`, `sessionCount`, `lastEnd` (ms), `changed` (the session key
      the write touched), `sessions` map key = start ms → `{start, end, credited (s), category, tz (UTC offset minutes)}`.
      A session belongs to the day it started on in the phone's zone (a session past midnight counts on its start day).
      Rules: read own days only; create/update must add exactly one session (key == string(start), start ≥ 2024, end >
      start, end ≤ server time + 10 min, credited ≥ 1 and ≤ span + 1 min, tz −720..840, category 1–40 chars, its local
      date == the doc ID via `timestamp.value(start + tz·60000)`, start ≥ lastEnd, total' = total + credited ≤ 86,400,
      count + 1, lastEnd' = end, ≤ 200 sessions), or remove exactly one (total − credited, count − 1, lastEnd kept), or
      change only one session's category; no deletes. Uses MapDiff (`diff().addedKeys()` etc.).
    - Domain: `model/Sync.kt` (`SyncedEntry` with `key`/`day`, `DayDocument`, `SyncRecord`, `SyncRefusal` OVERLAPS /
      OVER_A_DAY / TOO_MANY_IN_A_DAY / NOT_VALID, `SyncProblem` OFFLINE / NO_DATABASE / NOT_ALLOWED / FAILED, `StoreOutcome`,
      `SyncStatus`); `usecase/SessionSync.kt`: `DayRules` (the rules' checks, run by the app inside the transaction so a
      refusal is recorded instead of retried, and PERMISSION_DENIED always means "not set up"), `SyncPlanner` (SAVED +
      INTERRUPTED with ≥1 s credited sync; PENDING_REVIEW waits for the studio to close; category trimmed to 40, blank →
      "Other"; order: discards, category changes, new sessions oldest first; refused ones skipped, forgotten once
      discarded); `usecase/SyncSessions` (@Singleton, Mutex, one change at a time, stops at the first problem; `status`).
    - Data: `synced_sessions` (uid, sessionKey, day, category, creditedSeconds, refused; PK uid+sessionKey; per account,
      so another account signing in gets the sessions too) + `SyncDao` + `RoomSyncRecordRepository`;
      `data/sync/FirestoreDayStore` (transaction: read day → `DayRules` → set whole doc; memory cache only; error codes →
      `SyncProblem`), `DayDocumentMapper` (Longs, so the rules' `is int` holds), `SessionSyncRunner` (started by
      `KeepupApplication`; while the app process runs, no background job: account + synced sessions' start/subject/credit +
      network callback → 1.5 s settle → run; retries 30 s doubling to 15 min; a connection coming back retries at once).
      Manifest declares ACCESS_NETWORK_STATE (already merged from WorkManager): permission list unchanged.
    - UI: Settings' Account card: signed-in body "Signed in with Google. Each session's times, focus time and category sync
      to your account, never videos or photos. Signing out keeps everything on this phone." + a sync line under the
      account (`syncStatusText`: "5 sessions synced · up to date" / "Syncing 3 sessions…" / "2 sessions waiting for a
      connection" / "1 session not synced yet · Stoic will try again" / "+. 1 session can't sync: …"). Sign-in screen's
      second point: "Only each session's times, focus time and category go to your account. Never videos or photos."
    - Docs: `docs/firebase-setup.md` section 6 (create the database, paste the rules); privacy policy ("Your sessions" in
      the account card, short version, network, deletion); `docs/release-guide.md` Data safety: App activity → Other
      actions from the sync build.
    - Debug: `adb shell am start -n com.ayan.keepup/.debug.SyncRulesProbeActivity --es mode dump` lists the account's day
      documents (logcat KeepupSyncProbe); `--es mode probe --es day <yyyymmdd of an existing day>` sends 18 writes/reads
      the rules must refuse (new days in 2025/2023/the future, another uid, an existing day's overlap/totals/delete).
    - Checks: build + 309 unit tests (23 new: `SessionSyncTest.kt` = SyncedEntry, DayRules, SyncPlanner, SyncSessions with
      `FakeDayServer` + `FakeSyncRecordRepository`, DayDocumentMapper, SyncStatusText; MigrationTest 4→5). F62 (backup
      `C:\Users\ayank\stoic-db-backups\2026-12-23-before-C14\`, identical to C13's): before the database existed →
      "PERMISSION_DENIED: Permission denied on the service" → NOT_ALLOWED, "5 sessions not synced yet · Stoic will try
      again", nothing marked refused. After the owner created the database and published the rules: the 5 past sessions →
      day 20261213, 156 s, 5 sessions (keys = starts). Test session (45 s): not synced while the studio was open; Back →
      day 20261223; probe: all 18 refused, own read allowed; category Reading → synced; Discard → removed (the day stays
      as an empty document: total 0, no sessions; the rules allow no deletes). Settings "5 sessions synced · up to date".
      Database: sessions and every other table identical to the backup (v4 → v5, + 5 `synced_sessions` rows); settings
      restored from the backup (the studio's category pick had changed `lastSubject`).
      Release build (R8, 9.7 MB, permissions unchanged): a 30-s test session → Back → synced; Discard → removed. Debug
      build back, still signed in; database tables and settings identical to the backup, thumbnails/time-lapses intact.
15. Study circle as designed: invite by App Link (Firebase Hosting) or username, group weekly goal +
    contributions, "in the library now" (heartbeat, ~10-min expiry), cheers, nudges. Comments
    ("3 notes") not now: hide that button.
    Owner's answers (24 Dec 2026): **two halves**, each with its own phone check and "next": C15a = groups, invites,
    Figma's weekly leaderboard; C15b = "focusing now", the group weekly goal + contributions, cheers and nudges (in-app;
    C16 adds notifications) and the App Link. Invites: **a 6-character code now** (shared as text), the tappable App Link
    (Firebase Hosting; Node.js + Firebase CLI on this PC) in C15b. Names: **the Profile name**, defaulting to the Google
    first name; no usernames, no search (people join only by code). Global tab: **"coming later"** until App Check (S6).
    Joining another person's group is tested **on the emulator in C17** (only one account on the F62).
    C15a done (24 Dec 2026, approved with "next"; Claude's six choices kept: synced sessions by start day count, the first
    group saves the Google first name as the Profile name, the group list as a dialog, the invite code on the card until
    15b, limits 50 members / 10 groups / 30-character names, notes stay until closed). No Figma frames: phone stills approved.
    - Firestore (`firestore.rules`, group rules added below the session rules; the owner published them):
      `groups/{gid}` = name, code, createdBy, createdAt, memberCount (members read it; only memberCount changes, by one,
      as the requester's own line appears/goes; ≤50); `groups/{gid}/members/{uid}` = name, code, joinedAt, weekStart
      (yyyymmdd Monday), weekSeconds (≤604,800), updatedAt (= server time) — members read them, each writes only their
      own name/week; `inviteCodes/{code}` = groupId, name (get by anyone signed in, never listed; made only with a new
      group by its maker; can't be overwritten); `users/{uid}/groups/{gid}` = joinedAt (own list). Making, joining and
      leaving are one batch/transaction and each rule checks the others with `existsAfter`/`getAfter`, so member line,
      own list and memberCount always change together; joining needs the code on the new line. The last member leaving
      deletes the group and its code (transaction). No indexes.
    - Domain: `model/Groups.kt` (`Group` + MAX_MEMBERS 50 / MAX_NAME_LENGTH 30 / MAX_GROUPS_PER_PERSON 10 (app-checked),
      `GroupMember`, `MemberStats`, `JoinPreview`, `GroupProblem`, `GroupResult`, `Live` Loading/Ready/Failed);
      `usecase/Groups.kt`: `InviteCodes` (32 characters without I/O/0/1; `read` takes "k7p 2qm", "K7P-2QM" or a whole
      pasted message), `GroupWeeks` (Monday–Sunday in the phone's zone; the week total = this week's **synced, unrefused**
      records by start day; "Dec 21–27" / "Dec 28 – Jan 3"), `GroupLeaderboard` (most first, ties by name, a line from an
      earlier week counts 0), `GroupNames` (tidy; Profile name else Google first name, never the email; "Stoic friend"),
      `StudyGroups` (@Singleton: `mine` shared live list, `lookUp` (NO_SUCH_CODE / ALREADY_MEMBER / TOO_MANY_GROUPS),
      `create`, `join`, `leave`, `myStats`; the first make/join saves the Google first name as the Profile name when none
      is set, so Profile shows what groups see).
    - Data: `data/sync/FirestoreProvider` (the one configured Firestore, memory cache; the day store uses it too),
      `data/groups/FirestoreGroupRepository` (snapshot listeners; the own-list listener skips pending writes so a group
      is read only after the server confirmed the join; a refused group read = just left), `GroupStatsPublisher`
      (started by `KeepupApplication`, while Stoic runs: on synced-records changes (`SyncDao.observeAccount`), Profile
      name changes and a new Monday, 2 s settle → writes name + week to each group whose line differs from what this run
      wrote; offline waits for the next change; log `KeepupGroups`).
    - Ranks (`feature/ranks`): signed out = the sign-in card; signed in = Figma's "My groups / Global" chips; no groups →
      "Study groups" card with Create a group (Dark) + Join with a code (Outline: Soft vanished on the green card);
      groups → Figma's group card ("Probe Owls ▾" opens the group list, "Dec 21–27", second line "Invite code 8NH EC5" +
      Invite pill → share sheet text with the code; 15b puts "focusing now" there), "This week · N members", Figma's rows
      (01, name Medium 13 / SemiBold for you + "You", time SemiBold 13 Primary, your row tinted, no divider next to it;
      new `StoicType.RowName`, `StoicShapes.LeaderRow`), footer. Global → "Global ranking comes later". Problems/notes in
      a white card with a close button above the group card ("One moment…" while working). Dialogs (Stoic style): group
      list (pick, Create a group, Join with a code, "Leave <name>"), New group (name ≤30 + who sees what), Join a group
      (code or pasted message), "Join <name>?" confirm, "Leave <name>?" (last member: deleted). Texts in `RanksText.kt`.
    - Profile: under the name "Shown in your study groups" (in a group) / "Only on this phone"; Study groups card "Night
      Owls · 6 members" / "Night Owls and 1 more group" / "Make one or join with an invite code". Sign-in screen's third
      point mentions that groups see only the name and weekly focus time.
    - Docs: `docs/firebase-setup.md` section 7 (publish the rules) + what Firebase stores; privacy policy "Study groups"
      (what members see, what is stored, leaving; dated 24 Dec 2026); `docs/release-guide.md` Data safety note.
    - Debug probe: `SyncRulesProbeActivity --es mode groups` (ids, counts, own week; no names) and `--es mode groupprobe
      --es group <id>` (4 member reads/writes allowed, 18 bad writes refused).
    - Checks: build + 325 unit tests (16 new in `GroupsTest.kt`: InviteCodes, GroupWeeks, GroupLeaderboard, GroupNames,
      StudyGroups with `FakeGroupServer`, RanksText). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-24-before-C15\`):
      before the rules → "Couldn't load your groups", no crash; after: empty state → made "Probe Owls" (code 8NHEC5, the
      Google first name saved as Profile name) → probe 4 allowed / 18 denied → join "hello" / "zzzzzz" / "8nh-ec5" → the
      three messages → Profile name "Tester" → the row followed in ~2 s → a 1-min test session → synced → row "1m" →
      second group "Probe Pals" (selected, 1m) → switch back → Invite opened the share sheet (not looked at) → Global →
      Profile "Probe Owls and 1 more group" → Leave both (last member: deleted; "8NHEC5" then "No group has the code") →
      probe: 0 groups. Test session discarded (removed from the account), settings restored (byte-identical), every table
      identical to the backup, thumbnails/time-lapses intact.
    C15b done (24 Dec 2026, approved with "next"), no Figma frames for the new parts (Figma's group card has the "N focusing now" line): phone
    stills + debug stills with sample members shown for approval. Owner's answers: **"focusing now" on by default with a
    switch** (Settings "Show when I'm focusing"; heartbeat every 5 min, gone 10 min after the last; pauses and breaks read
    as not focusing); **any member sets the group goal** (the card says who; no goal until someone sets one); **today's
    time is shared** (nudges only to members with nothing today, one a day per person; cheers to anyone, one a day per
    person; the faces show today's time); **the App Link in C15b** (Firebase Hosting, deployed by Claude with the owner's
    approval).
    - Firestore (`firestore.rules`): member lines gain optional `todayDate`, `todaySeconds` (≤86,400), `focusingSince`
      (Timestamp ≤ now + 10 min, null = not focusing), `beatAt` (must be the server time when written); groups gain
      `weeklyGoalHours` (0–500, 0 = none) + `goalSetBy` (**the setter's uid**, changed on the phone check from a name so
      a renamed or departed member leaves nothing behind; the card shows their current name, nothing once they left);
      any member updates only those two. `groups/{gid}/notes/{type_from_to_day}` = type cheer/nudge, from (= auth),
      fromName (= the sender's member name), to (a member, not self), day (today somewhere on Earth, UTC−12…+14), at
      (= server time); a nudge only when the target's line has under 60 s for that day; the ID makes it one of each a
      day per pair; no updates; read/delete by sender or receiver (or anyone when the group has one member).
    - Domain (`usecase/Groups.kt`): `InviteLinks` (https://stoic-9a515.web.app/join/CODE ↔ code), `PendingInvite`
      (@Singleton, a link's code until Ranks takes it), `GroupPresence` (BEAT_MS 5 min, EXPIRY_MS 10 min, `isFocusing`,
      `focusing` longest first, `todaySecondsNow` = the line's today + the running session, used by faces and the member
      card alike), `GroupGoals` (`suggested` = 10 h × members, 5..500 in steps of 5; `progress` → `GroupGoalProgress`:
      top 4 shares + "N others"), `Nudges` (`canNudge`, `candidate`), `StudyGroups.setGoal/send/inbox/sent/markSeen`
      (notes seen are remembered in `UserSettings.notesSeenAt`; notes older than yesterday deleted on close; leaving
      deletes the notes you sent and got; the last member leaving deletes all).
    - `GroupStatsPublisher`: also writes today's synced time and, while the camera records (RECORDING/STARTING) and the
      switch is on, `focusingSince` = the session start + a `beatAt` every 5 min; pause/stop/switch off → null. Log
      `KeepupGroups`: "week total sent to N of M groups (focusing | heartbeat N | not focusing)".
    - Ranks: InboxCard ("Maya and Leo cheered you on · In Night Owls", close = seen) → group card (Figma's line: LiveDot
      + "2 focusing now" + names, or the idle dot + "Nobody focusing right now"; then "Invite code …" + Invite) →
      "Focusing now" faces (48 dp initial with a LiveDot ring, name, "2h 15m today") → the board (other rows open the
      member card) → GoalCard ("GOAL THIS WEEK · Set by Maya · Change", hero total "of 60h together", a bar of shares in
      `StoicColors.GoalShares`, legend, "16h 30m to go · 4 days left"; none: "Group goal" + Soft "Set a goal") → NudgeCard
      ("Sam hasn't focused yet today" + Dark "Nudge") → footer ("Tap a friend to cheer them on." with 2+ members).
      Member card: initial, name, "10h 30m this week · 1h 35m today", "Focusing now", "Cheer Maya on" / "Cheered today",
      "Send a nudge" / "Nudged today", Close. Goal dialog: − / + stepper, "About 10h each for 6 members", Save goal,
      "Remove the goal". New tokens `LiveDot` #76917A (Figma 32:227), `LiveDotIdle` #D1DAD0, `GoalShares`.
    - Invite message: "Join my study group "X" on Stoic and let's compare focus time each week:
      https://stoic-9a515.web.app/join/CODE … Or open Stoic → Ranks → Join with a code and enter CODE". App Link: an
      autoVerify intent filter on MainActivity (https, stoic-9a515.web.app, /join/); `MainActivity.takeInviteLink` (cold
      start and onNewIntent) → `PendingInvite` → Ranks tab (not while recording) → the usual join confirm. Signed out:
      the sign-in card says "Sign in to join your friend's group".
    - Hosting (`firebase.json`, `.firebaserc`, `hosting/public/`): `/.well-known/assetlinks.json` (the debug key's SHA-256
      for now; add the upload key's and Play's app-signing key's before the Play build, `docs/firebase-setup.md` §8),
      `/join/<code>` → `join.html` + `join.js` (shows the code, an "Open in Stoic" intent link, how to join by hand; no
      cookies, no trackers, strict CSP), index and 404. Deploy: `firebase deploy --only hosting --project stoic-9a515`.
    - Settings: "Show when I'm focusing" card for signed-in users (SwitchRow, also used by Crash reports). Sign-in screen
      and "who sees what" texts mention today's time and recording. Privacy policy and `docs/firebase-setup.md` updated
      (the policy is still dated 24 Dec 2026).
    - Debug: `SyncRulesProbeActivity --es mode groups` now shows today, focusing yes/no, the last beat's age and the goal;
      `groupprobe` adds 4 allowed (goal, heartbeat, list notes to me / mine today) and 12 refused (goal 501 h, signed as
      someone else, signed with a name, goal + rename, phone-clock heartbeat, over 24 h today, focusing from tomorrow,
      cheer to self, cheer/nudge to a non-member, wrong ID, last year). `RanksStillActivity --es show board|member|goal`
      draws Ranks with sample members (debug builds only; the app never shows made-up people).
    - Checks: build + 343 unit tests (`GroupsLiveTest.kt`: InviteLinks, GroupPresence, GroupGoals, Nudges, StudyGroups
      live, Ranks texts). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-24-before-C15b\`): `pm get-app-links` →
      verified; made "Probe Owls" (C5C 9RS) → "Nobody focusing right now", Set a goal (10h suggested) → 20h → "0m of 20h
      together"; probe 8 allowed / 29 denied; recording → "focusing" at once, "heartbeat 1" at 5:00; force-stop
      mid-session → dump "focusing yes, last beat 25 s ago" then after recovery "not focusing", 324 s today; goal 5h →
      bar "You 5m"; links from a cold start and from Profile → Ranks "You're already in that group." / "No group has the
      code ZZZZZZ…"; switch off → a 12-s recording sent nothing; sample stills (faces, inbox, goal shares, nudge, member
      card, goal dialog). After the goal-by-uid change the owner published the rules again: probe 8 allowed / 30 denied
      ("signed with a name" refused), Set a goal → "Set by you". Cleanup: left Probe Owls (0 groups), the 5-min test
      session discarded, settings restored (byte-identical to the backup), every table identical, thumbnails/time-lapses
      intact. Stills sheet: scratchpad `c15b-sheet.png` (may be cleared). Not testable with one account (C17's emulator):
      other members focusing, receiving and sending cheers and nudges, joining through a link from another account.
16. Cheers/nudges: in-app banners + a background check every 15+ min with local notifications (no Blaze);
    keep a seam to switch to Cloud Functions + FCM later. POST_NOTIFICATIONS asked only when joining a
    circle. INTERNET approved.
    Owner's answers (24 Dec 2026): **permission after creating or joining a group**: a Stoic sheet first ("Get cheers
    and nudges as notifications", Allow / Not now), then Android's dialog; Not now → a Settings row turns it on later
    (opens the system settings once Android stops asking). **WorkManager as a direct dependency** (`work-runtime-ktx`,
    latest stable compatible with Glance; worker gets its objects through a Hilt EntryPoint, **no hilt-work**); runs
    only signed in, in a group, online. **Every 15 min.** Events: **cheers, nudges, someone joined a group, group goal
    reached** (once a week per group). Texts: "Maya cheered you on" / "In Night Owls" (several merge: "Maya and Leo
    cheered you on"), "Leo nudged you" / "Night Owls · A short session still counts today" + a **"Start a session"
    button → Record**, "Sam joined Night Owls" / "4 members now", "Night Owls reached its goal" / "60h together this
    week"; a tap opens Ranks on that group; one notification per kind per group, updated, not stacked. **In-app
    banner** at the top of Progress / Studio / Profile (hides after a few seconds; never while recording or in a
    break; no system notification while the app is open). Channels Cheers / Nudges / Group updates; Settings
    "Notifications" card with **three switches + quiet hours** (on by default 10 pm – 7 am, From / Until rows with
    Android's time picker; held events wait for the first check after quiet hours). **FCM seam: interface only**
    (event source = polling now, shown by one notifier; no firebase-messaging, no tokens). **No Figma frames: phone
    stills + debug stills** of each notification and banner, as in C15.
    Done (24 Dec 2026, approved with "next"; rules re-published by the owner, the index deployed by Claude):
    - Firestore (`firestore.rules`, **re-publish needed**): groups gain `goalReachedWeek` (Monday yyyymmdd): any member may
      set only that field, an int between the Monday of 7½ days ago and tomorrow, when the group has a goal; a goal change
      must not write it (the app deletes it with `FieldValue.delete()`, which old rules also allow). `firestore.indexes.json`
      (notes: `to` + `at`, collection scope) for "notes to me since the last check"; `firebase.json` now names it (never the
      rules). Without the index the app reads every note to the user instead (FAILED_PRECONDITION, logged once).
      `docs/firebase-setup.md` §9: publish the rules, make the index (`firebase deploy --only firestore:indexes` or the console).
    - Domain: `model/GroupAlerts.kt` (`AlertChannel` CHEERS/NUDGES/GROUP_UPDATES, `AlertKind` CHEER/NUDGE/JOINED/GOAL,
      `GroupAlert` key "KIND:groupId" + `mergedWith`, `AlertMarks`/`GroupMarks` = what was already raised, `QuietHours`
      (wraps midnight; equal times = never quiet), `NotificationAccess` ALLOWED/NOT_ASKED/DENIED/OFF); `Group.goalReachedWeek`,
      `Group.unconfirmed` (this phone's own change not yet confirmed: alerts ignore the group until it is, so a refused write
      never counts as news; found on the phone), `GroupMember.joinedAt`; `UserSettings.alertChannels/quietHours/
      notificationsPromptDone/notificationsAsked`. `repository/AlertNotifier.kt` = **the FCM seam**: `AlertNotifier`
      (permitted, show, cancel, cancelGroup, cancelAll) + `AlertScheduler`; events come from polling now, a push service
      would call the same notifier later. `GroupMemoryRepository` (marks + the publisher's last line).
    - `usecase/GroupAlerts.kt`: `AlertTexts` (the owner's drafts; names merge newest first via `GroupNames.listed`: "Maya and
      Leo", "Maya, Leo and 2 others"), `GoalMarks` (`isCurrent` = the week ± a day; `shouldMark` from `GroupGoals.progress`),
      `AlertDiff` (pure: a group new to the marks starts quietly; notes after max(cursor, notes seen on Ranks), never one's
      own; joins only when memberCount rose, read as `joinedAt > mark`; leaves say nothing; the goal once per (week, hours);
      the first check ever looks back 24 h for notes), `GroupAlertCheck` (@Singleton, Mutex; `poll` = server reads for the
      worker, `update` = the open app's live lists; both read members only for grown groups and store the marks),
      `BackgroundAlerts.run()` (skips: signed out / every kind off / not allowed / Stoic open / quiet hours / offline;
      takes left groups' notifications away; shows only the kinds switched on), `AlertBanners` (queue, ≤5, merged per key),
      `PendingGroupOpen`, `OpenAppAlerts` (while visible: live lists → banners; hidden: waiting banners become notifications,
      not in quiet hours), `AlertSchedule` (check on only when signed in, in a group, a kind on and allowed; sign-out clears
      the shade and the banners), `MarkReachedGoals` (after the publisher's week write: groupOnce → membersOnce →
      `markGoalReached`).
    - Read costs (Spark: 50k/day for the whole project): a check = the user's list + each group + its new notes ≈ 3 reads per
      group when nothing happened (~300/day in one group at 15-min checks, less when offline/quiet/open); members only when
      the count rose; the goal needs no extra read (the reaching member's phone marks it). `GroupStatsPublisher` stores its
      last line (`group_last_published`), so the worker's process starts don't re-write the groups.
    - Data: `data/alerts/GroupAlertWorker` (CoroutineWorker, EntryPoint, always SUCCESS, log `KeepupAlerts` "background check:
      …") + `WorkManagerAlertScheduler` (unique periodic "group-alerts", 15 min, CONNECTED, KEEP); `SystemAlertNotifier`
      (channels Cheers / Nudges / Group updates, importance default; tag = key, id 16, so one per kind per group, updated;
      names merged with the one still showing; small icon `drawable/ic_notification` (the symbol), colour Primary, category
      social; tap → MainActivity `ACTION_OPEN_GROUP` (Ranks on that group, cancels it), nudge button "Start a session" →
      `ACTION_RECORD`); `DataStoreGroupMemory` (JSON in the settings file: `group_alert_marks`). Manifest: POST_NOTIFICATIONS.
      `core/util/AppVisibility` (MainActivity onStart/onStop).
    - UI: `feature/alerts/AlertsUi.kt`: banner (`AlertBannerHost` in `TabScaffold`: top of Progress / Studio / Profile, 4.5 s,
      slide in, initial with the LiveDot ring, title + body + "View" → Ranks on that group; never on Ranks (cleared there),
      never on Record, so never while recording or in a break); `NotificationsSheet` ("Get cheers and nudges", points "About
      every 15 minutes" / "Yours to change", Green "Allow notifications" / Soft "Not now") shown by Ranks once, after the first
      group is made or joined, then Android's dialog (13+). Settings "Notifications" card (signed in): the off line + "Allow
      notifications" (Android's dialog while it still asks) / "Open Android settings" (after a denial or when blocked), three
      SwitchRows, a divider, "Quiet hours" + From / Until rows → Android's `TimePickerDialog` in the Stoic colours
      (`Theme.Stoic.TimePicker`, `res/values/colors.xml` picker_*; Material's teal before the phone check).
    - Privacy policy (`F:\stoic-privacy\index.html`, still dated 24 Dec 2026): short version, a Notifications paragraph in Study
      groups, "the week it was reached", permissions (Notifications, network, background work).
    - Debug: `AlertsProbeActivity` (logcat `KeepupAlertsProbe`): `--es mode post --es kind cheer|cheer2|nudge|joined|goal|all
      [--es group <id>]`, `banner`, `check` (the real background check now; WorkManager refuses a forced early run),
      `goal --es group <id>` (a real "reached" write), `dump` (marks, settings, permission, next run), `clear`, `still`
      (Stoic's own notifications drawn with Android's templates, for stills without the owner's shade). `SyncRulesProbeActivity
      groupprobe` adds 3 allowed (mark, a goal clearing it, the notes-since query: FAILED_PRECONDITION = no index yet) and 5
      refused (next year, three weeks ago, as text, with a new goal, a group without a goal).
    - Checks: build + 376 unit tests (`GroupAlertsTest.kt`: QuietHours, AlertTexts, GoalMarks, AlertDiff, BackgroundAlerts with
      `FakeGroupServer` (+ `onceReads`, `joinedAt`), AlertBanners, AlertSchedule, NotificationAccess + Settings texts; settings
      and memory round trips in `DataStoreSettingsRepositoryTest`; fakes `FakeGroupMemory`, `FakeAlertNotifier`,
      `FakeAlertScheduler`). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-24-before-C16\`; the phone is in dark mode):
      made "Probe Owls" → sheet → Not now (no Android dialog) → Settings "Notifications are off until you allow them." →
      Allow → Android's dialog (granted with `pm grant`: the guard never taps other apps' windows) → card without the off line;
      check scheduled (first run at once: "Stoic is open", next in 15 min, needs a validated network); 4 samples + a second
      cheer ("Leo and Maya cheered you on") via `dumpsys notification` and the still; banners on Progress one after another,
      View → Ranks; banners waiting when Stoic went Home → 4 notifications; a cheer's tap intent → Ranks on Probe Owls (from
      Probe Pals) and that one cancelled; the nudge's button → Record (front camera preview, nothing recorded; screenshot
      deleted) and the nudge cancelled; `check` → "checked 2 groups: 0 new" (index fallback logged); From 10:00 am → "quiet
      hours", quiet off → checked; all three kinds off → "background check off" (job gone), on again → scheduled; a goal
      under the old rules → saved; the "reached" mark → refused (NOT_ALLOWED, no crash); leaving Probe Pals → its 4
      notifications and marks gone. Quiet hours set back to 10 pm. Not testable with one account (C17's emulator): real
      cheers, nudges and joins from others.
    - Second half (24 Dec, after the owner re-published the rules and approved the index; `firebase deploy --only
      firestore:indexes` by Claude): `groupprobe` **crashed Stoic** at "goal reached: as text": the refused write showed in the
      group listener until the refusal, and `getLong` threw. Fixed: `FirestoreGroupRepository` reads every field through
      `long` / `text` / `time` helpers that read a wrong type as missing. Then 10 allowed / 35 refused, no crash (the
      notes-since query FAILED_PRECONDITION while the index was still building, fine minutes later). A probe-made group
      delete (refused) also made the group vanish briefly: its marks were re-made quietly (no false alert; only the probe
      does such writes). `AlertsProbeActivity` now has its own task (`taskAffinity=""`), so starting it doesn't bring Stoic
      forward. Real goal: 15h goal + the "reached" mark with Stoic on Progress → banner "Probe Owls reached its goal · 15h
      together this week" (hid after 4.5 s); 20h + mark with Stoic in the background → `check` "checked 1 groups: 1 new" →
      notification (Group updates channel) "… · 20h together this week"; again → "0 new"; no index fallback any more.
      Cleanup: left Probe Owls (deleted; "You left Probe Owls.", notifications gone, "background check off", `groups` probe:
      0 groups), settings file restored (byte-identical), POST_NOTIFICATIONS revoked + flags cleared (never asked, as
      before), database byte-identical to the backup, thumbnails/time-lapses intact. Left: WorkManager's own database in
      `no_backup/` (harmless). Not seen: Stoic's notifications in the owner's real shade (Claude doesn't scroll it; the
      `still` shows the small icon faint on dark mode).
App Distribution (the owner's plan, 24 Dec 2026, done before C17; committed by the owner as 1cc2ca3, hosting deployed the
same day). Test builds for friends through **Firebase App Distribution with the CLI only** (no SDK, no Gradle plugin, no new
dependency). Full guide: `docs/app-distribution.md`.
    - Privacy page moved into this repo: `hosting/public/privacy.html` + `privacy.css` (the CSP allows no inline styles) +
      `favicon.svg` (also linked from index/join), served at https://stoic-9a515.web.app/privacy (`cleanUrls`). Updated for
      C16 (notification choices and quiet hours in Settings; the phone remembers which news it showed) and a new "Test builds"
      section (from Firebase's own list: email, name if given, Android's secure ID, Firebase installation ID, tester feedback;
      kept until the tester is removed, then deleted within 180 days). The URL replaced the github.io one in `AboutLinks.kt`,
      `hosting/public/index.html`, `join.html`, `docs/release-guide.md` and here. `F:\stoic-privacy` is no longer the source
      (the owner may retire that GitHub Pages site). Hosting deployed 24 Dec 2026 after the owner's "yes, deploy the hosting
      site" (`firebase deploy --only hosting`, 9 files, 5 new): live /privacy, /privacy.css, /favicon.svg, /, /join/ABC234
      and assetlinks.json all 200; /privacy.html 301 → /privacy; CSP, Referrer-Policy and nosniff headers present; the live
      /privacy and privacy.css are byte-identical to the repo files.
    - Version **0.5.0 / versionCode 500**.
    - `scripts/distribute.ps1` (ASCII, Windows PowerShell 5.1): JAVA_HOME → Android Studio's jbr when unset; stops on
      uncommitted changes (`git status --porcelain`); `testDebugUnitTest` then `assembleRelease` (stops on failure); prints the
      APK's package/version (aapt2 `dump badging`), size and signer DN + SHA-256 (apksigner, newest build-tools from sdk.dir),
      with a warning line for the debug key; asks for notes (or `-Notes`) and a typed `yes`; uploads with `firebase.cmd
      appdistribution:distribute <apk> --app <from google-services.json> --groups friends --release-notes … --project
      stoic-9a515`. `-DryRun` = everything but the upload (uncommitted changes only warn). Dry run on 24 Dec: tests + release
      pass, 0.5.0 (500), 9.4 MB, CN=Android Debug, SHA-256 1fa89143…397b (= `assetlinks.json`).
    - Tester group: alias `friends` ("Friends"), made with `firebase appdistribution:group:create` (0 testers). **Tester emails
      never go into the repo, logs or this file (public repo)**: the owner adds them in the console or in a terminal.
    - First upload (24 Dec 2026, owner: "publish the app in distribution"): `scripts/distribute.ps1` on the clean commit
      1cc2ca3 → tests + release pass → 0.5.0 (500), 9.4 MB, debug key → "uploaded new release 0.5.0 (500)", release notes
      added, "distributed to testers/groups" (the group had 1 tester, added by the owner). The "yes" was piped in by Claude
      after the owner's request.
    - Second upload (25 Dec 2026, the owner: "upload 0.6.0 (600) to the friends group … Use these release notes"): the script
      on the clean commit 2493378 (L2 + the bar fix) → 440 tests + release pass → 0.6.0 (600), 9.6 MB, debug key (SHA-256
      1fa89143…397b, as before) → "uploaded new release 0.6.0 (600)", the owner's notes added, distributed to 'friends'.
      Lesson: Claude had started L3 edits while the script's Gradle build ran; the APK was written before they could reach it
      (the same resources as a build of the commit, none of the new ones), but **never edit the project while an upload builds**.
    - Third upload (26 Dec 2026, the owner: "Upload 0.7.0 (700) to the friends group … You have my OK"): the script on the clean
      commit c34bcaa (S2) → unit tests (up to date: the same 469 that passed on that code) + release pass → 0.7.0 (700), 9.7 MB
      (10,185,212 bytes), debug key (SHA-256 1fa89143…397b) → "uploaded new release 0.7.0 (700)", Claude's release notes ("→"
      written as ">") added, distributed to 'friends'. No project file was touched while it built.
    - Fourth upload (26 Dec 2026, the owner: "upload 0.8.0 with your notes"): the script on the clean commit da616e6 (S3 kudos,
      video quality, the studio font fix, the Start check) → unit tests + release pass → 0.8.0 (800), 9.7 MB, debug key (SHA-256
      1fa89143…397b) → "uploaded new release 0.8.0 (800)", Claude's release notes added (one line, "-" between the points),
      distributed to 'friends'. No project file was touched while it built.
    - Signing: still this PC's debug key (`C:\Users\ayank\.android\debug.keystore`, never copied into the repo); the guide
      says how to back it up and what breaks without it (updates, Google sign-in SHA-1, invite links).
    - F62 release check (24 Dec; backup `C:\Users\ayank\stoic-db-backups\2026-12-24-before-AD\`; the settings file there
      already holds empty `group_alert_marks`/`group_last_published`, which the C16 debug build wrote at its first launch after
      the C16 restore): release APK (debug-signed) installed over debug with `-r`, data kept: Progress/Profile real data, still
      signed in ("5 sessions synced · up to date"), About "Version 0.5.0 (500)"; made "Probe Owls" → the notifications sheet →
      Allow → Android's dialog (granted with `pm grant`) → "background check on" and the worker's first run ("Stoic is open":
      the Hilt EntryPoint works under R8); a 1-min Pomodoro round (the owner's stored timer) → "focusing" sent → break → Stop
      (Back) → 59 s credited → time-lapse 15 s → studio Back → synced (6 on the account) → group row + a 10h goal ("9h 59m to
      go"); Home → the periodic check under R8: "checked 1 groups: 0 new" (marks JSON written and read back). Cleanup: left
      the group ("background check off", 0 notifications), session discarded (account back to 5), POST_NOTIFICATIONS revoked
      + flags cleared, debug build back, settings byte-identical to that backup, every table identical, thumbnails/time-lapses
      unchanged, nothing named *926* left. The camera had been left on the front lens, so the test clip showed the owner:
      Claude only viewed blurred captures from the Studio onwards and deleted them. Not testable: a real notification in the
      release build (needs another account; friends' cheers will do it), a fresh Google sign-in (C13 checked it in release).
17. Firestore security rules + tests on the emulator (Firebase CLI + `@firebase/rules-unit-testing`,
    development only, approved).
    Owner's answers (24 Dec 2026): **rules tests + an app check**: Node tests for every rule (2–3 person cases too), plus
    a debug-only switch that points the app at the emulators on this PC, run on the Android 9 emulator (never the F62, so
    the owner's account and data stay untouched), with a script playing friends who join, focus, cheer and nudge. **Add
    `firebase` 13.5.1** (the JS SDK, the peer of `@firebase/rules-unit-testing` 6.0.0), both only in the test folder,
    never in the app; Node's built-in test runner (no extra package). **Fixed rules are pasted by the owner** in the
    console as before (`firebase.json` keeps leaving the rules out).
    Done (24 Dec 2026, approved with "next"; committed by the owner as 916750b). Guide: `docs/rules-tests.md`.
    - `firestore-tests/` (npm, dev only; `node_modules/` and `firestore-debug.log` gitignored): `package.json` (exact
      versions, `package-lock.json` committed), `firebase.json` for the emulators only (Firestore 8080, Auth 9099, no UI;
      **no rules path**: the CLI refuses files outside its folder, so the tests and `friends.mjs` load `../firestore.rules`
      themselves). `npm test` = `firebase emulators:exec --only firestore --project demo-stoic "node --test
      --test-concurrency=1 test/*.test.js"` (needs JAVA_HOME = Android Studio's jbr; ~20 s). `RULES_FILE` loads another
      rules file (for weakened copies).
    - Tests (123): `test/setup.js` helpers write exactly what the app writes (`makeGroup`/`joinGroup`/`leaveGroup` =
      FirestoreGroupRepository's batches and transaction, `withAdded`/`withRemoved`/`withCategory` = DayRules); `days`
      (39: every session check incl. tz −720..840, start day, 24 h, 200 sessions, 10-min clock leeway, a minute's credit
      leeway, never deleted, owner only), `groups` (make/code/join/leave/50 members/no kicking/other collections), `members`
      (own line only, server-time heartbeat and updatedAt, bounds, code and joinedAt fixed), `goals` (goal 0–500 by self,
      reached mark range dayNumber(now−180 h)…(now+14 h)), `notes` (one a day per pair and type, signed by sender ID +
      name, nudge only under 60 s today, today somewhere UTC−12…+14, private, closed by either, leaving takes them).
      **No holes found** (all pass on the published rules). Weakened-copy check (scratchpad script, not in the repo): 27
      copies with one check removed → 25 caught; the 2 not caught are backed up by other rules (`!exists(group)` on a new
      code; `isOwner(uid)` on a new member line), so they can't fail alone. `firestore.rules` changed only in its header
      comment (points to the tests): no re-publish needed.
    - App check (debug only): `core/util/FirebaseEmulator` (`connectIfOn` first thing in `KeepupApplication.onCreate`,
      before Hilt: Auth `useEmulator(host, 9099)` + Firestore `(host, 8080)` when the private prefs
      `debug_firebase_emulator` hold a host; `BuildConfig.DEBUG` guard, so R8 removes it: the release APK has no trace of
      it, 9.4 MB as before). Debug `EmulatorSwitchActivity` (logcat KeepupEmulator): `--es mode on [--es host 10.0.2.2]`
      (refused while a real account is signed in), `signin --es name Sam` (a made-up Google token as plain JSON, which the
      Auth emulator accepts; one-word names: adb splits at spaces), `status`, `off` (signs the made-up account out; the
      process ends in onDestroy, after Android has flushed Firebase's background save: ending it at once kept the account
      signed in, found on the emulator, the real project then refused its writes). Debug manifest
      `networkSecurityConfig` = `res/xml/debug_network_security.xml` (cleartext only to 10.0.2.2/127.0.0.1/localhost).
      `firestore-tests/friends.mjs` plays friends ("friend-<name>" IDs via rules-unit-testing contexts on project
      stoic-9a515, real rules loaded on every run): make, join, time, focus, stop, cheer, nudge, goal, leave, show.
      `npm run emulators` = Auth + Firestore for the app's project ID; the Firestore emulator allows everything until a
      `friends.mjs` command loads the rules.
    - Android 9 emulator check (`stoic_api28`, IST, the B11 data; F62 untouched apart from the new debug build): mode on →
      "using the Firebase emulators at 10.0.2.2" → signed in as Sam → the 2 B11 sessions synced to the emulator → made
      "Test Circle" (NWB 4BD) → Maya and Leo joined with the code → board 3 members, Maya "1 focusing now" + face "36m
      today" → on Progress: banner "Maya cheered you on · In Test Circle"; Priya joined + nudged → banners "Priya joined
      Test Circle · 4 members now" then "Priya nudged you · Test Circle · A short session still counts today" → Ranks
      inbox "Maya cheered you on / Priya and Leo nudged you to focus today / In Test Circle" → Maya's member card "Cheer
      Maya on" (no nudge: 38m today) → the note arrived → Maya's 20 h goal: "Set by Maya", "2h 16m of 20h together", shares
      bar, "17h 43m to go · 4 days left" → NudgeCard "Leo hasn't focused yet today" → Nudge → arrived, card moved to Priya
      → Home, Leo cheered + Zoe joined → `AlertsProbeActivity check`: "2 notifications shown (joined, cheer)", shade "Leo
      cheered you on / In Test Circle" → Priya made "Exam Crew", its link opened "Join Exam Crew?" → joined (2 members) →
      Record: both groups showed Sam "focusing since 2:01:42 pm" within 2 s, Back → cleared (11-s session left on the
      emulator) → mode off. Observation: a newer banner interrupted the one showing, which came back afterwards for its full
      4.5 s (C16 behaviour; changed with the owner's "next", see "Banners in order" below). Cleanup: emulators stopped (a leftover Java process on 8080 ended by its PID),
      Android emulator shut down. F62: new debug build installed over the old one (data kept), Stoic started; no emulator
      line, no emulator prefs, the rules probe's `dump` read the account's 3 day documents from the real project.
    - Docs: `docs/rules-tests.md` (running, what's covered, what the rules can't check, the app check);
      `docs/firebase-setup.md` §11 (test before publishing). Checks: build + 376 unit tests + 123 rules tests.
    - Banners in order (24 Dec 2026, the owner with C17's "next": "a new one waits for the current one to finish and
      none shows twice"; approved with "next" the same day): `AlertBanners` keeps `BannerQueue(current, waiting)`: news joins the end of the line in the
      order it happened (a batch sorted by `atMillis`); news of a kind and group already waiting merges into it in its
      place; the banner on screen never changes, so news of its own kind waits as a new banner; at most 5 waiting, the
      newest kept. `AlertBannerHost` calls `showNext()` when the spot is free, shows `current` 4.5 s + 0.4 s slide out,
      then `finished(current)`; a tap, or leaving the page (Ranks, a session) while one is on screen, also counts as
      shown (`DisposableEffect`). `takeAll()` (Stoic going to the background) returns only what never reached the screen.
      Each tab page has its own host and two are composed while pages cross-fade, so `showNext()` returns the banner to
      the host that took it and only that host shows it (found in review: otherwise the new page also showed the
      leaving page's banner and, with nothing waiting, left it on screen). Tests: 3 new in `AlertBannersTest`
      (replacing "newest first"), 378 in all. Android 9 emulator (made-up friends, top strip captured every ~0.25 s):
      5 news in 2.6 s → Priya's cheer 2.0–6.3 s, "Leo and Maya joined … 4 members now" (Leo's join merged into Maya's
      waiting one) 7.1–11.3, Priya's nudge 12.1–16.2, Maya's cheer (arrived during Priya's: waited) 17.0–21.4, then
      20 s of nothing; Studio tapped mid-banner with nothing waiting → Studio clear; Profile tapped mid-banner with one
      waiting → the waiting one on Profile, the first never again; Record opened mid-banner, Back → only the waiting
      nudge. Cleanup: mode off ("signed in: nobody"), emulators stopped (the Firestore Java process by its PID), Android
      emulator shut down. F62: new debug build installed, Stoic started. Sheet: scratchpad `banners-sheet.png`.
18. Privacy controls: private profile, leave group, delete account and all synced data.
    Owner's answers (24 Dec 2026): **private profile = week total only**: one "Private profile" switch; groups see only
    the name and week total (the board needs them); today's time and "focusing now" are never sent; nobody can nudge a
    private member (the rules refuse it, a nudge needs today's time); cheers still work; later it also keeps the user off
    the Global ranking. **Delete account = account + synced data**: leaves every group (as Leave does), deletes every synced
    day and the Firebase account; videos and sessions on the phone stay and Stoic keeps working offline; needs a
    connection and a fresh Google pick (Firebase wants a recent sign-in). **A Privacy card in Settings** (signed in): Private
    profile, "Show when I'm focusing" (moved in), the user's groups each with Leave; Delete account at the bottom of the
    Account card; Leave in Ranks stays. **Delete tested on the emulator only**: rules tests first (the owner pastes the new
    rules), the full delete with made-up friends on the Android 9 emulator; on the F62 the delete dialog is only opened and
    cancelled, the real account is never deleted.
    Done (24 Dec 2026, approved with "next"; committed by the owner as 7bb73c4 together with the banner queue). No Figma frames
    (phone/emulator stills). **The owner pasted the new `firestore.rules` in the console on 24 Dec** (before that: a private line
    was refused, Delete account stopped at the synced days before anything changed). Hosting deployed the same day after the
    owner's "deploy the hosting site": /privacy and privacy.css byte-identical to the repo, all pages 200, headers present.
    After the deploy: the policy's Delete account sentence listed the steps in the old order (groups before days); fixed and
    redeployed the same day with the owner's OK (live /privacy byte-identical to the repo). The C14 debug probe (`SyncRulesProbeActivity --es mode probe`) tried to delete an existing day of
    the signed-in account and expected a refusal; under the new rules it would really delete it, so it now tries someone else's
    day instead (never run between the rules change and the fix).
    - Rules (`firestore.rules`): member lines may hold `private` (bool); when true no `todayDate`/`todaySeconds`/`focusingSince`/
      `beatAt`; a nudge is refused when the target's line is private; `stats/{uid}/days` deletable by its owner. Tests:
      `firestore-tests/test/privacy.test.js` (11) + days.test.js changed → 134 pass; 4 weakened copies all caught.
      `friends.mjs` gained `private <name> [on|off]` and `days` (who still has synced days / a group list).
    - Private profile: `UserSettings.privateProfile` (DataStore `private_profile`, default off); `StudyGroups.myStats` then
      returns name + week only (`MemberStats.isPrivate`); `FirestoreGroupRepository.publish/newMember` write `private: true` and
      delete the four fields (open lines delete `private`, which the old rules also allow); `GroupStatsPublisher` sends no
      heartbeat while private and its stamp includes the flag; `GroupMember.isPrivate` read back; `Nudges.canNudge` false for a
      private member; Ranks' member card "30m this week · Private profile" (no nudge), `whoSeesWhat(name, private)`.
    - Settings: Privacy card (signed in): Private profile, "Show when I'm focusing" (moved in; off and faded with "Off while
      your profile is private."), "Your study groups" rows (name, members, Leave → the Ranks leave dialog; "You left …");
      "Delete account" (a quiet link, `TextAction`, under Sign out) → dialog `deleteAccountMessage(groupCount)` ("Keep it" /
      "Delete account") → Google's account sheet → `DeleteAccount`; status line `deleteStatusText` (Deleting… / deleted /
      offline / different Google account: <email> / couldn't be deleted completely). Texts in `SettingsText.kt`.
    - `domain/usecase/DeleteAccount` (@Singleton, Mutex): confirm (`AccountRepository.confirm`: Stoic first compares the picked
      token's `sub` (`data/account/GoogleTokens`) with the signed-in Google ID, so another person's token is never sent; then
      `reauthenticate`, ERROR_USER_MISMATCH matched by error code: Firebase throws it as
      FirebaseAuthInvalidCredentialsException) → `SyncSessions.deleteAll` (closes sync to that uid, deletes every day from the
      server in batches of 400, forgets the records) → leave every group (`myGroupIds`, now its own server query with a limit so a
      lagging listener can't answer it) → read the list again, account only when empty → `AccountRepository.delete` → forget the
      alert marks. Any failure after the days reopens sync (the days come back). Logs without names. Phone data stays; the Profile
      name (a local setting) stays too.
    - `FirestoreGroupRepository.leave`: a refusal when the user's own list entry is already gone on the server = already left
      (a lost answer that Firestore retried), logged "leave: already left".
    - Debug: on the emulators `CredentialManagerGooglePicker` skips Google's sheet (`FirebaseEmulator.madeUpPick`: the signed-in
      made-up account confirms itself; `EmulatorSwitchActivity --es mode confirmas --es name Zoe` makes the next pick someone
      else, once). Release builds: always null (BuildConfig.DEBUG guard in `FirebaseEmulator`).
    - Docs: privacy policy (short version, Private profile paragraph, nudges, stored data, Leave in Settings, the `createdBy`/
      `goalSetBy` IDs a group keeps, in-app deletion with email kept as the fallback; still dated 24 Dec 2026; **not deployed**),
      `docs/firebase-setup.md` §12 (paste the rules) + what Firebase stores, `docs/rules-tests.md` (privacy tests, weakened
      copies, Delete account on the emulator, the emulator quirk), `docs/release-guide.md` Data safety (deletion in the app).
    - Checks: build + 394 unit tests (`PrivacyTest.kt`: PrivateProfileTest 3, DeleteAccountTest 9 incl. a missed group in the
      list read; `GoogleTokensTest` 3; a DataStore round trip) + 134 rules tests. Android 9 emulator (made-up friends): Leo
      private → his nudge card gone, card "30m this week · Private profile", cheer sent; Sam private → all 3 lines "private
      profile", Leo's nudge to Sam refused by the rules, Maya's cheer went, a 18-s recording sent no "focusing" (session
      discarded), private off → today back; Leave from Privacy (Exam Crew, alone) → group and code gone; Delete with made-up Zoe
      picked → "That's a different Google account… sam@example.com", no Zoe account created, nothing deleted; Delete → "Your
      account was deleted…", days 0, own list 0, Night Owls kept Leo and Maya, Quiet Room and its code gone, Auth account gone;
      Progress/Profile kept the 3 sessions, Ranks the sign-in card. Found and fixed on the way: (1) the mismatch exception class;
      (2) the Auth emulator **creates an account** for a picked other Google account on re-sign-in (fixed by the `sub` check);
      (3) the Firestore emulator fails writes after a listener lost access or an app process was killed (see
      `docs/rules-tests.md`): a join reported failed though it worked, the live list then lagged and a delete **left 0 groups
      and deleted the account** while Sam was still in Night Owls (fixed by the separate list query and the second list read;
      unit-tested); (4) Delete now deletes the days first (old rules stop it before any change). Final build re-checked on a
      fresh emulator run (2 groups → all gone). F62: final debug build installed; Settings shows the Privacy card ("You're not
      in a study group.") and the dialog, opened and closed with "Keep it" (no confirm/delete in the log; still signed in).
      Cleanup: emulator mode off, emulators stopped (leftover Firestore Java processes ended by PID), Android emulator shut
      down, emulator logs deleted. Stills: scratchpad `c18-sheet.png`, `f62-c18.png` (may be cleared).
19. Sunday wrap (last step of Part C): every Sunday a weekly summary card (group total vs goal, my hours,
    best day), shareable as a story with the existing export.
    Owner's answers (24 Dec 2026): **Sunday 6 pm + notification**: the wrap opens Sunday at 6 pm with "so far" numbers that
    keep updating until the week ends at midnight; a notification "Your week in focus is ready" only when notifications are
    already allowed (its own channel, a Settings switch, quiet hours respected, no new permission prompt); from Monday it
    stays in Profile → Recaps as last week's wrap. **Personal + one per group**: everyone gets "My week" story cards (hours,
    best day, sessions, streak, compared with last week), offline and without an account too; signed in, one card per study
    group (group total vs its goal, my hours, my rank). **Only you + totals** on the shared group card: group name, total vs
    goal, my hours and rank ("2nd of 6"); no other member's name leaves the app.
    Done (24 Dec 2026; the owner called it finished and committed it as cc353dc). No Figma frames (emulator stills).
    Finished afterwards (24 Dec, the owner's request): the snapshot fix re-checked on the Android 9 emulator (emulator started
    with `-memory 2048` and the Firebase emulators with `JAVA_TOOL_OPTIONS=-Xmx512m`, as the PC had ~3.3 GB free): Maya 600 min,
    Leo 95, Priya 240, Sam 2 min, goal 20 h; Sunday 18:05 → saved 56,223 s; `friends.mjs newweek Priya` → run again → still
    56,223 s (before the fix: 41,823); Monday 07:01 → still 56,223 s, next run 2027-01-03 18:00; the wrap's group card "Night
    Owls: 15h 37m of 20h together … Your place 4th of 4 · Goal 4h 22m short", 9 cards. A saved week of another (made-up) account
    stays in `group_weeks` but is never shown (the wrap filters by uid). Emulators shut down, `auto_time` back to 1, logs deleted.
    F62: backup `C:\Users\ayank\stoic-db-backups\2026-12-24-before-C19-install\app-data.tar` (the whole app folder), the final
    build installed over the old one (data kept); Progress (no wrap card on a Thursday), Ranks, Studio, Profile ("Your Year in
    Focus 2026 is ready"), Recaps ("Weeks · Week of Dec 7") → the week's 8 cards (no group: no group card), Settings' Weekly wrap
    switch off/on stored as `weekly_wrap_alert`, the OPEN_WRAP intent → that week; no crash. The job stays off on the F62
    (notifications not allowed, no group): as designed. Settings file put back byte-identical, every table identical. Note: the
    trophies card counts records only from sessions of ≥1 min (`RecordsCalculator.MIN_SECONDS`), so "Most sessions in a week 1
    session" while the week had 5. Hosting deployed the same day (owner's OK): live /privacy byte-identical to the repo.
    - Domain: `model/WeeklyWrap.kt` (`GroupWeek`: group, Monday, own uid, goal, seconds per member ID, savedAt; total, mine,
      memberCount, `myRank` = 1 + members with more; `WrapNotice`). `usecase/WeeklyWrap.kt`: `WeeklyWrap` (a week's wrap opens
      on its Sunday at 18:00; `freshWeek` = this week's from Sunday 6 pm, last week's all of Monday; Recaps lists the last 8
      opened weeks; `nextRun` = Sunday 18:00, Sunday 23:30, next Sunday 18:00, plus the end of quiet hours while a held
      notification is still new), `GroupWeekSnapshots.update` (while the week runs: lines on that week give their value, a line
      from an earlier week counts 0, a line already on the next week (a friend further east) keeps the saved value, members who
      left drop out, my own value from the local synced records; after the week only an existing snapshot is updated),
      `WrapTexts` ("Your week in focus is ready" / "12h 30m of focus · 18% more than the week before", else "· best day
      Thursday"), `GroupWeekRecorder.refresh`, `WeeklyWrapRun.run` (saves the groups' week, the notification once per week:
      switched on, allowed, not quiet hours, the week had focus; then asks for the next run), `WeeklyWrapSchedule` (the job
      runs while the notification is on and allowed, or the user is in a group).
    - Settings: `weeklyWrapAlert` (default on), `wrapNotifiedWeek`, `wrapSeenWeek` (DataStore `weekly_wrap_alert`,
      `wrap_notified_week`, `wrap_seen_week`); `GroupMemoryRepository.groupWeeks` (JSON `group_weeks`, 8 weeks kept, forgotten
      with the alert marks).
    - Data: `data/alerts/WeeklyWrapWorker` (CoroutineWorker through an EntryPoint, log `KeepupWrap`, unique one-time work
      "weekly-wrap": `schedule` KEEP, `next` APPEND_OR_REPLACE only from inside a run, `runNow` REPLACE for the probe; no network
      condition, so the personal wrap works offline; the delay counts elapsed time, so a changed clock doesn't fire it early) +
      `SystemWrapNotifier` (channel "Weekly wrap" `weekly_wrap`, tag "wrap" id 19, no new permission prompt; tap →
      `ACTION_OPEN_WRAP` + `EXTRA_WEEK` → that week's wrap, the notification cancelled).
    - Recap: `RecapPeriod.Week(monday)` with "so far" until Sunday ends (`inProgress`); `RecapCard.Group` + `DayGrid.Week`;
      `RecapPainter.group`/`weekRow`. Cards: cover "YOUR WEEK IN FOCUS · Dec 21–27 · Week 52 · 2026", total with 7 bars and the
      best day, one card per group ("STUDY GROUP · 4 MEMBERS · Night Owls · 15h 37m of 20h together · You · 2m · Everyone else
      · 15h 35m · Your place 4th of 4 · Goal 4h 22m to go": no other member's name), longest session, category, trophies new
      this week, days "1 day out of 7 so far", heatmap, summary. Save PNG → `Pictures/Stoic/stoic_week_yyyy_MM_dd_<n>.png`.
    - UI: `RecapRoute(year, month, week)`; Recaps: the week hero while it's new + a "Weeks" list; Profile's Recaps link says
      "Your week in focus is ready"; Progress: a LinkCard "Your week in focus · 2m of focus · see your story cards" under the
      header until opened (`wrapSeenWeek`); Settings: the Notifications card is shown signed out too, with the "Weekly wrap"
      switch (the three group switches only signed in; the Privacy card only signed in).
    - Docs: privacy policy (the wrap, group weeks stored by member ID for 8 weeks, deleted with the account; not deployed),
      `docs/rules-tests.md` ("Sunday wrap on the emulator": moving the emulator's clock, the probe modes, `friends.mjs newweek`),
      `docs/firebase-setup.md` §13 (nothing to publish; about 8 reads a run for a group of 6, some 30 a week per person).
    - Debug: `AlertsProbeActivity --es mode wrap` (runs the real job now in place of the queued one, then logs the saved weeks:
      members, total, mine, place, goal; no names) and `--es mode wrapreset` (forgets that the wrap was announced and opened).
      `friends.mjs newweek <name>` moves a made-up friend's line to next week.
    - Checks: build + 414 unit tests (`WeeklyWrapTest.kt`: times 4, snapshots 4, recap 5, run 4, recorder 1, schedule 1; a
      DataStore round trip). Android 9 emulator (made-up friends; Sam in Night Owls with Maya 600 min, Leo 95, Priya 240, goal
      20 h; only the emulator's clock was moved): Thursday → job planned for Sunday 18:00; Sunday 18:05 → the real worker (`cmd
      jobscheduler run -f`): "saved the week of 1 groups", notification "Your week in focus is ready · 2m of focus · best day
      Wednesday" → tap → "Week of Dec 21 · so far", 9 cards, Save PNG 1080×1920 without other names; Profile/Recaps/Progress
      cards (the Progress card gone after opening); switch off → "notification off"; 22:30 → "quiet hours", next run 23:30; 23:30 →
      next Monday 07:00; Monday 07:01 → shown, next 2027-01-03 18:00. Found there: a Sunday refresh set a friend already on next
      week to 0 (fixed as above, unit test added); the probe's old direct run appended runs to the job (fixed with `runNow`).
    - Note: a build hung on 24 Dec because drive F: (a USB NVMe) logged controller errors; after the owner reconnected it,
      builds were normal again.

## Redesign to "Stoic" (owner decisions, 14 Dec 2026)
**Status (22 Dec 2026): redesign complete (R1–R9 done; R8's choices approved by the owner: "ok do it all"); old design system deleted. Next: Phase 4 Tier 1.**
**Since 24 Dec 2026 the look follows `ui design/momentum/` (see "Momentum look"), not the Figma file or the tokens below.**
New designs in Figma: https://www.figma.com/design/eFDQDFZSdLIUCTHEIiDv7p/Untitled (22 frames, one page).
Read exact values with the claude.ai Figma connector (`get_design_context` per frame; signed in, no `/mcp`
needed). The file has no Figma variables: the tokens below were taken from the frames' code.
Frames: 00 Splash; Onboarding 01 Recording / 02 Time-lapses / 03 Leaderboards / 04 Progress; 01 Log in;
01b Sign up; 02 Record; 02 Record — Preferences (sheet: Do Not Disturb, Lock mode, Dim screen);
02 Record — In session; 02b Choose a break (5/10/15 min); 02c/02d Break countdown; 02e Break complete;
03 Templates (Time-lapse studio, video templates Halo/Film/Flip/Minimal); 03b Photo posts (4:5 PNG,
Ledger/Split/Dial/Stamp); 03a Creating your time-lapse; 03c Share time-lapse sheet; 03d Share post sheet;
04 Leaderboard (My groups / Global); 05 Productivity (Week/Month/All time); 06 Profile; Stoic logo.
Bottom nav: Progress · Ranks · Record · Studio · Profile. Frames 390×846, background #F8F8F2, border #D9DED4.
1. Rename to **Stoic** and restyle everything to the Figma look; Figma replaces `ui design/` as the source
   of truth. Package / applicationId stay `com.ayan.keepup`.
2. Accounts: Figma's email + password screens plus "Continue with Google"; optional ("Not now"):
   recording, time-lapses and stats work without an account; needed only for Leaderboard/groups.
3. Recording screen: Figma's live-camera look + a small focus timer added + automatic dimming kept
   (screen brightness ~1% after a few seconds, tap to wake).
4. Breaks: both. Figma's manual breaks (5/10/15 min picker → countdown → "Break complete", tap Resume;
   soft vibration when the time is up) and A1's Countdown/Pomodoro (their breaks use the same countdown
   screen and resume by themselves).
5. Video stays 720p; the Record screen says "Rear camera · 720p". **Replaced (26 Dec 2026):** the user picks 720p (default) or
   1080p in Record's options; see "Video quality" under Tier 2.
6. New features wanted: photo posts (4:5 PNG templates), Profile + Week/Month/All time stats, a Global
   leaderboard (needs opt-in and anti-cheat checks in Part C), Instagram Reel/Post + WhatsApp Status
   share targets (share intents, still no Meta app ID).
7. Kept from our app (no Figma design, restyled, still shown first): timers + sounds (A1, A2) in the
   Record preferences sheet, and the sound pill. Dropped: subject + intention pickers, time-lapse length
   choice + full-video switch, Home screen + to-do note.
Follow-up answers (14 Dec 2026):
8. Category is picked after recording, in the Time-lapse studio: chips Study, Deep work, Reading, Other +
   own ones; defaults to the last used. Feeds "Focus by category" and the session labels.
9. Time-lapse length is automatic, scaled with the session (about 15 s for short sessions up to 30 s,
   e.g. 1 s per 4 min of focus); the studio pill shows the real length ("18s clip").
10. Settings (keep full recordings, storage, daily goal, crash reports) with About (version, privacy
    policy, sound credits) at the bottom: opened by a gear at the top right of Profile, in the Figma style.
11. The Studio tab is a list/grid of all sessions' time-lapses; tapping one opens its Time-lapse studio.
12. Existing data: each old subject becomes that session's category; intentions and to-do items stay in
    the database unused (nothing deleted).
Redesign order (owner approved 14 Dec 2026; one step at a time, stop for the owner's check, never commit):
R1 design system (Stoic tokens, type, shapes, components, app name, logo) → R2 app shell (5-tab bar,
splash; Home removed) → R3 Record + preferences sheet (timers, sounds) + in-session screen → R4 breaks →
R5 Time-lapse studio (templates, category, automatic length, Creating screen, share sheet) → R6 photo
posts → R7 Studio list + Productivity (+ Room migration subjects → categories) → R8 Profile, Settings,
About → R9 onboarding (4 screens, replaces B8) → then A3/A4 (the DND/Lock switches), A6, Part B, Part C.
Owner's additions:
- Until Part C exists, the Ranks tab shows a friendly empty state ("sign in to compare with friends") in
  the Figma style; never fake people.
- Productivity uses real Room data from the start (reuse `JournalCalculator`), including Focus by
  category, Activity days and the "Today · daily goal" row.
- Log in / Sign up have a clear "Continue without an account"; the whole app works offline without one.
- Record: Figma look while the camera is visible, then dim after 5 s as before.
- Time-lapse template stats (focus time, pauses, break minutes) come from the real session events.
- The Stoic wordmark in the templates replaces "made with Keepup".
R1 (built 14 Dec 2026): the Stoic design system sits *next to* the old one until R2–R8 move each screen over
(then `FocusColors/FocusType/FocusShapes`, the old components and `FocusTheme` are deleted).
- Tokens: `theme/StoicColors.kt` (`StoicColors`, `StoicCameraColors` incl. the camera gradient),
  `theme/StoicType.kt` (`StoicType`, `stoic(size, weight, lineHeight, letterSpacing)` with Figma line heights
  centred via LineHeightStyle; `StoicType.wordmark(size)`), `theme/StoicShapes.kt` (`StoicShapes`,
  `StoicSpacing`), `theme/StoicTheme.kt`, `icon/StoicIcons.kt` (Figma SVG paths, each at its Figma size).
- Components in `component/stoic/`: `StoicLogo`/`StoicSymbol` (`StoicLogoSize` Large/Header/Template),
  `StoicButton` (Dark/Green/Soft, optional icon), `SegmentedChips` (Soft = Week/Month, Solid = Video/Photo
  post), `PillBadge`, `CloseButton`, `OptionTile` (break lengths), `HeroCard`, `ContentCard`, `Metric(sRow)`,
  `SectionHeader`, `StoicDivider`, `SessionRow`, `LinkCard`, `StoicTextField` (password Show/Hide),
  `UnderlineTabs`, `FormLink`, `StoicToggle`, `PreferenceRow` (whole row toggles), `StoicSheet` (grabber, title,
  close), `StoicNavBar` + `StoicTabs`, camera: `CameraScrim`, `StartRecordingButton`, `PauseRecordingButton`,
  `StopRecordingButton`, `RecordingPill`, `SwipeUpHint`. All have @Previews.
- Showcase: `showcase/StoicShowcase.kt`, on the phone (debug builds only) with
  `adb shell am start -n com.ayan.keepup/.debug.StoicShowcaseActivity`.
- App name is now **Stoic** (launcher label, and "Keepup" in on-screen texts). Still "Keepup" for now: (the
  gallery folder moved to Movies/Stoic in R6), "made with Keepup" in the story card (replaced in R5), the theme name
  `Theme.Keepup`, log tags, package/applicationId (stay).
R2 (built 14 Dec 2026): app shell.
- Tabs (`navigation/TabScaffold.kt`, `StoicTab`): Figma's full-width `StoicNavBar` under the page, above the
  system navigation bar. Progress (`ProgressRoute`) is the start and the bottom of the back stack; Back from
  another tab returns to it. **Record is not a page**: its tab opens the full-screen camera flow on top
  (Figma's Record frames have no bottom bar); Back returns to the tab it came from. The recap after a session
  replaces Setup + Recording (`popUpTo<SetupRoute>`), so Back from it returns to that tab too.
- Interim pages until their steps: Progress = the old Journal (R7), Record = Set the mood (R3), Studio = a
  real list of sessions (`feature/studio`, newest first, "Evening session" / "Dec 14 · physics" / credited
  time, tap → recap; R7 turns it into the time-lapse grid), Profile = title + a Settings card (R8).
- Ranks (`feature/ranks/RanksScreen`): Figma's "Leaderboard" title/subtitle + a group-card-style "Sign in to
  compare with friends" card (no people) + "Ranked by focus time. Resets every Monday." until Part C.
- Home (`feature/home`, its to-do note and `HomeLogicTest`) and the fake Study circle (`feature/circle`) are
  deleted. Old components only they used stay until the redesign cleanup.
- Shared: `StoicTabPage` (scrolling tab page), `ScreenHeader` (35 sp title + subtitle), `StoicIcons.Settings`,
  `StoicShapes.GroupCard` (15). The whole app now runs in `StoicTheme` (old screens still paint FocusColors).
- Splash (`feature/splash/SplashScreen`, no library): Android 12+'s system splash gets the Stoic background
  and an empty icon (`values-v31/themes.xml`, `drawable/splash_blank.xml`); then Compose plays Figma's
  reveal (symbol 108 dp: opacity 0.42→1 over 0–31 %, scale 0.91→1 and 13 dp up over 0–39 %; wordmark 59.8 sp
  waits until 9 %, then opacity 0.17→1 and 9 dp up until 46 % of a 2 s timeline, CSS ease-out), holds until
  1.55 s and dissolves in 220 ms (Figma's prototype). Cold start only (not on recreation). The app is built
  under the splash only after 0.95 s (`SPLASH_SETTLED_MS`): building it during the reveal dropped frames on
  the F62. Window background is now #F8F8F2. Cold start before the first frame is ~1.3–1.5 s on the F62
  (the blank system splash shows meanwhile); not investigated yet.
R3 (built 14 Dec 2026): the Record screen (`feature/record`), replacing Set the mood + Recording (both deleted,
with their subject/intention pickers, goal dots and the old window code moved here).
- One route `RecordRoute`, one `RecordViewModel`. Figma's "02 · Record" over the live camera ("New session",
  "Rear camera · 720p": tap switches camera when the phone has both, Start recording, "Swipe up for
  preferences"); Start turns it into "In session" on the same screen. Stop → recap (`popUpTo<RecordRoute>`);
  Back before recording leaves, Back during a session = Stop. Camera permission asked on opening (a notice
  with Allow camera / Open settings on the camera frame); start problems (camera in use, low storage, session
  ended by a kill) as a notice with Try again / Back.
- Camera: `CameraSegmentRecorder.bind(owner, front, surfaceProvider)` binds Preview + VideoCapture together
  (PreviewView PERFORMANCE = SurfaceView); `CameraPreviewBinder` is gone (`CameraTypes.kt` keeps
  `CameraLenses`/`CameraProblem`). The tilt is read when Start is tapped (`lockRotationForNewSession`, sets
  `VideoCapture.targetRotation`), so the recording follows how the phone stands on the desk; kept for the
  session (`sessionRotation`) so a re-bind records the same way.
- Owner's choice (14 Dec): the focus timer on its own line under the pill (Medium 22), then a line from
  `recordHeading` (JVM-tested): "Time-lapse" (Stopwatch, Figma's text), "Countdown · 3 hours", "Round 2 of 4 ·
  13 min left", break countdowns, "Recording is paused", "Paused while you were away", problems, "Saving
  your session…". Pill: Recording / Paused (grey dot, Resume triangle) / On a break / Saving.
- The session's subject is the last-used one (`lastSubject`, else "Study") until R5's category chips.
- Sound pill centred above the controls (tap = off/on for the session). Preferences sheet
  (`RecordPreferencesSheet`): Do Not Disturb (works since A3) + Lock mode (works since A4), Dim screen, Timer
  (Stopwatch/Countdown/Pomodoro chips + number badges that step, hidden during a session), Sound; Done.
  Opens on a drag up of ≥48 dp anywhere or a tap on the hint; scrim/Back/Done close it.
- Dimming: 5 s after the last touch, only while recording (not paused, not with the sheet open): brightness
  0.01 and a near-black cover with only pill + timer; the first tap only wakes. The camera preview keeps
  running under the cover.
- F62 (14 Dec): Ready → preferences → Start (rotation 0 from tilt, 24 fps) → dims at 5 s → tap wakes →
  Pause/Resume → 1-min Pomodoro break ("On a break", counts down) → Stop → recap (59 s); Home + return →
  "Paused while you were away" with Resume; Back from Ready → Progress. Test sessions discarded.
R4 (built 14 Dec 2026): breaks (Figma 02b–02e, `feature/record/BreakUi.kt`, `BreakScreen.kt`).
- Pause opens "Take a break" (Figma's prototype: Pause → OPEN_OVERLAY 02b): a floating menu over the
  `ScrimMenu` scrim, 24 dp from the sides, its 15 dp pointer aimed at the Pause button (measured with
  onGloballyPositioned). Tiles 5/10/15 min (`BREAK_CHOICES_MINUTES`); the last picked one is dark (default 5).
  Scrim, ✕ or Back close it. There is no plain open-ended pause any more (Figma has none); leaving the app
  and camera problems still pause with Resume.
- Engine: `SessionManager.takeBreak(lengthMs)` = pause(BREAK) with `BreakKind.PICKED` and `breakEndsAt`;
  the timer watch now runs for every session; when the time is up `TimerStatus.breakComplete` turns true,
  `TimerCue.BREAK_ENDED` (soft vibration), and it waits for Resume (no auto-resume, also while away).
  Pomodoro rounds don't move during it; Resume keeps the round. JVM-tested.
- Screens: `BreakOverlay` = shade `#17231BA1` over the live camera, 60 dp `#E8EEE4` circle with the clock
  (or check) icon at 252/846 of the height, "On a break" Medium 32, "05:00" SemiBold 64 in fixed 88 dp
  digit boxes with a Medium colon, "Recording is paused." Regular 14; "Break complete" + "Resume whenever
  you’re ready." + Soft "Resume recording" (52 tall, radius 13, 46 dp above the nav bar).
  Not in Figma: the countdown has "Resume now" (Pomodoro long break: "Keep going") in that same place, to
  end a break early. Pomodoro breaks use the same countdown ("Round 3 starts by itself." / "All 4 rounds
  done. The session ends after this break.") and still resume by themselves.
- Dimming also runs during a break countdown (only the countdown stays, no button); not on Break complete.
- F62: menu → 5 min → countdown → dims → vibration + "Break complete" after 5:00 → Resume recording; a
  1-min Pomodoro round → automatic short-break countdown. Test sessions discarded.
R5 (built 14 Dec 2026): the Time-lapse studio (`feature/studio`, Figma 03 / 03a / 03c), replacing the old Recap
(`feature/recap`, `StoryCardPainter`, `FramePaper`, `RecapStyle`/`RecapFrame` and the length chips are deleted).
- Route `TimelapseStudioRoute(sessionId)` (after Stop, replacing Record; and from the Studio tab). One screen,
  `TimelapseStudioViewModel`: while the time-lapse is MAKING → "Creating your time-lapse" (03a, real progress, note
  "Keep Stoic open while it's made…"); FAILED → same layout with "Try again"; no video → "No video to share" + Done;
  DONE → the studio. Back keeps the session (`ReviewSession.save`); "Discard session" link (not in Figma) + Stoic
  confirm dialog (`component/stoic/StoicDialog.kt`) discards it.
- Automatic length (decision 9): `TimelapseLength.forFocus` = 1 s per 4 min of focus, 15..30 s; stored in
  `SessionMedia.timelapseSeconds` (column `timelapseLengthSeconds`). The pill shows the real length from
  `TimelapsePlanner` ("15s clip" for a 20-s session: shorter sessions aren't sped up). Old time-lapses keep their 30 s.
- Templates (`VideoTemplate` Halo/Film/Flip/Minimal, default Halo) stored in `SessionMedia.template`, written to the
  old `recapStyle` column (old style names read as Halo; `recapFrame` no longer written): no Room migration.
  `data/timelapse/TemplatePainter` draws each template in Figma's 188×334 units (positions from the hidden full
  previews 39:45 / 39:79 / 39:100 and Halo 39:25), scaled to the canvas: the live preview (ExoPlayer TextureView +
  Compose Canvas overlay), the 39.4×70 tiles (session thumbnail under the overlay) and the export all use it.
  Template texts: `templateContent` (StudioText.kt, JVM-tested): "EVENING STUDY" = part of day + category,
  "24 May", "2h 00m", "02:00:00", Flip "02"/"00". Pauses / break minutes from the events
  (`SessionStatsCalculator`: PAUSED/APP_BACKGROUNDED without a BREAK reason = a pause; BREAK pause → resume/stop =
  break time, rounded to minutes). The Stoic wordmark replaces "made with Keepup".
- Export (`StoryExporter`): Presentation 720×1280 scale-to-fit-with-crop + one static OverlayEffect bitmap. F62:
  30-s time-lapse → 720×1280, 24.0 fps, 720 frames, 16.9 MB. Note: Instagram's own UI covers the bottom ~220 px of
  a story, where Figma puts the logo (y ≈ 1146).
- Category (decision 8, not in Figma): "Category" chips under the templates (Study, Deep work, Reading, Other, the
  session's own, then recent subjects, `categoryChoices`) + "+ Add" dialog (max 24 chars). Stored as the session's
  `subject` (no migration) and as `lastSubject` (the next session starts with it): `ReviewSession.setCategory`.
- Share sheet (03c): Instagram Story / Reel (Instagram's own share screen whose class name contains "story" /
  "reel"/"clips", else its default share screen; no Meta app ID), WhatsApp Status (`com.whatsapp`, then w4b; its
  share screen lists "My status"), More apps (share sheet), Save MP4 (gallery). Not installed → share sheet.
  Manifest `<queries>` now also lists WhatsApp. Status line above "Share video": "Making your video… N% · keep
  Stoic open" / "Saved to Movies/Keepup ✓". Photo post tab is shown but does nothing until R6.
- Debug: `--es still spike/clip.mp4` writes `files/spike/still_<template>.png`; `--es story spike/clip.mp4 --es
  template Film --es out x.mp4` exports one.
- F62: Studio tab → session 908 studio (Halo live, stats 1m/0/0) → share sheet → Save MP4 (file checked, then
  deleted from the gallery); Record 20 s → Stop → Creating → studio "15s clip" → Flip + Study stored (DB) → physics
  restored → Discard (session, time-lapse and thumbnail gone). Instagram/WhatsApp not installed: not tested.
R6 (built 14 Dec 2026): photo posts (Figma 03b / 03d).
- The studio's Video / Photo post tabs work (`StudioTab`, kept in SavedStateHandle). Photo post: 256×320 preview
  (radius 14) on the stage, "Post templates · 4 styles · 4:5" with 56×70 previews in the same 78×72 tiles
  (`TemplateTile` is now generic), "Share post" + "PNG · 4:5 portrait".
- `PostTemplate` Ledger/Split/Dial/Stamp (default Ledger), stored in `SessionMedia.postTemplate` = the old
  `recapFrame` column (old colour names read as Ledger): no Room migration. `TemplatePainter.drawPost` draws them
  in Figma's 256×320 units (positions from 39:268 / 39:290 / 39:307 / 39:346); new tokens `PostDialFill`,
  `PostDialTick`, `StampFill`, `StampBorder`.
- Photo = the time-lapse's middle frame (`PostRenderer.photo`, OPTION_CLOSEST), cropped to 4:5; the preview and the
  PNG use the same frame and painter. PNG 1080×1350 (`PostRenderer.render`, ≈0.9 MB).
- `StoryRequest.format` = `StoryFormat.Video(template)` / `Post(template)`; `SaveStoryVideo`/`ShareStoryVideo` are
  now `SaveStory`/`ShareStory` (temp file `cache/stories/session_<id>.png`, shared `cache/shared/keepup_<…>.png`).
  `Gallery.saveImage` → Pictures/Keepup (MediaStore.Images on 10+, file + scan on 8–9).
- Share post sheet (03d): Instagram Post (Instagram activity whose class name contains "feed", else its default
  share screen), Instagram Story ("story"), WhatsApp Status, More apps, Save PNG; `StoryShareIntents.forFile` sends
  image/png or video/mp4 by extension. `StoicIcons.Photo`.
- F62: Photo post tab on session 908 (all four templates match Figma), Save PNG → Pictures/Keepup 1080×1350 (same
  as the preview; then deleted), More apps → chooser with the PNG. Instagram/WhatsApp not installed: not tested.
- Owner (14 Dec): gallery saves now go to **Movies/Stoic** and **Pictures/Stoic**, named `stoic_<yyyyMMdd_HHmm>.mp4/.png`
  (also the shared temp files). Files saved earlier stay in Movies/Keepup. Phase 2's notes above still say Keepup.
R7a (built 21 Dec 2026): Productivity (Figma 05, `feature/progress`), the Progress tab; the old Journal
(`feature/journal`, `JournalCalculator` and their tests) is deleted. No Room migration: R5 already stores the
category in `subject` (decision 12 holds as is).
- `domain/usecase/ProductivityCalculator` (JVM-tested, replaces `JournalCalculator`): `ProductivityRange` WEEK
  (Mon–Sun) / MONTH (the calendar month) / ALL_TIME (first session's day … today). Total, active days (≥1 min),
  sessions started in the range, current streak (`StreakCalculator`), today, categories (time in the range, most
  first), best day (ties → the later day), day cells, bars (7 days / every day of the month / the last 6 months).
  Change in % vs the same span of the previous week/month (Mon..same weekday, 1st..same date); hidden for All
  time, without earlier history, or when that span was empty. Days via `DailyCredit` (midnight split).
- Activity colour steps (from Figma's example week): <1 min none, <3 h, <4.5 h, <6 h, ≥6 h
  (`activityLevel`). Today: its own fill + border.
- `component/stoic/FocusCharts.kt`: `FocusBarChart` (Figma 32:316 in its own 310×83 units, stretched to the
  width: guides at 6/35/64, bars 20 wide in 40-unit slots from x 25, thinner for a month, radius 4, min 2 tall,
  best bar dark) and `ActivityCells` (rows of 7, calendar offset for a month). Axis top: `chartTopHours`
  (even hours up to 24, then 10s, then 50s; at least 2 h); middle = half.
- Not in Figma (own choices, same parts): Month = daily bars labelled 1/8/15/22/29 + a calendar of cells;
  All time = 6 monthly bars, "Since Dec 1", no comparison, no cells (only "Best day"). Today row below the goal:
  clock icon + "4h 00m to go" (Figma only shows the reached state). No sessions: zeros + "Nothing here yet.
  Record a session to see it." under Focus by category. Range kept in SavedStateHandle.
- F62 (21 Dec): Week (empty Monday), Month (Dec 13 cell, calendar starts Tuesday), All time ("Since Dec 13").
R7b (built 22 Dec 2026): the Studio grid. The owner's Figma seat is View (the MCP can't write frames), so for this
screen only the owner approved a phone still instead of a Figma frame (22 Dec).
- `feature/studio/StudioGrid.kt` (`StudioGridContent`, `StudioSection`, `StudioClip`, `ClipState`) replaces the
  interim list (`StudioRow`/`studioRows` deleted). Title "Studio" + "Your time-lapses, newest first."; sections
  "This week" (started since this Monday) / "Earlier", newest first, caption "N sessions"; empty sections left
  out; no sessions → "No time-lapses yet" card. 2 columns 12 apart; 4:5 thumbnails radius 14
  (`StoicShapes.ClipCard`) with a compact "30s clip" pill, a bottom shade (TemplateBase 0→78% from 45%),
  "FOCUS TIME" (`StoicType.OverlineSmall` 9/11 +1.3) + time Medium 20 white; title SemiBold 13
  ("Evening physics" = `sessionLabel`, capitalised) + "Dec 13 · physics" 11. Tap → Time-lapse studio.
- States (`studioClip`, JVM-tested): DONE → Ready (clip length from `TimelapsePlanner` on the credited time =
  the saved video); FAILED → "Couldn't make it · Open to try again"; no credit or full video deleted → "No video";
  MAKING or an export running → "Making… N%" (live `MakeTimelapse.progress`, capped at 99) or "Making…";
  NONE → "Not made yet · Open to make it". Owner (22 Dec): time-lapses are still made only while Stoic is open.
- Owner (22 Dec): `StoicTabPage` puts the status bar padding outside the scroll, so every tab page scrolls below
  the status bar on the plain background.
- F62 (22 Dec): 5 real sessions under "Earlier", thumbnails, lengths; tap → studio ("30s clip" matches), Back →
  grid. Seen, not fixed (pre-existing): the thumbnail of one sideways recording (a 17-s Dec 13 session) shows rotated 90°.
- Fixed during the phone check (22 Dec): `SessionPhoto` kept the previous picture when its path changed (a card
  moved after a session was added/discarded showed the wrong photo). It now resets on a new path, and
  `ThumbnailCache` keys entries on the file's modification time (SQLite can reuse a deleted session's id, so
  `session_<id>.jpg` can be a new file). Grid cards use `key(sessionId)`. F62: 40-s test session → "Making… 41%" →
  "15s clip"; 10-s session → "10s clip"; both discarded, all cards keep their own photos; Progress showed the
  40 s at once. Progress/Profile are too short on the F62 to scroll, so the status-bar strip was only seen on Studio.
R8 (built 22 Dec 2026): Profile, Settings, About.
- Profile (Figma 06, `feature/profile`): title + gear (48 dp, Settings; decision 10), summary card (ProfileCard
  radius 17, padding 16): name SemiBold 21 + "Only on this phone" + pill, then Focused / Sessions / Active days
  (all time, `ProductivityCalculator` ALL_TIME); streak card ("6-day streak" / "One focus day from a full week" /
  "6 / 7", `ProfileText.kt`, JVM-tested: no streak → "Focus for a minute today to start one", not yet today →
  "Focus today to keep it going", past 7 → "…another full week", multiples of 7 → "N full weeks in a row");
  Recent sessions = 3 newest (`SessionRow`, tap → studio), "View all ›" → Studio tab.
  No accounts yet (Part C), so (Claude's choices, to confirm): the name is a local `UserSettings.displayName`
  (DataStore `display_name`, ≤30 chars, saving it empty removes it; default "Your profile" with an "Add your
  name" pill, then "Edit profile"), shown instead of the @handle line "Only on this phone"; Figma's "Night Owls"
  card is "Study groups · Sign in to join one" → Ranks (its sign-in card). Shared `StoicTextInputDialog`
  (also "New category" now).
- Settings (no Figma frame, phone still): `StoicPushedPage` (new: 40 dp Tint back circle with `StoicIcons.Back`
  + title Medium 29, scrolls under it) with `SectionCard`s (new: white, 1 dp border, radius 12, padding 14): Daily
  goal 1/2/3/4/6/8 h (`DAILY_GOAL_CHOICES`, Productivity's chips in rows of 3; Progress follows at once), Full
  recordings (rows of 2), Storage + "Clean up now" (Soft button), "About Stoic" link. Texts now sentence case
  ("Cleaning up…", "open it in Studio once"). Crash reports wait for B12 (Crashlytics).
- About (`feature/about`, `AboutRoute`): logo, one-line description, "Version 0.1.0 (1)" (BuildConfig), "Your
  privacy" (stays on the phone; full policy with the first public release, B9), Sound credits (from
  `AmbientSound.credit`, each row opens its page).
- F62 (22 Dec): Profile (2m / 5 / 1, no streak, 3 recent), name set to "Tester" and cleared again, gear →
  Settings, row → studio, View all → Studio, Study groups → Ranks; goal 2h → Progress "2h 00m to go", set back to
  6h; About.
R9 (built 22 Dec 2026): onboarding (Figma 38:6 / 38:10 / 38:14 / 38:18, `feature/onboarding/OnboardingScreen.kt`).
- Shown once at the first launch, after the splash (`UserSettings.onboardingDone`, DataStore `onboarding_done`;
  `MainActivity` shows it instead of the NavHost until it is done). Header (logo `StoicLogoSize.Onboarding` 30/22/5 +
  "01 / 04"), a `HorizontalPager` with the 304-tall illustration panel (radius 22, Figma's 338×304 drawings with
  absolute positions) + overline / title Medium 42/45 / body 15/20, then step dots (7×6, current 21 wide) and
  Skip (Outline, 94×52) + Next → (Green, 52, trailing arrow). Back = previous page.
- Own choices: Skip goes to the app (Figma: Log in, which comes in Part C); the last page says "Get started".
  Page 03's leaderboard is Figma's illustration (made-up names inside a drawing, not a ranking).
- New tokens: onboarding/illustration colours in `StoicColors`, `StoicType.OnboardingTitle/OnboardingBody/
  OverlineWide/StepCounter/Illustration*`, `StoicShapes.Illustration/IllustrationInner/StepDot`, icons Arrow,
  Crop, VideoCamera, Play, ShareSmall; `StoicButtonColor.Outline`, `StoicButton(trailingIcon)`.
- F62: all 4 pages match Figma; swipe, Next, Back; "Get started" → Productivity; relaunch skips onboarding.
Redesign cleanup (22 Dec 2026): the old design system is deleted (`theme/Color.kt`, `Type.kt`, `Shape.kt`,
`Theme.kt`, `FocusIcons`, the old components and `DesignShowcase`); the sound icons moved to `StoicIcons`,
`PhotoPlaceholder` into `SessionPhoto.kt` (now light green). Fraunces and Caveat fonts removed (Inter only).

### Stoic design tokens (read from Figma 14 Dec 2026; replace the "study aesthetic" tokens in R1)
Frame node ids (for `get_design_context`): 00 Splash 38:2 · Onboarding 38:6 / 38:10 / 38:14 / 38:18 ·
01 Log in 15:2 · 01b Sign up 38:280 · 02 Record 15:6 · In session 33:22 · Preferences 33:49 ·
02b Choose a break 41:7 · 02c/02d Break countdown 41:22 / 41:41 · 02e Break complete 41:60 ·
03 Templates 15:10 · 03b Photo posts 39:2 · 03a Creating 39:550 · 03c Share video 39:571 ·
03d Share post 39:632 · 04 Leaderboard 15:14 · 05 Productivity 15:18 · 06 Profile 15:22 · Logo 32:2.
Screenshots of 01/02/05/06 and the SVGs (logo, toggles, shutter, record/pause controls, nav icons, halo
dial, check, share, close, next, film, group) are saved in `ui design/stoic/` and `ui design/stoic/assets/`.
Mapping 1 Figma px = 1 dp (font px = sp), as before; frames are 390×846.

Colours (light):
| Role                                   | Hex        |
|----------------------------------------|------------|
| background (screens, sheets, nav)      | `#F8F8F2`  |
| surface (cards, unselected chips)      | `#FEFEFA`  |
| form sheet (Log in / Sign up)          | `#FCFCF7`  |
| input field fill                       | `#F6F8F3`  |
| ink (titles, values)                   | `#252D26`  |
| muted text (labels, captions)          | `#59655A`  |
| muted text on forms / studio           | `#526057`  |
| primary dark (buttons, masthead, chips)| `#31463A`  |
| primary (selected text, links, toggles, logo) | `#3E5846` |
| link on forms ("Show", "Forgot password?", tab underline) | `#42614C` |
| sage tint (selected chip/nav, hero cards, close buttons) | `#E8EEE4` |
| sage tint 2 (template tiles / stage)   | `#E7EDE3` / `#E5EBE0` |
| border (cards, chips)                  | `#DCE2D7`  |
| border (frame)                         | `#D9DED4`  |
| border (forms, inactive tab underline) | `#D7DFD5`  |
| border (studio)                        | `#D2DDD0`  |
| selected chip border                   | `#C8D6C8`  |
| divider (preferences)                  | `#E1E7DE`  |
| toggle off track                       | `#D1DAD0`  |
| sheet grabber                          | `#9CA99B`  |
| selected template outline              | `#4D6D52`  |
| chart bars / guides                    | `#8AA48C` bars, `#3E5846` best day, `#CCD7CA` guides |
| activity days (none → most)            | `#EDF0E9`, `#E3EBDF` (today, 1 dp `#76917A` border), `#D9E5D7`, `#CADBC9`, `#BFD2BD`, `#8BA68D` |
| scrims                                 | sheet `#0B110D40`, break menu `#1017113D` |
Camera / dark (Record, breaks, templates):
| Role                                   | Hex        |
|----------------------------------------|------------|
| frame behind camera                    | `#262A24`  |
| text on camera                         | `#FEFEFA` (secondary `#F0F3ED`) |
| camera gradient (top→bottom)           | `#101711` at 67% → 5% (26%) → 2% (62%) → 87% (100%) |
| record button fill / stop square       | `#AEC4AC` (shutter ring 2 dp `#FEFEFA`) |
| pause control                          | `#27382D` at 91%, 1.5 dp `#D5E3D2` ring |
| recording pill / dot                   | `#242E24` at 86% / dot `#BBD0B8` |
| home indicator on camera               | `#FEFEFA` at 86% |
| template dark / gradient base          | `#15221B`; small caps text `#DCEADA`; divider `#B6C8B7` at 68%; dial ring `#C2DEC0` |
| flip tile / seam                       | `#263B2E` at 93% / `#79947E` at 63% |

Typography: **Inter only** (Fraunces and Caveat go away in the Stoic look). Weights 400/500/600, plus
**700 (Bold)** for the template small caps: the bundled variable `inter.ttf` already covers 100–900, so no
new file. Its optical-size axis is pinned to 14 (text cut): Figma does *not* use the Display shapes at big
sizes (checked on the F62). Sizes (sp / line height / letter spacing):
- Screen title (Productivity, Profile) Medium 35/44, −1.225 (−3.5%). Studio title Medium 29/32, −1.16.
  Log in hero Medium 42/46, −1.764. Sheet title Medium 25/31. Break menu title Medium 23/26.
  Record heading Medium 22/28. Wordmark Medium, tracking ≈ −4.35% (23.46/25.5, −1.02 on Log in).
- Hero number Medium 34/43, −1.19. Metric value Medium 20/25. Name SemiBold 21/27.
- Section heading SemiBold 17/22 (Studio: 16/20). Row title SemiBold 13–14/17–18. Body Regular 12–13/15–17.
- Small label Regular/Medium 11/14; caption 10/13; chart axis 9/11.
- Small caps label SemiBold 10/13, tracking +1.45 ("FOCUS TIME").
- Buttons SemiBold 14–15 (primary), chips SemiBold/Medium 12, nav labels 10/13 (SemiBold selected, Medium otherwise).

Shapes and sizes:
- Primary button: `#31463A` fill (Done in preferences: `#3E5846`), height 48–54, radius 12, text `#F8F8F2`/`#FEFEFA`.
- Segmented chips (Week/Month/All time): height 43, radius 11, 1 dp border; selected `#E8EEE4` + `#C8D6C8`
  border + `#3E5846` SemiBold text; others `#FEFEFA` + `#DCE2D7` border + `#59655A` Medium. Gap 7.
- Studio tabs (Video/Photo post): height 41, radius 10; selected `#31463A` + white text; other `#FEFEFA` + `#D2DDD0`.
- Hero card: `#E8EEE4`, radius 16–17, padding 14–16. Content card: `#FEFEFA`, 1 dp `#DCE2D7`, radius 12, padding 11–12.
- Pill badge ("6 / 7", "Edit profile", "18s clip"): radius 18–20, padding 11×7 (clip 9×5), SemiBold 11 (10) `#3E5846`/`#31463A`.
- Inputs: height 53, radius 11, `#F6F8F3` fill, 1 dp `#D7DFD5`, padding 15, Regular 14 placeholder `#526057`.
- Tabs (Log in / Sign up): 47 tall, 2 dp underline (selected `#42614C`, other `#D7DFD5`).
- Toggle: 43×26 track, radius 13, 9-radius `#FEFEFA` thumb; on `#3E5846`, off `#D1DAD0`; touch area 57×46 (→ 48).
- Bottom sheet: `#F8F8F2`, top radius 26, grabber 40×4 `#9CA99B` radius 3; preference rows 62 tall, 24 side padding.
- Floating menu (breaks): `#F8F8F2`, radius 20, 342 wide; option tiles 98×55 radius 10 (selected `#31463A`, others `#E8EEE4`).
- Close button: 40 circle `#E8EEE4` (menu: 36), 18 (16) icon.
- Bottom nav: not floating any more. Full width, 19 side padding, 10 top, below: the system nav bar's inset or 10 when
  there is none (never both; owner, 23 Dec), background `#F8F8F2`; 5 equal items
  with 3 gap, icon 18 + 4 gap + label; selected item gets a `#E8EEE4` box with radius 11 and padding 6.
- Screen padding: 26 sides, 16 top under the status bar; vertical gaps 13 (Productivity) / 21 (Profile).
- Record controls: shutter ring 72 (2 dp white), record button 58 `#AEC4AC`; in session a 34 square radius 8
  stop and a 68 pause circle; labels SemiBold 13–14 white. "Swipe up for preferences" Medium 12 + 16 up icon.
- Logo: the "hourglass S" symbol (two `#3E5846` shapes, `assets/stoic_symbol.svg`, viewBox 60×64, drawn at
  66.7%×71.1% of a square box) + "Stoic" in Inter Medium; gap ≈ 0.19 × the symbol box.
Figma vs our decisions: Figma's Record says "1080p": we show "Rear camera · 720p" (decision 5). Figma
frames have 28-radius corners and a fake status bar: ignore both (device frame, not app UI).

## Phase 4 plan: Strava-style features (owner approved 21 Dec 2026; one step at a time)
**Status (23 Dec 2026): T1–T5 done (T4 approved: "approved"; T5 approved with "next", keeping the week as of the session
and 12 focus blocks). T6 done (approved 23 Dec: "right"), with the owner's 5-am rule for "Earliest start". T7 done (approved 23 Dec with "next",
Claude's six choices kept). T8 done (approved 23 Dec with "next",
Claude's four choices kept). T9 done (approved 23 Dec with "next",
Claude's eight choices kept). Tier 1 complete. A3 (Do Not Disturb) done (approved 23 Dec with "next", Claude's four
choices kept). A4 (Lock mode) done (approved 23 Dec: "go ahead", Claude's four choices kept). A6 (widget)
done (approved 23 Dec with "next", Claude's four choices kept). Part A complete. B7 (icon; splash kept) done (approved 23 Dec with
"next"). B9 (privacy policy + About links) done (approved 23 Dec with "next"; the owner publishes the
`stoic-privacy` repo). B10 (release build + Play guide) done (approved 23 Dec: "ok"). B11 (Android 9 emulator + the tab bar gap
fix) done (approved 23 Dec with "next"). B12 (Crashlytics; B8 was done as R9's onboarding) done (approved 23 Dec with "next"). Part B
complete. Now: Part C. C13 (Google sign-in) done (approved 23 Dec with "next"). C14 (sync) done (approved 23 Dec: "ok"). Now: C15 (Study circle): C15a (groups, invite codes, weekly leaderboard) done (approved 24 Dec with "next"). C15b (focusing now, group goal, cheers, nudges, App Link) done (approved 24 Dec with "next"). Next (from 25 Dec):
C16 (notifications) done (approved 24 Dec with "next"). App Distribution (the owner's plan, before C17) built and checked
on the F62 (24 Dec 2026), committed by the owner (1cc2ca3); **0.5.0 (500) uploaded to "friends" on 24 Dec** at the owner's
request ("publish the app in distribution"); hosting deployed the same day, so https://stoic-9a515.web.app/privacy is live.
Every later upload needs the owner's OK. C17 (rules tests on the emulator + the app with made-up friends on the Android 9
emulator) done (approved 24 Dec with "next", committed as 916750b); banners now queue in order (the owner's request with
that "next"), approved with "next" on 24 Dec. C18 (privacy controls) done (approved 24 Dec with "next", committed with the
banner queue as 7bb73c4; rules pasted by the owner; hosting deployed). C19 (Sunday wrap) done (24 Dec 2026, committed as
cc353dc; re-checked on the emulator, installed on the F62, policy deployed). Part C complete. Then the Momentum look (M1–M9) and the
light look (L1–L3), done 25 Dec 2026. Now (26 Dec): Tier 2. S1 (following) done (committed by the owner as 59f2866); the new sign-in page (06c) done (committed by the owner as 2c02ebb). S2 (feed) done 26 Dec (committed by the owner as c34bcaa; 0.7.0 (700) uploaded to "friends"). S3 (kudos) done 26 Dec (committed as 66b0b89). Now: video quality 720p / 1080p.** Goal: Strava's features that make sense for focus/study
sessions, plus the sharing habits of real Strava users on Instagram. Not wanted: GPS, maps, routes, safety
beacon, gear tracking.

Design reference (real #strava / @strava posts):
- Most common: a transparent stat sticker (stats + orange route line + small logo) over the user's OWN photo
  or video (selfie, shoes, road, sunrise). The user's photo is the post; the app is the overlay.
- Milestone captions ("My first half-marathon", "Day One", "Broke the last record"); journey series week after
  week ("Week 11 · 4 miles"); charts as content (splits stickers, annotated heart-rate graphs); year totals over
  a photo ("1,392 hours · 6 countries"); funny custom titles; meme culture ("posting X stats like it's Strava").
  Stoic = Strava-style stats for studying.

Order:
- Finish the redesign: R7 (Productivity, then the Studio grid; no Room migration needed, see R7a), R8 (Profile,
  Settings, About), R9 (onboarding).
- Then Tier 1 (T1–T9) → A3/A4 (DND, Lock) → A6 (widget) → Part B (release) → Part C (C13–C19) →
  the Momentum look (M1–M9, owner 24 Dec 2026) → Tier 2 (S1–S8) → Tier 3 only when the owner asks.
- Rules for every step: any screen or sticker layout not in the Figma file is first proposed as frames in the
  Figma file (Figma MCP) in the Stoic style and approved before code (since Momentum: a still picture in the Momentum style); build + tests; check on the F62; wait
  for "next"; never commit. Everything keeps working offline without an account.

### Tier 1: offline, no account (Room v3→v4, one migration in T1)
Data model: `ProductivitySession.title` (null = automatic) and `note` (already exists). New tables:
`Journey(id, name, startDate, examDate?, archived)`, `Goal(id, period WEEK/MONTH/YEAR, category?, targetMinutes)`,
`Achievement(key, earnedAt, sessionId?, value)` (badges, milestones and records, so each is celebrated only
once), `StreakFreeze(month, day)`. DataStore: weekly streak target (default 3 days), last sticker layout.
Computed, not stored: focus line, block chart, quality score, records, heatmap.
- T1. Groundwork: migration + MigrationTest; pure-Kotlin calculators (JVM-tested): `SessionTitler` ("Evening
  Study", "Late Night Deep Work" from time of day + category), `FocusLine` (timeline from segments + events:
  flat = focus, dips = pauses/breaks; our version of Strava's route line), `RecordsCalculator` (longest session,
  best day, best week, longest streak, earliest start, most sessions in a week), `MilestoneDetector`,
  `WeeklyStreak` + freeze, `FocusQuality` (pauses, interruptions, length), `PeriodTotals`.
  Built 22 Dec 2026: Room v4 (AutoMigration 3→4, `schemas/4.json`, MigrationTest): `sessions.title` (null = automatic;
  written by `updateCore`), tables `journeys` (startEpochDay, examEpochDay, archived), `goals` (period WEEK/MONTH/YEAR,
  category, targetMinutes), `achievements` (key PK, earnedAtMillis, sessionId, value), `streak_freezes` (month PK
  "2026-12", epochDay); `ProgressDao` (no repository yet: added with the screens that use it). Domain:
  `model/Progress.kt` (`Journey.dayNumber/daysToExam`, `Goal`, `GoalPeriod`); `SessionTitler` (Morning 5–11 /
  Afternoon 12–16 / Evening 17–20 / Night 21–23 / Late Night 0–4 + title-cased category; the UI still uses
  `sessionLabel` until T3); `PeriodTotals` (+ `GoalProgress`); `FocusLine` (`FocusSpan` FOCUS/PAUSE/BREAK from the
  events + `blocks(n)` focus share per block); `FocusQuality` (100 − up to 40 for unrecorded time (breaks left out)
  − 8 per pause per focus hour (≤30) − 10 if cut short − up to 10 under 15 min; ≥85 "Deep focus", ≥70 "Steady
  focus", ≥50 "Good focus", else "Focus in short bursts"; null under 1 min); `RecordsCalculator` (+ `RecordKind`
  keys, ties keep the older record, no "new record" on the very first session; owner, 23 Dec: "Earliest start" counts
  the day from 5 am, where the titles switch from Late Night to Morning, so 5:00 am is the earliest possible start and
  4:59 am the latest: a 2 am start is late, not early); `MilestoneDetector` (first
  session, first 2-h session, 10/100/500 h, 7/30/100-day streak; `newlyReached` vs stored keys);
  `StreakCalculator` freezes (a frozen day bridges, adds nothing; `longestStreak`; `freezeCandidate` = yesterday,
  one per month); `WeeklyStreak` (target 3 by default, the week in progress doesn't break it). JVM tests in
  `Tier1CalculatorsTest.kt`. F62: the real v3 database (backed up first) migrated to v4, 5 sessions intact.
- T2. Stickers (top priority, this is what spreads the app): a "Sticker" tab in the Time-lapse studio next to
  Video / Photo post; several layouts (focus time, category, date, streak or "Day N", focus line, small Stoic
  wordmark); transparent PNG export. Sticker editor: pick an own photo/video (system Photo Picker, no
  permission) or take one (CameraX ImageCapture, existing camera permission); move/pinch/rotate the sticker;
  export a 9:16 story or 4:5 post (PNG for photos; MP4 via Transformer + OverlayEffect for videos).
  T2 so far (22 Dec 2026): `domain/model/Sticker.kt` (`StickerLayout` Stats / Line / DayCount / Compact, `StickerInk`
  Light (white + 50% black shadow, blur 6) / Dark (ink, no shadow), `StickerContent`), `data/timelapse/StickerPainter`
  (Canvas, 300 design units wide; focus line = flat focus, pause dips 60%, break dips fully, start dot / end ring;
  logo at the bottom). Debug still: `adb shell am start -n com.ayan.keepup/.debug.StickerStillActivity [--ez dark true]`.
  T2 built (22 Dec 2026): studio tab "Sticker" (`StudioTab.Sticker`): 256×320 stage (light ink over the session photo,
  dark over Surface), 4 layout tiles, Ink chips, "Add to a photo or video" + "Save sticker (PNG)" (see-through,
  1080 wide, Pictures/Stoic). Layout + ink stored in DataStore (`sticker_layout`, `sticker_ink`). Content from
  `BuildStickerContent` (SessionTitler, FocusLine spans, streak as of the session's day; JVM-tested). Editor
  (`StickerParts.kt`, full screen over the studio): Story 9:16 / Post 4:5, background from the system Photo Picker
  (images + videos, no permission) or the camera app (`TakePicture` into `cache/capture` via the FileProvider;
  asks the existing CAMERA permission first, since a declared-but-denied permission blocks the camera intent:
  simpler than an in-app CameraX ImageCapture screen); one/two-finger drag, pinch, twist (`StickerPlacement`
  fractions, width 0.2..1.4, JVM-tested); `StickerPainter.drawPlaced` for preview and export. Export
  `AndroidStickerMaker`: photo → PNG 1080×1920 / 1080×1350 (EXIF-upright, centre crop, `UserMedia`); video → MP4
  720×1280 / 720×900, first 60 s, no sound (Presentation crop + static OverlayEffect). Share sheet = the post rows
  (photo) or video rows (video), Save → Pictures/ or Movies/Stoic. `SaveStory.saveFile` / `ShareStory.shareFile`
  are the generic versions the story export also uses.
  F62 (22 Dec): Sticker tab on session 908 (real title/streak/line; the dip = its 23-s Pomodoro break), Save sticker →
  1080×964 see-through PNG; editor: camera photo (upright) and Photo Picker photo, drag, Story/Post, Save PNG →
  1080×1350 matching the preview; picked video → Save MP4 in ~7 s, 720×1280, 24 fps, 30 s; layout/ink remembered
  across sessions and a reinstall; Back closes the editor. Fixed on the phone: `UserMedia.decodeImage` gave up on
  every photo (decodeStream returns null with inJustDecodeBounds). Pinch/twist not testable over adb (one finger
  only). Test files deleted; layout/ink set back to Stats/Light.
- T3. Titles + notes: automatic title, editable in the studio, optional note; both shown on templates, posts
  and stickers.
  T3 built (22 Dec 2026): `ReviewSession.setTitle` (trimmed, ≤40 chars, blank or equal to the automatic title →
  null, so it keeps following the category) / `setNote` (one line, whitespace collapsed, ≤80 chars, blank → null).
  `SessionTitler.title` replaces `sessionLabel` everywhere (studio subtitle, Creating line, Studio grid, Profile
  rows, templates; `partOfDay` in StudioText removed): "Night Physics", 0–4 h "Late Night". `TemplateContent.title`
  + `note`. Studio: "Title · automatic" / "Note" card under the stats card (rows open `StoicTextInputDialog`, now
  with `singleLine = false`, a helper line + "12 / 80" count, focus + keyboard on open, cursor at the end of
  existing text). Templates: titles shrink to 72 % then end in "…" (`TextFit`; Minimal/Dial keep " / 13 DEC"
  whole); the note = up to 3 lines Medium 9/12 white with a soft shadow, standing just above each template's
  numbers (Halo/Flip/Dial centred; Film/Minimal/Ledger/Split/Stamp left). Line sticker: the title shrinks to fit,
  the note (Regular 14/18, ≤2 lines) under "time · date", the layout grows (`StickerPainter.size(layout, content)`).
  F62: all 8 templates + the Line sticker (both inks) checked with a 36-char title and a 55-char note, then cleared
  again; 908's templates restored (Halo / Ledger), sticker choice Stats / Light.
- T4. Journeys + milestones: a named goal "Day 47 of JEE prep", optional exam countdown "32 days to go", on
  templates and stickers; milestone cards (first session, first 2-hour session, new record, 10/100/500 hours)
  on the studio and as stickers.
  T4 built (22 Dec 2026), no Figma frames (the owner's seat is View): phone stills shown for approval.
  - Journeys: `JourneyRepository` (`RoomJourneyRepository`: current = newest active journey; save inserts when id 0,
    else updates; end = `archived`). `Journey.stampOn(day)` → `JourneyStamp(name, day, daysToExam)`: "Day 47 of JEE
    prep", "32 days to go" / "1 day to go" / "Exam day"; null before the start or after the exam. Name ≤30 chars.
    A session gets the stamp of its start date in the current journey.
  - Journey page (`feature/journey`, `JourneyRoute`): `StoicPushedPage("Your journey")`, intro line, hero "TODAY /
    Day N / of name · countdown", Name field (placeholder "JEE prep"), rows Started (Change) / Exam or deadline (Add,
    or Remove + Change), "Start journey" / "Save changes" (enabled when valid and changed), "End this journey" +
    confirm ("Your videos, posts and stickers stop showing its day count. Your sessions stay as they are.").
    Start: last 5 years up to today; exam: max(today, start) up to +5 years. New `StoicDatePickerDialog`
    (`component/stoic`, Monday-first month grid, 36 dp days, picked PrimaryDark, today ringed, outside the range
    `StoicColors.TextFaint` #ADB8AC). Opened from Profile (LinkCard with `StoicIcons.Flag` after the streak card:
    "Start a journey · Count the days to an exam or goal" → "Day 22 of JEE prep · 83 days to go") and from the
    studio's Journey row.
  - Templates: `TemplateContent.journey/countdown`; `TemplatePainter.story()` draws "DAY 13 OF JEE PREP · 92 DAYS TO
    GO" (Bold 8/10 caps, tracking 1, the note's shadow, shortened keeping the countdown whole) 3 units above the
    note on all 8 templates. Stickers (`StickerContent.journey`): Line gets a caps journey line on top; Day count
    shows the journey day + name + "92 days to go · 1m today" instead of the streak; Compact "Day 13 · JEE prep".
  - Milestones (`domain/usecase/SessionMilestones`, JVM-tested; computed, nothing stored until T6): what this session
    reached, from the counted history before vs. including it (sessions under 1 min get none): HOURS_500/100,
    STREAK_100/30, HOURS_10, STREAK_7, FIRST_TWO_HOUR_SESSION, FIRST_SESSION, then new records (longest session
    unless it is the first 2-h one; best day/week only when the date changed and the total beats this session
    alone; most sessions in a week when the week changed; longest streak only without a streak milestone and when it
    passes an older streak; earliest start). `MilestoneCard(key, kind MILESTONE/RECORD, badge, title, detail)`.
  - Studio: milestone card under the stats card (42 dp ring with "1st"/"10h" or a star, "Milestone"/"New record",
    title, detail, "Sticker" → Sticker tab with the Milestone layout, scrolled to the top). The title/note card has
    a third row "Journey" (value or "Count the days to an exam or goal"; Set up / Edit). Sticker tab: a 5th tile
    "Milestone" only when the session has one; picked per session (SavedStateHandle), never stored as the default
    layout. Milestone sticker (300×196 units): "MILESTONE · DEC 13" caps, ring r 38 with the badge (or a star for
    records), title SemiBold 22, detail 13, logo. Debug still: `StickerStillActivity --ez t4 true [--ez record true]`.
  - F62 (22 Dec): journey from Profile (Dec 1 → Mar 15, 2027: "Day 22 · 83 days to go"); session 908 (Dec 13) shows
    "Day 13 of JEE prep · 92 days to go" on all 8 templates and the Line / Day count / Compact stickers; milestone
    "Your first session · Day one · 1m of focus" → Milestone sticker → Save → 1080×705 PNG (then deleted); edit view,
    End journey. Afterwards the database was restored from the backup (byte-identical; no journey row), sticker
    choice Stats/Light, 908 Halo/Ledger, category physics.
- T5. Chart stickers: the session focus chart (focus vs pauses per block) and the week bar chart (like
  Strava's splits sticker).
  T5 built (23 Dec 2026), no Figma frames: phone stills shown for approval.
  - `StickerLayout.FocusChart` ("Focus chart") and `WeekChart` ("Week chart"); `StickerContent.blocks: SessionBlocks?`
    and `week: WeekBars?`, from `domain/usecase/ChartStickers` (JVM-tested) via `BuildStickerContent`.
  - Focus chart (300×200 units): caps "NIGHT PHYSICS · DEC 13" (the date never cut), focus time Medium 30, "73% focused
    · 1 break" ("no pauses" without any; any pause keeps it ≤99 %), 12 equal blocks of the session (`FocusLine.blocks`,
    the ends labelled with clock times "11:10 pm" / "11:12 pm"): each bar 12 wide, filled from the bottom up to its
    share of focus over a faint full-height track. Offered only when the session has a timeline.
  - Week chart (300×210): "WEEK OF DEC 7", the week's total, "4 days of focus · 7 sessions" (a focus day = ≥1 min,
    as on Productivity), a bar a day Monday first scaled to the best day; the session's day full ink with its total
    above, the others softer (with the shadow), empty days a 3-unit stub. As of the session: later sessions are
    left out, as the streak on the other stickers.
  - New tokens: `StoicCameraColors.StickerTrack` (white 32 %) / `StickerBarSoft` (white 55 %), `StoicColors.StickerTrack`
    (ink 14 %) / `StickerBarSoft` (ink 45 %).
  - Sticker tab: the layout tiles now sit in rows of four (56-wide previews), "7 styles" with a milestone.
  - Debug still: `StickerStillActivity` (its sample is now Friday Dec 18 with a week of Dec 14).
  - F62 (23 Dec): stills in both inks; session 908: Focus chart "73% focused · 1 break, 11:10 pm–11:12 pm" (the last
    blocks are its Pomodoro break), Week chart "WEEK OF DEC 7 · 2m · 1 day of focus · 5 sessions" with Sunday raised;
    Save sticker → 1080×756 see-through PNG (then deleted). Sticker choice set back to Stats/Light.
    Note: builds were very slow (30+ min) while another session copied large videos on drive F: (the USB SSD at
    ~350 ms per write); the Kotlin daemon then hung on a file close. Stopping the stale Gradle/Kotlin daemons and
    waiting for the drive fixed it.
- T6. Records + badges: new records celebrated on the studio after a session; Records and a Trophy case
  (first session, 10/100/500 h, 7/30/100-day streaks, records, milestones) on Profile.
  T6 written (23 Dec 2026), no Figma frames: phone stills to show for approval. **To resume:** run `./gradlew assembleDebug
  testDebugUnitTest` (new tests: `TrophiesTest.kt` = `TrophyCaseTest` + `CelebrationsTest`; `ReviewSessionTest` now passes a
  `FakeAchievementRepository`), fix anything, install on the F62. Phone plan: back up the database first (as of 23 Dec it
  is unchanged: sessions 18/902/903/905/908, no achievement rows). Check Profile's Trophy case card and the page (908 =
  "First session" Dec 13, 6 records). Then record a ~70-s test session, Stop: after Creating, the dialog should show
  "Longest session yet" plus "Earliest start yet" if it starts between 5:00 am and 11:10 pm (the focus day starts at
  5 am since 23 Dec). Try "Make a sticker", check the `achievements` rows, Discard the session (its rows go), then
  restore the backup.
  Progress (23 Dec 2026): build + all 222 unit tests passed; the 5-am rule for "Earliest start" added (+1 test, 223 pass). Database
  backed up to `C:\Users\ayank\stoic-db-backups\2026-12-23-before-T6\` (focus.db + -wal + -shm, app force-stopped first).
  F62 (23 Dec): Profile card "1 of 8 badges · 6 records" + "1st" ring; Trophy case page (908 = First session Dec 13, 6 records,
  Earliest start 11:10 pm); badge → 908's studio, no dialog. Test session 921 (11:23 am, 2m focus; the phone's timer is a
  1-min × 2 Pomodoro from earlier tests, left as is) → Creating → dialog "Longest session yet · 2m · up from 1m" + row
  "Earliest start yet · Started at 11:23 am · before 11:10 pm" (the 5-am rule) → Make a sticker → Sticker tab, Milestone
  layout. Rows `record_longest_session` 120 / `record_earliest_start` 41004, written on closing. Trophy case updated live
  (2m Dec 23, 11:23 am, week of Dec 21); reopening 921 showed no dialog; Discard removed 921, both rows, thumbnail and
  time-lapse. Backup restored (byte-identical), camera set back to Front. Stills approved by the owner (23 Dec).
  - Storage: `domain/model/Achievement`, `AchievementRepository` (`RoomAchievementRepository` on the T1 `achievements`
    table: `addBadge` keeps the first row, `putRecord` replaces, `removeFor(sessionId)`). Rows are written only when a
    celebration is closed; `ReviewSession.discard` removes the discarded session's rows (reaching it again is
    celebrated again). `MilestoneCard.value` = a record's new value (seconds / days / count; earliest start as
    seconds of the day).
  - Celebration: `TimelapseStudioRoute(sessionId, justRecorded = false)`; only Record's Stop passes true.
    `Celebrations.unseen` (JVM-tested): of `SessionMilestones.of(session)`, a badge with no row, a record with no row
    or a row from an earlier session. `CelebrationDialog` (feature/studio): 96 dp `BadgeRing` (badge text in the new
    `StoicType.BadgeLarge` Medium 28/34, or a star for a record), "MILESTONE" / "NEW RECORD", title, detail, any other
    cards as small rows, "Nice" (Soft) + "Make a sticker" (Dark → Sticker tab with the Milestone layout). Shown once
    the studio itself shows (after Creating), once per session (`KEY_CELEBRATED` in SavedStateHandle); closing it
    stores the rows. Old sessions are never celebrated (no backfill).
  - Trophy case (`feature/trophies`, `TrophiesRoute`, `StoicPushedPage("Trophy case")`): intro line; "Badges · N of 8"
    card with rows of four 54 dp rings (earned: Primary ring + date; not yet: faint ring + "10h 55m so far" / "Best 3
    days" / "2h in one go" / "No streak yet" / "Record a minute"); "Records" card: Longest session, Best day, Best week,
    Longest streak, Earliest start, Most sessions in a week (value right in PrimaryDark, date or "Not set yet"). A badge
    or a session record opens its session's studio. Computed live from the history (`domain/usecase/TrophyCase`,
    JVM-tested; `MilestoneDetector.firstReached` walks the history oldest first), so a discarded session takes its
    badges with it.
  - Profile: "Trophy case" card after the journey card (new `StoicIcons.Trophy`, "N of 8 badges · M records", or
    "Badges for your first session, hours and streaks" with nothing yet; the newest earned badges as 36 dp rings, up
    to 6). Shared `component/stoic/BadgeRing` (earned / not yet; also used by the dialog).
- T7. Weekly streak (weeks meeting a weekly target, so rest days don't break it) next to the daily streak +
  one streak freeze a month; goals (week/month/year hours, overall or per category) with progress on
  Productivity.
  T7 built (23 Dec 2026), no Figma frames: phone stills approved by the owner ("next"), with these choices:
  - Streak freeze: used by hand, not automatically. While yesterday was missed, a streak of ≥2 days would come back,
    and the missed day's month has no freeze used yet (`StreakCalculator.freezeCandidate`), Profile's streak card shows
    "Save your 5-day streak" / "You missed yesterday. Use December's streak freeze to keep it going." + Soft "Use
    streak freeze" in place of the daily streak line. `StreakFreezeRepository` (`RoomStreakFreezeRepository` on the T1
    `streak_freezes` table, one row per month, IGNORE on conflict). Frozen days feed every streak: Productivity,
    Profile, the Trophy case (badges + Longest streak), milestones/celebrations and sticker streaks (`frozen` parameter
    on `ProductivityCalculator.summarize`, `TrophyCase.of`, `SessionMilestones.of`, `BuildStickerContent`).
  - Weekly streak: a second line in Profile's streak card (`StreakStatusCalculator` → `StreakStatus`): "4-week streak"
    / "No weekly streak yet", "1 more focus day this week to keep it" / "…to start one" / "Done for this week · rest
    days won't break it" / "Out of reach this week · a new week starts Monday", pill "2 / 3". Last line: "1 streak
    freeze left in December · it can save a missed day" or "December's freeze saved Dec 22 · next one in January".
    Settings card "Weekly streak": 1–6 days (`WEEKLY_TARGET_CHOICES`, rows of 3; DataStore `weekly_streak_target`,
    default 3, read as 1..7).
  - Goals: `GoalRepository` (`RoomGoalRepository`); `SaveGoal` keeps one goal per period + category (case and spaces
    ignored; a goal changed into another one's scope replaces it). Productivity: "Goals" section with "+ Add goal"
    after the Today card, the same whatever range is picked (week, month, year in order, all focus first): white cards
    "All focus · this week" + "14h 20m of 20h", a progress line (new `StoicProgressBar`: ProgressTrack/ProgressFill,
    Primary once reached) and "5h 40m to go · 4 days left" / "last day" / "✓ Goal reached"; no goals → one muted line.
    Tap → the goal page.
  - Goal page (`feature/goals`, `GoalRoute(goalId = 0)`, `StoicPushedPage` "New goal" / "Your goal"): intro line, hero
    card "ALL FOCUS · THIS WEEK" + the hours between − / + (new `StoicStepper`, steps 1 h a week / 5 h a month / 25 h
    a year, `GoalTargets`) + "About 2h 51m a day · 3h 20m so far"; "Every" Week/Month/Year (switching keeps about the
    same amount: 20 h a week → 85 h a month); "Counts" chips All focus + the category chips; "Save goal" / "Save
    changes" (enabled once changed); "Delete this goal" + confirm.
  - The studio's category chip is now the shared `ChoiceChip` (`component/stoic/StoicChoices.kt`, same look).
  - Tests: `T7StreaksAndGoalsTest.kt` (StreakStatusTest, FreezesAcrossTheAppTest, GoalsTest), `GoalTextTest`, new cases
    in `ProfileTextTest` / `SettingsTextTest`; fakes `FakeGoalRepository`, `FakeSettingsRepository.setWeeklyStreakTarget`.
    Build + 239 unit tests pass (builds took ~1–2 min again on 23 Dec).
  - F62 (23 Dec): database backed up to `C:\Users\ayank\stoic-db-backups\2026-12-23-before-T7\` (same checksums as after
    T6). Real data: streak card "No streak yet" / "No weekly streak yet · 3 more focus days this week to start one · 0 / 3" /
    "1 streak freeze left in December…"; Settings target 1 day → Profile "0 / 1", set back to 3; Productivity's empty Goals
    line. Seeded copy (two test sessions: Sun Dec 20 Study 2h, Mon Dec 21 physics 5h 30m, none on Dec 22): "Save your
    2-day streak" → Use streak freeze → "2-day streak · Focus today to keep it going", "December's freeze saved Dec 22 ·
    next one in January", Productivity "Current streak 2 days"; row `streak_freezes` ('2026-12', 20809). Goals: new goal
    stepped 10h → 20h ("About 2h 51m a day · 5h 30m so far"), saved → "5h 30m of 20h · 14h 30m to go · 5 days left";
    Month (10h → 45h) + physics, − to 5h (− fades at the minimum) → "5h 32m of 5h · ✓ Goal reached"; edit view ("Save
    changes" off until changed), Delete + confirm → one goal left (also on the Month tab). Studio category chips unchanged.
    Fixed on the phone: the stepper's light green circles vanished on the light green hero card; now white with the card
    border. Backup restored (byte-identical), no leftover files, weekly target 3.
- T8. "When you focus best" heatmap (weekday × hour) on Productivity; gentle focus-quality score per session
  (never shaming, e.g. "steady focus").
  T8 built (23 Dec 2026), no Figma frames: phone stills approved by the owner ("next"), with these choices:
  - Heatmap (`domain/usecase/FocusHeatmap.kt`, JVM-tested): `FocusHeatmapCalculator.of(sessions, from, to, zone)` spreads each
    session's credited time over the clock hours it ran through (in proportion, as `DailyCredit` does for days; parts add
    up exactly) into 7 × 24 cells, Monday first, for the days of the picked range (Week / Month / All time, like the rest of
    the page). Best weekday (ties → earlier) and best window: 2 hours with the most focus, may run past midnight; on a tie
    the window that starts with more focus; 1 hour when its second hour is empty ("5–6 pm"). The window counts only
    cells the grid shows (≥ a minute), so the words match the drawing. Colour steps
    (`level`): under a minute none, then quarters of the busiest cell (the Activity colours).
  - Productivity: "When you focus best" section at the bottom (after Activity): "Most focus on Mondays · 5–7 pm"
    (`heatmapCaption`, `hourWindow`, `hourLabel`) + `FocusHeatmapGrid` (`component/stoic/FocusCharts.kt`: weekday letters,
    24 cells per row 13 dp tall, 2 dp apart, radius 2.5, "12 am / 6 am / 12 pm / 6 pm" under their columns; one
    content description). Nothing in the range → "Record a few sessions to see the days and hours you focus most."
  - Focus quality (T1's `FocusQuality`, now also `cameraPercent`; it now leaves breaks out to the second with
    `SessionStats.breakSeconds`, as a 23-s Pomodoro break rounded to 0 minutes read as off-camera time): a card under the
    studio's stats card (white, studio border): 42 dp ring with the score, "Focus quality" + "How it works" link on one
    line, the words ("Steady focus"), and facts only:
    "On camera the whole time · 1 pause" (≥97 % reads as the whole time: the camera starts a moment after Start),
    "On camera 84% of the time · no pauses", "· the phone ended it early" when interrupted. Tapping the card ("How it
    works") shows: "It starts at 100 and drops a little for time off camera, pauses, and very short sessions. Breaks you
    take never count against it." Sessions under a minute show no card.
  - Tests: `T8FocusBestTest.kt` (FocusHeatmapTest, FocusQualityCameraShareTest), `FocusBestTextTest` (in GoalTextTest.kt),
    `FocusQualityTextTest` (in StudioTextTest.kt); `SessionStatsCalculatorTest` checks `breakSeconds`. Build + 250 tests pass.
  - F62 (23 Dec): backup `C:\Users\ayank\stoic-db-backups\2026-12-23-before-T8\` (identical to the T7 one). Real data: Week
    → the empty line; Month → one cell (Sun 11 pm, session 908) and "Most focus on Sundays · 11 pm–12 am" (fixed on the
    phone: it first said "10 pm–12 am" because of 905's blank 47-s cell). Studio 908: "90 · Deep focus · On camera the
    whole time · no pauses" (fixed on the phone: it first said 71 % because of the rounded break; the link moved beside
    "Focus quality" so the facts fit one line), How it works / Hide. Seeded copy (13 sessions in December, evening
    weekdays + weekend mornings): Week "Mondays · 6–8 pm", Month "Mondays · 7–9 pm". Backup restored (byte-identical),
    no leftover files.
- T9. Monthly recap + "Year in Focus" (December): wrapped-style story cards (total hours, best month, top
  category, longest session, streaks, records) through the existing story export, and a totals sticker over
  an own photo ("1,392 hours · 312 sessions · 41-day streak").
  T9 built (23 Dec 2026), no Figma frames: phone stills approved by the owner ("next"), with these choices:
  - Numbers (`domain/usecase/Recap.kt`, JVM-tested in `T9RecapTest.kt` = `RecapCalculatorTest`): `RecapPeriod.Month(YearMonth)` /
    `Year(Int)`; `RecapCalculator.of(history, period, today, zone, frozen)` → total, sessions started in the period, focus days
    (≥1 min, `DailyCredit` split), daily (and for a year monthly) seconds, best day (ties → later), best month (ties → later),
    categories, longest session (ties → earlier), longest streak with its dates (frozen days bridge, add nothing; clipped to the
    period), heatmap (T8), and badges/records set inside the period as they stood at its end (`TrophyCase` over the history up
    to then; Best week / Most sessions in a week count when the week overlaps the period; Longest streak is left out, the
    Focus days card shows it). The month in progress counts "so far" (`through` = today); a comparison ("18% more than
    November") only once the period is over and the one before had focus. `available()`: the Year in Focus is offered from
    December 1 (and for past years), months with a minute of focus newest first, the current month included.
  - Cards (`domain/model/RecapCard.kt`, `feature/recap/RecapText.kt`, JVM-tested in `RecapTextTest`): Cover (Dark), Total
    (Light: bars per day or per month, best one dark, note "Best day · Sun, Dec 13 · 2m" / "Best month · September · 22h 30m"),
    Longest session (Dark), Top category (Tint, rows with bars, "all of your focus" or "N% of your focus"), Trophies (Deep, only
    when something new: "NEW IN DECEMBER", rings + record rows), Focus days (Light: month calendar or a year grid of 12 rows,
    future days outlined, levels relative to the busiest day; "out of 23 so far"; "Longest streak · 7 days · Dec 13 – 19" from
    2 days), Focus best (Tint, the T8 heatmap; only with a best hour of ≥1 min), Summary (Dark, 2×3 cells). Totals from 100 h
    read in whole hours ("161 hours", "1,392 hours"). `data/timelapse/RecapPainter` draws them in 360×640 units (content in
    Instagram's safe band, top row logo + "DEC 2026"); PNG 1080×1920 via `AndroidRecapCardMaker` (`RecapCardMaker`).
  - Totals sticker: `StickerLayout.Totals` (only for recaps, never offered in the studio) + `StickerContent.totals`
    (`TotalsSticker`): caps label ("DECEMBER 2026" / "YEAR IN FOCUS · 2026"), total Medium 60, "109 sessions · 7-day streak"
    (or "N days of focus" without a 2-day streak), the bars, logo. Light ink by default (kept per page in SavedStateHandle).
  - Screens: Profile "Recaps" LinkCard (StoicIcons.Photo, after the Trophy case, only when there is a recap: "Your Year in
    Focus 2026 is ready" / "December so far, as story cards to share") → `RecapsRoute` (`StoicPushedPage("Recaps")`: a hero
    card for the newest Year in Focus "See your year", "Months" rows with total and "17 sessions · so far", "Earlier years")
    → `RecapRoute(year, month = 0)`: subtitle "Dec 1 – 23, 2026 · so far", a `HorizontalPager` of the cards (peeking
    neighbours), `StepDots` (moved from onboarding into `component/stoic`), "Share this card" → sheet Instagram Story /
    WhatsApp Status / More apps / Save PNG (Pictures/Stoic `stoic_recap_2026_12_3.png`, `stoic_year_2026_8.png`); then
    "Totals sticker" with Light/Dark ink, "Add to a photo or video" (the T2 editor, Story/Post, own photo/video or camera;
    its share rows are the studio's photo/video ones) and "Save sticker (PNG)". Shared code: `SaveStory.saveNamed`,
    `ShareStory.shareNamed`, `RecordingFiles.temporaryStoryPath`, `rememberBackgroundPickers` (StickerParts.kt).
  - Known difference (since T1): records and badges leave out sessions under a minute, totals don't. With the owner's
    sub-minute Dec 13 test sessions the Total card says "Best day · 2m" and the Trophies card "Best day 1m"; with real
    sessions (over a minute) they agree.
  - Tests: 267 pass (17 new). F62 (23 Dec): backup `C:\Users\ayank\stoic-db-backups\2026-12-23-before-T9\` (same as the T8 one).
    Real data: Profile card, list (Year 2026 + December), all 8 cards of both, card share sheet, Save PNG → 1080×1920 (same as
    the preview), Save sticker → 1080×705 see-through PNG, More apps → chooser with the PNG. Seeded copy (`seed_t9.py`, 2026
    from March, 161 h, 109 sessions, Dec 13–19 streak): year cards ("161 hours", best month September, 5 badges · 5 records),
    December cards (ties right: best day Dec 21, longest session Dec 19), stickers in both inks, editor with a generated
    test picture (drag, Post 4:5 → 1080×1350 PNG matching the preview). Saved files and the test picture deleted; backup
    restored (byte-identical); thumbnails/time-lapses unchanged. Note: this phone's Photo Picker is Google Photos (shows the
    owner's own photos): never screenshot it.
Screens (Figma first): sticker tab + editor, session details (title/note/quality), journey setup, milestone
card, records, trophy case, goals, heatmap, recaps. Changed: Time-lapse studio, Productivity, Profile,
Settings, video templates and photo posts.
New dependencies/permissions: none expected (Photo Picker, CameraX ImageCapture, Transformer already in).

### Tier 2: needs Part C (Firestore; Part C's sync state is Room v5)
Collections: `users/{uid}` (name, private flag, hide-from-leaderboards), `users/{uid}/followers|following|
requests|blocked`, `sessions/{id}` (metadata only: title, note, category, times, credited, visibility, tiny
thumbnail), `sessions/{id}/kudos/{uid}` (doc ID = uid → one per person), `sessions/{id}/comments`,
`inbox/{uid}/items` (notifications), `groups/{gid}` + `members`, `groups/{gid}/meetups` (scheduled "join at
8 pm"), `challenges/{cid}` + `participants/{uid}`, `stats/{uid}/days/{date}` (Part C's per-day document,
reused for leaderboards), `reports/{id}` (write-only).
- S1. Following + followers; private accounts need approval.
  Owner's answers (25 Dec 2026): **find people only from a study group member's card or a personal follow link/code** (no
  search, nobody can be found by name); **private by default** (every follow request waits for approval; a switch in Settings →
  Privacy makes the account public: anyone with the link or a group card can then follow at once); **until S2's feed a follower
  sees the name + this week's focus time, the current streak and total hours** (no sessions, no photos); **Profile + Ranks**:
  Profile gets a "12 followers · 8 following" row that opens a People page (followers, following, requests, the follow link),
  Ranks' member cards get a Follow button; the bottom bar stays as it is. Screens are not drawn: stills first.
  In progress (25 Dec 2026): the screens are written with made-up people only, nothing wired yet (`feature/people/PeopleScreen.kt`:
  People page, a person's page, the follow-link dialog; Profile's row `ProfilePeopleUi` (null = hidden); `MemberDialog(follow)`
  (null = hidden); Settings' "Approve followers" switch (`SettingsUiState.approveFollowers`, null = hidden)). Debug stills:
  `PeopleStillActivity --es show people|peoplefollowing|peopleempty|peopleopen|person|personlocked|personrequested|
  personfollowsyou|followlink|followlinkopen`, `PagesStillActivity --es show profile|settings --ez people true`,
  `RanksStillActivity --es show member --es follow NOT_FOLLOWING|REQUESTED|FOLLOWING`. Not built yet: drive F: logged controller
  errors (22:58, 23:10) and the build hung; a copy of the uncommitted work (L3 + S1) is in
  `C:\Users\ayank\stoic-db-backups\2026-12-25-L3-S1-work-copy\` (`git diff --binary` from 2493378 + a tar of the new files).
  Stills (26 Dec, both looks): `C:\Users\ayank\stoic-db-backups\2026-12-26-S1-stills\` (`s1-dark.png`, `s1-light.png`), waiting
  for the owner's OK. Accept buttons are Dark with Accent text (one sage button a page). F: logged another error on 26 Dec
  (00:23) after the reconnect, so these were built from a copy on C: (`C:\Users\ayank\stoic-build\`, robocopy without build
  folders; F: stays the source, the copy is overwritten for each build).
  The stills were approved on 26 Dec with Claude's three choices (dark Accept buttons, the name "Approve followers", the person's
  name as the page title); L3 and the screens were committed as 599a3cd.
  Firebase half (26 Dec 2026, in `C:\Project Folder\Stoic`; the owner published the rules on 26 Dec, the phone check was good and S1 was committed as 59f2866; hosting (`/follow/` page) deployed 26 Dec with S2's policy):
  - Firestore (`firestore.rules`, "Following"): `users/{uid}` = card {name, approve, code, updatedAt (server time)}, get by anyone
    signed in, never listed, made in one batch with `followCodes/{code}` = {uid} (get only), the code never changes;
    `follows/{from}_{to}` = {from, to, state requested|following, at}: made by `from` (both cards needed; "requested" exactly when
    the target's card approves followers; user IDs with "_" refused), accepted only by `to` (requested → following, only state +
    at), deleted by either, read/listed only by the two; `followStats/{uid}` = {weekStart, weekSeconds ≤ 7 days, streakDays,
    streakDay, totalSeconds ≤ 100 years, updatedAt}, written by its owner, read by the owner and accepted followers. No index.
    Groups' "no other collections" test now checks that cards can't be listed (a card is readable).
  - Rules tests: `firestore-tests/test/follows.test.js` (22) → 156 in all. Weakened copies (scratchpad loop over each `&&` line of
    the Following rules, 38 copies): 29 caught after 8 tests were added for gaps the first run showed; the 9 left are backed up by
    other checks (listed in `docs/rules-tests.md`). `friends.mjs`: card, follow, accept, unfollow, remove, numbers, follows.
  - App: `domain/model/Follows.kt` (FollowCard, FollowStatus, Follow, FollowNumbers, People.of), `domain/repository/FollowRepository`
    → `data/follows/FirestoreFollowRepository` (log `KeepupFollows`; card read from the server before writing; codes from
    `InviteCodes`, 5 tries for a free one), `domain/usecase/Following.kt` (`FollowLinks` …/follow/CODE, `PendingFollow`,
    `FollowNumbersRules` (readers count an old week as 0 and a streak whose last day is before yesterday as over), `Following`
    (shared live lists, card written when name or Approve followers changed in this run, follow writes the user's card first)),
    `data/follows/FollowPublisher` (started by `KeepupApplication`; only while Stoic is visible: the card 2 s after a change, the
    numbers (Profile's week, streak and total, frozen days included) only while someone follows the user, when they change).
    `UserSettings.approveFollowers` (DataStore `approve_followers`, default on). Delete account: groups → `Following.deleteAll`
    (every follow both ways, the numbers, code, card) → the account; its dialog now names followers and the people followed.
  - UI: `feature/people/PeopleViewModel.kt` (People and Person view models), `PeopleScreen`/`PersonScreen` routes (`PeopleRoute`,
    `PersonRoute(uid, name)`), new states: signed out ("Sign in to follow your friend"), a message line, busy. Profile's row
    (`ProfileViewModel.people`), Profile's name note signed in: "Shown to people who follow you" / "…study groups and to
    followers". Ranks' member card Follow (`RanksUiState.people`, hidden for oneself and signed out). Settings → Privacy →
    Approve followers (shown signed in). Follow links: manifest `pathPrefix="/follow/"`, `MainActivity` → `PendingFollow` →
    People (not over Record), signed out it waits for sign-in. Hosting: `hosting/public/follow.html` + `follow.js`, rewrite
    `/follow/**` in `firebase.json`. Privacy policy: "Following" section, short version, deletion (dated 26 Dec 2026).
    Debug stills added: `PeopleStillActivity --es show peopleout|peoplemessage|personmessage`.
  - Checks: build + 453 unit tests (`FollowingTest.kt`: links, numbers, lists, Following with `FakeFollowServer`; DeleteAccount
    with follows; DataStore round trip) + 156 rules tests. Android 9 emulator (made-up Sam, Maya, Leo, Priya, Zoe): card made on
    opening; Maya's request → Profile "1 request" → Accept → "Maya follows you now", Sam's numbers sent; Leo's link (open) →
    following at once, "25m this week"; Maya's link → "Ask to follow" → accepted → "6h 20m this week · 5-day streak", her page
    with stats → Unfollow → locked → Remove from followers; Approve followers off → card open (same code), Priya followed at
    once; Priya's group joined by link, member card "Follow Priya" → request; Delete account → no card, code, follows or
    numbers of Sam left, friends' data kept; a follow link while signed out → sign-in card → after sign-in the dialog. F62
    (backup `C:\Users\ayank\stoic-db-backups\2026-12-26-before-S1b\app-data.tar`; the F62 was signed out already, its sign-in
    store empty): dark look = the 23 stills from a 599a3cd build (temporary worktree, removed) and this build identical below the
    status bar apart from the breathing live dots; contrast over 38 captures (both looks): under 4.5 only disabled buttons
    ("Following", "Follow request sent", Accept/Decline while busy) and measuring artefacts checked by eye ("Not now", the "2026"
    gradient); touch: shared buttons drawn 45.5 dp with Compose's 48-dp touch area (M9), the bottom row cut by uiautomator;
    export check 103 of 103 identical to the M8 baseline, folder deleted; settings, every table, thumbnails and time-lapses
    identical to the backup.
- Sign-in page 06c (owner approved the design in both looks, 26 Dec 2026; built 26 Dec, phone check good, committed by the owner as 2c02ebb):
  source `ui design/momentum/html/06c_Sign_in.html` + `light/html/06c_Sign_in.html` and their pictures. Only the layout of
  `SignInScreen` changed: first launch's header with "Optional" (StepCounter, Soft) where "1 of 4" sits, title 42/46 + one line
  (`SIGN_IN_INTRO`), a made-up group card (`SampleGroupCard`: tinted + rim, glow `StoicSurfaces.SampleCardGlow` blur 50 / 18 down,
  `LiveDot` + "2 focusing now", Ana (`AvatarSample`, new pair #D2DCD3→#869A88, the kit's "A") and Ben (`AvatarOthers[1]`), "Group goal
  21h of 30h", `GoalTube(0.7, 26)`; `clearAndSetSemantics {}`, not tappable, never real data), two small cards (`PointCard`: SmallTile
  20, 38-dp TintTile with `KitIcon.Camera` / new `KitIcon.People`, merged for TalkBack; texts `SIGN_IN_POINTS`), the line
  `SIGN_IN_WITHOUT_ACCOUNT`, then (in `TopThenRest`'s rest, at the bottom) the problem line just above the Sage "Continue with
  Google" (G disc 26, mark 16), Dark "Continue without an account", "Privacy policy" (14/19 Medium Accent, 48 real dp). Sign-in,
  Back, the states and their texts unchanged. `LiveDot` moved from Ranks into `component/stoic/LiveDot.kt` (same code).
  Checks: build + 453 unit tests. F62 (debug still only, no account touched): Ranks (1/3/6, member card), first launch pages 1 and
  3, Progress identical before/after in both looks (animations off for the capture, then back to default); contrast ≥6.1:1 in both
  looks (lowest: the intro over the glow), apart from the faded Google button while busy / unavailable (as before); buttons 50.5
  real dp, link 48; the dot breathes only with animations on; font 1.3 scrolls, nothing cut. Android 9 emulator: 411×891 dp fits
  without scrolling; 360×780, 360×567 and 411×610 dp (also with font 1.3) scroll, nothing cut; density, size and font reset.
  Stills: `C:\Users\ayank\stoic-db-backups\2026-12-26-signin-stills\` (`signin-dark.png`, `signin-light.png`).
  Texts against S1 and the policy: the drawing's "Only session times and categories sync." left out focus time (and names and
  streaks sync too), "Your name, focus time and when you record." left out the streak followers see. The owner's wording (26 Dec):
  "Videos stay here · Never uploaded. Session times, focus time and categories sync." and "What friends see · Your name, focus
  time, streak and when you record."; no point about the Google name and email (the policy and Google's sheet say it). Both fit
  in both looks (3 lines at font 1.0, 4 at 1.3, the cards the same height; at 1.3 the page scrolls to the buttons); build + 453
  tests; installed on the F62. Still: `signin-texts.png` in the stills folder.
- S2. Feed of friends' sessions: time-lapse thumbnail, title, note, stats, kudos count, comments.
  Owner's answers (26 Dec 2026; kudos and comments wait for S3):
  - Place: Ranks gets a third chip, **"Friends · My groups · Global"** (the bottom bar stays); Profile's People page gets a
    "See their sessions" link. Ranks opens on My groups until the user follows someone, then remembers the last chip used.
  - Sharing is **off until the user turns it on** (Settings → Privacy → "Share my sessions with followers"). Then sessions
    saved from that moment on are shared, never older ones; each session has a "Shared with followers" switch in the studio.
    Only accepted followers see them. The switch's text says exactly what followers see before anything is shared.
  - A card shows: name, **day + part of the day only** ("Today · Evening"; never the exact start or end time, neither
    shown nor uploaded), title, category, focus time, pauses, breaks, the focus chart (12 blocks, labelled only Start / End).
    **No note** (the studio says "Note · only you see it" while the session is shared). **No pictures** (photos still never
    leave the phone; the privacy policy, the sign-in page's "Never uploaded" and Play's Data safety stay true).
  - Removal: the studio switch, Discard, sharing off in Settings, Delete account and removing a follower all take sessions
    away; cards stay **30 days** (the author's phone deletes older ones).
  - Reads: refresh when the feed opens or on a pull down, **at most every 5 minutes**; friends' phones keep a copy and only
    ask for what is new.
  - If Approve followers is off when sharing is turned on, or is turned off while sharing is on, say clearly that anyone
    with the follow link (or a study group card) can follow at once and see the sessions.
  Stills `C:\Users\ayank\stoic-db-backups\2026-12-26-S2-stills-dark.png` / `-light.png`: approved by the owner ("they're
  fine", 26 Dec), and all three proposals below approved (the card delay, holding the follower numbers the same way, the
  index + cards plan).
  Claude's proposal (approved 26 Dec 2026):
  - Firestore: `feeds/{uid}` = header {rev, cards: map cardId → rev} (≤ ~150 entries, a few KB) + `feeds/{uid}/cards/{cardId}`
    (random IDs, never the start time; fields: day yyyymmdd, part of day, title, category, focusSeconds, pauses,
    breakMinutes, blocks[12]). Read by the owner and accepted followers only (path uid → `follows/{me}_{uid}` following).
  - Copies stay correct: a refresh reads each followed person's header (1 read). Same rev → nothing else. Changed rev →
    cards missing from the map are deleted from the copy (hidden, discarded, older than 30 days), cards with a new rev are
    fetched (1 read each, `whereIn` on document IDs). Header gone (sharing off, deleted account) → all their cards deleted;
    read refused (follower removed, unfollowed) → all their cards deleted. Removals cost no extra read. The copy is a Room
    table on the phone (Room v6), cleared on sign-out and unfollow. Cost: 1 read per followed person per refresh + 1 per new
    or edited card (15 friends, 6 refreshes, 20 new cards ≈ 110 reads a day; writes: 2 per change (header + card)).
  - Exact time: a card has no clock time, but Firestore keeps each document's create/update time and a follower's own
    token can read it over the REST API, so uploading at once would give the end time away. Proposal: a card is uploaded
    only after the part of the day in which the session **ended** is over (an Evening session that ends 20:40 goes up after
    21:00 at the next moment Stoic runs), so friends see it later. **Found in S1:** `followStats` (week total, streak, total
    + `updatedAt` = server time) is sent 2 s after a session is synced, so followers can already see when a session ended;
    proposal: hold those numbers the same way. Groups still show "focusing now" and today's time live to members (C15b,
    the owner's choice, off with the switch or a private profile).
  Screens so far (26 Dec, made-up people only, nothing wired, the Friends chip in the real app shows "Loading…" until it is):
  `feature/feed/FeedText.kt` (FeedCardUi, FriendsUi, `feedDayLabel`, `feedWhenLine`, offline line, texts; `FeedTextTest` 3),
  `feature/feed/FeedParts.kt` (`FriendsPart`, `FeedCard`, focus blocks, follow / nothing-yet cards, offline card), Ranks:
  `RanksTab.FRIENDS` first, `RanksUiState.friends`, the Friends subtitle, the sign-in card mentions friends' sessions;
  Settings: `shareSessions` (null = hidden), the switch, `WarningNote`, `ShareOpenDialog` ("Anyone can see your sessions":
  "Share anyway" / "Turn off approval" / Cancel), texts in `SettingsText.kt`; studio: `StudioSharingUi`, the "Shared with
  followers" row in the title card. Not done yet: Ranks remembering the chip (addition 4), the People page link.
  Debug stills: `RanksStillActivity --es show friends|friendsempty|friendsnothing|friendsoffline|signedout`,
  `PagesStillActivity --es show settings --es share off|on [--ez approve false] [--es dialog on|off]`,
  `StudioStillActivity --es show video --es sharing on|off` (scroll down). Build + 456 unit tests pass. Captures (both looks):
  scratchpad `s2/` (may be cleared).
  Built (26 Dec 2026, after the OK; not committed):
  - Screens finished: Ranks' chip = `ranksTabShown(picked, stored, followsSomeone)` (picked this visit → the stored chip,
    `UserSettings.ranksChip` / DataStore `ranks_chip`, stored only while following someone → Friends when following someone →
    My groups); People: "See their sessions" LinkCard (shown while following someone) → `PendingFriendsOpen` → Ranks on Friends.
    Follow texts now mention shared sessions (People's intro, the follow dialog); the delete-account dialog names them.
  - Settings: `UserSettings.shareSessionsSince` (DataStore `share_sessions_since`, epoch ms of the first switch-on, removed when
    off; `shareSessions` = since > 0), `SettingsViewModel.setShareSessions`. Studio: `StudioSharingUi` (signed in, sharing on,
    ≥1 min, last 30 days) with `studioShareLine`: "Followers see it after this afternoon / after midnight / after 5 am, without
    the time", "Followers can see it, without the time", "Only you see this session"; the switch → `feed_choices`.
  - Domain: `model/Feed.kt` (`DayPart` Late Night 0–5 / Morning 5–12 / Afternoon 12–17 / Evening 17–21 / Night 21–24, `FeedCard`
    (blocks as whole percents on the server), `FeedHeader`, `FriendCard`, `FeedUpload`, `FeedStatus`), `repository/FeedRepository.kt`
    (`FeedRepository` + `FeedLocalRepository`), `usecase/Feed.kt`: `FeedRules` (`releaseAt` = the end of the part of the day the
    session ENDED in; `released`; shared by choice else end ≥ since; SAVED/INTERRUPTED, ≥60 s, start day in the last 30 days; card
    = start day + start's part, title, category, focus, pauses, break minutes, 12 blocks), `ShareSessions` (publish: one
    transaction per change, card IDs random 20 characters kept per session in `feed_uploads`, a re-shared session gets a new ID;
    sharing off: one header read a run, the feed deleted only when one exists; `deleteAll`/`reopen` for Delete account),
    `FriendsFeed` (refresh: 1 header read per person followed, only new/changed cards fetched (`whereIn` IDs, 30 a batch), cards
    gone from the header deleted, NOT_ALLOWED or no header = all of theirs dropped, unfollowed = dropped without a read; at most
    every 5 min except people never read; `status` refreshing / last success / offline).
  - Data: Room **v6** (AutoMigration 5→6, `schemas/6.json`, MigrationTest): `feed_choices` (FK sessions CASCADE),
    `feed_uploads` (uid + sessionId), `friend_feeds` / `friend_cards` (per viewer); `FeedDao`, `RoomFeedLocalRepository`,
    `FirestoreFeedRepository` (server reads, log `KeepupFeed`), `FeedPublisher` (started by `KeepupApplication`; while Stoic is
    visible and signed in: 2 s settle, publish, retry 30 s doubling to 15 min, then waits for the next release or midnight + 5 s;
    clears friends' copies of any other account). `FollowPublisher`'s numbers count only released sessions (checked each minute).
    Delete account: groups → the feed → follows → the account.
  - Ranks Friends: `friendsUi(...)` from the kept cards (only people followed now, last 30 days, newest first), refresh when the
    chip shows (`LifecycleStartEffect`) and on a pull down (Material3 `PullToRefreshBox`, indicator Raised/Accent); a card opens
    the person's page (TalkBack "Open Maya's page").
  - Rules (`firestore.rules` "Feed"): `feeds/{uid}` get by the owner and accepted followers, never listed, written by the owner
    (hasOnly/hasAll name/rev/cards, rev ≥ 1 and rising, ≤300 cards); `cards/{id}` read by the same, written by the owner with the
    ID pattern, every field bounded, a 12-int chart of 0–100, and `getAfter(header).cards[id] == rev`; deletes by the owner.
    `firestore-tests/test/feeds.test.js` (16) → 170 rules tests; weakened copies: 24 of 26 caught (the 2 `hasAll` lines are backed
    by the field checks). `friends.mjs`: share, unshare, feeds.
  - Docs: privacy policy "Sharing your sessions" + the short version, the numbers' delay, deletion, network (dated 26 Dec 2026,
    deployed 26 Dec with the owner's OK: /privacy, privacy.css and /follow/ byte-identical to the repo, all pages 200, headers present); `docs/firebase-setup.md` §15 (publish the rules; reads ≈110 a day for 15 friends) + what Firebase stores;
    `docs/rules-tests.md`; `docs/release-guide.md` Data safety (App activity → Other actions; title = Other user-generated content).
  - Checks: build + 469 unit tests (`FeedTest.kt`: FeedRulesTest, ShareSessionsTest (+ one read and no writes with sharing never
    on), FriendsFeedTest; `FeedTextTest`; MigrationTest 5→6) + 170 rules tests. Android 9 emulator with the Firebase emulators
    (made-up Sam = the app, Maya, Leo; the B11 data, migrated to v6): follow links (Maya open, Leo approves) → Ranks opened on
    Friends, 5 cards, "Today · Morning", no times; People → See their sessions → Friends; Settings → Share on; a 1m 15s session at
    1:53 pm → studio "Followers see it after this afternoon, without the time" → only an empty header uploaded, Maya (accepted)
    got the numbers without it (2 min); clock moved to 17:01 → "1 written", card with a random ID and only the 9 fields, numbers
    3 min / streak 1; studio switch off → 0 cards, on → a new ID; Maya took one back and Leo removed Sam → after 5 min the
    Friends chip showed Maya's 2 and none of Leo's (local table too); Share off → the feed deleted; Approve off + Share on → "Anyone
    can see your sessions" (Cancel). Restored: Approve followers on, emulator mode off, automatic clock; the 1-min test session
    stays on the emulator.
  - The owner published the rules and checked Friends, the Settings switch and the studio switch on the F62 (26 Dec). The F62
    then still had an 11:49 debug build (database v5): the current debug build was installed over it (backup
    `C:\Users\ayank\stoic-db-backups\2026-12-26-before-S2-install\app-data.tar`), database v5 → v6, 6 sessions kept; signed in by
    the owner, "card made", sharing on → the first (empty) feed write accepted (no failure line, no PERMISSION_DENIED in the log).
    Reads untestable there (the account follows nobody); covered on the emulator. **S2 approved by the owner (26 Dec).**
  - Version **0.7.0 / versionCode 700** (the owner, for friends). 469 unit tests + 170 rules tests, release with R8 (10.2 MB,
    debug key SHA-256 1fa89143…397b as before). F62 (backup `C:\Users\ayank\stoic-db-backups\2026-12-26-before-0.7.0-release\app-data.tar`):
    the release build installed over debug (data kept; not debuggable, so `run-as` stops until a debug build is back): opens on
    Progress, Ranks → Friends (empty state + "Your own sessions aren't shared"), Profile → People, Settings, a studio (no share
    row: the session has 11 s, under the minute), no crash, no refusal. Sharing was found off before this install (only the
    Settings switch writes it), so it was turned on again as the owner asked; left **on**, Approve followers on. Not uploaded.
- S3. Kudos + notifications (Part C's 15-min background check, no FCM). **Comments moved to after S8** (the owner, 26 Dec 2026:
  "kudos only. Leave comments for later, after block and report exist"). The owner's list: a kudos button and count on each
  card in Ranks → Friends, one per person per session, a second tap takes it back; only accepted followers who can see the
  session; the author sees who gave kudos on their own shared sessions; a notification ("Maya gave you kudos") from the
  background check with its own Settings switch, quiet hours respected, several merged into one; a hidden, discarded or
  unshared session, or a deleted account, takes its kudos away; few reads, Spark plan, no new dependency or permission
  without asking. Questions first, then stills in both looks with made-up people, then the Firebase part after the OK.
  Owner's answers (26 Dec 2026, all four of Claude's recommendations): **the count lives in the author's feed index**
  (`feeds/{uid}`, a map cardId → count; the giver's tap adds or removes 1 there together with its kudos document, the rules
  check the change is exactly one, like `memberCount`; friends get the counts with the header they already read: no extra
  reads); **only the author sees who gave kudos** (followers see the count and whether they gave one); **the author sees them in
  the studio** (the "Shared with followers" row: "3 kudos · Maya, Leo and 1 other", a tap opens the list; the notification opens
  that studio); **kudos stay when the giver unfollows or is removed, a deleted account takes away every kudos it gave** (found
  with a collection-group query on the giver, one more index in `firestore.indexes.json`). Claude's other choices (stated, not
  asked): kudos documents `feeds/{author}/cards/{cardId}/kudos/{giverUid}` = {name, at}; only accepted followers, never on
  one's own session; hiding, discarding, unsharing, sharing off and Delete account take a session's kudos away; a "Kudos"
  channel + Settings switch (on), quiet hours, merged ("Maya and Leo gave you kudos · On Evening Physics"), tap → the studio;
  the 15-min check also runs while sharing (one own-header read a check, kudos read only when a count rose); the
  notifications sheet is also offered when sharing is turned on; no new dependency or permission.
  Screens so far (26 Dec, made-up people only, nothing reads or writes Firebase yet): `KitIcon.Kudos` / `KitFill.Kudos` (a
  thumb drawn for Stoic in the kit's style); `FeedCardUi.kudosCount/kudosGiven`, the card's kudos row ("No kudos yet" /
  "Kudos from 3 people" / "Kudos from you and 1 other" + a Kudos pill: raised with the outline, or given = Tint + 1.5 dp Accent
  ring + the filled thumb; TalkBack: a custom action "Give Ana kudos" / "Take back your kudos"), `FriendsActions.onKudos`;
  studio `StudioSharingUi.kudos` → `KudosRow` ("Kudos from 4 people" / "Ana, Ben and 2 others") → `KudosListDialog` (name, day,
  "Only you see who gave kudos. Your followers see how many."); `AlertChannel.KUDOS` (`group = false`: the group check still
  runs only for group kinds) + `AlertKind.KUDOS` ("Ana and Ben gave you kudos" / "On Evening Physics"; groupId = the card,
  groupName = the title), the Settings switch and the Notifications intro; `NotificationsSheet(kudos = true)` ("Know when you
  get kudos"). Debug stills: `RanksStillActivity --es show friends`, `StudioStillActivity --es show video --es sharing kudos`
  (tap the row), `PagesStillActivity --es show settings --es share on`, new `KudosStillActivity --es show
  banner|sheet|notification`. Build + 470 unit tests. Stills (both looks): `C:\Users\ayank\stoic-db-backups\2026-12-26-S3-stills\`
  (`s3-kudos-dark.png`, `s3-kudos-light.png`), approved by the owner (26 Dec, "keep the thumbs-up icon"). The F62 got the debug
  build for the stills, then the uploaded 0.7.0 release APK back (data kept); `cache/studiostill` deleted.
  Firebase part (26 Dec 2026, not committed; the owner's three extra points: the sheet's bar icons, the notification icon, 0.7.0):
  - **Design change from the answers:** the counts are NOT in the feed header. 0.7.0 publishes with `tx.set(name, rev, cards)`
    (the whole header), so counts there would be wiped by every 0.7.0 share and 0.7.0's readers would see a changed header shape.
    Counts live in `feeds/{author}/tally/kudos` = {cards: {cardId: count}, last: cardId} (`last` = the card this write changed:
    rules Sets have no `toList()`); kudos `feeds/{author}/cards/{card}/kudos/{giver}` = {giver, author, name, at}. A follower's
    refresh reads the tally once per followed person whose header lists cards (1 extra read).
  - Rules (`firestore.rules`, **re-publish needed**): kudos create = the giver, an accepted follower, not the author, on a card
    document that exists, name == the giver's card name, at == server time, with the count +1 in the same batch; update never;
    delete by the author, or by the giver with the count −1 (no follow needed: Delete account after an unfollow); tally get by the
    owner and accepted followers; a giver changes only `last`'s count by exactly one with their kudos made/gone; the author only
    removes keys; collection-group `{path=**}/kudos/{giver}` list only where `giver == auth.uid`. Index (`firestore.indexes.json`,
    **deploy needed**): fieldOverride `kudos.giver` with COLLECTION_GROUP ASC (Delete account's "every kudos I gave", a new phone's
    "given" marks). Rules tests: `kudos.test.js` (22) → 192 in all; weakened copies 30 of 33 caught (the 3 backed up, in
    `docs/rules-tests.md`); 0.7.0's share/edit/hide/sharing-off/read writes pass and keep the counts, leftovers of 0.7.0 can be
    taken back and cleared.
  - App: `FeedRepository` kudos calls (`kudosCounts`, `giveKudos`, `takeBackKudos`, `kudosGiven`, `kudosOn`, `clearKudos`);
    Room **v7** (`friend_kudos`, AutoMigration 6→7, MigrationTest); `FriendsFeed.toggleKudos` (at once on the card, reverted on a
    refusal), `readCounts` in every refresh, `readGiven` once a run, `takeBackAll`; `ShareSessions` clears kudos of cards that left
    the feed (once a run, and after removals: also what a 0.7.0 phone left behind); `AuthorKudos` (studio list, marks seen),
    `KudosAlerts` (counts read, a risen card's new kudos; a card not seen before looks back 24 h, as the group notes' first check),
    `KudosMarksStore` (DataStore `kudos_marks`); `BackgroundAlerts` runs kudos when the Kudos switch is on and sharing is on, also
    without a group (`AlertSchedule`); notification tap → `ACTION_OPEN_SESSION` → that studio; Delete account = groups → feed →
    kudos given → follows → account (its dialog now names kudos); Settings offers the notifications sheet when sharing is turned on
    and notifications were never asked.
  - Item 1: only the still drew the sheet without `SheetDialog`. Found on the way: in the light look the navigation buttons over
    a bottom sheet were light on the pale sheet (the notifications sheet, the studio and recap share sheets): now
    `LightBarIconsWhileShown(bottomSheet = true)` (`DarkScreens.sheets`) makes only the status bar light; `SheetDialog` sets its
    window's navigation icons dark in light. Item 2: the real Android 9 shade shows the symbol tinted (Android darkens #AAD6AE on
    its light shade); the still now builds the templates in the shade's own context (`--ez night`); Android 12+'s circle is not
    checked on a device yet (the F62 would need the v7 debug build, which can't go back to 0.7.0's v6 database).
  - Known limit: the check compares counts, so a take-back and someone else's new kudos between two checks isn't announced.
  - Checks: build + 483 unit tests (`KudosTest.kt` 12: giving/taking back, refusal revert, reinstall, removals, 0.7.0 rewrites and
    leftovers, alerts, quiet hours, the switch) + 192 rules tests + release with R8 (10.2 MB). Android 9 emulator + Firebase
    emulators (made-up Sam = the app, Maya, Leo, Zoe): Maya and Leo followed (accepted), sharing on; their kudos → count 2, a second
    from Maya refused, Zoe (not a follower) refused; background check → "Leo and Maya gave you kudos · On Afternoon Study" (real
    shade), tap → that studio, "Kudos from 2 people · Leo and Maya" → the list; take back + give again within one check: not again;
    a new one → "Leo gave you kudos"; at 22:30 "quiet hours", after → shown; Kudos switch off → "background check off"; Sam gave,
    took back and gave again on Maya's card from Friends; a 0.7.0-style header rewrite kept the count; hide, sharing off and
    Discard each cleared the session's kudos and count; Delete account took back Sam's kudos on Maya's card. Light and dark
    stills of the sheet and the real studio share sheet in Light. Emulator mode off, clock automatic, Appearance Dark, emulators
    shut down (the Firestore Java process ended by its PID), logs deleted. The emulator's S2 test session was discarded there.
  - `friends.mjs`: kudos, unkudos, tally. Docs: privacy policy "Kudos" + short version, notifications, deletion (still dated 26
    Dec 2026; **not deployed**), `docs/firebase-setup.md` §16, `docs/rules-tests.md`, `docs/release-guide.md` Data safety.
  - Version still 0.7.0 (700): bump before the next upload.
  - Done (26 Dec 2026): the owner published the rules (a first publish didn't reach the project: the live rules were still S2's,
    read back through the Rules API; the second publish matched `firestore.rules` byte for byte), the kudos index deployed and
    READY (19:47; the notes index kept), hosting deployed (live /privacy and every page byte-identical to the repo). F62: the
    debug build installed over 0.7.0 (data kept), backup before its first start
    `C:\Users\ayank\stoic-db-backups\2026-12-26-before-S3-install\app-data.tar` (database v6, 6 sessions); after it, v7 with every
    table identical (+ the empty `friend_kudos`), same thumbnails and time-lapses, no refused reads or writes once the rules were
    live. The owner's phone check good; S3 approved, committed and pushed as 66b0b89. Not tested yet: kudos with a real friend.

## Video quality: 720p or 1080p (the owner, 26 Dec 2026; replaces redesign decision 5 "video stays 720p")
The owner's list: a "Video quality" choice in Record's options sheet, 720p (default) and 1080p, remembered, not changeable in a
session, with roughly how much space an hour takes; 1080p only when the selected camera supports it, else 720p with a plain
note; Record shows the quality in use ("Rear camera · 1080p"); a 1080p session gets a 1080p time-lapse and 1080×1920 shared or
saved videos; 720p sessions and every older session exactly as now; a 1080p bitrate and free-space checks that follow the choice;
a failed 1080p time-lapse or export falls back to 720p, the recording is never lost; no 4K, no audio, no new dependency or
permission. Stills (dark and light) and questions first; F62 numbers afterwards (size per hour, sharpness, dropped frames,
battery and heat over ≥20 minutes, time-lapse and export times, 720p exports unchanged).
- S4. Groups (campus / exam / friends), group challenges, scheduled group sessions.
- S5. Monthly challenges ("100 hours in January", "Consistency: 20 days"): join, progress, badge.
- S6. Category leaderboards + "Library Legend" (most active days in a category over 90 days); only
  camera-verified credited time counts.
- S7. "Studied together" (opt-in): friends recording at the same time get linked sessions; worked out when
  reading overlapping sessions of mutual follows, nothing extra written.
- S8. Privacy: private sessions, hide from leaderboards, approve followers, blur the camera image on shared
  cards, block, report.
Until Part C, every Tier 2 entry point shows a friendly "Sign in to …" state in the Figma style (as Ranks).
Screens (Figma first): feed, session detail with kudos/comments, other people's profiles + follow, requests,
notifications, group detail, challenges, leaderboard tabs.

### Tier 3: later, only when the owner asks
AI weekly insights, brand-sponsored challenges, a paid "Stoic Plus" plan.

### Risks
- Cheating: rules can only check that writes are well formed (Part C step 14); a modified app could fake
  sessions. Mitigations: Firebase App Check with Play Integrity, caps (≤24 h/day, no overlap), "Library
  Legend" counts days instead of hours, report button.
- Cost: no Cloud Functions on Spark, so aggregates (leaderboards, kudos counts, 90-day windows) are written by
  clients and checked by rules. Cloud Storage needs Blaze, so feed thumbnails are a small JPEG inside the
  session document (owner's choice). Feed reads count against the 50k/day free reads.
- Privacy: photos never leave the phone unless the user shares; blur option; many users are minors
  (JEE/NEET students) on a social feed.
- Instagram: time-lapses are 15–30 s; Stories may limit shared background videos (to check in the research).

### Research before deciding (item 21, no code until the owner decides)
Share a sticker straight into Instagram Stories over the user's own background (`com.instagram.share.ADD_TO_STORY`
with `interactive_asset_uri`). Needs a Meta App ID in `source_application` (free: Meta for Developers account →
create app). To check in Meta's current docs: size and length limits, whether the app must be Live, policy
requirements. Fallback without it (what works today): save PNG / share sheet.

### Owner's answers (21 Dec 2026)
1. A3/A4 (DND, Lock), A6 (widget) and Part B (release) stay before Part C: they come after Tier 1.
2. "Day N" = calendar days since the journey started (the start day is Day 1).
3. Weekly streak target: default 3 days a week, changeable in Settings.
4. Focus quality: words together with a 0–100 score (e.g. "Steady focus · 82"), still never shaming.
5. T2 includes stickers on the user's own video (MP4 export), not only photos.
6. Feed thumbnails: the free option, a tiny JPEG (≈20–30 KB, well under Firestore's 1 MiB document limit)
   stored inside the Firestore session document. No Blaze, no Cloud Storage.
7. Leaderboards: friends, groups AND Global. Global needs Firebase App Check with Play Integrity (a new
   dependency: ask before adding it in Part C/S6), plus opt-in as in redesign decision 6.

## Decisions log
- Kotlin pinned to 2.4.x: Hilt 2.61 (latest) can't read Kotlin 2.5 metadata.
- Room 2.8.x rather than Room 3 (Room 3 is a multiplatform rewrite; migrate later).
- compileSdk 37.2 (Android minor SDK release); targetSdk 37.
- Segment length: 5 minutes.
- Recording engine (step 5): `domain/recording/SessionManager` (pure Kotlin, JVM-tested with a fake
  recorder) drives everything; CameraX sits behind the `SegmentRecorder` interface
  (`data/camera/CameraSegmentRecorder`). Segments end via CameraX's duration limit.
- Recording video: 720p, no audio, target bitrate 2 Mbit/s, fixed 24 fps (15 fps if 24 isn't offered, else the
  camera default; `FrameRateChoice`). The F62 encoder overshoots its target: 2 Mbit/s at 30 fps gave
  93 MB per 5-min segment (2.48 Mbit/s actual); 1.7 Mbit/s at 24 fps still averaged 2.47 Mbit/s
  (75.5 MB for 245 s) and looked too soft, so it was dropped. The size at 2 Mbit/s + 24 fps has not
  been measured yet. At 3 Mbit/s / 30 fps it was 135 MB.
- Storage: refuse to start below 500 MB free; stop safely (interruption LOW_STORAGE) below 200 MB,
  checked every 30 s. 3 failed segments in a row → pause with a message instead of retrying.
- Back on the recording screen = Stop (the session is kept, never discarded). Leaving the app = pause.
- Recording screen (step 6): dims 5 s after the last touch (window brightness 0.01, only when
  "Dim screen" is on). The layout stays exactly like the mockup while dimmed; the first tap only
  wakes the screen (it never presses a button). Chip shows "screen resting" only while dimmed.
- Recap (step 7): Stop → the engine hands the session to `RecapRoute(sessionId)` (it stays
  PENDING_REVIEW, its time already counts). Back saves it (`ReviewSession.save`); the trash discards
  it after a confirm dialog (session, segments, events and files deleted). A recap that never got
  saved (app closed) is auto-saved by launch recovery. The polaroid plays the valid segments as a
  muted, looping ExoPlayer playlist (TextureView so it tilts with the polaroid; tap = pause/play).
  Styles are visibly applied: Minimal = credited time, Journal = last to-do ticked that day before the
  session ended (else the subject) + ✓, Clock = time of day of the frame on screen. Warning card only
  when something cut the session short or video was lost.
- Journal and Study circle (step 8): exact copies of the mockups fed by fake data (`FakeCircle`
  in the feature package; the Journal moved to real data in 8b; plain data classes so real data can replace them later).
  Only Cheer reacts (toggles 14 ↔ 15); Settings, Invite, notes and Send a nudge do nothing yet.
  (Since 8b the Journal calendar shows the real month and today.)
- Journal on real data (step 8b): `domain/usecase/JournalCalculator` (JVM-tested) over all counted
  sessions. Weeks run Monday–Sunday. A session crossing midnight has its credited time split between
  the days in proportion to its wall-clock span on each (`DailyCredit`); Home's "today", the streak and
  the recording goal dots use the same split. Home's "today's pages" also shows a session that
  started the day before and ran past midnight, captioned "from last night".
  Daily avg = this week / days so far; longest = longest single session ever; "X more/less than last
  week" compares the same Mon..today span and is hidden when nothing exists before this Monday.
  Calendar: <1 min none, <1 h light, <3 h medium, ≥3 h strong; "N of M days" counts days ≥1 min.
  Subject tags = this week's time per subject (≥1 min). No sessions → a gentle empty state with a
  "Start a study session" button.
- Crash recovery (step 9), checked on the F62 with CameraX 1.7: a segment cut off by a crash
  (`am crash`) or a hard kill (`am force-stop`, SIGKILL) is still a readable MP4 (CameraX keeps an
  index at the start of the file), so recovery credited 6m 05s of a 6m 05s session and 39 s of
  a ~40 s one. Files with no readable index are still deleted and not counted (JVM-tested).
  Tapping a polaroid on Home opens that session's recap (warning card, video, discard).
- Times under a minute are shown in seconds everywhere ("39s"); 0 is "0m"; from a minute on,
  leftover seconds are dropped ("57m", "2h 05m"). Journal subject tags show any subject with time.
- Upright recordings however the phone is held (owner, 13 Dec, during Phase 2 step 5): the UI stays
  portrait-locked, so `data/camera/PhoneTilt` (OrientationEventListener, on only while the camera is
  bound) reads the tilt when recording starts and `CameraSegmentRecorder.bind` sets
  `VideoCapture.setTargetRotation` (mapping in `domain/recording/VideoRotation`, JVM-tested). Fixed for the
  whole session so all segments match; lying flat or no reading within 500 ms = upright. The time-lapse
  keeps the recording's shape (720×1280 or 1280×720); thumbnails, Recap and story centre-crop.
  F62 check: upright → rotation 0, portrait file; sideways (clockwise) → rotation 3, a 1280×720 upright
  recording, time-lapse and story.
- The whole app is portrait-only (`android:screenOrientation="portrait"` on MainActivity), owner's
  decision. (Android 16+ may ignore this on tablets/foldables ≥ 600 dp; phones are unaffected.)
- Recovery runs at app launch (`KeepupApplication`); `SessionManager.start` waits for it first.
- How the mockups map to what works (owner approved; screens look exactly like the mockups):
  - Home: greeting with italic accent, goal ring card (daily goal default 6h in
    DataStore) with a real streak, today's sessions as polaroids, a tickable to-do sticky
    note stored in Room (add/delete), "in the library" card with fake data, start button,
    floating nav bar.
  - Set the mood: polaroid-framed live preview, camera switch. Timer chips work (Stopwatch, Countdown,
    Pomodoro; Phase 3 A1). A **subject** chip row under "timer" (not in the mockup, same style).
    The intention is the editable polaroid caption, with the placeholder "frame your desk, then
    breathe". Sound tiles pick the background sound (A2). Of the toggle chips only Dim screen works. "Begin quietly".
  - Recording (portrait-locked): the Caveat line shows the subject; the dark sticky note shows
    the intention. The round dots show quarters of today's goal (filled = reached, faded =
    current), or the Pomodoro rounds. Status chips only state true things ("screen resting · battery 64%"), so there
    is no "notifications hushed" text; the sound pill shows only when a sound is picked (A2). The cup button pauses like Pause but
    shows "on a break".
  - Recap: video playback in the polaroid (the time-lapse once made; a time-lapse / full video
    switch while both exist), warning card, time-lapse length chips, style/frame pickers stored with
    the session and drawn into the exported video, Save video (gallery) and Share to story (Phase 2).
    Leaving auto-saves the session; the trash icon discards it after confirmation.
  - Journal and Study circle: exactly as designed, with fake data.

## Out of scope (do NOT build yet)
Accounts / backend, real social data (Study circle stays fake),
foreground service / background export, audio recording, Journal thumbnails.
Never (Phase 4, owner): GPS, maps, routes, safety beacon, gear tracking.
(Time-lapse, exported overlays, saving and sharing moved into Phase 2.)

## TODO (later, owner asked)
- Journal thumbnails (Phase 2 kept thumbnails to Home and Recap).
Stills (26 Dec, made-up states over the placeholder, F62): `C:\Users\ayank\stoic-db-backups\2026-12-26-video-quality-stills\`
(`vq-sheet.png`: 720p, 1080p, a camera without 1080p, Ready "Rear camera · 1080p"; the light ones are pixel-identical: Record
always stays dark). Section "Video quality" between Timer and Sound, chips 720p / 1080p (44), a Soft line ("About 1.1 GB an
hour. Clear enough for time-lapses and stories." / "About 2.5 GB an hour. Sharper time-lapses and videos to share." / "This
camera can't record in 1080p, so Stoic records in 720p.", no chips). Measured: the F62's 720p segments run 2.48 Mbit/s at 24 fps
(target 2 Mbit/s) ≈ 1.1 GB an hour. Code so far: `domain/model/VideoQuality` (HD "720p", FHD "1080p"), `VideoQualityUi` +
`qualityLine` + `RecordPreferencesUi.quality` (null = hidden; the real app passes null until built), Record still states
`prefsquality`, `prefsquality720`, `prefsnofhd`, `readyfhd`.
The owner's answers (26 Dec): 1080p records at **4.5 Mbit/s** (time-lapse and exports at 8 Mbit/s; correct the sheet's "2.5 GB"
after measuring); the section is **hidden during a session** (like Timer); a 1080p time-lapse or export that falls back to 720p
**says so in the studio** ("Made in 720p: this phone couldn't make it in 1080p."); free space **scales with the bitrate** (1080p:
1.1 GB to start, stop below 450 MB, 600 MB for a time-lapse; 720p unchanged). Claude's choices kept unless the owner objects: no
database change (time-lapse and exports follow the recording files' size), a camera without 1080p records 720p and keeps the
stored 1080p choice for the other camera, thumbnails and sticker videos over the user's own media unchanged.
The owner (26 Dec): "The stills are OK, with the studio line under the clip." Addition: a 1080p session can stop at 450 MB free,
but its time-lapse needs 600 MB: with less than 600 MB but at least 300 MB, make the time-lapse **in 720p** instead of failing and
show a short line ("Made in 720p to save space."); the same for shared and saved videos if they have a similar limit; the
recording must always be kept. Build now, run all the tests, then **stop before the F62 recordings** (the owner charges the
phone, places it on the desk and unplugs it). Never commit.
Built (26 Dec 2026, not committed, not installed on the F62 yet):
- `domain/model/VideoQuality` HD "720p" (500 / 200 MB) / FHD "1080p" (1100 / 450 MB): `minFreeBytesToStart` / `…ToContinue`;
  `UserSettings.videoQuality` (DataStore `video_quality`, by name, default HD). `SessionManager.start(…, quality)` uses the
  quality's limits (start, each new segment, the 30-s watch), logs `quality=1080p` in SESSION_STARTED; `RecordingState.Active.quality`.
- Camera: `CameraLenses.frontFhd/backFhd` (`Recorder.getVideoCapabilities(cameraInfo).isQualitySupported(FHD, SDR)`, logged
  "Cameras: …"), `fhd(front)` (same lens rule as bind); `bind(…, quality)`: FHD = `QualitySelector.from(FHD,
  lowerQualityOrHigherThan(FHD))` at 4.5 Mbit/s, HD exactly as before (2 Mbit/s). Record: `qualityInUse(chosen, lenses, front)`
  (1080p only where the lens can; lenses unknown = 720p); a session re-binds at its own quality; the bind follows
  `settings.videoQuality`; label "Rear camera · 1080p" = the quality in use; the sheet's section only before Start and once the
  lenses are known; low space for 1080p but enough for 720p: "Only N MB free: not enough for 1080p. Pick 720p in Options, or free
  up some space."
- Time-lapse: `TimelapseEngine.render(…, allowFhd, …): TimelapseMade(source, made)`; `TimelapseRenderer.qualityOf(path)` (shorter
  side ≥1080 = 1080p), `sizeFor` (1080×1920), `bitrateFor` (8 Mbit/s); the engine tries 1080p (with its keyframe → decode-all
  fallback), then 720p once. `MakeTimelapse`: <300 MB fails as before, <600 MB (`MIN_FREE_BYTES_FHD`) = 720p; the reason goes into
  `timelapseError` of the DONE row (`MADE_720_FOR_SPACE` / `MADE_720_AFTER_FAILURE`; no database change), shown under the clip on
  the Video and Photo post tabs (`timelapseNote`: "Made in 720p to save space." / "Made in 720p: this phone couldn't make it in
  1080p.").
- Saved / shared videos: `StoryMaker.make(): StoryMade(fellBackTo720)`; `AndroidStoryMaker` makes 1080×1920 at 8 Mbit/s from a
  1080p time-lapse (`StoryExporter(…, quality)`, overlay drawn at 1080 wide), else 720×1280 exactly as before; a failed 1080p
  export is made again in 720p. `SaveOutcome.Saved.in720`, `ShareOutcome.Ready.in720` → studio line "Saved to Movies/Stoic ✓" +
  "Made in 720p: …" / `ShareUi.SharedIn720`. Exports have no free-space limit of their own (a 30-s 1080p video ≈ 30 MB), so
  there is no space rule to scale; photo posts, stickers over the user's own media, thumbnails and the export check's 720 stills
  are unchanged.
- Checks: build + 495 unit tests (new: `VideoQualityTest` 3, `TimelapseNoteTest`, MakeTimelapse 3, SessionManager 2, Save/Share
  fallbacks 2, a DataStore round trip) + release with R8 (10.2 MB) + 192 rules tests (rules unchanged).
- Next: the F62 test (the owner places the phone; ≥20-min recordings in each quality, size per hour, sharpness, dropped frames,
  battery and heat, time-lapse and export times, 720p exports unchanged), then correct the sheet's "2.5 GB" from the measurement.
F62 test (26 Dec 2026; wireless adb, unplugged, rear camera, Stopwatch, dimmed to 0.01; backup
`C:\Users\ayank\stoic-db-backups\2026-12-26-before-video-quality\app-data.tar`). Battery from Android's own history (charge
counter, the same 20 minutes from Start in each run); the 1080p run started 2 °C warmer (cooled ~25 min, the owner said start).
| | 720p (session 933) | 1080p (session 934) |
|---|---|---|
| Recorded | 24.3 min, 1280×720 | 20.2 min, 1920×1080 |
| Bitrate (target) | 2.46 Mbit/s (2) | 5.33 Mbit/s (4.5) |
| Size per hour | 1.11 GB | 2.40 GB (the sheet now says "About 2.4 GB an hour") |
| Frames | 23.99 fps, 10 missing (0.03%), longest gap 167 ms | 23.99 fps, 10 missing (0.03%), longest gap 125 ms |
| Battery, 20 min | 263 mAh (100 → 95%) | 238 mAh (91 → 87%) |
| Battery / skin / processor °C, start → end (max) | 29.4 → 31.4 / 32 → 36 / 34 → 40 (42) | 31.4 → 32.4 / 34 → 36 (37) / 36 → 40 (43) |
| Time-lapse (Stop tap → done) | 8.5 s, 720×1280, 15 s, 360 frames, 3.9 Mbit/s, 7.8 MB | 9.7 s, 1080×1920, 15 s, 360 frames, 7.9 Mbit/s, 15.2 MB |
| Save MP4 (tap → in the gallery) | 5.3 s, 720×1280, 7.8 MB (as before) | 7.3 s, 1080×1920, 15.2 MB |
- Sharpness not settled: the camera showed the owner at the desk (not only a desk and a page), who moved between the runs, so the
  Laplacian numbers disagree (1080p sharper at 2 of 3 moments when both are shown at 1080×1920, equal at one). Only one shrunk
  side-by-side overview was looked at; every frame and video copy was deleted. A fair check needs a still scene with nobody in view.
- Still-scene try (26 Dec, 22:5x; the owner set it up, nobody in view): two 67-s clips, rear camera, Stopwatch, back to back
  (sessions 935 and 936, discarded in the studio before anything synced). Still: frames 15 s apart differ by 2–4 of 255 (noise),
  the two views match (correlation 0.994). Measured on 12 averaged frames, lit high-contrast tiles only, 720p enlarged to
  1080×1920: 1080p has 2.4× the fine detail in the recording, 2.4× in the time-lapse, 2.8× in the saved video; noise about the
  same (frame-to-frame 1.6 vs 1.8). Shown at 720×1280, 1080p brings nothing (0.8×). But the camera did not see a page: most of the
  frame was a dark room and the lit bottom quarter an object a few cm from the lens, out of focus, so this says nothing about
  text. A text check needs the page lit, 30–50 cm away and sharp on Record's preview. Gallery videos deleted, settings file
  byte-identical, every table identical (only `sqlite_sequence`), every copy deleted.
- Page test (26 Dec, ~23:00; the owner lit the page and checked it sharp; first the owner's own 1080p pick in Options, found in
  the bind log, was set back to 720p for the 720p clip): two 67-s clips, rear camera, Stopwatch (sessions 937, 938, discarded in the
  studio). Still (frames 30 s apart differ by 1.7–1.9 of 255), the same view (correlation 1.000). On the page's handwriting, 12
  averaged frames (leftover noise ≈ 0), 720p enlarged to 1080×1920: 1080p has 2.4× the fine detail in the recording, 2.3× in the
  time-lapse, 2.4× in the saved video; ink edges 8% steeper. Seen side by side: strokes thinner and crisper, letter shapes clearer
  at 1080p in all three; at 720p they are softer and run together. Small handwriting at that distance is not fully readable in
  either. Single 1080p frames are grainier (frame-to-frame 1.07 vs 0.38: enlarging 720p smooths its noise). Gallery videos deleted,
  settings file byte-identical (720p again), every table identical (only `sqlite_sequence`), copies deleted except the crops sheet
  for the owner (scratchpad `vq/sharpness-crops.png`).
- 720p unchanged: export check 103 of 103 identical to the M8 baseline (folder deleted); the 720p time-lapse and saved MP4 have
  the sizes, frame counts and lengths of B10/M5's.
- **Found and fixed (older than this feature, since M5): the studio leaked native memory and crashed Stoic.** The painters set
  `paint.fontVariationSettings` with a different weight several times per drawn frame (`TemplatePainter.text()` / `story()`,
  `StickerPainter` and `RecapPainter` too); on Android 13 each change builds a new native typeface that is never given back. With
  the live preview open, native heap grew ~5 MB/s (326 → 851 MB in 100 s on a 720p session's studio) and Stoic crashed after ~3½
  min on the 1080p studio (`malloc failed` in FreeType's `ft_var_load_hvvar`, SIGABRT). Fix (the owner's OK, 26 Dec):
  `data/timelapse/InterFaces.kt` makes Inter once per weight for the app (the same `fontVariationSettings` call, done once); the
  three painters set `paint.typeface = inter(weight)`. Only `InterFaces` sets variation settings now. Checks: build + 495 unit
  tests; export check 103 of 103 identical to the M8 baseline (folder deleted); F62, the Afternoon Physics studio open 10 min with
  the screen on (timeout 10 min): native heap 50–55 MB throughout, no crash.
- Seen once: the first time Options closed after picking 1080p, the camera bound at 720p and 0.6 s later at 1080p. Not
  reproduced afterwards (the owner asked for a fix, 26 Dec): three tries with a temporary probe log (front and rear camera, Record
  opened through the RECORD intent from Progress, 720p → 1080p → Done) each gave one bind per change and none on Done; the only
  caller is Record's `LaunchedEffect`, one settings store, nothing writes an old copy back, so the cause is unknown. Made safe
  instead: `RecordViewModel` keeps the bound quality as a flow (null while unbound), and Start records at the quality the screen
  shows: `awaitBoundQuality` waits up to 2 s (`BIND_WAIT_MS`) for a bind at it, else uses what the camera is bound at (720p when
  unbound) and logs "start: camera bound at …". Every bind logs one line (`KeepupRecord` "bind: stored 1080p, rear, lenses …,
  session none -> 1080p"), so a repeat shows its cause. Test in `VideoQualityTest` (496 in all).
- Cleanup: both test sessions discarded in the studio (account back to 6 sessions, the feed card removed), the two gallery
  videos deleted, settings file put back byte-identical (3-h Countdown, front camera, 720p), every table identical (only
  `sqlite_sequence` moved), the same thumbnails, time-lapses and recording; the on-phone battery logger stopped, its logs
  deleted. Build + 495 unit tests after the "2.4 GB" change, installed on the F62. After the font fix and the Start check:
  496 unit tests, installed on the F62, settings file put back byte-identical again.
