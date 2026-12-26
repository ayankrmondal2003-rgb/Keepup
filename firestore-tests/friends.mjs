// Made-up friends for trying the app against the Firebase emulators (Part C step 17).
//
// Start the emulators first (npm run emulators), point a debug build at them
// (EmulatorSwitchActivity, see docs/rules-tests.md), then play friends from a second terminal:
//
//   node friends.mjs make Maya "Night Owls"        Maya makes a group: prints its code and invite link
//   node friends.mjs join K7P2QM Maya Leo          friends join a group with its code
//   node friends.mjs time Maya 90 20               Maya's week (90 min) and today (20 min)
//   node friends.mjs focus Maya [minutes ago]      Maya is "focusing now" (lasts 10 minutes, like the app)
//   node friends.mjs stop Maya                     ... and stops
//   node friends.mjs cheer Maya [name]             Maya cheers someone (default: the app's user)
//   node friends.mjs nudge Leo [name]              Leo nudges someone with nothing today
//   node friends.mjs goal Maya 20                  Maya sets the group's weekly goal (hours)
//   node friends.mjs private Maya [on|off]         Maya keeps a private profile (step 18): only name + week
//   node friends.mjs newweek Priya                 Priya's phone has started next week (step 19's Sunday wrap):
//                                                  her line says next Monday with 0 min, as after Monday midnight
//   node friends.mjs leave Leo                     Leo leaves
//   node friends.mjs show                          every group: members, times, notes
//   node friends.mjs days                          whose synced days and group lists exist (step 18's delete)
//
// Following (Tier 2 S1); "the app's user" is the card whose ID isn't a friend's:
//   node friends.mjs card Maya [open]              Maya's card and follow code (open = she doesn't approve followers)
//   node friends.mjs follow Maya [name]            Maya follows (or asks to follow) the app's user, or [name]
//   node friends.mjs accept Maya [name]            Maya accepts the app's user's (or [name]'s) request
//   node friends.mjs unfollow Maya [name]          Maya unfollows / takes her request back
//   node friends.mjs remove Maya [name]            Maya removes a follower (or declines a request)
//   node friends.mjs numbers Maya 380 5 84         what Maya's followers see: 380 min this week, 5-day streak, 84 h
//   node friends.mjs follows                       every card, follow and set of numbers (no names of real people)
//
// The feed (Tier 2 S2):
//   node friends.mjs share Maya 3 [daysAgo]        Maya shares 3 made-up sessions (the newest [daysAgo] days ago)
//   node friends.mjs unshare Maya [1]              Maya keeps her newest card back (or with no number turns sharing off)
//   node friends.mjs feeds                         every feed: header revision, cards (day, part, title), no times
//
// Kudos (Tier 2 S3); the card is the app user's newest shared one unless [n] picks the n-th newest:
//   node friends.mjs kudos Maya [n]                Maya gives the app's user kudos (the rules check she follows them)
//   node friends.mjs unkudos Maya [n]              Maya takes her kudos back
//   node friends.mjs tally                         every feed's kudos counts and who gave them (IDs only)
//
// Every write goes through the real firestore.rules (loaded into the emulator on each run) and
// has the app's own shape (the helpers in test/setup.js), so this also exercises the rules.
// A friend's user ID is "friend-<name>"; the app's user is the member whose ID isn't.

import { readFileSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Timestamp, collection, collectionGroup, deleteDoc, deleteField, doc, getDoc, getDocs, serverTimestamp, setDoc, setLogLevel, updateDoc } from 'firebase/firestore';
import { DAY, accept, cardId, dayNumber, follow, followRef, followStats, giveKudos, joinGroup, leaveGroup, makeCard, makeGroup, note, noteId, noteRef, publishFeed, takeBackKudos, tallyRef, thisMonday, today } from './test/setup.js';

const PROJECT = 'stoic-9a515'; // the app's project ID (the emulators never touch the real one)
const CODE_LETTERS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

setLogLevel('error');
const env = await initializeTestEnvironment({
  projectId: PROJECT,
  firestore: {
    host: '127.0.0.1',
    port: 8080,
    rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8'),
  },
});

