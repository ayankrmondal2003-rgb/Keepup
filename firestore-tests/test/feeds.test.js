// The feed (Tier 2 step S2's rules): the sessions a person shares with their followers. Only the
// owner writes; only the owner and accepted followers read; a card is written together with the
// header that lists it, and holds no clock time and no note.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection,
  deleteDoc,
  doc,
  documentId,
  getDoc,
  getDocs,
  query,
  setDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import { accept, as, cardId, feedCard, follow, makeCard, peek, publishFeed, rulesEnv } from './setup.js';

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

/** Alice shares; Bob follows her (accepted); Carol only asked; Mallory is a stranger. */
async function people() {
  await makeCard(as(env, 'alice'), 'alice', { name: 'Alice', code: 'AAAAA2' });
  await makeCard(as(env, 'bob'), 'bob', { name: 'Bob', code: 'BBBBB2' });
  await makeCard(as(env, 'carol'), 'carol', { name: 'Carol', code: 'CCCCC2' });
  await makeCard(as(env, 'mallory'), 'mallory', { name: 'Mallory', code: 'MMMMM2' });
  await follow(as(env, 'bob'), 'bob', 'alice');
  await accept(as(env, 'alice'), 'bob', 'alice');
  await follow(as(env, 'carol'), 'carol', 'alice');
}

const header = (db, uid) => doc(db, 'feeds', uid);
const cardRef = (db, uid, id) => doc(db, 'feeds', uid, 'cards', id);

describe('publishing', () => {
  it("the app's own publish, edit and removal are allowed", async () => {
    const alice = as(env, 'alice');
    await assertSucceeds(publishFeed(alice, 'alice', 'Alice', { write: [cardId(1), cardId(2)] }));
    await assertSucceeds(publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)], cardOverrides: { title: 'Chapter 7' } }));
    await assertSucceeds(publishFeed(alice, 'alice', 'Alice', { remove: [cardId(2)] }));
    const stored = await peek(env, async (db) => (await getDoc(header(db, 'alice'))).data());
    assert.deepEqual(stored, { name: 'Alice', rev: 3, cards: { [cardId(1)]: 2 } });
  });

  it('a card needs the header listing it at its revision', async () => {
    const alice = as(env, 'alice');
    await assertFails(setDoc(cardRef(alice, 'alice', cardId(1)), feedCard(1)));
    await publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)] });
    // The header says rev 1: a card claiming another revision, or one it doesn't list, is refused.
    await assertFails(setDoc(cardRef(alice, 'alice', cardId(1)), feedCard(2)));
    await assertFails(setDoc(cardRef(alice, 'alice', cardId(3)), feedCard(1)));
  });

  it('every header change raises the revision', async () => {
    const alice = as(env, 'alice');
    await publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)] });
    await assertFails(setDoc(header(alice, 'alice'), { name: 'Alice B', rev: 1, cards: { [cardId(1)]: 1 } }));
    await assertSucceeds(setDoc(header(alice, 'alice'), { name: 'Alice B', rev: 2, cards: { [cardId(1)]: 1 } }));
  });

  it('a card holds no clock time, no note and nothing else', async () => {
    const alice = as(env, 'alice');
    for (const extra of [{ start: Date.now() }, { endedAt: Date.now() }, { note: 'Finished the worksheet' }, { photo: 'x' }]) {
      await assertFails(publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)], cardOverrides: extra }));
    }
  });

  it('card values stay in bounds', async () => {
    const alice = as(env, 'alice');
    const bad = [
      { part: 'noon' },
      { title: '' },
      { title: 'x'.repeat(41) },
      { category: 'x'.repeat(41) },
      { focusSeconds: 59 },
      { focusSeconds: 86401 },
      { pauses: -1 },
      { breakMinutes: 1441 },
      { day: 20231231 },
      { blocks: [100, 100, 100] },
      { blocks: [101, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100] },
      { blocks: [100, 100, 100, 100, 100, -1, 100, 100, 100, 100, 100, 100] },
      { blocks: [100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100] },
      { rev: 'one' },
      { blocks: [100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 'a lot'] },
    ];
    for (const overrides of bad) {
      await assertFails(publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)], cardOverrides: overrides }));
    }
    await assertFails(publishFeed(alice, 'alice', 'Alice', { write: ['short'] }));
    await assertFails(publishFeed(alice, 'alice', 'x'.repeat(31), { write: [cardId(1)] }));
  });

  it('a header and a card hold every field, and revisions start at 1', async () => {
    const alice = as(env, 'alice');
    await assertFails(setDoc(header(alice, 'alice'), { name: 'Alice', rev: 1 }));
    await assertFails(setDoc(header(alice, 'alice'), { name: 'Alice', rev: 0, cards: {} }));
    await assertFails(setDoc(header(alice, 'alice'), { name: 'Alice', rev: 'one', cards: {} }));
    const { pauses, ...noPauses } = feedCard(1);
    const batch = writeBatch(alice);
    batch.set(header(alice, 'alice'), { name: 'Alice', rev: 1, cards: { [cardId(1)]: 1 } });
    batch.set(cardRef(alice, 'alice', cardId(1)), noPauses);
    await assertFails(batch.commit());
    // A card the header doesn't list, claiming revision 0 (what a missing entry reads as).
    await publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)] });
    await assertFails(setDoc(cardRef(alice, 'alice', cardId(5)), feedCard(0)));
  });

  it("nobody writes someone else's feed", async () => {
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1)] });
    const mallory = as(env, 'mallory');
    await assertFails(publishFeed(mallory, 'alice', 'Alice', { write: [cardId(2)] }));
    await assertFails(deleteDoc(cardRef(mallory, 'alice', cardId(1))));
    await assertFails(deleteDoc(header(mallory, 'alice')));
  });

  it('the header holds at most 300 cards', async () => {
    const cards = Object.fromEntries(Array.from({ length: 301 }, (_, i) => [cardId(i), 1]));
    await assertFails(setDoc(header(as(env, 'alice'), 'alice'), { name: 'Alice', rev: 1, cards }));
  });
});

