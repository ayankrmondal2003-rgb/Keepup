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
- Media3 Transformer + Effect (1.11.1, approved for Phase 2) for the time-lapse and its overlays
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
4. Lock phone: screen pinning (`startLockTask`) during a session, unpinned on Stop/Recap; explain limits
   (Android's own confirmation, Back+Recents exits, calls still ring, Samsung "Pin windows" setting).
5. Journal thumbnails: layout (a), a "this week's pages" polaroid strip under the week card, tap → Recap.
   Show the owner a still first.
6. Home-screen widget (Jetpack Glance, approved): today's focus time, streak, "Start session"; system
   fonts (widgets can't use bundled fonts).

Part B: ready for friends
7. App icon (2–3 adaptive-icon options with a monochrome layer, previews first) and splash
   (`core-splashscreen`, approved).
8. First-launch onboarding: 3 screens (what Keepup does; privacy; daily goal). Stills first.
9. Privacy policy (hosted on GitHub Pages; covers what stays on the phone, what Part C syncs, Crashlytics)
   and an About screen (version, policy link, sound credits). **Contact email still needed from the
   owner** (they wrote the placeholder "[YOUR EMAIL HERE]"; never fill it in without asking).
10. Release build: R8 + keep rules (whole release build tested on the F62), signing from
    `keystore.properties` (gitignored), versionCode/versionName, `.aab`; step-by-step Play Console guide
    (internal testing; note the 12-testers/14-days closed test needed later for production).
11. Android 9 (API 28) emulator: gallery saving with the storage permission + main flow (system image
    download approved).
12. Firebase Crashlytics: on by default, switch in Settings, stated in the policy. The owner creates the
    Firebase project at this step (Claude writes the steps).

Part C: accounts and the real Study circle (Firebase, Spark plan, no Blaze for now)
13. Google sign-in (Firebase Auth + Credential Manager), only for the Study circle; the app stays fully
    usable offline without an account. `google-services.json` is NOT committed (gitignored); Claude says
    where to put it.
14. Sync session metadata only (never video): deterministic session IDs (idempotent retries), one
    document per user per day; security rules check each write adds one valid session, raises the total
    by exactly its credit, total ≤ 24 h, no overlap (starts after the day's last end). Room v4 sync state.
    Past sessions are synced too on first sign-in.
15. Study circle as designed: invite by App Link (Firebase Hosting) or username, group weekly goal +
    contributions, "in the library now" (heartbeat, ~10-min expiry), cheers, nudges. Comments
    ("3 notes") not now: hide that button.
16. Cheers/nudges: in-app banners + a background check every 15+ min with local notifications (no Blaze);
    keep a seam to switch to Cloud Functions + FCM later. POST_NOTIFICATIONS asked only when joining a
    circle. INTERNET approved.
17. Firestore security rules + tests on the emulator (Firebase CLI + `@firebase/rules-unit-testing`,
    development only, approved).
18. Privacy controls: private profile, leave group, delete account and all synced data.
19. Sunday wrap (last step of Part C): every Sunday a weekly summary card (group total vs goal, my hours,
    best day), shareable as a story with the existing export.

## Redesign to "Stoic" (owner decisions, 14 Dec 2026)
**Status (14 Dec 2026): R1–R5 done; R6 built (awaiting the owner's check).**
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
5. Video stays 720p; the Record screen says "Rear camera · 720p".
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
  (`RecordPreferencesSheet`): Do Not Disturb + Lock mode faded "Coming soon" (A3/A4), Dim screen, Timer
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
- Bottom nav: not floating any more. Full width, 19 side padding, 10 top/bottom, background `#F8F8F2`; 5 equal items
  with 3 gap, icon 18 + 4 gap + label; selected item gets a `#E8EEE4` box with radius 11 and padding 6.
- Screen padding: 26 sides, 16 top under the status bar; vertical gaps 13 (Productivity) / 21 (Profile).
- Record controls: shutter ring 72 (2 dp white), record button 58 `#AEC4AC`; in session a 34 square radius 8
  stop and a 68 pause circle; labels SemiBold 13–14 white. "Swipe up for preferences" Medium 12 + 16 up icon.
- Logo: the "hourglass S" symbol (two `#3E5846` shapes, `assets/stoic_symbol.svg`, viewBox 60×64, drawn at
  66.7%×71.1% of a square box) + "Stoic" in Inter Medium; gap ≈ 0.19 × the symbol box.
Figma vs our decisions: Figma's Record says "1080p": we show "Rear camera · 720p" (decision 5). Figma
frames have 28-radius corners and a fake status bar: ignore both (device frame, not app UI).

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
widgets, foreground service / background export, audio recording, Journal thumbnails.
(Time-lapse, exported overlays, saving and sharing moved into Phase 2.)

## TODO (later, owner asked)
- Journal thumbnails (Phase 2 kept thumbnails to Home and Recap).