const [command, ...args] = process.argv.slice(2);
try {
  await run(command, args);
} catch (e) {
  console.error(`refused or failed: ${e.code ?? ''} ${e.message}`);
  process.exitCode = 1;
} finally {
  await env.cleanup();
}

async function run(command, args) {
  switch (command) {
    case 'make': {
      const [name, groupName = `${name}'s group`] = args;
      const { db, uid } = friend(name);
      const gid = `g${Date.now().toString(36)}`;
      const code = Array.from({ length: 6 }, () => CODE_LETTERS[Math.floor(Math.random() * CODE_LETTERS.length)]).join('');
      await makeGroup(db, uid, { gid, code, name: groupName, me: name });
      console.log(`${name} made "${groupName}": code ${code}, link https://stoic-9a515.web.app/join/${code}`);
      break;
    }
    case 'join': {
      const [code, ...names] = args;
      for (const name of names) {
        const { db, uid } = friend(name);
        const found = await getDoc(doc(db, 'inviteCodes', code.toUpperCase()));
        if (!found.exists()) throw new Error(`no group has the code ${code}`);
        await joinGroup(db, uid, found.data().groupId, code.toUpperCase(), name);
        console.log(`${name} joined "${found.data().name}"`);
      }
      break;
    }
    case 'time': {
      const [name, weekMinutes = '0', todayMinutes = '0'] = args;
      await publish(name, { weekSeconds: Number(weekMinutes) * 60, todaySeconds: Number(todayMinutes) * 60 });
      console.log(`${name}: ${weekMinutes} min this week, ${todayMinutes} min today`);
      break;
    }
    case 'focus': {
      const [name, minutesAgo = '0'] = args;
      await publish(name, { focusingSince: Timestamp.fromMillis(Date.now() - Number(minutesAgo) * 60_000) });
      console.log(`${name} is focusing now (shown for 10 minutes without another heartbeat)`);
      break;
    }
    case 'stop': {
      await publish(args[0], { focusingSince: null });
      console.log(`${args[0]} stopped focusing`);
      break;
    }
    case 'newweek': {
      // What a friend's phone sends once next week has begun; the app's saved wrap must keep her old total.
      const next = Number(new Date(Date.parse(`${String(thisMonday()).replace(/(\d{4})(\d{2})(\d{2})/, '$1-$2-$3')}T00:00:00Z`) + 7 * 86_400_000)
        .toISOString().slice(0, 10).replaceAll('-', ''));
      await publish(args[0], { weekStart: next, weekSeconds: 0, todayDate: next, todaySeconds: 0 });
      console.log(`${args[0]}'s line now shows the week of ${next} with 0 min`);
      break;
    }
    case 'private': {
      const [name, onOff = 'on'] = args;
      if (onOff === 'off') {
        await publish(name, { private: deleteField() });
      } else {
        // What the app sends when the switch goes on: today and "focusing now" taken away.
        const gone = deleteField();
        await publish(name, { private: true, todayDate: gone, todaySeconds: gone, focusingSince: gone, beatAt: gone });
      }
      console.log(`${name}'s profile is ${onOff === 'off' ? 'open again' : 'private: only the name and week are shared'}`);
      break;
    }
    case 'cheer':
    case 'nudge': {
      const [name, toName] = args;
      const { db, uid } = friend(name);
      const { gid, members } = await myGroup(db, uid);
      const to = toName
        ? members.find((m) => m.data().name.toLowerCase() === toName.toLowerCase())
        : members.find((m) => !m.id.startsWith('friend-'));
      if (!to) throw new Error(`nobody called ${toName ?? '(the app user)'} in the group`);
      const day = today();
      await setDoc(noteRef(db, gid, noteId(command, uid, to.id, day)), note(command, uid, name, to.id, day));
      console.log(`${name} sent a ${command} to ${to.data().name}`);
      break;
    }
    case 'goal': {
      const [name, hours] = args;
      const { db, uid } = friend(name);
      const { gid } = await myGroup(db, uid);
      await updateDoc(doc(db, 'groups', gid), { weeklyGoalHours: Number(hours), goalSetBy: uid });
      console.log(`${name} set the goal to ${hours} h`);
      break;
    }
    case 'leave': {
      const { db, uid } = friend(args[0]);
      const { gid } = await myGroup(db, uid);
      await leaveGroup(db, uid, gid);
      console.log(`${args[0]} left`);
      break;
    }
    case 'show': {
      await env.withSecurityRulesDisabled(async (context) => {
        const db = context.firestore();
        const groups = await getDocs(collection(db, 'groups'));
        if (groups.empty) console.log('no groups');
        for (const g of groups.docs) {
          const { name, code, memberCount, weeklyGoalHours = 0 } = g.data();
          console.log(`"${name}" (${g.id}) code ${code}, ${memberCount} members, goal ${weeklyGoalHours} h`);
          for (const m of (await getDocs(collection(db, 'groups', g.id, 'members'))).docs) {
            const d = m.data();
            const focusing = d.focusingSince ? `, focusing since ${d.focusingSince.toDate().toLocaleTimeString()}` : '';
            const today = d.private ? 'private profile' : `today ${Math.round((d.todaySeconds ?? 0) / 60)} min`;
            console.log(`  ${d.name} (${m.id}): week ${Math.round(d.weekSeconds / 60)} min, ${today}${focusing}`);
          }
          for (const n of (await getDocs(collection(db, 'groups', g.id, 'notes'))).docs) {
            console.log(`  note ${n.id}`);
          }
        }
      });
      break;
    }
    case 'days': {
      // Counts only (no session details): what "Delete account" must leave at zero.
      await env.withSecurityRulesDisabled(async (context) => {
        const db = context.firestore();
        const count = (docs, owner) => docs.reduce((by, d) => by.set(owner(d), (by.get(owner(d)) ?? 0) + 1), new Map());
        const days = count((await getDocs(collectionGroup(db, 'days'))).docs, (d) => d.ref.parent.parent.id);
        // "groups" is also the top-level collection: only the ones under users/{uid} are lists.
        const lists = count((await getDocs(collectionGroup(db, 'groups'))).docs.filter((d) => d.ref.parent.parent), (d) => d.ref.parent.parent.id);
        if (days.size === 0 && lists.size === 0) console.log('no synced days, no group lists');
        for (const [uid, n] of days) console.log(`${uid}: ${n} synced days`);
        for (const [uid, n] of lists) console.log(`${uid}: in ${n} groups (own list)`);
      });
      break;
    }
    case 'card': {
      const [name, open] = args;
      const { db, uid } = friend(name);
      const code = Array.from({ length: 6 }, () => CODE_LETTERS[Math.floor(Math.random() * CODE_LETTERS.length)]).join('');
      await makeCard(db, uid, { name, code, approve: open !== 'open' });
      console.log(`${name}'s card: ${open === 'open' ? 'anyone can follow' : 'approves followers'}, link https://stoic-9a515.web.app/follow/${code}`);
      break;
    }
    case 'follow': {
      const [name, toName] = args;
      const { db, uid } = friend(name);
      const to = await personId(toName);
      const state = await follow(db, uid, to);
      console.log(`${name} → ${toName ?? 'the app user'}: ${state}`);
      break;
    }
    case 'accept': {
      const [name, fromName] = args;
      const { db, uid } = friend(name);
      await accept(db, await personId(fromName), uid);
      console.log(`${name} accepted ${fromName ?? 'the app user'}`);
      break;
    }
    case 'unfollow':
    case 'remove': {
      const [name, otherName] = args;
      const { db, uid } = friend(name);
      const other = await personId(otherName);
      await deleteDoc(command === 'unfollow' ? followRef(db, uid, other) : followRef(db, other, uid));
      console.log(`${name} ${command === 'unfollow' ? 'unfollowed' : 'removed'} ${otherName ?? 'the app user'}`);
      break;
    }
    case 'numbers': {
      const [name, weekMinutes = '0', streak = '0', totalHours = '0'] = args;
      const { db, uid } = friend(name);
      await setDoc(doc(db, 'followStats', uid), followStats({
        weekSeconds: Number(weekMinutes) * 60, streakDays: Number(streak), totalSeconds: Number(totalHours) * 3600,
      }));
      console.log(`${name}'s followers see ${weekMinutes} min this week, a ${streak}-day streak, ${totalHours} h in all`);
      break;
    }
    case 'follows': {
      await env.withSecurityRulesDisabled(async (context) => {
        const db = context.firestore();
        for (const c of (await getDocs(collection(db, 'users'))).docs) {
          const { name, approve, code } = c.data();
          console.log(`card ${c.id}: ${name}, ${approve ? 'approves followers' : 'open'}, code ${code}`);
        }
        for (const f of (await getDocs(collection(db, 'follows'))).docs) console.log(`follow ${f.id}: ${f.data().state}`);
        for (const n of (await getDocs(collection(db, 'followStats'))).docs) {
          const d = n.data();
          console.log(`numbers ${n.id}: week ${Math.round(d.weekSeconds / 60)} min (of ${d.weekStart}), streak ${d.streakDays} (to ${d.streakDay}), total ${Math.round(d.totalSeconds / 3600)} h`);
        }
      });
      break;
    }
    case 'share': {
      const [name, count = '1', daysAgo = '0'] = args;
      const { db, uid } = friend(name);
      const parts = ['morning', 'afternoon', 'evening', 'night', 'latenight'];
      const titles = { morning: 'Morning Study', afternoon: 'Afternoon Reading', evening: 'Evening Deep Work', night: 'Night Study', latenight: 'Late Night Study' };
      const header = (await getDoc(doc(db, 'feeds', uid))).data();
      const start = Object.keys(header?.cards ?? {}).length;
      for (let i = 0; i < Number(count); i++) {
        const part = parts[(start + i) % parts.length];
        const id = cardId(`${uid.length}${start + i}${Date.now() % 100000}`.slice(-16));
        await publishFeed(db, uid, name, {
          write: [id],
          cardOverrides: {
            day: dayNumber(Date.now() - (Number(daysAgo) + i) * DAY, 330),
            part,
            title: titles[part],
            category: part === 'afternoon' ? 'Reading' : 'Study',
            focusSeconds: 1800 + 600 * ((start + i) % 5),
            pauses: (start + i) % 3,
            breakMinutes: 5 * ((start + i) % 2),
          },
        });
      }
      console.log(`${name} shared ${count} sessions`);
      break;
    }
    case 'unshare': {
      const [name, n] = args;
      const { db, uid } = friend(name);
      const header = (await getDoc(doc(db, 'feeds', uid))).data();
      const ids = Object.entries(header?.cards ?? {}).sort((a, b) => b[1] - a[1]).map(([id]) => id);
      if (n) {
        await publishFeed(db, uid, name, { remove: ids.slice(0, Number(n)) });
        console.log(`${name} kept ${Math.min(Number(n), ids.length)} sessions back`);
      } else {
        for (const id of ids) await deleteDoc(doc(db, 'feeds', uid, 'cards', id));
        await deleteDoc(doc(db, 'feeds', uid));
        console.log(`${name} turned sharing off`);
      }
      break;
    }
    case 'feeds': {
      await env.withSecurityRulesDisabled(async (context) => {
        const db = context.firestore();
        for (const f of (await getDocs(collection(db, 'feeds'))).docs) {
          const d = f.data();
          console.log(`feed ${f.id}: rev ${d.rev}, ${Object.keys(d.cards).length} cards`);
          for (const c of (await getDocs(collection(db, 'feeds', f.id, 'cards'))).docs) {
            const x = c.data();
            console.log(`  ${c.id}: rev ${x.rev}, ${x.day} ${x.part}, ${x.title}, ${Math.round(x.focusSeconds / 60)} min, keys ${Object.keys(x).sort().join(',')}`);
          }
        }
      });
      break;
    }
    case 'kudos':
    case 'unkudos': {
      const [name, n = '1'] = args;
      const { db, uid } = friend(name);
      const author = await personId();
      const header = (await getDoc(doc(db, 'feeds', author))).data();
      const ids = Object.entries(header?.cards ?? {}).sort((a, b) => b[1] - a[1]).map(([id]) => id);
      const card = ids[Number(n) - 1];
      if (!card) throw new Error(`the app's user has no card ${n}`);
      if (command === 'kudos') await giveKudos(db, uid, author, card, name);
      else await takeBackKudos(db, uid, author, card);
      console.log(`${name} ${command === 'kudos' ? 'gave kudos on' : 'took kudos back from'} card ${card}`);
      break;
    }
    case 'tally': {
      await env.withSecurityRulesDisabled(async (context) => {
        const db = context.firestore();
        for (const f of (await getDocs(collection(db, 'feeds'))).docs) {
          const t = (await getDoc(tallyRef(db, f.id))).data();
          console.log(`feed ${f.id}: header cards ${Object.keys(f.data().cards).length}, counts ${JSON.stringify(t?.cards ?? {})}`);
        }
        for (const k of (await getDocs(collectionGroup(db, 'kudos'))).docs) {
          const d = k.data();
          console.log(`  kudos ${k.ref.parent.parent.id} from ${d.giver} to ${d.author}, name ${d.name}`);
        }
        // Counts left in tallies whose header is gone (0.7.0 turning sharing off).
        for (const t of (await getDocs(collectionGroup(db, 'tally'))).docs) {
          const owner = t.ref.parent.parent.id;
          if (!(await getDoc(doc(db, 'feeds', owner))).exists()) console.log(`tally of ${owner} without a header: ${JSON.stringify(t.data().cards)}`);
        }
      });
      break;
    }
    default:
      console.log('commands: make, join, time, focus, stop, cheer, nudge, goal, private, leave, show, days, card, follow, accept, unfollow, remove, numbers, follows, share, unshare, feeds, kudos, unkudos, tally (see the top of friends.mjs)');
  }
}

