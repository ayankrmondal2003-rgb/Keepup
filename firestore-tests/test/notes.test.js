// Cheers and nudges: groups/{gid}/notes/{type_from_to_day} (Part C step 15b's rules).
// Alice, Bob and Carol are in Night Owls; Mallory isn't.

import { after, before, beforeEach, describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import {
  Timestamp,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  query,
  setDoc,
  updateDoc,
  where,
} from 'firebase/firestore';
import {
  DAY,
  HOUR,
  as,
  dayNumber,
  joinGroup,
  leaveGroup,
  makeGroup,
  note,
  noteId,
  noteRef,
  peek,
  rulesEnv,
  seed,
  today,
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
  await joinGroup(as(env, 'carol'), 'carol', GID, CODE, 'Carol');
});

const GID = 'owls';
const CODE = 'K7P2QM';
const NAMES = { alice: 'Alice', bob: 'Bob', carol: 'Carol', mallory: 'Mallory' };

/** [from] sends a cheer or nudge to [to] the way the app does; [changes] alters the note. */
function send(type, from, to, { day = today(), id, ...changes } = {}) {
  const data = { ...note(type, from, NAMES[from], to, day), ...changes };
  return setDoc(noteRef(as(env, from), GID, id ?? noteId(type, from, to, day)), data);
}

function notesOf(uid) {
  return collection(as(env, uid), 'groups', GID, 'notes');
}

describe('sending', () => {
  it("a cheer the app's way is allowed, and Alice reads it", async () => {
    await assertSucceeds(send('cheer', 'bob', 'alice'));
    const got = await assertSucceeds(getDoc(noteRef(as(env, 'alice'), GID, noteId('cheer', 'bob', 'alice', today()))));
    assert.equal(got.data().fromName, 'Bob');
  });

  it('one of each kind a day for each pair, to anyone in the group', async () => {
    await assertSucceeds(send('cheer', 'bob', 'alice'));
    await assertFails(send('cheer', 'bob', 'alice'));
    await assertSucceeds(send('cheer', 'bob', 'carol'));
    await assertSucceeds(send('cheer', 'carol', 'alice'));
    await assertSucceeds(send('nudge', 'bob', 'alice'));
    await assertFails(send('nudge', 'bob', 'alice'));
  });

  it('never to yourself, nor to someone outside the group', async () => {
    await assertFails(send('cheer', 'bob', 'bob'));
    await assertFails(send('cheer', 'bob', 'mallory'));
    await assertFails(send('nudge', 'bob', 'mallory'));
  });

  it("nobody outside the group sends one", async () => {
    await assertFails(send('cheer', 'mallory', 'alice'));
  });

  it("signed with the sender's own user ID and their name in the group", async () => {
    await assertFails(send('cheer', 'bob', 'alice', { from: 'carol' }));
    await assertFails(send('cheer', 'bob', 'alice', { fromName: 'Carol' }));
    await assertFails(send('cheer', 'bob', 'alice', { fromName: 'bob@example.com' }));
  });

  it('its ID says what it is', async () => {
    await assertFails(send('cheer', 'bob', 'alice', { id: 'cheer_anything' }));
    await assertFails(send('cheer', 'bob', 'alice', { id: noteId('nudge', 'bob', 'alice', today()) }));
    await assertFails(send('cheer', 'bob', 'alice', { id: noteId('cheer', 'bob', 'carol', today()) }));
  });

  it('sent at server time, a cheer or a nudge, nothing else in it', async () => {
    await assertFails(send('cheer', 'bob', 'alice', { at: Timestamp.now() }));
    await assertFails(send('hug', 'bob', 'alice'));
    await assertFails(send('cheer', 'bob', 'alice', { message: 'go!' }));
  });

  it('dated today somewhere on Earth (UTC-12 to UTC+14)', async () => {
    const now = Date.now();
    await assertSucceeds(send('cheer', 'bob', 'alice', { day: dayNumber(now - 12 * HOUR) }));
    await assertSucceeds(send('cheer', 'carol', 'alice', { day: dayNumber(now + 14 * HOUR) }));
    await assertFails(send('cheer', 'bob', 'carol', { day: dayNumber(now - 12 * HOUR - DAY) }));
    await assertFails(send('cheer', 'bob', 'carol', { day: dayNumber(now + 14 * HOUR + DAY) }));
    await assertFails(send('cheer', 'bob', 'carol', { day: 20251224 })); // last year
    await assertFails(send('cheer', 'bob', 'carol', { day: String(today()), id: noteId('cheer', 'bob', 'carol', today()) }));
  });
});

