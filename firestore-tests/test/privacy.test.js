// Privacy controls (Part C step 18's rules): a private profile, and deleting an account.
// A private line shares only the name and the week (no today, no "focusing now") and nobody can
// nudge its member; "Delete account" deletes every synced day and leaves every group before the
// Firebase account itself goes.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp,
  collection,
  deleteDoc,
  deleteField,
  doc,
  getDocs,
  increment,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
} from 'firebase/firestore';
import {
  DAY,
  HOUR,
  MINUTE,
  as,
  dayNumber,
  dayRef,
  emptyDay,
  joinGroup,
  leaveGroup,
  makeGroup,
  memberLine,
  note,
  noteId,
  noteRef,
  peek,
  rulesEnv,
  seed,
  session,
  thisMonday,
  today,
  withAdded,
} from './setup.js';

let env;
before(async () => {
  env = await rulesEnv();
});
after(async () => {
  await env.cleanup();
});
beforeEach(async () => {
  await env.clearFirestore();
  await makeGroup(as(env, 'alice'), 'alice', { gid: GID, code: CODE, me: 'Alice' });
  await joinGroup(as(env, 'bob'), 'bob', GID, CODE, 'Bob');
});

const GID = 'owls';
const CODE = 'K7P2QM';

function lineRef(db, uid, gid = GID) {
  return doc(db, 'groups', gid, 'members', uid);
}

/** A private member line as the app makes it when joining (newMember with a private profile). */
function privateLine(name, code) {
  const { todayDate, todaySeconds, ...rest } = memberLine(name, code);
  return { ...rest, private: true };
}

/** Joining with a private profile: [line] replaces the app's private line. */
function joinWith(uid, line, gid = GID) {
  const db = as(env, uid);
  const batch = writeBatch(db);
  batch.update(doc(db, 'groups', gid), { memberCount: increment(1) });
  batch.set(lineRef(db, uid, gid), line);
  batch.set(doc(db, 'users', uid, 'groups', gid), { joinedAt: serverTimestamp() });
  return batch.commit();
}

/** What GroupStatsPublisher sends with a private profile: today and "focusing now" taken away. */
function publishPrivate(uid, name, extra = {}) {
  return updateDoc(lineRef(as(env, uid), uid), {
    name,
    weekStart: thisMonday(),
    weekSeconds: 3600,
    updatedAt: serverTimestamp(),
    private: true,
    todayDate: deleteField(),
    todaySeconds: deleteField(),
    focusingSince: deleteField(),
    beatAt: deleteField(),
    ...extra,
  });
}

/** ... and without one: today back, the flag taken away. */
function publishOpen(uid, name, todaySeconds = 0) {
  return updateDoc(lineRef(as(env, uid), uid), {
    name,
    weekStart: thisMonday(),
    weekSeconds: 3600,
    todayDate: today(),
    todaySeconds,
    focusingSince: null,
    updatedAt: serverTimestamp(),
    private: deleteField(),
  });
}

describe('a private profile', () => {
  it('can join a group with only the name and week', async () => {
    await assertSucceeds(joinWith('carol', privateLine('Carol', CODE)));
  });

  it("can't join with today's time or a focusing mark on a private line", async () => {
    await assertFails(joinWith('carol', { ...privateLine('Carol', CODE), todayDate: today(), todaySeconds: 0 }));
    await assertFails(joinWith('carol', { ...privateLine('Carol', CODE), focusingSince: Timestamp.now(), beatAt: serverTimestamp() }));
  });

  it('is turned on the way the app does it, and off again', async () => {
    await assertSucceeds(publishPrivate('bob', 'Bob'));
    const line = await peek(env, (db) => getDocs(collection(db, 'groups', GID, 'members')));
    const bob = line.docs.find((d) => d.id === 'bob').data();
    assert.equal(bob.private, true);
    assert.equal('todaySeconds' in bob, false);
    await assertSucceeds(publishOpen('bob', 'Bob', 600));
  });

  it("can't keep today's time or focus while private", async () => {
    await assertFails(publishPrivate('bob', 'Bob', { todayDate: today(), todaySeconds: 600 }));
    await assertFails(publishPrivate('bob', 'Bob', { focusingSince: Timestamp.now(), beatAt: serverTimestamp() }));
    await assertSucceeds(publishPrivate('bob', 'Bob'));
    // Already private: adding today back without turning private off is refused too.
    await assertFails(updateDoc(lineRef(as(env, 'bob'), 'bob'), { todayDate: today(), todaySeconds: 60, updatedAt: serverTimestamp() }));
  });

  it('is a true/false flag, set only by its own member', async () => {
    await assertFails(publishPrivate('bob', 'Bob', { private: 'yes' }));
    await assertFails(updateDoc(lineRef(as(env, 'alice'), 'bob'), { private: true, updatedAt: serverTimestamp() }));
  });
});

