# Releasing Stoic on Google Play

Part B step 10. A step-by-step guide for the owner: make the upload key, build the `.aab`, and get
it to friends through Play's **internal testing**. Facts about Play checked against Play Console
Help on 23 Dec 2026; Play changes its rules, so trust what Play Console shows over this file.

The app's facts you will need:

| Item | Value |
|---|---|
| App name | Stoic |
| Package name | `com.ayan.keepup` (can never change once uploaded) |
| Version | 0.5.0, versionCode 500 (`app/build.gradle.kts`; 0.5.0 went to friends through App Distribution first, docs/app-distribution.md) |
| Target API | 37 (Play needs 36 or higher for new apps and updates since 31 Aug 2026) |
| Privacy policy | https://stoic-9a515.web.app/privacy (`hosting/public/privacy.html`, on Stoic's Firebase Hosting site) |
| Contact email | ayankr.mondal6296@gmail.com |
| Play Store icon | `app/src/main/ic_launcher-playstore.png` (512 × 512) |

---

## 1. Make the upload key (once)

The upload key proves to Google that an upload comes from you. Google then signs the app for your
users with its own key ("Play App Signing"), so if the upload key is ever lost, Play support can
reset it; the app itself is never lost. Still, keep it safe.

1. Make a folder outside the project, for example `C:\Users\ayank\stoic-keys\`.
2. In a terminal (PowerShell or Command Prompt), run:

   ```
   "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore C:\Users\ayank\stoic-keys\stoic-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```

   It asks for a password (twice), then your name, organisation, city, state and country code
   (`IN`). The name can be your own or "Stoic". If it asks for a separate key password, press Enter
   to use the same one. 10000 days ≈ 27 years (Play wants the key to last at least 25 years).
3. Back up `stoic-upload.jks` **and the password** somewhere other than this PC (a password
   manager, or a USB drive you keep safe). Never put the key or password into git or a chat.
4. Create `C:\Project Folder\Stoic\keystore.properties` (next to `settings.gradle.kts`) with:

   ```
   storeFile=C:/Users/ayank/stoic-keys/stoic-upload.jks
   storePassword=YOUR_PASSWORD
   keyAlias=upload
   keyPassword=YOUR_PASSWORD
   ```

   Use forward slashes in the path. The file is in `.gitignore`: check that `git status` does
   **not** list it.

Without `keystore.properties`, release builds are signed with Android's debug key. That's fine for
trying a release build on your phone, but Play rejects such a bundle.

## 2. Build the bundle

