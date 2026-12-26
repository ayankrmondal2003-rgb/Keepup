# Firebase setup (Part B step 12: crash reports; Part C step 13: Google sign-in; step 14: Firestore; step 16: notifications)

Stoic uses two Firebase products: **Crashlytics** (crash reports, B12) and **Authentication** with
Google sign-in (the optional account, C13). No Google Analytics. Later Part C steps add Firestore to
this same project.

The free **Spark** plan is enough: no billing account, no card.

You do these steps yourself in the browser, signed in with the Google account that should own
Stoic's Firebase project (the same one as the Play Console is best). They take about 5 minutes.

## 1. Create the project

1. Open https://console.firebase.google.com and sign in.
2. **Create a project** (on some screens: "Get started with a Firebase project" or "Add project").
3. Project name: `Stoic`. Firebase adds a project ID below it (like `stoic-1a2b3`). Leave it as it
   is. Continue.
4. If it offers **Gemini in Firebase** or other AI help, that's up to you; Stoic doesn't use it.
5. **Google Analytics for this project: turn it OFF.** Stoic's privacy policy promises no
   Analytics. If it is already on, switch the toggle off before you continue.
6. **Create project**, wait for "Your new project is ready", then **Continue**.

## 2. Add the Android app

1. On the project's overview page, click the **Android** icon (or "+ Add app" → Android).
2. **Android package name:** `com.ayan.keepup`. It must be exactly this; it can't be changed
   later. (The app is called Stoic, but the package name stayed `com.ayan.keepup`.)
3. **App nickname:** `Stoic`.
4. **Debug signing certificate SHA-1:** leave it empty. Crash reports don't need it; Google sign-in
   does, and section 5 adds it.