describe('nudges and a private profile', () => {
  beforeEach(async () => {
    await joinWith('carol', privateLine('Carol', CODE));
  });

  function send(type, from, fromName, to) {
    return setDoc(noteRef(as(env, from), GID, noteId(type, from, to, today())), note(type, from, fromName, to));
  }

  it("nobody can nudge a private member, but cheers still go", async () => {
    await assertFails(send('nudge', 'bob', 'Bob', 'carol'));
    await assertSucceeds(send('cheer', 'bob', 'Bob', 'carol'));
  });

  it('a nudge goes again once the profile is open (and nothing today)', async () => {
    await assertSucceeds(publishOpen('carol', 'Carol', 0));
    await assertSucceeds(send('nudge', 'bob', 'Bob', 'carol'));
  });

  it('a private member can still nudge others', async () => {
    await assertSucceeds(publishOpen('bob', 'Bob', 0));
    await assertSucceeds(send('nudge', 'carol', 'Carol', 'bob'));
  });
});

describe('synced days', () => {
  const start = Date.UTC(2026, 11, 22, 4, 0); // Dec 22, 9:30 am in India
  const DAY_ID = String(dayNumber(start, 330));

  beforeEach(async () => {
    await seed(env, (db) => setDoc(dayRef(db, 'alice', DAY_ID), withAdded(emptyDay(), session(start, HOUR, 3600))));
  });

  it('only their owner deletes them', async () => {
    await assertFails(deleteDoc(dayRef(as(env, 'bob'), 'alice', DAY_ID)));
    await assertFails(deleteDoc(dayRef(env.unauthenticatedContext().firestore(), 'alice', DAY_ID)));
    await assertSucceeds(deleteDoc(dayRef(as(env, 'alice'), 'alice', DAY_ID)));
  });

  it("nobody lists someone else's days", async () => {
    await assertFails(getDocs(collection(as(env, 'bob'), 'stats', 'alice', 'days')));
    await assertSucceeds(getDocs(collection(as(env, 'alice'), 'stats', 'alice', 'days')));
  });
});

describe('deleting an account', () => {
  const ALONE = 'solo';

  beforeEach(async () => {
    const alice = as(env, 'alice');
    // Alice: in Night Owls with Bob and Carol, alone in a second group, with cheers both ways and two synced days.
    await joinGroup(as(env, 'carol'), 'carol', GID, CODE, 'Carol');
    await makeGroup(alice, 'alice', { gid: ALONE, code: 'ABCDEF', name: 'Just me', me: 'Alice' });
    await setDoc(noteRef(alice, GID, noteId('cheer', 'alice', 'bob', today())), note('cheer', 'alice', 'Alice', 'bob'));
    await setDoc(noteRef(as(env, 'bob'), GID, noteId('cheer', 'bob', 'alice', today())), note('cheer', 'bob', 'Bob', 'alice'));
    await setDoc(noteRef(as(env, 'bob'), GID, noteId('cheer', 'bob', 'carol', today())), note('cheer', 'bob', 'Bob', 'carol'));
    const first = Date.now() - 2 * DAY;
    await setDoc(dayRef(alice, 'alice', String(dayNumber(first, 330))), withAdded(emptyDay(), session(first, 30 * MINUTE, 1800)));
    const second = Date.now() - DAY;
    await setDoc(dayRef(alice, 'alice', String(dayNumber(second, 330))), withAdded(emptyDay(), session(second, 30 * MINUTE, 1800)));
  });

  it("the app's way leaves nothing of the account behind, and nothing else changes", async () => {
    const alice = as(env, 'alice');
    // DeleteAccount: every synced day, in one batch (FirestoreDayStore.deleteAll) ...
    const days = await assertSucceeds(getDocs(collection(alice, 'stats', 'alice', 'days')));
    assert.equal(days.size, 2);
    const batch = writeBatch(alice);
    days.docs.forEach((d) => batch.delete(d.ref));
    await assertSucceeds(batch.commit());
    // ... then every group on the user's list (FirestoreGroupRepository's leave), and the list again.
    const mine = await assertSucceeds(getDocs(collection(alice, 'users', 'alice', 'groups')));
    assert.equal(mine.size, 2);
    for (const group of mine.docs) await assertSucceeds(leaveGroup(alice, 'alice', group.id));
    assert.equal((await assertSucceeds(getDocs(collection(alice, 'users', 'alice', 'groups')))).size, 0);

    const left = await peek(env, async (db) => ({
      days: (await getDocs(collection(db, 'stats', 'alice', 'days'))).size,
      list: (await getDocs(collection(db, 'users', 'alice', 'groups'))).size,
      alone: (await getDocs(collection(db, 'groups'))).docs.map((d) => d.id),
      codes: (await getDocs(collection(db, 'inviteCodes'))).docs.map((d) => d.id),
      members: (await getDocs(collection(db, 'groups', GID, 'members'))).docs.map((d) => d.id).sort(),
      notes: (await getDocs(collection(db, 'groups', GID, 'notes'))).docs.map((d) => d.id),
      count: (await getDocs(collection(db, 'groups'))).docs.find((d) => d.id === GID).data().memberCount,
    }));
    assert.deepEqual(left, {
      days: 0,
      list: 0,
      alone: [GID], // the group she was alone in went with her
      codes: [CODE],
      members: ['bob', 'carol'],
      notes: [noteId('cheer', 'bob', 'carol', today())], // only the cheer that wasn't hers
      count: 2,
    });
  });
});
