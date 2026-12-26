# Firestore rules tests (Part C step 17)

`firestore.rules` decides who may read and write what in Stoic's Cloud Firestore database. The tests
in `firestore-tests/` run those rules on the **Firestore emulator** on this PC: made-up people (Alice,
Bob, Carol and Mallory, who tries to cheat or snoop) send the app's own writes and many bad ones,
and each test says whether the rules must allow or refuse it. Nothing touches the real database.

Development only: the two npm packages (`@firebase/rules-unit-testing` 6.0.0 and `firebase` 13.5.1)
live in `firestore-tests/node_modules/` and never go into the app.

## Running the tests

Once, after cloning (needs Node.js 24.12 or newer):

```powershell
cd "C:\Project Folder\Stoic\firestore-tests"
npm ci
```

Every time (the emulator needs Java 21 or newer; Android Studio's own Java is fine):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
cd "C:\Project Folder\Stoic\firestore-tests"
npm test
```

`npm test` starts the emulator, runs every `test/*.test.js` file and stops it again. The end of the
output should say `ℹ fail 0` (26 Dec 2026: 170 tests since Tier 2 S2, about 30 seconds). The first run downloads the
emulator (about 60 MB, into Firebase's own cache).

**Run them whenever `firestore.rules` changes, before pasting the rules into the Firebase console**
(Firestore Database → Rules → Publish). The rules are still published by hand: `firebase.json`
leaves them out on purpose.

## What is tested

| File | What it covers |
| --- | --- |
| `test/days.test.js` | Synced sessions (`stats/{uid}/days/{day}`): adding one session, removing one, changing a category; the day is the start day in the session's time zone; no overlaps, ≤ 24 h, ≤ 200 sessions, nothing before 2024 or in the future; only the owner reads, writes or deletes (step 18: only "Delete account" deletes). |
| `test/groups.test.js` | Making a group (with its invite code, the maker's line and list entry in one batch), looking a code up, joining with it, the 50-member limit, leaving, the last member deleting the group and its code; nobody reads a group they aren't in, lists groups or codes, kicks someone or joins without the code. |
| `test/members.test.js` | Member lines: each member writes only their own name, week and today totals, "focusing now" and its heartbeat (server time only). |
| `test/goals.test.js` | The weekly goal (any member, 0–500 h, signed with their own user ID) and its "reached" mark. |
| `test/notes.test.js` | Cheers and nudges: one of each a day per pair, signed with the sender's ID and name, nudges only to someone with under a minute today, private to sender and receiver, closed by either, gone when someone leaves. |
| `test/follows.test.js` | Tier 2 S1: a card and its follow code are made together and can't take another person's code; cards hold only name / approve / a valid code / server time, are read but never listed, and keep their code; a follow is a request when the card approves followers and following at once otherwise (never skipping the request), signed by its own ID and the server time, needs both cards, can't be overwritten; only the person asked accepts and changes nothing else; either of the two ends it; only the two read or list it; the numbers are bounded, readable by the owner and accepted followers only (not a pending request, not after removal); "Delete account" the app's way leaves nothing of that person. |
| `test/feeds.test.js` | Tier 2 S2: the app's publish, edit and removal (one transaction: header + cards) are allowed; a card needs the header listing it at its revision; every header change raises the revision; a card holds no clock time, note or anything else, and its values stay in bounds (part of the day, texts 1–40, focus 1 min–24 h, a 12-bar chart of 0–100); nobody writes someone else's feed; at most 300 cards; the owner and accepted followers read the header and the cards by ID, a pending request, a stranger, nobody signed in or a removed follower read nothing; feeds can't be listed; the owner deletes everything, a follower nothing. |
| `test/kudos.test.js` | Tier 2 S3: an accepted follower's kudos and the card's count go up together and down together (one batch); one per person per card; a request, a stranger, nobody signed in or the author give none, nor a removed follower, nor on a card that isn't on the feed; the count never moves alone, by two, on two cards or for someone else; the count document holds only `cards` and `last`; a kudos holds the giver's card name, the server time and nothing else, and is never edited; only the author lists who gave, a giver reads their own, the counts are read by the author and accepted followers; the collection-group query finds only one's own kudos; a giver who unfollowed or was removed can still take kudos back; the author clears a card's kudos and count, and only takes counts away. **0.7.0 phones:** their share, edit, hide and sharing-off writes still pass and keep every count, their readers still read, nobody can put counts in the header, and kudos 0.7.0 leaves behind on deleted cards can still be taken back and cleared. |
| `test/privacy.test.js` | Step 18: a private line holds only the name and week (no today, no "focusing now", with them it's refused), turned on and off the app's way, a true/false flag only its member sets; nobody nudges a private member, cheers still go, a private member can nudge others; only the owner deletes synced days; "Delete account" the app's way (leave each group, then delete the days) leaves nothing of that person behind while the others' groups and notes stay. |
| `test/setup.js` | Helpers that write exactly what the Android app writes (`FirestoreGroupRepository`, `DayDocumentMapper`). |

The tests were also checked against **weakened copies of the rules** (24 Dec 2026): 27 copies, each
with one check taken out (the overlap check, the 50-member limit, the code needed to join, the
sender's name on a cheer, …). 25 copies made at least one test fail, so those checks are really
tested. The other two remove a check that other rules back up, so nothing can get through without
it: `!exists(group)` when a new invite code is made (a group's code can never change, and a code is
only made or deleted together with its group), and `isOwner(uid)` when a member line is made (only
the person themselves can add the group to their list, and the count only rises with the sender's
own line). Step 18 added 4 more weakened copies (anyone may delete a day; a private line keeps today;
`private` not a true/false; a nudge ignores a private profile): each made 1–2 tests fail. Tier 2 S1
(26 Dec 2026): 38 copies, each without one line of the Following rules. The first run left 17 uncaught;
8 of them were real gaps in the tests (a code made without its card or with an extra field, a follow
signed with someone else's `from`, a user ID holding "_", accepting twice, a bad `weekStart` or
`totalSeconds`), now tested, so 29 are caught. The other 9 are backed up by other checks: the three
`hasAll` lines (a missing field fails where the next line reads it), the card's and the code's
pattern (a card's code must be its code document's ID), the code's owner and "no card yet" (the
card's own checks and its fixed code), `to is string` (the follow ID is built from it), and the
target's card (its `approve` is read for the state). Tier 2 S2 (26 Dec 2026): 26 copies of the Feed
rules (each without one `&&` line, or with one `allow` made `true`); the first run left 6 uncaught, 4 of
them real gaps (a revision that isn't a number or is 0, a 13-bar chart, a bar below 0), now tested, so 24
are caught. The other 2 are the `hasAll` lines (a missing field fails where the next line reads it).
Tier 2 S3 (26 Dec 2026): 33 copies of the kudos rules; 30 caught after 2 tests were added for gaps the
first run showed. The 3 left are backed up: the kudos `hasAll` line (a missing field fails on the next
lines), the count document's detail line (`last` and `cards` are read by the next checks), and `!exists`
before the +1 (the count can only rise by one with a kudos that is new, and a second one by the same
person would need an update, which is never allowed). The tests found **no holes** in the rules. To try a weakened copy yourself, save a changed copy of the rules somewhere outside the repo and run
`$env:RULES_FILE = "C:\path\to\copy.rules"` before `npm test` (remove it afterwards with
`Remove-Item Env:RULES_FILE`).

## What the rules can't check

These are known and accepted for now (they need Cloud Functions, which the Spark plan doesn't have,
or App Check, planned for later):

- **Week and today totals are what the phone says.** A modified app could claim more focus time
  (up to 7 days a week, 24 hours a day); the rules can't add up the synced sessions.
- **"Reached its goal"** can be marked early by a modified app (it only sends a notification).
- **A nudge** checks the receiver's own published "today", so it depends on their phone publishing.
- **Anyone with an invite code can join** (that is the design: the code is the key). Codes can't
  be listed or guessed in practice (32⁶ ≈ 1 billion).
- **Names** (groups and members) are 1–30 characters; the rules don't filter what they say, and two
  members may use the same name.
- **"One cheer a day"** is one per day number, and three day numbers are "today" somewhere on
  Earth at once, so a modified app could send up to three cheers to the same person in a day.

## Trying the app with made-up friends

The rules tests use made-up people; this does the same with the real app, so you can see a friend
join your group, appear as "focusing now", and cheer or nudge you. It uses the **Android 9 emulator**
(`stoic_api28`), never the F62, so your account and data are untouched. Debug builds only.

1. Start the Firebase emulators (Auth + Firestore) and leave the window open (Java as above):

   ```powershell
   cd "C:\Project Folder\Stoic\firestore-tests"
   npm run emulators
   ```

   Then, from a second terminal in the same folder, load the rules: the Firestore emulator starts
   by allowing everything, and every `friends.mjs` command loads `firestore.rules` into it.

   ```powershell
   node friends.mjs show
   ```

2. Start the Android emulator and install the debug build (see CLAUDE.md, Part B step 11, for the
   emulator command; `adb -s emulator-5580 install -r app\build\outputs\apk\debug\app-debug.apk`),
   then point Stoic at the Firebase emulators and sign in as a made-up person (one word: adb splits
   a name at its spaces):

   ```powershell
   adb -s emulator-5580 shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode on
   adb -s emulator-5580 shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode signin --es name Sam
   ```

   `mode on` refuses while a real account is signed in. Stoic's log says "using the Firebase
   emulators at 10.0.2.2", Settings → Account shows Sam (sam@example.com), and every group, cheer and
   synced session goes to the emulators. To see notifications without waiting 15 minutes, put Stoic
   in the background and run the real check now:
   `adb -s emulator-5580 shell am start -n com.ayan.keepup/.debug.AlertsProbeActivity --es mode check`.

3. Play friends from a second terminal (`firestore-tests/friends.mjs` lists every command):

   ```powershell
   node friends.mjs join K7P2QM Maya Leo   # the code from Ranks → Invite
   node friends.mjs focus Maya
   node friends.mjs cheer Maya
   node friends.mjs nudge Leo
   node friends.mjs make Priya "Exam Crew"  # prints a link to join from Stoic
   node friends.mjs private Leo on          # step 18: Leo shares only name + week
   node friends.mjs show
   node friends.mjs days                    # who still has synced days / a group list
   node friends.mjs newweek Priya           # step 19: Priya's phone has started next week
   node friends.mjs card Maya               # S1: Maya's card (approves followers) + her follow link
   node friends.mjs card Leo open           # S1: anyone can follow Leo at once
   node friends.mjs follow Maya             # S1: Maya asks to follow you (People shows the request)
   node friends.mjs accept Maya             # S1: Maya accepts your request to follow her
   node friends.mjs numbers Maya 380 5 84   # S1: what Maya's followers see (380 min, 5-day streak, 84 h)
   node friends.mjs follows                 # S1: every card, follow and set of numbers
   node friends.mjs share Maya 3            # S2: Maya shares 3 made-up sessions (today, yesterday, …)
   node friends.mjs unshare Maya 1          # S2: Maya keeps her newest one back (no number: sharing off)
   node friends.mjs feeds                   # S2: every feed's revision and cards (no times)
   node friends.mjs kudos Maya [n]          # S3: Maya gives kudos on the app user's newest (or n-th) shared card
   node friends.mjs unkudos Maya [n]        # S3: ... and takes it back
   node friends.mjs tally                   # S3: every feed's counts and who gave kudos (IDs only)
   ```

   **Sunday wrap on the emulator** (step 19): only on the Android emulator, never on a real phone,
   move the clock to Sunday evening: `adb -s emulator-5580 root`, then `adb -s emulator-5580 shell
   settings put global auto_time 0` and `adb -s emulator-5580 shell date 122718052026.00` (MMDDhhmmYYYY.ss;
   Sunday 27 Dec 2026, 6:05 pm). WorkManager counts its delay in elapsed time, so moving the clock
   doesn't start the job; run the real job now with `adb -s emulator-5580 shell am start -n
   com.ayan.keepup/.debug.AlertsProbeActivity --es mode wrap` (logcat `KeepupWrap` and
   `KeepupAlertsProbe`: what it did, the next run, the saved weeks by group ID). `--es mode wrapreset`
   forgets that the wrap was announced and opened, so the notification and the Progress card come
   again. Friends' writes use the PC's clock (still that week), so `time` changes their week and
   `newweek` plays a friend whose Monday has begun: the saved wrap must keep their old total. Don't
   record sessions with the clock moved: the server refuses sessions that end in its future. Put
   `auto_time` back to 1 afterwards (or shut the emulator down: it starts with the PC's time).

   **Delete account on the emulator** (step 18): on the emulators Google's account sheet is skipped
   (the Android emulator has no Google account); the signed-in made-up person confirms themselves. To
   see the "different Google account" message, make the next pick someone else first:
   `adb -s emulator-5580 shell am start -n com.ayan.keepup/.debug.EmulatorSwitchActivity --es mode
   confirmas --es name Zoe`. After a delete, `node friends.mjs days` should list no synced days or
   group list for that person, and the Auth emulator no account for them.

   **Emulator quirk** (firebase-tools' Firestore emulator, seen 24 Dec 2026): when a listener loses
   access to a group (leaving it) or an app process is killed with listeners open (`adb install -r`),
   the emulator keeps that listen stream registered, and later writes to documents it watched are
   applied but answered with an error ("Stream is already completed" / "call already cancelled" in
   `firestore-debug.log`). Firestore then retries and the rules refuse the retry (Stoic logs "leave:
   already left" and carries on; a join may say it failed although it worked). Restart the emulators
   after reinstalling the app, and don't reinstall in the middle of a check.

4. Back to the real project: `--es mode off` (signs Sam out first, then Stoic stops; `--es mode
   status` should then say "emulators off, signed in: nobody"). Closing the emulators window
   (Ctrl+C) throws everything away: nothing is saved between runs. If a Java process still holds
   port 8080 afterwards, end it in Task Manager.
