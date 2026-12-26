// Kudos (Tier 2 step S3's rules): an accepted follower gives one kudos per session, together with the
// count going up by one; taking it back lowers the count by one. Only the author sees who gave kudos;
// followers see the count. The count lives in its own document (feeds/{uid}/tally/kudos), so a phone
// still on 0.7.0, which writes the header whole, keeps working and never erases the counts.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  collection,
  collectionGroup,
  deleteDoc,
  doc,
  documentId,
  getDoc,
  getDocs,
  increment,
  query,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import {
  accept,
  as,
  cardId,
  clearKudos,
  deleteFeedLikeVersion070,
  follow,
  giveKudos,
  kudosRef,
  makeCard,
  peek,
  publishFeed,
  rulesEnv,
  takeBackKudos,
  tallyRef,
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

/** Alice shares two sessions; Bob and Dave follow her (accepted); Carol only asked; Mallory is a stranger. */
async function people() {
  await makeCard(as(env, 'alice'), 'alice', { name: 'Alice', code: 'AAAAA2' });
  await makeCard(as(env, 'bob'), 'bob', { name: 'Bob', code: 'BBBBB2' });
  await makeCard(as(env, 'carol'), 'carol', { name: 'Carol', code: 'CCCCC2' });
  await makeCard(as(env, 'dave'), 'dave', { name: 'Dave', code: 'DDDDD2' });
  await makeCard(as(env, 'mallory'), 'mallory', { name: 'Mallory', code: 'MMMMM2' });
  for (const friend of ['bob', 'dave']) {
    await follow(as(env, friend), friend, 'alice');
    await accept(as(env, 'alice'), friend, 'alice');
  }
  await follow(as(env, 'carol'), 'carol', 'alice');
  await publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(1), cardId(2)] });
}

const counts = () => peek(env, async (db) => (await getDoc(tallyRef(db, 'alice'))).data()?.cards ?? {});
const stored = (giver, card = cardId(1)) => peek(env, async (db) => (await getDoc(kudosRef(db, 'alice', card, giver))).data());

