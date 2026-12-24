// Member lines: groups/{gid}/members/{uid} (Part C steps 15a and 15b's rules).
// Each member writes only their own line: name, this week's and today's focus time, and while
// recording when they started plus a heartbeat at server time.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { Timestamp, deleteField, doc, getDoc, serverTimestamp, setDoc, updateDoc } from 'firebase/firestore';
import { MINUTE, as, joinGroup, leaveGroup, makeGroup, memberLine, rulesEnv, thisMonday, today } from './setup.js';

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

function lineRef(db, uid) {
  return doc(db, 'groups', GID, 'members', uid);
}

/**
 * What GroupStatsPublisher sends (FirestoreGroupRepository.publish): name, week, today and
 * "focusing since", with a heartbeat at server time only while focusing.
 */
function publish(uid, { name = 'Bob', weekSeconds = 3600, todaySeconds = 600, focusingSince = null } = {}, extra = {}) {
  const line = {
    name,
    weekStart: thisMonday(),
    weekSeconds,
    todayDate: today(),
    todaySeconds,
    focusingSince,
    updatedAt: serverTimestamp(),
    ...extra,
  };
  if (focusingSince !== null && !('beatAt' in extra)) line.beatAt = serverTimestamp();
  return updateDoc(lineRef(as(env, uid), uid), line);
}

/** Bob changes only [fields] (plus updatedAt at server time, as every write does). */
function bobChanges(fields) {
  return updateDoc(lineRef(as(env, 'bob'), 'bob'), { ...fields, updatedAt: serverTimestamp() });
}

describe('my own line', () => {
  it("the app's update is allowed: name, this week and today", async () => {
    await assertSucceeds(publish('bob'));
    const line = await getDoc(lineRef(as(env, 'alice'), 'bob'));
    assert.equal(line.data().weekSeconds, 3600);
  });

  it('focusing now: when the session started, with a heartbeat at server time', async () => {
    await assertSucceeds(publish('bob', { focusingSince: Timestamp.fromMillis(Date.now() - 5 * MINUTE) }));
    const line = await getDoc(lineRef(as(env, 'alice'), 'bob'));
    assert.ok(line.data().beatAt instanceof Timestamp);
  });

  it('stopping: focusingSince goes back to null', async () => {
    await publish('bob', { focusingSince: Timestamp.now() });
    await assertSucceeds(publish('bob', { focusingSince: null }));
  });

  it("a heartbeat from the phone's own clock is refused", async () => {
    await assertFails(publish('bob', { focusingSince: Timestamp.now() }, { beatAt: Timestamp.now() }));
    await assertFails(bobChanges({ beatAt: Timestamp.fromMillis(Date.now() + 60 * MINUTE) }));
  });

  it('focusing can start at most 10 minutes from now', async () => {
    await assertSucceeds(publish('bob', { focusingSince: Timestamp.fromMillis(Date.now() + 5 * MINUTE) }));
    await assertFails(publish('bob', { focusingSince: Timestamp.fromMillis(Date.now() + 24 * 60 * MINUTE) }));
    await assertFails(publish('bob', { focusingSince: 'yes' }));
  });

  it('a week holds at most 7 days and a day at most 24 hours, never less than nothing', async () => {
    await assertSucceeds(publish('bob', { weekSeconds: 604800, todaySeconds: 86400 }));
    await assertFails(publish('bob', { weekSeconds: 604801 }));
    await assertFails(publish('bob', { todaySeconds: 86401 }));
    await assertFails(publish('bob', { weekSeconds: -1 }));
    await assertFails(publish('bob', { todaySeconds: -1 }));
  });

  it('numbers are whole numbers and days are yyyymmdd numbers', async () => {
    await assertFails(publish('bob', { weekSeconds: 1.5 }));
    await assertFails(bobChanges({ weekStart: String(thisMonday()) }));
    await assertFails(bobChanges({ todayDate: 100000000 }));
    await assertFails(bobChanges({ todayDate: -1 }));
  });

  it('a name has 1 to 30 characters', async () => {
    await assertSucceeds(publish('bob', { name: 'x'.repeat(30) }));
    await assertFails(publish('bob', { name: '' }));
    await assertFails(publish('bob', { name: 'x'.repeat(31) }));
    await assertFails(publish('bob', { name: 42 }));
    await assertFails(bobChanges({ name: deleteField() }));
  });

  it('every write stamps server time', async () => {
    await assertFails(updateDoc(lineRef(as(env, 'bob'), 'bob'), { weekSeconds: 60 }));
    await assertFails(updateDoc(lineRef(as(env, 'bob'), 'bob'), { weekSeconds: 60, updatedAt: Timestamp.now() }));
  });

  it("the code and the join time never change", async () => {
    await assertFails(bobChanges({ code: 'AAAAAA' }));
    await assertFails(bobChanges({ joinedAt: serverTimestamp() }));
  });

  it('no other fields', async () => {
    await assertFails(bobChanges({ streak: 3 }));
    await assertFails(bobChanges({ email: 'bob@example.com' }));
  });
});

describe("someone else's line", () => {
  it('nobody writes it, not even another member', async () => {
    await assertFails(updateDoc(lineRef(as(env, 'bob'), 'alice'), { weekSeconds: 0, updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(lineRef(as(env, 'mallory'), 'alice'), { weekSeconds: 0, updatedAt: serverTimestamp() }));
    await assertFails(setDoc(lineRef(as(env, 'bob'), 'mallory'), memberLine('Mallory', CODE)));
  });

  it("after leaving, a line can't be written back without joining again", async () => {
    await leaveGroup(as(env, 'bob'), 'bob', GID);
    await assertFails(setDoc(lineRef(as(env, 'bob'), 'bob'), memberLine('Bob', CODE)));
    await assertFails(getDoc(lineRef(as(env, 'bob'), 'alice')));
  });
});
