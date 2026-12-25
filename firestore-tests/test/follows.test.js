// Following (Tier 2 step S1's rules): people's cards, follow codes, follows and what followers see.
// Nobody can be searched for (cards and codes can't be listed); a new follower waits for approval
// unless the person turned "Approve followers" off; followers see only followStats.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import {
  accept,
  as,
  card,
  follow,
  followRef,
  followStats,
  makeCard,
  peek,
  rulesEnv,
  seed,
  updateCard,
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

/** Alice approves followers (the default), Bob doesn't, Carol and Mallory have cards too. */
async function cards() {
  await makeCard(as(env, 'alice'), 'alice', { name: 'Alice', code: 'AAAAA2' });
  await makeCard(as(env, 'bob'), 'bob', { name: 'Bob', code: 'BBBBB2', approve: false });
  await makeCard(as(env, 'carol'), 'carol', { name: 'Carol', code: 'CCCCC2' });
  await makeCard(as(env, 'mallory'), 'mallory', { name: 'Mallory', code: 'MMMMM2' });
}

const statsRef = (db, uid) => doc(db, 'followStats', uid);

describe('a card and its follow code', () => {
  it('can be made with its code in one batch', async () => {
    await assertSucceeds(makeCard(as(env, 'alice'), 'alice', { name: 'Alice', code: 'K7P2QM' }));
    const stored = await peek(env, async (db) => (await getDoc(doc(db, 'followCodes', 'K7P2QM'))).data());
    assert.deepEqual(stored, { uid: 'alice' });
  });

  it("can't be made without its code, or for someone else", async () => {
    await assertFails(setDoc(doc(as(env, 'alice'), 'users', 'alice'), card('Alice', 'K7P2QM')));
    const db = as(env, 'mallory');
    const batch = writeBatch(db);
    batch.set(doc(db, 'users', 'alice'), card('Alice', 'K7P2QM'));
    batch.set(doc(db, 'followCodes', 'K7P2QM'), { uid: 'alice' });
    await assertFails(batch.commit());
  });

  it("can't take a code that is already someone's, or point a code at someone else", async () => {
    await makeCard(as(env, 'alice'), 'alice', { name: 'Alice', code: 'K7P2QM' });
    await assertFails(makeCard(as(env, 'mallory'), 'mallory', { name: 'Mallory', code: 'K7P2QM' }));
    await assertFails(setDoc(doc(as(env, 'mallory'), 'followCodes', 'ZZZZZ2'), { uid: 'alice' }));
  });

  it('a code is made only together with its own new card, and holds only the uid', async () => {
    // Without the card (holding codes back for later): refused.
    await assertFails(setDoc(doc(as(env, 'mallory'), 'followCodes', 'ZZZZZ2'), { uid: 'mallory' }));
    // With an extra field: refused.
    const db = as(env, 'alice');
    const batch = writeBatch(db);
    batch.set(doc(db, 'users', 'alice'), card('Alice', 'K7P2QM'));
    batch.set(doc(db, 'followCodes', 'K7P2QM'), { uid: 'alice', name: 'Alice' });
    await assertFails(batch.commit());
  });

  it('keeps a valid name, a yes/no approve, a code of the invite-code alphabet and server time', async () => {
    const bad = [
      { ...card('', 'K7P2QM') },
      { ...card('x'.repeat(31), 'K7P2QM') },
      { ...card('Alice', 'K7P2QM'), approve: 'yes' },
      { ...card('Alice', 'K7P2QM'), updatedAt: new Date() },
      { ...card('Alice', 'K7P2QM'), email: 'a@example.com' },
    ];
    for (const data of bad) {
      const db = as(env, 'alice');
      const batch = writeBatch(db);
      batch.set(doc(db, 'users', 'alice'), data);
      batch.set(doc(db, 'followCodes', 'K7P2QM'), { uid: 'alice' });
      await assertFails(batch.commit());
    }
    const db = as(env, 'alice');
    const batch = writeBatch(db);
    batch.set(doc(db, 'users', 'alice'), card('Alice', 'K7P2Q0'));
    batch.set(doc(db, 'followCodes', 'K7P2Q0'), { uid: 'alice' });
    await assertFails(batch.commit());
  });

  it('changes its name and approve setting, never its code; only its owner', async () => {
    await cards();
    await assertSucceeds(updateCard(as(env, 'alice'), 'alice', { name: 'Ali', code: 'AAAAA2', approve: false }));
    await assertFails(updateCard(as(env, 'alice'), 'alice', { name: 'Ali', code: 'AAAAA3' }));
    await assertFails(updateCard(as(env, 'mallory'), 'alice', { name: 'Hacked', code: 'AAAAA2' }));
  });

  it('is read by anyone signed in who knows the ID or code, but never listed', async () => {
    await cards();
    await assertSucceeds(getDoc(doc(as(env, 'carol'), 'users', 'alice')));
    await assertSucceeds(getDoc(doc(as(env, 'carol'), 'followCodes', 'AAAAA2')));
    await assertFails(getDocs(collection(as(env, 'mallory'), 'users')));
    await assertFails(getDocs(collection(as(env, 'mallory'), 'followCodes')));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(), 'users', 'alice')));
  });

  it('goes with the account: its owner deletes card and code, nobody else', async () => {
    await cards();
    await assertFails(deleteDoc(doc(as(env, 'mallory'), 'users', 'alice')));
    await assertFails(deleteDoc(doc(as(env, 'mallory'), 'followCodes', 'AAAAA2')));
    await assertSucceeds(deleteDoc(doc(as(env, 'alice'), 'followCodes', 'AAAAA2')));
    await assertSucceeds(deleteDoc(doc(as(env, 'alice'), 'users', 'alice')));
  });
});