5. **Register app**.
6. **Download google-services.json.** Save it as:

   ```
   C:\Project Folder\Stoic\app\google-services.json
   ```

   It goes inside the `app` folder, next to `app\build.gradle.kts`, not in `C:\Project Folder\Stoic` itself.
   - It is in `.gitignore`: never commit it.
   - Keep a copy somewhere safe outside the project, for example next to your upload key in
     `stoic-keys\`. You can also download it again any time: Project settings → Your apps → Stoic.
7. Firebase then shows "Add Firebase SDK" and other steps with code. **Skip them** (click Next or
   Continue to the console): Claude has already done that part in the project.

## 3. Crashlytics

Nothing to switch on. Crashlytics appears in the console's menu (search for "Crashlytics" in the
console's search bar if the menu groups it under another heading). Until the first crash report
arrives it shows a waiting screen; that's normal.

## 4. Tell Claude

Say that `google-services.json` is in place. Claude then:

1. builds a release version (the only kind that sends crash reports) and installs it on the F62
   over the debug build, keeping your data, as in B10;
2. makes Stoic crash on purpose with `adb shell am crash com.ayan.keepup` (Crashlytics sends the
   report right away, as the app goes down);
3. checks the phone's log says the report went out, then asks you to look at Crashlytics in the
   console (the first report can take a few minutes to show);
4. turns crash reports off in Settings, crashes it again and checks nothing is sent;
5. puts your debug build back.

## 5. Google sign-in (Part C step 13)

The app's "Continue with Google" needs three things in the console: the Google provider switched
on, this PC's signing key fingerprint, and a fresh `google-services.json`. About 5 minutes.

1. **Turn on Google sign-in.** In the console's menu open **Authentication** (under "Build", or use
   the search bar) → **Get started** if it asks → tab **Sign-in method** → **Add new provider** →
   **Google** → switch **Enable** on.
   - **Public-facing name for project:** `Stoic` (Google's account sheet shows it).
   - **Support email for project:** pick the address you want people who sign in to see (the list
     only offers your own Google addresses).
   - **Save.** (The panel's "Web SDK configuration" needs nothing: its web client ID ends up in
     `google-services.json`, and the build reads it from there.)
2. **Add the debug key's SHA-1.** Google only hands an account to an app whose signing key it knows.
   Gear icon → **Project settings** → **General** → **Your apps** → Stoic (Android) → **SHA certificate
   fingerprints** → **Add fingerprint** → paste this PC's debug key (it signs debug builds, and release
   builds made without `keystore.properties`):

   ```
   D4:5A:84:1B:32:9F:1F:4C:27:BD:45:58:AA:3B:61:F3:32:97:ED:AE
   ```

   → **Save**. (To read it again, or on another PC: `./gradlew signingReport`, the `debug` variant's
   SHA1 line.)
3. **Download `google-services.json` again** (same page, the `google-services.json` button) and
   replace `C:\Project Folder\Stoic\app\google-services.json` with it. The new file holds the OAuth client IDs that
   sign-in needs; with the old one the app says "This build of Stoic can't sign in."
4. **Before testers get a Play build** (not needed now): add two more SHA-1 fingerprints in the same
   place, then download the file once more:
   - your **upload key**: `keytool -list -v -keystore <your .jks> -alias upload` (docs/release-guide.md);
   - **Google Play's app signing key**: Play Console → your app → **Test and release** → **App
     integrity** → **App signing** → "App signing key certificate" → SHA-1.
   Without them, sign-in fails in the Play version only ("Couldn't sign in").
5. Tell Claude the new file is in place. Claude rebuilds, checks that the button opens Google's
   account sheet on the F62, and asks you to pick your account there (Claude doesn't sign in to your
   Google account for you). Your account then shows under **Authentication → Users**.

People who sign in appear under **Authentication → Users** (email, provider, created, last sign-in,
Firebase user ID). Deleting someone there deletes their Stoic account (until Part C step 18 adds
"Delete account" to the app).

## 6. Cloud Firestore for syncing sessions (Part C step 14)

Signed-in users' session details (start and end time, focus time, category; never videos, photos,
titles or notes) go into Cloud Firestore, one document per day. It needs a database and the rules in
`C:\Project Folder\Stoic\firestore.rules`. About 5 minutes; free on the Spark plan.

1. **Create the database.** Console menu → **Build** → **Firestore Database** (or search for
   "Firestore") → **Create database**.
   - If it asks for an **edition**: **Standard edition**.
   - **Database ID:** leave `(default)`.
   - **Location:** **asia-south1 (Mumbai)**. This can never be changed later.
   - **Security rules:** **Start in production mode** (everything locked until step 2).
   - **Create.** It takes a minute.
2. **Publish Stoic's rules.** In Firestore Database, tab **Rules** → select everything in the editor
   and delete it → paste the whole of `C:\Project Folder\Stoic\firestore.rules` → **Publish**. If the editor marks
   an error, don't publish: copy the message to Claude.
3. Tell Claude it's done. Claude rebuilds, and the sessions on the F62 sync by themselves (you're
   signed in). They show under **Firestore Database → Data → stats → (your user ID) → days**, one
   document per day (for example `20261213`).

Leave the rest alone: no indexes are needed, and the **Usage** tab shows reads and writes against
the free daily limits (50,000 reads, 20,000 writes).

## 7. Study groups: publish the new rules (Part C step 15a)

Study groups live in the same database. They need the updated `C:\Project Folder\Stoic\firestore.rules` (the
session rules are unchanged; the group rules are added below them). About 2 minutes.

1. Console → **Firestore Database** → tab **Rules** → select everything in the editor and delete it
   → paste the whole of `C:\Project Folder\Stoic\firestore.rules` → **Publish**. If the editor marks an error,
   don't publish: copy the message to Claude.
2. Tell Claude it's done.

Nothing else to set up: no indexes. Groups show under **Data** as `groups` (each with its `members`),
`inviteCodes` and `users` (each user's list of groups).

## 8. Study groups, part two: rules again + the invite link site (Part C step 15b)

Step 15b adds "focusing now", today's focus time, the group goal, cheers and nudges. They need the
rules once more, and the tappable invite link (`https://stoic-9a515.web.app/join/K7P2QM`) needs a
small website on Firebase Hosting (free on the Spark plan).

1. **Rules**: as in section 7, paste the whole of `C:\Project Folder\Stoic\firestore.rules` → **Publish**. Do this
   before installing the 15b build: the app writes the new fields, and the old rules refuse them.
2. **Log in the Firebase CLI** (once per PC; Node.js and `firebase-tools` are installed): in Claude
   Code type `! firebase login`, pick your Google account in the browser, allow the access. Claude
   never picks the account.