/** A made-up friend: user ID "friend-<name>", signed in on the emulator. */
function friend(name) {
  if (!name) throw new Error('which friend?');
  const uid = `friend-${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
  return { uid, db: env.authenticatedContext(uid, { name }).firestore() };
}

/** A friend's user ID, or with no name the app's user (the card whose ID isn't a friend's). */
async function personId(name) {
  if (name) return friend(name).uid;
  let id;
  await env.withSecurityRulesDisabled(async (context) => {
    id = (await getDocs(collection(context.firestore(), 'users'))).docs.map((d) => d.id).find((d) => !d.startsWith('friend-'));
  });
  if (!id) throw new Error("the app's user has no card yet (open Stoic signed in)");
  return id;
}

/** The friend's group (the latest they joined) and its member lines. */
async function myGroup(db, uid) {
  const mine = await getDocs(collection(db, 'users', uid, 'groups'));
  if (mine.empty) throw new Error(`${uid} isn't in a group`);
  const latest = mine.docs.sort((a, b) => b.data().joinedAt.toMillis() - a.data().joinedAt.toMillis())[0];
  const members = (await getDocs(collection(db, 'groups', latest.id, 'members'))).docs;
  return { gid: latest.id, members };
}

/**
 * What GroupStatsPublisher writes, for a friend: their line in their group. A private line (step 18)
 * keeps only the name and week, unless [changes] turns private on or off.
 */
async function publish(name, changes) {
  const { db, uid } = friend(name);
  const { gid, members } = await myGroup(db, uid);
  const mine = members.find((m) => m.id === uid).data();
  const staysPrivate = mine.private === true && !('private' in changes);
  const line = { name, weekStart: thisMonday(), weekSeconds: mine.weekSeconds, updatedAt: serverTimestamp() };
  if (!staysPrivate) {
    line.todayDate = today();
    line.todaySeconds = mine.todayDate === today() ? mine.todaySeconds : 0;
    line.focusingSince = mine.focusingSince ?? null;
  }
  Object.assign(line, changes);
  if (staysPrivate) for (const key of ['todayDate', 'todaySeconds', 'focusingSince']) delete line[key];
  if (line.focusingSince instanceof Timestamp) line.beatAt = serverTimestamp();
  await updateDoc(doc(db, 'groups', gid, 'members', uid), line);
}