describe('following', () => {
  it('asks someone who approves followers, and follows someone who doesn\'t at once', async () => {
    await cards();
    assert.equal(await follow(as(env, 'carol'), 'carol', 'alice'), 'requested');
    assert.equal(await follow(as(env, 'carol'), 'carol', 'bob'), 'following');
  });

  it("can't skip the request, or ask when following is open", async () => {
    await cards();
    const db = as(env, 'carol');
    await assertFails(setDoc(followRef(db, 'carol', 'alice'), { from: 'carol', to: 'alice', state: 'following', at: serverTimestamp() }));
    await assertFails(setDoc(followRef(db, 'carol', 'bob'), { from: 'carol', to: 'bob', state: 'requested', at: serverTimestamp() }));
  });

  it('only for oneself, never oneself, with the right ID and server time', async () => {
    await cards();
    const db = as(env, 'mallory');
    await assertFails(setDoc(followRef(db, 'alice', 'bob'), { from: 'alice', to: 'bob', state: 'following', at: serverTimestamp() }));
    await assertFails(setDoc(followRef(db, 'mallory', 'mallory'), { from: 'mallory', to: 'mallory', state: 'requested', at: serverTimestamp() }));
    await assertFails(setDoc(doc(db, 'follows', 'mallory_carol'), { from: 'mallory', to: 'bob', state: 'following', at: serverTimestamp() }));
    await assertFails(setDoc(followRef(db, 'mallory', 'bob'), { from: 'mallory', to: 'bob', state: 'following', at: new Date() }));
    await assertFails(setDoc(followRef(db, 'mallory', 'bob'), { from: 'mallory', to: 'bob', state: 'following', at: serverTimestamp(), note: 'hi' }));
    // Its own ID, but signed as someone else.
    await assertFails(setDoc(followRef(db, 'mallory', 'bob'), { from: 'carol', to: 'bob', state: 'following', at: serverTimestamp() }));
  });

  it('never someone whose ID holds "_" (the follow ID splits there)', async () => {
    await cards();
    await makeCard(as(env, 'bob_x'), 'bob_x', { name: 'Bobx', code: 'XXXXX2', approve: false });
    await assertFails(setDoc(doc(as(env, 'carol'), 'follows', 'carol_bob_x'), { from: 'carol', to: 'bob_x', state: 'following', at: serverTimestamp() }));
  });

  it('needs both cards', async () => {
    await makeCard(as(env, 'alice'), 'alice', { name: 'Alice', code: 'AAAAA2', approve: false });
    // Dave has no card: he can't follow, and nobody can follow him.
    await assertFails(setDoc(followRef(as(env, 'dave'), 'dave', 'alice'), { from: 'dave', to: 'alice', state: 'following', at: serverTimestamp() }));
    await assertFails(setDoc(followRef(as(env, 'alice'), 'alice', 'dave'), { from: 'alice', to: 'dave', state: 'requested', at: serverTimestamp() }));
  });

  it("can't be written over: a second follow is an update, and only acceptance is", async () => {
    await cards();
    await follow(as(env, 'carol'), 'carol', 'bob');
    await assertFails(setDoc(followRef(as(env, 'carol'), 'carol', 'bob'), { from: 'carol', to: 'bob', state: 'following', at: serverTimestamp() }));
  });

  it('a request is accepted only by the person asked', async () => {
    await cards();
    await follow(as(env, 'carol'), 'carol', 'alice');
    await assertFails(accept(as(env, 'carol'), 'carol', 'alice'));
    await assertFails(accept(as(env, 'mallory'), 'carol', 'alice'));
    await assertSucceeds(accept(as(env, 'alice'), 'carol', 'alice'));
    const stored = await peek(env, async (db) => (await getDoc(followRef(db, 'carol', 'alice'))).data().state);
    assert.equal(stored, 'following');
  });

  it('accepting changes only the state (and its time)', async () => {
    await cards();
    await follow(as(env, 'carol'), 'carol', 'alice');
    await assertFails(updateDoc(followRef(as(env, 'alice'), 'carol', 'alice'), { state: 'following', at: serverTimestamp(), from: 'mallory' }));
    await assertFails(updateDoc(followRef(as(env, 'alice'), 'carol', 'alice'), { state: 'blocked', at: serverTimestamp() }));
    await assertFails(updateDoc(followRef(as(env, 'alice'), 'carol', 'alice'), { state: 'following', at: new Date() }));
    // Once: an accepted follow can't be accepted again (or its time moved).
    await assertSucceeds(accept(as(env, 'alice'), 'carol', 'alice'));
    await assertFails(accept(as(env, 'alice'), 'carol', 'alice'));
  });

  it('is ended by either person (unfollow, cancel, decline, remove), nobody else', async () => {
    await cards();
    await follow(as(env, 'carol'), 'carol', 'bob');
    await follow(as(env, 'carol'), 'carol', 'alice');
    await assertFails(deleteDoc(followRef(as(env, 'mallory'), 'carol', 'bob')));
    await assertSucceeds(deleteDoc(followRef(as(env, 'carol'), 'carol', 'bob'))); // unfollow
    await assertSucceeds(deleteDoc(followRef(as(env, 'alice'), 'carol', 'alice'))); // decline
    await follow(as(env, 'carol'), 'carol', 'bob');
    await assertSucceeds(deleteDoc(followRef(as(env, 'bob'), 'carol', 'bob'))); // remove a follower
  });

  it('is read and listed only by the two people', async () => {
    await cards();
    await follow(as(env, 'carol'), 'carol', 'alice');
    await assertSucceeds(getDoc(followRef(as(env, 'carol'), 'carol', 'alice')));
    await assertSucceeds(getDoc(followRef(as(env, 'alice'), 'carol', 'alice')));
    // Asking about a follow that doesn't exist yet tells nothing about anyone else.
    await assertSucceeds(getDoc(followRef(as(env, 'carol'), 'carol', 'bob')));
    await assertFails(getDoc(followRef(as(env, 'mallory'), 'carol', 'alice')));
    await assertSucceeds(getDocs(query(collection(as(env, 'alice'), 'follows'), where('to', '==', 'alice'))));
    await assertSucceeds(getDocs(query(collection(as(env, 'carol'), 'follows'), where('from', '==', 'carol'))));
    await assertFails(getDocs(query(collection(as(env, 'mallory'), 'follows'), where('to', '==', 'alice'))));
    await assertFails(getDocs(collection(as(env, 'mallory'), 'follows')));
  });
});

