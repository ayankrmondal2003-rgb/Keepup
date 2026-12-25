// Study groups: making, joining (with the invite code) and leaving (Part C step 15a's rules).
// Alice makes "Night Owls"; Bob and Carol join with its code; Mallory isn't in it.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  increment,
  serverTimestamp,
  setDoc,
  updateDoc,
  writeBatch,
} from 'firebase/firestore';
import {
  as,
  findByCode,
  joinGroup,
  leaveGroup,
  makeGroup,
  memberLine,
  peek,
  rulesEnv,
  seed,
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
});

const GID = 'owls';
const CODE = 'K7P2QM';

const alice = () => as(env, 'alice');
const bob = () => as(env, 'bob');
const carol = () => as(env, 'carol');
const mallory = () => as(env, 'mallory');

/** Alice's group with Alice in it, made the way the app makes it. */
async function aliceMakesOwls() {
  await makeGroup(alice(), 'alice', { gid: GID, code: CODE, me: 'Alice' });
}

/** A new-group batch with parts swapped out, for the refused variations. */
function newGroupBatch(db, uid, { gid = 'fresh', code = 'PRBQZ2', group = {}, codeDoc = {}, line = {}, skip = [] } = {}) {
  const batch = writeBatch(db);
  if (!skip.includes('group')) {
    batch.set(doc(db, 'groups', gid), {
      name: 'Probe',
      code,
      createdBy: uid,
      createdAt: serverTimestamp(),
      memberCount: 1,
      ...group,
    });
  }
  if (!skip.includes('code')) batch.set(doc(db, 'inviteCodes', code), { groupId: gid, name: 'Probe', ...codeDoc });
  if (!skip.includes('line')) batch.set(doc(db, 'groups', gid, 'members', uid), memberLine('Probe', code, line));
  if (!skip.includes('list')) batch.set(doc(db, 'users', uid, 'groups', gid), { joinedAt: serverTimestamp() });
  return batch.commit();
}

describe('making a group', () => {
  it("the app's batch is allowed, and the maker can read everything in it", async () => {
    await assertSucceeds(makeGroup(alice(), 'alice', { gid: GID, code: CODE, me: 'Alice' }));
    const group = await assertSucceeds(getDoc(doc(alice(), 'groups', GID)));
    assert.equal(group.data().memberCount, 1);
    await assertSucceeds(getDocs(collection(alice(), 'groups', GID, 'members')));
    await assertSucceeds(getDocs(collection(alice(), 'users', 'alice', 'groups')));
    await assertSucceeds(getDoc(doc(alice(), 'inviteCodes', CODE)));
  });

  it('needs to be signed in', async () => {
    await assertFails(newGroupBatch(env.unauthenticatedContext().firestore(), 'nobody'));
  });

  it('needs its invite code in the same batch', async () => {
    await assertFails(newGroupBatch(alice(), 'alice', { skip: ['code'] }));
  });

  it("needs the maker's member line and list entry in the same batch", async () => {
    await assertFails(newGroupBatch(alice(), 'alice', { skip: ['line'] }));
    await assertFails(newGroupBatch(alice(), 'alice', { skip: ['list'] }));
  });

  it('starts with exactly one member', async () => {
    await assertFails(newGroupBatch(alice(), 'alice', { group: { memberCount: 2 } }));
    await assertFails(newGroupBatch(alice(), 'alice', { group: { memberCount: 0 } }));
  });

  it('is made by the person sending it, at server time', async () => {
    await assertFails(newGroupBatch(alice(), 'alice', { group: { createdBy: 'bob' } }));
    await assertFails(newGroupBatch(alice(), 'alice', { group: { createdAt: new Date() } }));
  });

  it('has a name of 1 to 30 characters and no other fields', async () => {
    await assertFails(newGroupBatch(alice(), 'alice', { group: { name: '' }, codeDoc: { name: '' } }));
    const long = 'x'.repeat(31);
    await assertFails(newGroupBatch(alice(), 'alice', { group: { name: long }, codeDoc: { name: long } }));
    await assertFails(newGroupBatch(alice(), 'alice', { group: { weeklyGoalHours: 10 } }));
    await assertSucceeds(newGroupBatch(alice(), 'alice', { group: { name: 'x'.repeat(30) }, codeDoc: { name: 'x'.repeat(30) } }));
  });

  it("the invite code carries the group's own name", async () => {
    await assertFails(newGroupBatch(alice(), 'alice', { codeDoc: { name: 'Something else' } }));
  });

  it('a code is 6 characters without I, O, 0 or 1', async () => {
    for (const bad of ['PRBQZ', 'PRBQZ22', 'prbqz2', 'PRBQZ1', 'PRBQZO', 'PRBQZI', 'PRB-Z2']) {
      await assertFails(newGroupBatch(alice(), 'alice', { code: bad }));
    }
  });

  it("can't take a code another group already has", async () => {
    await aliceMakesOwls();
    await assertFails(newGroupBatch(mallory(), 'mallory', { code: CODE }));
    const still = await findByCode(bob(), CODE);
    assert.equal(still.groupId, GID);
  });

  it("can't make a second code for an existing group", async () => {
    await aliceMakesOwls();
    await assertFails(setDoc(doc(alice(), 'inviteCodes', 'PRBQZ3'), { groupId: GID, name: 'Night Owls' }));
    await assertFails(setDoc(doc(mallory(), 'inviteCodes', 'PRBQZ3'), { groupId: GID, name: 'Night Owls' }));
  });

  it("can't put the maker's line or list entry in someone else's name", async () => {
    const db = mallory();
    const batch = writeBatch(db);
    batch.set(doc(db, 'groups', 'fresh'), {
      name: 'Probe', code: 'PRBQZ2', createdBy: 'mallory', createdAt: serverTimestamp(), memberCount: 1,
    });
    batch.set(doc(db, 'inviteCodes', 'PRBQZ2'), { groupId: 'fresh', name: 'Probe' });
    batch.set(doc(db, 'groups', 'fresh', 'members', 'alice'), memberLine('Alice', 'PRBQZ2'));
    batch.set(doc(db, 'users', 'alice', 'groups', 'fresh'), { joinedAt: serverTimestamp() });
    await assertFails(batch.commit());
  });
});

