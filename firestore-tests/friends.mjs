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
//   node friends.mjs leave Leo                     Leo leaves
//   node friends.mjs show                          every group: members, times, notes
//
// Every write goes through the real firestore.rules (loaded into the emulator on each run) and
// has the app's own shape (the helpers in test/setup.js), so this also exercises the rules.
// A friend's user ID is "friend-<name>"; the app's user is the member whose ID isn't.

import { readFileSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { Timestamp, collection, doc, getDoc, getDocs, serverTimestamp, setDoc, setLogLevel, updateDoc } from 'firebase/firestore';
import { joinGroup, leaveGroup, makeGroup, note, noteId, noteRef, thisMonday, today } from './test/setup.js';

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
            console.log(`  ${d.name} (${m.id}): week ${Math.round(d.weekSeconds / 60)} min, today ${Math.round((d.todaySeconds ?? 0) / 60)} min${focusing}`);
          }
          for (const n of (await getDocs(collection(db, 'groups', g.id, 'notes'))).docs) {
            console.log(`  note ${n.id}`);
          }
        }
      });
      break;
    }
    default:
      console.log('commands: make, join, time, focus, stop, cheer, nudge, goal, leave, show (see the top of friends.mjs)');
  }
}

/** A made-up friend: user ID "friend-<name>", signed in on the emulator. */
function friend(name) {
  if (!name) throw new Error('which friend?');
  const uid = `friend-${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`;
  return { uid, db: env.authenticatedContext(uid, { name }).firestore() };
}

/** The friend's group (the latest they joined) and its member lines. */
async function myGroup(db, uid) {
  const mine = await getDocs(collection(db, 'users', uid, 'groups'));
  if (mine.empty) throw new Error(`${uid} isn't in a group`);
  const latest = mine.docs.sort((a, b) => b.data().joinedAt.toMillis() - a.data().joinedAt.toMillis())[0];
  const members = (await getDocs(collection(db, 'groups', latest.id, 'members'))).docs;
  return { gid: latest.id, members };
}

/** What GroupStatsPublisher writes, for a friend: their line in their group. */
async function publish(name, changes) {
  const { db, uid } = friend(name);
  const { gid, members } = await myGroup(db, uid);
  const mine = members.find((m) => m.id === uid).data();
  const line = {
    name,
    weekStart: thisMonday(),
    weekSeconds: mine.weekSeconds,
    todayDate: today(),
    todaySeconds: mine.todayDate === today() ? mine.todaySeconds : 0,
    focusingSince: mine.focusingSince ?? null,
    updatedAt: serverTimestamp(),
    ...changes,
  };
  if (line.focusingSince) line.beatAt = serverTimestamp();
  await updateDoc(doc(db, 'groups', gid, 'members', uid), line);
}
