# Keepup — project context for Claude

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
  new segment on every pause/resume. 720p by default. **No audio** (never request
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

## UI designs — the UI must match these EXACTLY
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
3. Domain/data: `intention` on sessions, `TodoItem` entity; credit, recovery and DAO tests
4. Navigation + Home + Set the mood
5. Segmented recording engine (+ persistence, recovery, error handling)
6. Recording screen (portrait-locked)
7. Recap screen (ExoPlayer playlist in the polaroid)
8. Journal and Study circle with fake data, plus bottom-bar navigation
8b. Journal on real data from Room (Study circle stays fake)
9. Crash recovery and polish

## Decisions log
- Kotlin pinned to 2.4.x: Hilt 2.61 (latest) can't read Kotlin 2.5 metadata.
- Room 2.8.x rather than Room 3 (Room 3 is a multiplatform rewrite; migrate later).
- compileSdk 37.2 (Android minor SDK release); targetSdk 37.
- Segment length: 5 minutes.
- Recording engine (step 5): `domain/recording/SessionManager` (pure Kotlin, JVM-tested with a fake
  recorder) drives everything; CameraX sits behind the `SegmentRecorder` interface
  (`data/camera/CameraSegmentRecorder`). Segments end via CameraX's duration limit.
- Video: 720p, no audio, target bitrate 2 Mbit/s. Measured on the F62 (twice, last on 13 Dec 2026): 93 MB per 5-min segment (~1.1 GB/hour; the encoder overshoots its target by ~24%). At 3 Mbit/s it was 135 MB.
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
- The whole app is portrait-only (`android:screenOrientation="portrait"` on MainActivity), owner's
  decision. (Android 16+ may ignore this on tablets/foldables ≥ 600 dp; phones are unaffected.)
- Recovery runs at app launch (`KeepupApplication`); `SessionManager.start` waits for it first.
- How the mockups map to what works (owner approved; screens look exactly like the mockups):
  - Home: greeting with italic accent, goal ring card (daily goal default 6h in
    DataStore) with a real streak, today's sessions as polaroids, a tickable to-do sticky
    note stored in Room (add/delete), "in the library" card with fake data, start button,
    floating nav bar.
  - Set the mood: polaroid-framed live preview, camera switch. Timer chips are shown but only
    Stopwatch works. A **subject** chip row under "timer" (not in the mockup, same style).
    The intention is the editable polaroid caption, with the placeholder "frame your desk, then
    breathe". Sound tiles are UI only. Of the toggle chips only Dim screen works. "Begin quietly".
  - Recording (portrait-locked): the Caveat line shows the subject; the dark sticky note shows
    the intention. The round dots show quarters of today's goal (filled = reached, faded =
    current). Status chips only state true things ("screen resting · battery 64%"), so there
    is no "notifications hushed" text and no rain pill. The cup button pauses like Pause but
    shows "on a break".
  - Recap: video playback in the polaroid, warning card, style/frame pickers that are UI
    only but visibly applied, Save video / Share to story disabled. Leaving auto-saves the
    session; the trash icon discards it after confirmation.
  - Journal and Study circle: exactly as designed, with fake data.

## Out of scope (do NOT build yet)
Time-lapse capture, exports/overlays, merging segments into one file, accounts /
backend, real journal stats / social data (those screens use fake data), Pomodoro,
ambient sounds, widgets, foreground service, audio recording.

## TODO (later, owner asked)
- **Storage setting**: keep the original segment videos for X days after the recap is made, then
  delete them automatically; show how much storage Keepup's recordings use. (Nothing cleans up
  old recordings yet.)