describe('giving and taking back', () => {
  it("a follower's kudos and the count go up together, and down together", async () => {
    await people();
    const bob = as(env, 'bob');
    await assertSucceeds(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob'));
    assert.deepEqual(await counts(), { [cardId(1)]: 1 });
    const k = await stored('bob');
    assert.equal(k.giver, 'bob');
    assert.equal(k.author, 'alice');
    assert.equal(k.name, 'Bob');
    await assertSucceeds(giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave'));
    await assertSucceeds(giveKudos(bob, 'bob', 'alice', cardId(2), 'Bob'));
    assert.deepEqual(await counts(), { [cardId(1)]: 2, [cardId(2)]: 1 });
    await assertSucceeds(takeBackKudos(bob, 'bob', 'alice', cardId(1)));
    assert.deepEqual(await counts(), { [cardId(1)]: 1, [cardId(2)]: 1 });
    assert.equal(await stored('bob'), undefined);
    // Given again after taking it back.
    await assertSucceeds(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob'));
    assert.deepEqual(await counts(), { [cardId(1)]: 2, [cardId(2)]: 1 });
  });

  it('one kudos per person per session', async () => {
    await people();
    const bob = as(env, 'bob');
    await giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob');
    await assertFails(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob'));
    assert.deepEqual(await counts(), { [cardId(1)]: 1 });
  });

  it("someone who only asked, a stranger, nobody signed in and the author herself can't give kudos", async () => {
    await people();
    await assertFails(giveKudos(as(env, 'carol'), 'carol', 'alice', cardId(1), 'Carol'));
    await assertFails(giveKudos(as(env, 'mallory'), 'mallory', 'alice', cardId(1), 'Mallory'));
    await assertFails(giveKudos(env.unauthenticatedContext().firestore(), 'mallory', 'alice', cardId(1), 'Mallory'));
    await assertFails(giveKudos(as(env, 'alice'), 'alice', 'alice', cardId(1), 'Alice'));
    assert.deepEqual(await counts(), {});
  });

  it('a removed follower gives no more kudos', async () => {
    await people();
    await deleteDoc(doc(as(env, 'alice'), 'follows', 'bob_alice'));
    await assertFails(giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob'));
  });

  it('only on a session that is on the feed', async () => {
    await people();
    await assertFails(giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(9), 'Bob'));
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { remove: [cardId(2)] });
    await assertFails(giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(2), 'Bob'));
  });

  it('the kudos and the count never change alone or by more than one', async () => {
    await people();
    const bob = as(env, 'bob');
    // The kudos without the count, the count without the kudos.
    await assertFails(setDoc(kudosRef(bob, 'alice', cardId(1), 'bob'), { giver: 'bob', author: 'alice', name: 'Bob', at: serverTimestamp() }));
    await assertFails(setDoc(tallyRef(bob, 'alice'), { cards: { [cardId(1)]: 1 }, last: cardId(1) }));
    // Up by two; another card's count with this kudos; two cards at once.
    const two = writeBatch(bob);
    two.set(kudosRef(bob, 'alice', cardId(1), 'bob'), { giver: 'bob', author: 'alice', name: 'Bob', at: serverTimestamp() });
    two.set(tallyRef(bob, 'alice'), { cards: { [cardId(1)]: increment(2) }, last: cardId(1) }, { merge: true });
    await assertFails(two.commit());
    const other = writeBatch(bob);
    other.set(kudosRef(bob, 'alice', cardId(1), 'bob'), { giver: 'bob', author: 'alice', name: 'Bob', at: serverTimestamp() });
    other.set(tallyRef(bob, 'alice'), { cards: { [cardId(2)]: increment(1) }, last: cardId(2) }, { merge: true });
    await assertFails(other.commit());
    const both = writeBatch(bob);
    both.set(kudosRef(bob, 'alice', cardId(1), 'bob'), { giver: 'bob', author: 'alice', name: 'Bob', at: serverTimestamp() });
    both.set(tallyRef(bob, 'alice'), { cards: { [cardId(1)]: increment(1), [cardId(2)]: increment(1) }, last: cardId(1) }, { merge: true });
    await assertFails(both.commit());
    assert.deepEqual(await counts(), {});
    // Once counts exist: another card's count changed along with this kudos.
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(2), 'Dave');
    const extra = writeBatch(bob);
    extra.set(kudosRef(bob, 'alice', cardId(1), 'bob'), { giver: 'bob', author: 'alice', name: 'Bob', at: serverTimestamp() });
    extra.set(tallyRef(bob, 'alice'), { cards: { [cardId(1)]: increment(1), [cardId(2)]: increment(5) }, last: cardId(1) }, { merge: true });
    await assertFails(extra.commit());
    assert.deepEqual(await counts(), { [cardId(2)]: 1 });
  });

  it('the count document holds the counts and the last card only', async () => {
    await people();
    const withExtra = (db, giver, name) => {
      const b = writeBatch(db);
      b.set(kudosRef(db, 'alice', cardId(1), giver), { giver, author: 'alice', name, at: serverTimestamp() });
      b.set(tallyRef(db, 'alice'), { cards: { [cardId(1)]: increment(1) }, last: cardId(1), total: 1 }, { merge: true });
      return b.commit();
    };
    // A new count document, then an existing one.
    await assertFails(withExtra(as(env, 'bob'), 'bob', 'Bob'));
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await assertFails(withExtra(as(env, 'dave'), 'dave', 'Dave'));
    assert.deepEqual(await counts(), { [cardId(1)]: 1 });
  });

  it("a follower can't raise, lower or clear the count for someone else", async () => {
    await people();
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    const bob = as(env, 'bob');
    await assertFails(updateDoc(tallyRef(bob, 'alice'), { [`cards.${cardId(1)}`]: increment(1), last: cardId(1) }));
    await assertFails(updateDoc(tallyRef(bob, 'alice'), { [`cards.${cardId(1)}`]: increment(-1), last: cardId(1) }));
    // Naming another card than the one changed.
    await assertFails(updateDoc(tallyRef(bob, 'alice'), { [`cards.${cardId(1)}`]: increment(-1), last: cardId(2) }));
    await assertFails(setDoc(tallyRef(bob, 'alice'), { cards: {}, last: cardId(1) }));
    await assertFails(deleteDoc(tallyRef(bob, 'alice')));
    // Bob taking back Dave's kudos.
    await assertFails(takeBackKudos(bob, 'dave', 'alice', cardId(1)));
    // Taking back kudos he never gave.
    await assertFails(takeBackKudos(bob, 'bob', 'alice', cardId(1)));
    assert.deepEqual(await counts(), { [cardId(1)]: 1 });
  });

  it('a kudos is signed with the giver’s own name and the server time, and holds nothing else', async () => {
    await people();
    const bob = as(env, 'bob');
    await assertFails(giveKudos(bob, 'bob', 'alice', cardId(1), 'Dave'));
    await assertFails(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob', { at: Timestamp.fromMillis(Date.now() - 60_000) }));
    await assertFails(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob', { giver: 'dave' }));
    await assertFails(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob', { author: 'carol' }));
    await assertFails(giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob', { note: 'well done' }));
    // Signed as someone else (Bob writing Dave's kudos).
    await assertFails(giveKudos(bob, 'dave', 'alice', cardId(1), 'Dave'));
    assert.deepEqual(await counts(), {});
  });

  it('a kudos is never edited', async () => {
    await people();
    const bob = as(env, 'bob');
    await giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob');
    await assertFails(updateDoc(kudosRef(bob, 'alice', cardId(1), 'bob'), { at: serverTimestamp() }));
    await assertFails(updateDoc(kudosRef(as(env, 'alice'), 'alice', cardId(1), 'bob'), { name: 'Robert' }));
  });
});

describe('reading', () => {
  it('only the author lists who gave kudos; a giver reads only their own', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    const list = (db) => getDocs(collection(db, 'feeds', 'alice', 'cards', cardId(1), 'kudos'));
    const listed = await assertSucceeds(list(as(env, 'alice')));
    assert.deepEqual(listed.docs.map((d) => d.data().name).sort(), ['Bob', 'Dave']);
    // The author's check: kudos since the last one.
    await assertSucceeds(getDocs(query(collection(as(env, 'alice'), 'feeds', 'alice', 'cards', cardId(1), 'kudos'), where('at', '>', Timestamp.fromMillis(0)))));
    await assertFails(list(as(env, 'bob')));
    await assertSucceeds(getDoc(kudosRef(as(env, 'bob'), 'alice', cardId(1), 'bob')));
    await assertFails(getDoc(kudosRef(as(env, 'bob'), 'alice', cardId(1), 'dave')));
    await assertFails(getDoc(kudosRef(as(env, 'mallory'), 'alice', cardId(1), 'bob')));
  });

  it('the count is read by the author and accepted followers only', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await assertSucceeds(getDoc(tallyRef(as(env, 'alice'), 'alice')));
    await assertSucceeds(getDoc(tallyRef(as(env, 'dave'), 'alice')));
    await assertFails(getDoc(tallyRef(as(env, 'carol'), 'alice')));
    await assertFails(getDoc(tallyRef(as(env, 'mallory'), 'alice')));
    await assertFails(getDocs(collection(as(env, 'alice'), 'feeds', 'alice', 'tally')));
    await assertFails(getDoc(doc(as(env, 'dave'), 'feeds', 'alice', 'tally', 'other')));
  });

  it('a person finds every kudos they gave, and nobody else’s', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(2), 'Bob');
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    const mine = await assertSucceeds(getDocs(query(collectionGroup(as(env, 'bob'), 'kudos'), where('giver', '==', 'bob'))));
    assert.equal(mine.size, 2);
    await assertFails(getDocs(query(collectionGroup(as(env, 'bob'), 'kudos'), where('giver', '==', 'dave'))));
    await assertFails(getDocs(collectionGroup(as(env, 'bob'), 'kudos')));
    await assertFails(getDocs(query(collectionGroup(as(env, 'mallory'), 'kudos'), where('author', '==', 'alice'))));
  });
});

describe('removing', () => {
  it('a giver who unfollowed or was removed can still take kudos back (Delete account)', async () => {
    await people();
    const bob = as(env, 'bob');
    await giveKudos(bob, 'bob', 'alice', cardId(1), 'Bob');
    await giveKudos(bob, 'bob', 'alice', cardId(2), 'Bob');
    await deleteDoc(doc(bob, 'follows', 'bob_alice'));
    // The kudos stay until he takes them back.
    assert.deepEqual(await counts(), { [cardId(1)]: 1, [cardId(2)]: 1 });
    await assertSucceeds(takeBackKudos(bob, 'bob', 'alice', cardId(1)));
    // Even on a card that has left the feed.
    await publishFeed(as(env, 'alice'), 'alice', 'Alice', { remove: [cardId(2)] });
    await assertSucceeds(takeBackKudos(bob, 'bob', 'alice', cardId(2)));
    assert.deepEqual(await counts(), { [cardId(1)]: 0, [cardId(2)]: 0 });
  });

  it("the author clears a card's kudos and its count when the card leaves the feed", async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(2), 'Bob');
    const alice = as(env, 'alice');
    await publishFeed(alice, 'alice', 'Alice', { remove: [cardId(1)] });
    await assertSucceeds(clearKudos(alice, 'alice', [cardId(1)]));
    assert.deepEqual(await counts(), { [cardId(2)]: 1 });
    assert.equal(await stored('bob'), undefined);
    assert.equal(await stored('dave'), undefined);
    // Sharing off: the rest, the count document, the cards and the header.
    await assertSucceeds(clearKudos(alice, 'alice', [cardId(2)]));
    await assertSucceeds(deleteDoc(tallyRef(alice, 'alice')));
    assert.equal(await stored('bob', cardId(2)), undefined);
  });

  it('the author only takes counts away, never adds or raises them', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    const alice = as(env, 'alice');
    await assertFails(updateDoc(tallyRef(alice, 'alice'), { [`cards.${cardId(1)}`]: 5 }));
    await assertFails(updateDoc(tallyRef(alice, 'alice'), { [`cards.${cardId(2)}`]: 3 }));
    await assertFails(setDoc(tallyRef(alice, 'alice'), { cards: { [cardId(1)]: 1 }, last: cardId(1), total: 1 }));
    await deleteDoc(tallyRef(alice, 'alice'));
    await assertFails(setDoc(tallyRef(alice, 'alice'), { cards: { [cardId(1)]: 9 }, last: cardId(1) }));
  });

  it("nobody else deletes kudos or counts", async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await assertFails(deleteDoc(kudosRef(as(env, 'dave'), 'alice', cardId(1), 'bob')));
    await assertFails(deleteDoc(kudosRef(as(env, 'mallory'), 'alice', cardId(1), 'bob')));
    await assertFails(deleteDoc(tallyRef(as(env, 'mallory'), 'alice')));
  });
});