describe('looking up a code', () => {
  beforeEach(aliceMakesOwls);

  it('anyone signed in can look up a code they know', async () => {
    const found = await assertSucceeds(findByCode(bob(), CODE));
    assert.deepEqual(found, { groupId: GID, name: 'Night Owls' });
  });

  it('looking up a code nobody has just finds nothing', async () => {
    assert.equal(await assertSucceeds(findByCode(bob(), 'ZZZZZZ')), null);
  });

  it('nobody signed out can look one up', async () => {
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'inviteCodes', CODE)));
  });

  it('nobody can list the codes or the groups', async () => {
    await assertFails(getDocs(collection(mallory(), 'inviteCodes')));
    await assertFails(getDocs(collection(alice(), 'inviteCodes')));
    await assertFails(getDocs(collection(mallory(), 'groups')));
    await assertFails(getDocs(collection(alice(), 'groups')));
  });

  it("nobody can change or delete a code while its group exists", async () => {
    await assertFails(setDoc(doc(mallory(), 'inviteCodes', CODE), { groupId: 'elsewhere', name: 'Mine' }));
    await assertFails(setDoc(doc(alice(), 'inviteCodes', CODE), { groupId: GID, name: 'Renamed' }));
    await assertFails(deleteDoc(doc(mallory(), 'inviteCodes', CODE)));
    await assertFails(deleteDoc(doc(alice(), 'inviteCodes', CODE)));
  });
});