describe('what followers see', () => {
  it('its owner writes their numbers, with server time, inside the bounds', async () => {
    const db = as(env, 'alice');
    await assertSucceeds(setDoc(statsRef(db, 'alice'), followStats()));
    await assertFails(setDoc(statsRef(as(env, 'mallory'), 'alice'), followStats()));
    const bad = [
      { weekSeconds: 604801 },
      { weekSeconds: -1 },
      { weekSeconds: 3.5 },
      { streakDays: 36601 },
      { totalSeconds: 3162240001 },
      { totalSeconds: -1 },
      { totalSeconds: 10.5 },
      { weekStart: '20261221' },
      { weekStart: -1 },
      { weekStart: 100000101 },
      { streakDay: '20261226' },
      { updatedAt: new Date() },
      { sessions: 4 },
    ];
    for (const change of bad) await assertFails(setDoc(statsRef(db, 'alice'), followStats(change)));
  });

  it('is read by the owner and their followers, not by someone asking or anyone else', async () => {
    await cards();
    await setDoc(statsRef(as(env, 'alice'), 'alice'), followStats());
    await follow(as(env, 'carol'), 'carol', 'alice');
    await assertSucceeds(getDoc(statsRef(as(env, 'alice'), 'alice')));
    await assertFails(getDoc(statsRef(as(env, 'carol'), 'alice'))); // still a request
    await accept(as(env, 'alice'), 'carol', 'alice');
    await assertSucceeds(getDoc(statsRef(as(env, 'carol'), 'alice')));
    await assertFails(getDoc(statsRef(as(env, 'mallory'), 'alice')));
    await assertFails(getDocs(collection(as(env, 'carol'), 'followStats')));
    // Removed: no longer.
    await deleteDoc(followRef(as(env, 'alice'), 'carol', 'alice'));
    await assertFails(getDoc(statsRef(as(env, 'carol'), 'alice')));
  });

  it("is deleted only by its owner", async () => {
    await seed(env, (db) => setDoc(statsRef(db, 'alice'), { ...followStats(), updatedAt: new Date() }));
    await assertFails(deleteDoc(statsRef(as(env, 'mallory'), 'alice')));
    await assertSucceeds(deleteDoc(statsRef(as(env, 'alice'), 'alice')));
  });
});