describe('a phone still on 0.7.0', () => {
  it('shares, edits and hides sessions as before, and its header write keeps every count', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(2), 'Bob');
    // publishFeed writes exactly what 0.7.0 writes: the whole header (name, rev, cards) and the cards.
    const alice = as(env, 'alice');
    await assertSucceeds(publishFeed(alice, 'alice', 'Alice', { write: [cardId(3)] }));
    await assertSucceeds(publishFeed(alice, 'alice', 'Alice', { write: [cardId(1)], cardOverrides: { title: 'Chapter 7' } }));
    await assertSucceeds(publishFeed(alice, 'alice', 'Alicia'));
    await assertSucceeds(publishFeed(alice, 'alice', 'Alicia', { remove: [cardId(2)] }));
    assert.deepEqual(await counts(), { [cardId(1)]: 2, [cardId(2)]: 1 });
    const header = await peek(env, async (db) => (await getDoc(doc(db, 'feeds', 'alice'))).data());
    assert.deepEqual(Object.keys(header).sort(), ['cards', 'name', 'rev']);
    // A newer friend still gives kudos on a card the 0.7.0 phone edited.
    await assertSucceeds(giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(3), 'Bob'));
    assert.deepEqual(await counts(), { [cardId(1)]: 2, [cardId(2)]: 1, [cardId(3)]: 1 });
  });

  it('turns sharing off as before, with kudos on its cards', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await assertSucceeds(deleteFeedLikeVersion070(as(env, 'alice'), 'alice'));
    const card = await assertSucceeds(getDoc(doc(as(env, 'bob'), 'feeds', 'alice', 'cards', cardId(1))));
    assert.equal(card.exists(), false);
    // Shared again later (any version): a fresh header and cards.
    await assertSucceeds(publishFeed(as(env, 'alice'), 'alice', 'Alice', { write: [cardId(5)] }));
  });

  it('kudos left behind by 0.7.0 can still be taken back, and the author clears the rest later', async () => {
    await people();
    await giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob');
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    await assertSucceeds(deleteFeedLikeVersion070(as(env, 'alice'), 'alice'));
    // The card is gone, its kudos and count stay (0.7.0 never deletes them).
    assert.deepEqual(await counts(), { [cardId(1)]: 2 });
    // Bob deletes his account: his kudos goes, the count one down.
    await assertSucceeds(takeBackKudos(as(env, 'bob'), 'bob', 'alice', cardId(1)));
    assert.deepEqual(await counts(), { [cardId(1)]: 1 });
    // But nobody can give one there any more.
    await assertFails(giveKudos(as(env, 'bob'), 'bob', 'alice', cardId(1), 'Bob'));
    // Alice's phone on this version clears what is left.
    await assertSucceeds(clearKudos(as(env, 'alice'), 'alice', [cardId(1)]));
    assert.deepEqual(await counts(), {});
    assert.equal(await stored('dave'), undefined);
  });

  it('reads friends’ feeds as before when they have kudos', async () => {
    await people();
    await giveKudos(as(env, 'dave'), 'dave', 'alice', cardId(1), 'Dave');
    const bob = as(env, 'bob');
    // What 0.7.0 reads: the header, then the cards by their IDs.
    const header = await assertSucceeds(getDoc(doc(bob, 'feeds', 'alice')));
    assert.deepEqual(Object.keys(header.data()).sort(), ['cards', 'name', 'rev']);
    const cards = await assertSucceeds(getDocs(query(collection(bob, 'feeds', 'alice', 'cards'), where(documentId(), 'in', [cardId(1), cardId(2)]))));
    assert.equal(cards.size, 2);
    cards.docs.forEach((d) => assert.equal(d.data().rev >= 1, true));
  });

  it('nobody can put counts into the header (0.7.0 readers expect only name, rev and cards)', async () => {
    await people();
    const alice = as(env, 'alice');
    await assertFails(updateDoc(doc(alice, 'feeds', 'alice'), { rev: 2, kudos: { [cardId(1)]: 1 } }));
    await assertFails(updateDoc(doc(as(env, 'bob'), 'feeds', 'alice'), { kudos: { [cardId(1)]: 1 } }));
  });
});