3. **The site** (Claude runs it after you approve): `firebase deploy --only hosting` from `C:\Project Folder\Stoic`.
   It publishes `hosting/public`: the invite page (`join.html` + `join.js`, shows the code, "Open in
   Stoic"), a short home page, the privacy policy (`privacy.html` + `privacy.css`, served at `/privacy`
   since 24 Dec 2026; the site's Content-Security-Policy allows no inline styles or scripts), a 404 page
   and `.well-known/assetlinks.json`. `firebase.json` and
   `.firebaserc` (project `stoic-9a515`) are at the repo root. `firebase.json` has hosting and (step
   16) the Firestore indexes, never the rules: a deploy never touches them.
4. **assetlinks.json** lists the SHA-256 of each key that signs Stoic, so Android opens invite links
   in the app without asking. Now: the debug key. Add, then deploy again:
   - the **upload key**'s SHA-256 (`keytool -list -v -keystore <your .jks> -alias <alias>`), once it
     exists (Part B step 10's guide);
   - **Play's app signing key** (Play Console → your app → Test and release → App integrity → App
     signing → SHA-256), because Play re-signs the app: without it, the Play build opens invite
     links in the browser page instead.
   Check on a phone: `adb shell pm get-app-links com.ayan.keepup` should say `stoic-9a515.web.app:
   verified`.

## 9. Notifications: rules again + one index (Part C step 16)

Step 16's notifications need no new Firebase product and stay on the free Spark plan (no Cloud
Functions, no Cloud Messaging): each phone looks for news itself, about every 15 minutes.

1. **Rules**: as in section 7, paste the whole of `C:\Project Folder\Stoic\firestore.rules` → **Publish**, before
   installing the step 16 build. New: any member may mark the week the group reached its goal
   (`goalReachedWeek`), and a new goal takes the mark away.
2. **The notes index** (`firestore.indexes.json`): lets a phone ask only for cheers and nudges sent
   since its last check (fields `to` + `at` of `notes`). Either Claude runs, after you approve,
   `firebase deploy --only firestore:indexes --project stoic-9a515` from `C:\Project Folder\Stoic`, or in the console
   Firestore Database → Indexes → Composite → Create index: collection ID `notes`, fields `to`
   Ascending and `at` Ascending, query scope Collection. It takes a few minutes to build. Without it
   the app still works, reading every unclosed cheer and nudge on each check (a few more reads).
3. **Reads**: a check costs about 3 reads per group the user is in (their list of groups, each
   group, the new cheers and nudges), plus the new members' lines when a group grew. Every 15
   minutes that is roughly 300 reads a day for someone in one group; the Spark plan's 50,000 reads
   a day are for the whole project. Firebase console → Firestore Database → Usage shows the count.

## 10. Test builds for friends (App Distribution)

Before Play, friends get test builds through Firebase App Distribution: no SDK, the Firebase CLI
uploads the release APK to the tester group `friends`. Everything is in `docs/app-distribution.md`
(adding testers, `scripts\distribute.ps1`, what testers do, backing up the signing key).

## 11. Testing the rules before publishing them (Part C step 17)

`firestore-tests/` runs `firestore.rules` on the Firestore emulator on this PC (nothing touches the
real database): `npm test` there, after `npm ci` once. **Whenever the rules change, the tests must
pass before the rules are pasted into the console.** The same folder lets a debug build on the
Android emulator talk to the emulators, with made-up friends who join, cheer and nudge. Everything
is in `docs/rules-tests.md`.

## 12. Privacy controls: rules again (Part C step 18)

Step 18 changed `firestore.rules`: a member line may say `private: true` (then it may not hold today's
time or "focusing now"), nobody may nudge a member whose line is private, and a user may delete their
own synced days (only "Delete account" does). The rules tests pass with them (134 tests).

1. Firebase console → **Firestore Database → Rules**: replace everything with the new
   `firestore.rules` from the repo, then **Publish**.
2. Until then the old rules refuse a private line, so turning on Private profile while in a group
   fails quietly (Stoic retries with the next change), and Delete account stops at the synced days
   ("couldn't be deleted completely") before anything has changed. Nothing else changes: an open
   profile's writes are allowed by both versions. (Published by the owner on 24 Dec 2026.)

## 13. Sunday wrap: nothing to publish (Part C step 19)