describe('deleting an account', () => {
  it('ends every follow both ways, then the stats, the code and the card', async () => {
    await cards();
    await follow(as(env, 'carol'), 'carol', 'bob');
    await follow(as(env, 'bob'), 'bob', 'carol');
    await accept(as(env, 'carol'), 'bob', 'carol');
    await follow(as(env, 'carol'), 'carol', 'alice'); // a request still waiting
    await setDoc(statsRef(as(env, 'carol'), 'carol'), followStats());
    // What DeleteAccount does for Carol.
    const db = as(env, 'carol');
    const mine = [
      ...(await getDocs(query(collection(db, 'follows'), where('from', '==', 'carol')))).docs,
      ...(await getDocs(query(collection(db, 'follows'), where('to', '==', 'carol')))).docs,
    ];
    assert.equal(mine.length, 3);
    const batch = writeBatch(db);
    mine.forEach((d) => batch.delete(d.ref));
    batch.delete(statsRef(db, 'carol'));
    batch.delete(doc(db, 'followCodes', 'CCCCC2'));
    batch.delete(doc(db, 'users', 'carol'));
    await assertSucceeds(batch.commit());
    const left = await peek(env, async (d) => (await getDocs(collection(d, 'follows'))).size);
    assert.equal(left, 0);
  });
});
