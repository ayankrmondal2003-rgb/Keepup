# Test builds for friends with Firebase App Distribution

Until Stoic is on Google Play, friends get test builds through **Firebase App Distribution**: you
build a release APK on this PC, upload it with the Firebase CLI, and Firebase emails your testers a
link to install it. It's free on the Spark plan. The app itself has **no App Distribution SDK and no
Gradle plugin**: the CLI does the upload, and nothing new goes into the app.

| Item | Value |
|---|---|
| Firebase project | `stoic-9a515` |
| Tester group | alias `friends` (shown as "Friends"), made with the CLI on 24 Dec 2026 |
| What testers get | the release APK (`assembleRelease`: R8, crash reports on) |
| Signed with | this PC's Android debug key (see "The signing key" below) |
| First build | 0.5.0 (versionCode 500) |
| Upload script | `scripts\distribute.ps1` |
| Privacy policy | https://stoic-9a515.web.app/privacy (has a "Test builds" section) |

---

## 1. Add your testers (once per friend)

**Never write tester emails into this repo, a script, a log or CLAUDE.md: the repo is public.**

The easy way: Firebase console → **App Distribution** (left menu) → **Testers &
Groups** → **Friends** → **Add testers** → type their Google account emails.

Or in a terminal (the emails stay in your terminal, not in a file):

```
firebase appdistribution:testers:add --group-alias friends --project stoic-9a515 friend1@gmail.com friend2@gmail.com
```

To take someone out: console → Testers & Groups → remove them from the project. (Firebase keeps a
tester's details until you remove them; then they are deleted within 180 days.)

## 2. Send a build

1. Make the version higher in `app/build.gradle.kts` (`versionCode` must go up with every upload,
   for example 0.5.1 → 501; testers' phones only treat a higher number as an update).
2. Commit everything. The script refuses to upload uncommitted code, so every build a friend has
   matches a commit.
3. In PowerShell, from `C:\Project Folder\Stoic`:

   ```
   powershell -ExecutionPolicy Bypass -File scripts\distribute.ps1 -Notes "What's new, in a sentence or two."
   ```

   It uses Android Studio's Java if `JAVA_HOME` isn't set, runs the unit tests, builds the release
   APK, shows the version, the file size and the signing certificate, and asks you to type `yes`.
   Only then does it upload to the `friends` group with your notes. Leave out `-Notes` and it asks
   for them.

   `-DryRun` does everything except the upload (and only warns about uncommitted changes): use it to
   check a build first.
4. The Firebase CLI must be logged in (`firebase login`, once per PC; it already is on this PC).

The release build also uploads R8's mapping file to Crashlytics (needs the internet), so crash
reports from testers show real class and method names. In the Crashlytics console, builds show as
`0.5.0 (500)`.

## 3. What your friends do

1. They get an email from Firebase: "… invited you to test Stoic". They open it **on their Android
   phone**, sign in with the Google account you added, and accept.
2. Firebase offers its **App Tester** app or a direct download. Either works. Android asks to allow
   installing apps from that source ("Install unknown apps"): they allow it once.
3. Play Protect may want to scan the app, or say it doesn't know the developer: let it scan, then
   install.
4. Later builds: Firebase emails them again; installing over the old build keeps their sessions.

What works on their phones as on yours:

- **Google sign-in**: the debug key's SHA-1 is in the Firebase project (docs/firebase-setup.md §5),
  and every build is signed with that key. If a friend sees "Access blocked" or "app not verified",
  check Google Cloud console → Google Auth Platform → Audience: the publishing status should be "In
  production" (name, email and profile need no Google review).
- **Invite links** open Stoic directly: `assetlinks.json` lists the debug key's SHA-256.
- **Crash reports** are on by default (they can turn them off in Settings), as the policy says.

## 4. The signing key: back it up

Android installs an update only when it's signed with the **same key** as the installed app. Test
builds are signed with this PC's Android debug key, because there is no `keystore.properties` (the
Play upload key from docs/release-guide.md isn't made yet). The key also unlocks Google sign-in
(its SHA-1 in Firebase) and invite links (its SHA-256 in `assetlinks.json`).

- The key: `C:\Users\ayank\.android\debug.keystore`, Android's standard debug key (store password
  `android`, alias `androiddebugkey`). Android Studio made it; if the file is deleted it silently
  makes a **new** one.
- Its SHA-256 (the script prints it with every build):
  `1F:A8:91:43:3E:B0:5B:97:4B:8B:15:AB:0D:FD:62:E3:B8:48:25:AF:B8:E5:15:8E:5A:C7:AE:D4:9C:56:39:7B`.
- **Back it up**: copy `debug.keystore` to a USB drive you keep safe, or attach it to an entry in a
  password manager. On a new PC, put it back in `C:\Users\<you>\.android\` before building.
- **Never copy it into this repo** (`.gitignore` blocks `*.keystore`, but don't put it there anyway).
  Anyone with this file could sign an app that installs over Stoic on your testers' phones.
- If it's lost: testers must **uninstall** Stoic (losing what is only on their phone; synced
  sessions stay in their account) and install a build with the new key; add the new SHA-1 in
  Firebase (docs/firebase-setup.md §5) and the new SHA-256 to `assetlinks.json`, then deploy hosting.

Check the backup is the same key:

```
"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -list -v -keystore <the backup> -storepass android -alias androiddebugkey
```

The SHA256 line must match the one above.

## 5. Later: moving to Google Play

Play builds are signed with Google's own key (Play App Signing), so they can't install over a test
build. When Stoic goes to Play, testers uninstall the test build first: their synced sessions stay in
their account, the rest on the phone is deleted. Before that, add the upload key's and Play's
SHA-256 to `assetlinks.json` and their SHA-1s to Firebase (docs/firebase-setup.md §8 and §5).