The weekly wrap needs no console change: no new rules, no index, nothing new stored in Firebase. On the
phone it is made from the user's own sessions; the study group cards read what Ranks already reads.
Reads: the user's group list, each group and its member lines, on Sunday at 6 pm and 11:30 pm (at the
end of quiet hours too, if they held the notification back) and when a wrap of this or last week is
opened. One group of 6 is about 8 reads a run, some 30 a week per person, far inside Spark's 50,000 a
day. The phone keeps each group's week totals by member ID for 8 weeks (DataStore `group_weeks`),
because member lines move on to the new week on Monday. The privacy policy has a "Weekly wrap"
paragraph: deploy the hosting site for it to go live.

## 14. Following: rules again + the follow link page (Tier 2 step S1)

S1 adds four collections to `firestore.rules`: `users/{uid}` (a person's card: name in groups, whether
they approve followers, their follow link's code), `followCodes/{code}` (which card a follow link opens),
`follows/{from}_{to}` (one document per pair: a request or an accepted follow) and `followStats/{uid}`
(this week's focus time, the streak and the total hours, readable only by the owner and their accepted
followers). The rules tests pass with them (154 tests; `test/follows.test.js`). No index is needed (the
app's two queries are on one field each).

1. Firebase console → **Firestore Database → Rules**: replace everything with the new
   `firestore.rules` from the repo, then **Publish**.
2. Until then the old rules refuse every read and write of the new collections: People says "Couldn't
   load your followers…", Follow fails, and the card is retried with the next change. Groups, sync and
   everything else work as before.
3. The follow link page: `hosting/public/follow.html` + `follow.js` and a `/follow/**` rewrite in
   `firebase.json`; the privacy policy gained a "Following" section. They go live with
   `firebase deploy --only hosting --project stoic-9a515` (ask the owner first). Until then a follow link
   still opens Stoic on a phone that has it (the App Link filter checks only the domain's
   `assetlinks.json`, already live), but shows Hosting's 404 page in a browser.

Reads: People reads the two lists live while it's open, one card per person shown and one set of numbers
per person followed; Profile and Ranks share the same live lists. The publisher writes the card when the
name or Approve followers changes, and the numbers (at most once a minute, only when they change and only
while someone follows the user) while Stoic is open.

## 15. Shared sessions: rules again (Tier 2 step S2)

S2 adds `feeds/{uid}` (the name followers see, a revision, and every shared card's ID with the
revision it was written at) and `feeds/{uid}/cards/{id}` (one shared session: day, part of the day,
title, category, focus time, pauses, break minutes, a 12-bar focus chart; random IDs; no clock time,
note or picture). Only the owner writes; only the owner and accepted followers read. A card must be
written together with the header listing it at its revision, and every header change raises the
revision. The rules tests pass with them (170 tests; `test/feeds.test.js`). No index is needed (cards
are read by their IDs).

1. Firebase console → **Firestore Database → Rules**: replace everything with the new
   `firestore.rules` from the repo, then **Publish**.
2. Until then the old rules refuse the new collection: sharing on keeps trying (every 30 s, doubling to
   15 minutes) and the Friends chip shows nobody's sessions. Everything else works as before.
3. The privacy policy gained "Sharing your sessions"; it goes live with
   `firebase deploy --only hosting --project stoic-9a515` (ask the owner first).

Reads: a follower's refresh (opening Friends or a pull down, at most every 5 minutes) reads one header
per person followed, then only the cards that are new or changed (whole batches of up to 30 IDs);
removed cards cost nothing. 15 friends, 6 looks a day and 20 new cards ≈ 110 reads a day. Writes: one
transaction per change (the header + the changed cards), only while Stoic is open and only once the
part of the day the session ended in is over (so Firestore's own update time can't give the end time
away). The follower numbers (section 14) now wait for the same moment.

## 16. Kudos: rules again + one index (Tier 2 step S3)

S3 adds `feeds/{author}/cards/{card}/kudos/{giver}` (giver ID, author ID, the giver's card name, the
server time; one per person per card) and `feeds/{author}/tally/kudos` (the count for each card, plus
`last`, the card the latest write changed). The counts are **not** in the feed header, because 0.7.0
phones rewrite the whole header on every share and would wipe them. A giver writes the kudos and the
count in one batch; the rules check that the count moves by exactly one, together with the kudos, and
only on a card that is on the feed, by an accepted follower who isn't the author. The author may only
remove counts and kudos (when a card leaves the feed). Rules tests: 191 (`test/kudos.test.js`, also the
0.7.0 cases).

1. Firebase console → **Firestore Database → Rules**: replace everything with the new
   `firestore.rules` from the repo, then **Publish**. Until then kudos are refused ("Couldn't give
   kudos…", the button goes back); 0.7.0 keeps working under both the old and the new rules.
2. The index for Delete account ("every kudos I gave": a collection-group query on `kudos.giver`):
   `firebase deploy --only firestore:indexes --project stoic-9a515` (ask the owner first), or the
   console: **Indexes → Single field → Add exemption**, collection ID `kudos`, field `giver`, collection
   group scope, Ascending. Without it Delete account stops at the kudos step (after leaving the
   groups and deleting the shared sessions; the account itself stays) and says it couldn't finish;
   trying again once the index exists carries on. A new phone also shows the user's own kudos as not
   given until then.
3. The privacy policy gained "Kudos"; it goes live with `firebase deploy --only hosting --project
   stoic-9a515` (ask the owner first).

Reads: a follower's refresh reads one more document per person followed who shares something (their
counts), and once a run the list of kudos the user gave. The background check (also while sharing,
not only in a group) reads the user's own counts (1 read) and only for a card whose count rose its new
kudos. Writes: 2 per kudos given or taken back.

## What Firebase stores

For an account (Authentication): the Google account's name, email address and profile photo link,
Google's ID for that account, Firebase's own user ID, and when it was created and last signed in.

For each session of a signed-in user (Firestore, from step 14): when it started and ended, its
focus time, its category and the phone's time zone offset, plus each day's total. Titles, notes,
journeys, goals, videos and photos stay on the phone.

For study groups (Firestore, from step 15a): each group's name, invite code, who made it and when,
its member count and (15b) its weekly goal with the user ID of who set it (shown by their current name; nothing once they leave); for each member, the name
they show in groups (their Profile name), the group's code, when they joined, this week's focus time
(with the week it belongs to), (15b) today's focus time (with the date), and while recording when
the session started and the last heartbeat (every 5 minutes; "focusing now" ends 10 minutes after
it; off in Settings → Privacy → "Show when I'm focusing"). Cheers and nudges (15b): type, sender (ID and name
in groups), receiver ID, the sender's day and the time; only the two of them can read one. Only
members can read a group and its members; anyone signed in who knows a code can see which group it
opens and that group's name. Each user's list of their groups is readable only by them. Step 16
adds only the week a group reached its goal (`goalReachedWeek`); notifications are made on the
phone from what it reads, and nothing about them is stored in Firebase. Leaving a
group deletes the member's line and the cheers and nudges they sent or got there; the last member
leaving deletes the group, its code and all its notes. Step 18: a member line with a private profile
holds `private: true` and only the name and week (no today, no "focusing now"); a group keeps the user
IDs in `createdBy` and `goalSetBy` after that member leaves or deletes their account (random IDs that
show no name). Delete account removes the member lines, notes, own list, synced days and the
Authentication account. Following (Tier 2 S1): a card per signed-in user who opened People, followed
someone or was followed (name in groups, Approve followers yes/no, the follow link's code; readable by
anyone signed in who knows the user ID or the code, never listable), each follow as `from`, `to`, state
(requested / following) and time (readable only by the two), and the numbers followers see (this week's
focus time with its Monday, the current streak with its last day, the total; readable by the owner and
accepted followers). Delete account removes every follow both ways, the numbers, the code and the card.
Shared sessions (Tier 2 S2, only after the user turns sharing on): the feed header (name, revision, card
IDs) and one card per shared session of the last 30 days (day, part of the day, title, category, focus
time, pauses, break minutes, 12 percentages; no time, note or picture), readable by the owner and accepted
followers. Turning sharing off and Delete account delete all of it; a session's switch or Discard deletes
its card. Kudos (Tier 2 S3): per kudos the giver's and the author's user IDs, the giver's name and the
time (readable by the author and the giver), and per author the count for each shared card (readable by
the author and accepted followers). A card leaving the feed takes its kudos and count with it; Delete
account also takes back every kudos the user gave.
Invite link pages (Hosting) have no cookies
or trackers; Hosting keeps the usual web request logs.

For crash reports, see the privacy policy's "Crash reports" section. In short:
- what crashed and where in the code;
- the time and the app version;
- the phone's model, Android version, memory and storage;
- whether the app was in the background;
- two random installation IDs.

Google keeps reports for 90 days.