describe('joining with the code', () => {
  beforeEach(aliceMakesOwls);

  it("the app's batch is allowed: one more member, Bob's line and his list entry", async () => {
    const found = await findByCode(bob(), CODE);
    await assertSucceeds(joinGroup(bob(), 'bob', found.groupId, CODE, 'Bob'));
    const group = await assertSucceeds(getDoc(doc(bob(), 'groups', GID)));
    assert.equal(group.data().memberCount, 2);
    const lines = await assertSucceeds(getDocs(collection(alice(), 'groups', GID, 'members')));
    assert.deepEqual(lines.docs.map((d) => d.id).sort(), ['alice', 'bob']);
  });

  it('a third friend joins too', async () => {
    await joinGroup(bob(), 'bob', GID, CODE, 'Bob');
    await assertSucceeds(joinGroup(carol(), 'carol', GID, CODE, 'Carol'));
    assert.equal((await getDoc(doc(alice(), 'groups', GID))).data().memberCount, 3);
  });

  it('nobody outside the group reads it, its members or the lists of its members', async () => {
    await assertFails(getDoc(doc(mallory(), 'groups', GID)));
    await assertFails(getDocs(collection(mallory(), 'groups', GID, 'members')));
    await assertFails(getDoc(doc(mallory(), 'groups', GID, 'members', 'alice')));
    await assertFails(getDocs(collection(mallory(), 'users', 'alice', 'groups')));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'groups', GID)));
  });

  it("needs the group's code on the new line (knowing the group's ID isn't enough)", async () => {
    const db = mallory();
    const batch = writeBatch(db);
    batch.update(doc(db, 'groups', GID), { memberCount: increment(1) });
    batch.set(doc(db, 'groups', GID, 'members', 'mallory'), memberLine('Mallory', 'AAAAAA'));
    batch.set(doc(db, 'users', 'mallory', 'groups', GID), { joinedAt: serverTimestamp() });
    await assertFails(batch.commit());
  });

  it('needs the count raised by exactly one', async () => {
    const db = bob();
    const lineAndList = (count) => {
      const batch = writeBatch(db);
      if (count !== null) batch.update(doc(db, 'groups', GID), { memberCount: increment(count) });
      batch.set(doc(db, 'groups', GID, 'members', 'bob'), memberLine('Bob', CODE));
      batch.set(doc(db, 'users', 'bob', 'groups', GID), { joinedAt: serverTimestamp() });
      return batch.commit();
    };
    await assertFails(lineAndList(null));
    await assertFails(lineAndList(2));
    await assertFails(lineAndList(0));
  });

  it('needs the list entry in the same batch', async () => {
    const db = bob();
    const batch = writeBatch(db);
    batch.update(doc(db, 'groups', GID), { memberCount: increment(1) });
    batch.set(doc(db, 'groups', GID, 'members', 'bob'), memberLine('Bob', CODE));
    await assertFails(batch.commit());
  });

  it('only adds yourself, never someone else', async () => {
    const db = bob();
    const batch = writeBatch(db);
    batch.update(doc(db, 'groups', GID), { memberCount: increment(1) });
    batch.set(doc(db, 'groups', GID, 'members', 'carol'), memberLine('Carol', CODE));
    batch.set(doc(db, 'users', 'carol', 'groups', GID), { joinedAt: serverTimestamp() });
    await assertFails(batch.commit());
  });

  it("a member can't join again", async () => {
    await assertFails(joinGroup(alice(), 'alice', GID, CODE, 'Alice'));
  });

  it('a group holds at most 50 members', async () => {
    await seed(env, (db) => updateDoc(doc(db, 'groups', GID), { memberCount: 49 }));
    await assertSucceeds(joinGroup(bob(), 'bob', GID, CODE, 'Bob'));
    await assertFails(joinGroup(carol(), 'carol', GID, CODE, 'Carol'));
  });

  it("a group that was just deleted can't be joined", async () => {
    await leaveGroup(alice(), 'alice', GID);
    await assertFails(joinGroup(bob(), 'bob', GID, CODE, 'Bob'));
  });

  it("the new line's join time is server time", async () => {
    const db = bob();
    const batch = writeBatch(db);
    batch.update(doc(db, 'groups', GID), { memberCount: increment(1) });
    batch.set(doc(db, 'groups', GID, 'members', 'bob'), memberLine('Bob', CODE, { joinedAt: new Date() }));
    batch.set(doc(db, 'users', 'bob', 'groups', GID), { joinedAt: serverTimestamp() });
    await assertFails(batch.commit());
  });

  it("a list entry can't name a group you aren't joining", async () => {
    await assertFails(setDoc(doc(mallory(), 'users', 'mallory', 'groups', GID), { joinedAt: serverTimestamp() }));
  });
});

describe('the group document', () => {
  beforeEach(async () => {
    await aliceMakesOwls();
    await joinGroup(bob(), 'bob', GID, CODE, 'Bob');
  });

  it("members can't rename it or change its code, maker or count", async () => {
    await assertFails(updateDoc(doc(bob(), 'groups', GID), { name: 'Renamed' }));
    await assertFails(updateDoc(doc(alice(), 'groups', GID), { name: 'Renamed' }));
    await assertFails(updateDoc(doc(alice(), 'groups', GID), { code: 'PRBQZ2' }));
    await assertFails(updateDoc(doc(bob(), 'groups', GID), { createdBy: 'bob' }));
    await assertFails(updateDoc(doc(alice(), 'groups', GID), { memberCount: increment(1) }));
    await assertFails(updateDoc(doc(bob(), 'groups', GID), { memberCount: increment(-1) }));
  });

  it("nobody deletes it while it has members", async () => {
    await assertFails(deleteDoc(doc(alice(), 'groups', GID)));
    await assertFails(deleteDoc(doc(mallory(), 'groups', GID)));
  });
});