describe('reading', () => {
  it('the owner and accepted followers read the header and the cards by ID', async () => {
    await people();
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1), cardId(2)] });
    for (const uid of ['alice', 'bob']) {
      const db = as(env, uid);
      await assertSucceeds(getDoc(header(db, 'alice')));
      const found = await assertSucceeds(
        getDocs(query(collection(db, 'feeds', 'alice', 'cards'), where(documentId(), 'in', [cardId(1), cardId(2)]))),
      );
      assert.equal(found.size, 2);
    }
  });

  it('someone who only asked, a stranger or nobody signed in reads nothing', async () => {
    await people();
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1)] });
    for (const db of [as(env, 'carol'), as(env, 'mallory'), env.unauthenticatedContext().firestore()]) {
      await assertFails(getDoc(header(db, 'alice')));
      await assertFails(getDoc(cardRef(db, 'alice', cardId(1))));
      await assertFails(getDocs(collection(db, 'feeds', 'alice', 'cards')));
    }
  });

  it('feeds can never be listed', async () => {
    await people();
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1)] });
    await assertFails(getDocs(collection(as(env, 'bob'), 'feeds')));
  });

  it('a removed follower reads nothing any more', async () => {
    await people();
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1)] });
    await deleteDoc(doc(as(env, 'alice'), 'follows', 'bob_alice'));
    await assertFails(getDoc(header(as(env, 'bob'), 'alice')));
    await assertFails(getDoc(cardRef(as(env, 'bob'), 'alice', cardId(1))));
  });
});

describe('deleting', () => {
  it('the owner deletes every card and the header (sharing off, Delete account)', async () => {
    const alice = as(env, 'alice');
    await publishFeed(alice, 'alice', 'Alice', { write: [cardId(1), cardId(2)] });
    const all = await assertSucceeds(getDocs(collection(alice, 'feeds', 'alice', 'cards')));
    const batch = writeBatch(alice);
    all.docs.forEach((d) => batch.delete(d.ref));
    batch.delete(header(alice, 'alice'));
    await assertSucceeds(batch.commit());
  });

  it("a follower can't delete or change anything", async () => {
    await people();
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1)] });
    const bob = as(env, 'bob');
    await assertFails(deleteDoc(cardRef(bob, 'alice', cardId(1))));
    await assertFails(setDoc(cardRef(bob, 'alice', cardId(1)), feedCard(1, { title: 'Edited' })));
    await assertFails(deleteDoc(header(bob, 'alice')));
  });
});