describe('nudges', () => {
  it('go to someone with under a minute of focus that day', async () => {
    await setCarol(today(), 59);
    await assertSucceeds(send('nudge', 'bob', 'carol'));
  });

  it("don't go to someone who has focused a minute or more that day", async () => {
    await setCarol(today(), 60);
    await assertFails(send('nudge', 'bob', 'carol'));
    // A cheer is always fine.
    await assertSucceeds(send('cheer', 'bob', 'carol'));
  });

  it("go to someone whose line still shows another day (nothing today yet)", async () => {
    await setCarol(dayNumber(Date.now() - 2 * DAY), 5000);
    await assertSucceeds(send('nudge', 'bob', 'carol'));
  });
});

describe('reading and closing', () => {
  beforeEach(async () => {
    await send('cheer', 'bob', 'alice');
  });
  const ID = () => noteId('cheer', 'bob', 'alice', today());

  it('the receiver lists the notes to them, also "since a time" (the background check)', async () => {
    const mine = await assertSucceeds(getDocs(query(notesOf('alice'), where('to', '==', 'alice'))));
    assert.equal(mine.size, 1);
    await assertSucceeds(
      getDocs(query(notesOf('alice'), where('to', '==', 'alice'), where('at', '>', Timestamp.fromMillis(0)))),
    );
  });

  it("the sender lists what they sent today (the faces' \"Cheered today\")", async () => {
    const sent = await assertSucceeds(
      getDocs(query(notesOf('bob'), where('from', '==', 'bob'), where('day', '==', today()))),
    );
    assert.equal(sent.size, 1);
  });

  it("other members can't read, list or close someone else's notes", async () => {
    await assertFails(getDoc(noteRef(as(env, 'carol'), GID, ID())));
    await assertFails(getDocs(notesOf('carol')));
    await assertFails(getDocs(query(notesOf('carol'), where('to', '==', 'alice'))));
    await assertFails(deleteDoc(noteRef(as(env, 'carol'), GID, ID())));
  });

  it('nobody outside the group reads anything', async () => {
    await assertFails(getDoc(noteRef(as(env, 'mallory'), GID, ID())));
    await assertFails(getDocs(query(notesOf('mallory'), where('to', '==', 'mallory'))));
    await assertFails(getDoc(noteRef(as(env, 'mallory'), GID, 'cheer_x_y_1')));
  });

  it("a member may look for a note that doesn't exist (it tells nothing)", async () => {
    const missing = await assertSucceeds(getDoc(noteRef(as(env, 'carol'), GID, noteId('cheer', 'carol', 'bob', today()))));
    assert.equal(missing.exists(), false);
  });

  it('notes are never edited, not even by their sender', async () => {
    await assertFails(updateDoc(noteRef(as(env, 'bob'), GID, ID()), { fromName: 'Bob' }));
    await assertFails(updateDoc(noteRef(as(env, 'alice'), GID, ID()), { type: 'nudge' }));
  });

  it('the receiver closes it', async () => {
    await assertSucceeds(deleteDoc(noteRef(as(env, 'alice'), GID, ID())));
  });

  it('the sender may take it back', async () => {
    await assertSucceeds(deleteDoc(noteRef(as(env, 'bob'), GID, ID())));
  });
});

describe('leaving with notes', () => {
  beforeEach(async () => {
    await send('cheer', 'bob', 'alice');
    await send('cheer', 'carol', 'alice');
    await send('nudge', 'alice', 'bob');
  });

  it("a member leaving takes the notes they sent and got; the others' stay", async () => {
    await assertSucceeds(leaveGroup(as(env, 'bob'), 'bob', GID));
    const left = await getDocs(query(notesOf('alice'), where('to', '==', 'alice')));
    assert.deepEqual(left.docs.map((d) => d.data().from), ['carol']);
    await assertFails(getDocs(query(notesOf('bob'), where('to', '==', 'bob'))));
  });

  it("nobody can cheer someone who has left", async () => {
    await leaveGroup(as(env, 'bob'), 'bob', GID);
    await assertFails(send('cheer', 'carol', 'bob'));
  });

  it('the last member leaving takes every note with the group', async () => {
    // A note left behind by people who left (an older app, or a crash mid-leave).
    await seed(env, (db) => setDoc(noteRef(db, GID, noteId('cheer', 'zoe', 'yuri', today())), note('cheer', 'zoe', 'Zoe', 'yuri')));
    await leaveGroup(as(env, 'bob'), 'bob', GID);
    await leaveGroup(as(env, 'carol'), 'carol', GID);
    await assertSucceeds(leaveGroup(as(env, 'alice'), 'alice', GID));
    const rest = await peek(env, (db) => getDocs(collection(db, 'groups', GID, 'notes')));
    assert.equal(rest.size, 0);
  });
});

/** Sets Carol's "today" on her member line, as if her phone had published it. */
function setCarol(todayDate, todaySeconds) {
  return seed(env, (db) => updateDoc(doc(db, 'groups', GID, 'members', 'carol'), { todayDate, todaySeconds }));
}