describe('leaving', () => {
  beforeEach(async () => {
    await aliceMakesOwls();
    await joinGroup(bob(), 'bob', GID, CODE, 'Bob');
  });

  it("the app's leave is allowed: one member fewer, and Bob can't read the group any more", async () => {
    await assertSucceeds(leaveGroup(bob(), 'bob', GID));
    assert.equal((await getDoc(doc(alice(), 'groups', GID))).data().memberCount, 1);
    await assertFails(getDoc(doc(bob(), 'groups', GID)));
    const mine = await getDocs(collection(bob(), 'users', 'bob', 'groups'));
    assert.equal(mine.size, 0);
  });

  it('the maker can leave a group others are still in', async () => {
    await assertSucceeds(leaveGroup(alice(), 'alice', GID));
    const group = await getDoc(doc(bob(), 'groups', GID));
    assert.equal(group.data().memberCount, 1);
  });

  it('the last member leaving deletes the group and its code', async () => {
    await leaveGroup(bob(), 'bob', GID);
    await assertSucceeds(leaveGroup(alice(), 'alice', GID));
    assert.equal(await findByCode(carol(), CODE), null);
    const left = await peek(env, (db) => getDoc(doc(db, 'groups', GID)));
    assert.equal(left.exists(), false);
  });

  it('the line, the list entry and the count only go together', async () => {
    await assertFails(deleteDoc(doc(bob(), 'groups', GID, 'members', 'bob')));
    await assertFails(deleteDoc(doc(bob(), 'users', 'bob', 'groups', GID)));
    const db = bob();
    const noCount = writeBatch(db);
    noCount.delete(doc(db, 'groups', GID, 'members', 'bob'));
    noCount.delete(doc(db, 'users', 'bob', 'groups', GID));
    await assertFails(noCount.commit());
    const countAndLine = writeBatch(db);
    countAndLine.update(doc(db, 'groups', GID), { memberCount: increment(-1) });
    countAndLine.delete(doc(db, 'groups', GID, 'members', 'bob'));
    await assertFails(countAndLine.commit());
  });

  it("nobody can remove someone else (no kicking, no deleting their list)", async () => {
    const db = alice();
    const batch = writeBatch(db);
    batch.update(doc(db, 'groups', GID), { memberCount: increment(-1) });
    batch.delete(doc(db, 'groups', GID, 'members', 'bob'));
    batch.delete(doc(db, 'users', 'bob', 'groups', GID));
    await assertFails(batch.commit());
    await assertFails(deleteDoc(doc(mallory(), 'users', 'bob', 'groups', GID)));
  });

  it("the last member can't delete the group and keep its code", async () => {
    await leaveGroup(bob(), 'bob', GID);
    const db = alice();
    const batch = writeBatch(db);
    batch.delete(doc(db, 'groups', GID));
    batch.delete(doc(db, 'groups', GID, 'members', 'alice'));
    batch.delete(doc(db, 'users', 'alice', 'groups', GID));
    await assertFails(batch.commit());
  });

  it("someone who left can join again with the code", async () => {
    await leaveGroup(bob(), 'bob', GID);
    await assertSucceeds(joinGroup(bob(), 'bob', GID, CODE, 'Bob'));
  });
});

describe('everything else', () => {
  it('no other collections or documents can be read or written', async () => {
    // users/{uid} is a person's card since S1 (follows.test.js): readable, but only well-formed with its code.
    await assertFails(setDoc(doc(alice(), 'users', 'alice'), { name: 'Alice' }));
    await assertFails(getDocs(collection(alice(), 'users')));
    await assertFails(setDoc(doc(alice(), 'stats', 'alice'), { total: 1 }));
    await assertFails(setDoc(doc(alice(), 'anything', 'else'), { x: 1 }));
    await assertFails(getDocs(collection(alice(), 'stats')));
  });
});
