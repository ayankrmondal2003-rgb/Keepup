// The group's weekly goal (Part C step 15b) and its "reached" mark (step 16): fields of groups/{gid}.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteField, doc, getDoc, increment, updateDoc } from 'firebase/firestore';
import { DAY, HOUR, as, dayNumber, joinGroup, makeGroup, rulesEnv, thisMonday } from './setup.js';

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

function group(uid) {
  return doc(as(env, uid), 'groups', GID);
}

/** FirestoreGroupRepository.setGoal: hours, the setter's user ID, and the old "reached" mark goes. */
function setGoal(uid, hours, by = uid) {
  return updateDoc(group(uid), { weeklyGoalHours: hours, goalSetBy: by, goalReachedWeek: deleteField() });
}

/** FirestoreGroupRepository.markGoalReached: the week's Monday as yyyymmdd. */
function markReached(uid, monday) {
  return updateDoc(group(uid), { goalReachedWeek: monday });
}

describe('the weekly goal', () => {
  it('any member sets it, signed with their own user ID', async () => {
    await assertSucceeds(setGoal('bob', 60));
    const data = (await getDoc(group('alice'))).data();
    assert.equal(data.weeklyGoalHours, 60);
    assert.equal(data.goalSetBy, 'bob');
    await assertSucceeds(setGoal('alice', 40));
  });

  it('0 removes it; at most 500 hours, whole hours only', async () => {
    await assertSucceeds(setGoal('bob', 0));
    await assertSucceeds(setGoal('bob', 500));
    await assertFails(setGoal('bob', 501));
    await assertFails(setGoal('bob', -1));
    await assertFails(setGoal('bob', 2.5));
    await assertFails(setGoal('bob', '10'));
  });

  it("can't be signed as someone else or with a name", async () => {
    await assertFails(setGoal('bob', 20, 'alice'));
    await assertFails(setGoal('bob', 20, 'Bob'));
    await assertFails(updateDoc(group('bob'), { weeklyGoalHours: 20 }));
  });

  it("can't come with other changes", async () => {
    await assertFails(updateDoc(group('bob'), { weeklyGoalHours: 20, goalSetBy: 'bob', name: 'Renamed' }));
    await assertFails(updateDoc(group('bob'), { weeklyGoalHours: 20, goalSetBy: 'bob', memberCount: increment(1) }));
  });

  it("nobody outside the group sets it", async () => {
    await assertFails(setGoal('mallory', 20));
  });
});

describe('the "reached" mark', () => {
  beforeEach(async () => {
    await setGoal('alice', 40);
  });

  it("any member marks this week's Monday once the group has a goal", async () => {
    await assertSucceeds(markReached('bob', thisMonday()));
    await assertSucceeds(markReached('alice', thisMonday()));
  });

  it('a new goal takes the mark away, and may not bring one', async () => {
    await markReached('bob', thisMonday());
    await assertSucceeds(setGoal('alice', 50));
    assert.equal('goalReachedWeek' in (await getDoc(group('alice'))).data(), false);
    await assertFails(updateDoc(group('alice'), { weeklyGoalHours: 30, goalSetBy: 'alice', goalReachedWeek: thisMonday() }));
  });

  it('a group without a goal is never marked', async () => {
    await setGoal('alice', 0);
    await assertFails(markReached('bob', thisMonday()));
  });

  it('marks a Monday from the last 7½ days up to tomorrow somewhere on Earth', async () => {
    const earliest = dayNumber(Date.now() - 180 * HOUR);
    const latest = dayNumber(Date.now() + 14 * HOUR);
    await assertSucceeds(markReached('bob', earliest));
    await assertSucceeds(markReached('bob', latest));
    await assertFails(markReached('bob', dayNumber(Date.now() - 180 * HOUR - DAY)));
    await assertFails(markReached('bob', dayNumber(Date.now() + 14 * HOUR + DAY)));
    await assertFails(markReached('bob', thisMonday() + 10000)); // next year
    await assertFails(markReached('bob', dayNumber(Date.now() - 21 * DAY))); // three weeks ago
  });

  it('is a number, set on its own, by a member', async () => {
    await assertFails(markReached('bob', String(thisMonday())));
    await assertFails(updateDoc(group('bob'), { goalReachedWeek: thisMonday(), name: 'Renamed' }));
    await assertFails(markReached('mallory', thisMonday()));
  });
});