1. In `C:\Project Folder\Stoic`, run `./gradlew bundleRelease`. (Android Studio's "Generate Signed App Bundle"
   wizard isn't needed: the Gradle task signs the bundle with the key in `keystore.properties`.)
2. The bundle is `app\build\outputs\bundle\release\app-release.aab`.
3. Check it is signed with your upload key, not the debug key:

   ```
   "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -printcert -jarfile app\build\outputs\bundle\release\app-release.aab
   ```

   The "Owner" line must show the name you typed in step 1, not `CN=Android Debug`.
4. Keep a copy of `app\build\outputs\mapping\release\mapping.txt` for each version you upload
   (for example `stoic-keys\mappings\400-mapping.txt`). R8 renames the code; this file turns crash
   traces back into readable ones. Play also reads it from the bundle.

## 3. Create the Play Console account (once)

1. Go to https://play.google.com/console and sign up with the Google account that should own the
   app. Choose a **personal** account.
2. Pay the one-time registration fee (Play Console shows the amount; it has been US$25).
3. Verify your identity (government ID) and contact details, and, if asked, confirm you have an
   Android phone by installing the Play Console app on the F62. Verification can take a few days.

Note on going public later: personal accounts created after 13 November 2023 must run a **closed
test with at least 12 testers who stay opted in for at least 14 days in a row** before they can
apply for production (public release). Internal testing (below) doesn't count towards it. When you
apply, Play asks about the test (how you found testers, their feedback, why the app is ready);
review usually takes up to 7 days. So start gathering 12+ friends early.

## 4. Create the app

In Play Console → **Create app**:

- App name: `Stoic` · Default language: English (United States) or English (India)
- App or game: **App** · Free or paid: **Free** (a free app can never become paid)
- Tick the declarations (Developer Program Policies, US export laws) → **Create app**.

## 5. Set up the app (Dashboard → "Set up your app")

Play lists the tasks it needs; do them in its order. Answers for Stoic:

- **Privacy policy:** the URL above.
- **App access:** All functionality is available without special access (no login). Once a build
  with sign-in (Part C step 13) is uploaded: still "all functionality available": signing in is
  optional and works with any Google account, so reviewers need no test login. If Play asks anyway,
  answer "Sign in with any Google account on the Ranks tab".
- **Ads:** No, the app doesn't contain ads.
- **Content rating:** fill in the questionnaire. Category: "All other app types" (a productivity app).
  No violence, sexual content, language, controlled substances, gambling. Users can't chat with or
  send content to each other inside Stoic (sharing goes through Android's share menu to other apps).
  No location sharing, no purchases.
- **Target audience and content:** ages 13–15, 16–17 and 18 and over (the policy says Stoic isn't
  directed at children under 13). Not appealing to children.
- **News app:** No. **Health apps:** None of these (Stoic is a productivity app).
  **Financial features / Government app:** No.
- **Data safety** (since B12's crash reports; everything else stays on the phone, and data that
  never leaves the device isn't "collected" in Play's sense):
  - "Does your app collect or share any of the required user data types?" → **Yes**.
  - "Is all of the user data collected by your app encrypted in transit?" → **Yes** (Firebase sends
    over HTTPS).
  - Accounts: none in v0.4. **From the first build with sign-in (Part C step 13):** "Does your app
    allow users to create an account?" → Yes, with **OAuth (Sign in with Google)**; the deletion link
    is the privacy policy's "Your account (optional)" section,
    https://stoic-9a515.web.app/privacy. Since step 18 it says how to delete the account in the app
    (Profile → Settings → Account → Delete account: the account, its synced sessions and its place in
    study groups, at once) and keeps the email route, within 30 days, for people who no longer have
    the app (Play wants a way that works without it).
  - "Do you provide a way for users to request that their data is deleted?" → **No** for v0.4. Crash
    reports aren't linked to a person, so a user's own can't be found; Google deletes them after 90
    days and the switch stops new ones. (The privacy policy says the same.) **From the sign-in build:
    Yes** (the account, by email; from step 18 also in the app; see above).
  - Data types, tick two:
    - **App info and performance → Crash logs** (the crash, the stack trace and the phone's state
      at that moment: model, Android version, memory, storage, background or not).
    - **Device or other IDs** (the Crashlytics installation ID and the Firebase installation ID:
      random IDs for this installation, used to count how many phones a crash hits).
    If Play's reviewers ever ask for more, **App info and performance → Diagnostics** is the
    cautious extra; nothing else applies (Firebase Sessions is switched off, no Analytics, no
    advertising ID).
  - For each of the two: Collected **Yes** · Shared **No** (Google processes it for you as a service
    provider; Play doesn't count that as sharing) · Processed ephemerally **No** · Required or
    optional → **Users can choose whether this data is collected** (every user can turn crash
    reports off: Profile → Settings → Crash reports) · Purpose → **Analytics** (how the app
    performs; add **App functionality** if you like: crash fixes).
  - **From the sign-in build (Part C step 13), also tick:** **Personal info → Name**, **Email
    address** and **User IDs** (Google's account ID and the Firebase user ID). For each: Collected
    **Yes** · Shared **No** (Firebase is a service provider) · Processed ephemerally **No** · **Users
    can choose** (accounts are optional) · Purpose → **Account management** (+ **App functionality**:
    study groups).
  - **From the sync build (Part C step 14), also tick:** **App activity → Other actions** (each kept
    session's start and end time, focus time, category and time zone offset, synced to the account).
    Collected **Yes** · Shared **No** · Processed ephemerally **No** · **Users can choose** (only when
    signed in) · Purpose → **App functionality** (study groups and leaderboards).
  - **From the study groups build (Part C step 15a):** no new data type (the name shown in groups is
    **Personal info → Name**, the week's focus time is **App activity → Other actions**). Shared stays
    **No**: other members see them only after the user joins a group, which Play's form treats as a
    transfer the user starts and expects (re-read the form's "sharing" help when filling it in). Add
    **App functionality** as a purpose for Name if it isn't ticked yet.
  - **From step 15b:** still no new data type: today's focus time, "focusing now", the group goal and
    cheers/nudges are all **App activity → Other actions** (and Name). Before the Play build, add Play's
    app signing key SHA-256 to `hosting/public/.well-known/assetlinks.json` and deploy (see
    `docs/firebase-setup.md` section 8), or invite links open the web page instead of the app.
  - **From the following build (Tier 2 S1):** still no new data type: the card (name, Approve followers,
    the follow link's code) is **Personal info → Name** and **User IDs**; follows are **User IDs**; the
    numbers followers see are **App activity → Other actions**. Shared stays **No** (a follower sees them
    only after the user shares a link or a group and, unless they turned Approve followers off, accepts
    them). Follow links use the same `assetlinks.json` as invite links.
  - **From the shared-sessions build (Tier 2 S2):** still no new data type: a shared session (day, part
    of the day, title, category, focus time, pauses, breaks, a focus chart) is **App activity → Other
    actions** (and **Other user-generated content** for the title, which the user can write). It's
    optional (off until the user turns it on) and seen only by the user's accepted followers.
  - **From the kudos build (Tier 2 S3):** still no new data type: a kudos (the giver's user ID and name,
    the session's author, the time) is **App activity → App interactions**, with the name and user ID
    already declared. It's optional (only an accepted follower's tap), seen by name only by the
    session's author (others see a count), and deleted with the session or the account.
  These answers were checked against Play's Data safety help and Firebase's data disclosure page on
  23 Dec 2026; Play changes the form's wording now and then, so match by meaning.
- **App category:** Productivity. **Contact details:** the email above.
- **Store listing:**
  - Short description (80 characters max), for example:
    `Record your study sessions on camera. Only the time you really focused counts.`
  - Full description, for example:

    ```
    Stoic is a focus app for students. Prop your phone on your desk, start a session, and the
    camera records you studying. Only the time the camera actually saw counts, so your numbers
    are honest.

    • Camera-checked focus time: pauses and breaks never count.
    • A time-lapse of every session, with templates for Stories and Reels.
    • Photo posts and stickers with your focus time, focus line and streak.
    • Pomodoro and countdown timers, breaks, and rain, café or lo-fi sounds.
    • Progress: daily goal, streaks, goals and when you focus best.
    • Trophy case with badges and records, monthly recaps and your Year in Focus.
    • Journeys: count the days to an exam ("Day 47 of JEE prep").
    • Do Not Disturb and Lock mode while you record.
    • A home-screen widget with today's focus time.

    Private by design: your recordings and stats stay on your phone. No account needed, no ads.
    ```
  - App icon: `ic_launcher-playstore.png`. Feature graphic: 1024 × 500 (Claude can make one).
    Phone screenshots: at least 2 (Claude can take clean ones on the F62).

## 6. Internal testing: get it to friends

1. Play Console → **Test and release → Testing → Internal testing**.
2. **Testers** tab → Create email list → add your friends' Google account emails (up to 100
   testers) → Save. Tick the list.
3. **Create new release.** The first time, Play asks about app signing: choose **Use Google-generated
   key** (Play App Signing).
4. Upload `app-release.aab`. Release name: `0.4.0 (400)`. Release notes, for example:
   `First test build. Record a session, make a time-lapse, and tell me what breaks.`
5. **Next → Save → Start rollout to Internal testing.** Internal builds usually reach testers
   within minutes.
6. On the **Testers** tab, copy the **link for testers** and send it to your friends. They open it
   with the Google account you added, accept, then install Stoic from Play.

Your own F62: the Play build is signed with Google's key, so it can't install over the debug build
you run from Android Studio. To try the Play version you would have to uninstall the debug app
first, which deletes its sessions (Stoic has no export yet). Keep the debug build if you want that
data.

## 7. Every later version

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` (0.4.1 → 401, 0.5.0 → 500).
   Play refuses a versionCode it has seen before.
2. `./gradlew bundleRelease`, keep the mapping file, upload to the same track.
