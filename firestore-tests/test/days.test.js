// Synced sessions: stats/{uid}/days/{yyyymmdd} (Part C step 14's rules).
// Each write may add one valid session, remove one, or change one session's category.

import { after, before, beforeEach, describe, it } from 'node:test';
import { assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { deleteDoc, getDoc, getDocs, collection, setDoc } from 'firebase/firestore';
import {
  DAY,
  HOUR,
  MINUTE,
  as,
  dayNumber,
  dayRef,
  emptyDay,
  rulesEnv,
  seed,
  session,
  withAdded,
  withCategory,
  withRemoved,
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

// 2 Jan 2025, 10:00 in India (UTC+5:30), 30 minutes, all of it focus time.
const START = Date.UTC(2025, 0, 2, 4, 30);
const DAY_ID = 20250102;
const first = session(START, 30 * MINUTE, 1800);
const oneSession = withAdded(emptyDay(), first);
const KEY = String(START);

function alice() {
  return as(env, 'alice');
}

/** Alice writes [data] as her day [day]. */
function write(data, day = DAY_ID) {
  return setDoc(dayRef(alice(), 'alice', day), data);
}

/** A new day holding only [s], filed under its start day in its own time zone. */
function newDayWith(s) {
  return write(withAdded(emptyDay(), s), dayNumber(s.start, s.tz));
}

describe('a new day', () => {
  it('the owner adds the first session of a day', async () => {
    await assertSucceeds(write(oneSession));
  });

  it('nobody signed out can write one', async () => {
    const db = env.unauthenticatedContext().firestore();
    await assertFails(setDoc(dayRef(db, 'alice', DAY_ID), oneSession));
  });

  it("nobody can write into someone else's account", async () => {
    await assertFails(setDoc(dayRef(as(env, 'mallory'), 'alice', DAY_ID), oneSession));
  });

  it("is filed under the session's start day in its own time zone", async () => {
    await assertFails(write(oneSession, 20250103));
    await assertFails(write(oneSession, 20250101));
    // The same moment is still 1 January in California (UTC-8).
    const california = session(START, 30 * MINUTE, 1800, { tz: -480 });
    await assertFails(write(withAdded(emptyDay(), california), 20250102));
    await assertSucceeds(write(withAdded(emptyDay(), california), 20250101));
  });

  it('a session past midnight counts on the day it started', async () => {
    const lateStart = Date.UTC(2025, 0, 2, 18, 20); // 23:50 in India
    const late = session(lateStart, 30 * MINUTE, 1800);
    await assertFails(write(withAdded(emptyDay(), late), 20250103));
    await assertSucceeds(write(withAdded(emptyDay(), late), 20250102));
  });

  it('time zones run from UTC-12 to UTC+14 only', async () => {
    await assertSucceeds(newDayWith(session(START, 30 * MINUTE, 1800, { tz: 840 })));
    await assertSucceeds(newDayWith(session(START + HOUR, 30 * MINUTE, 1800, { tz: -720 })));
    await env.clearFirestore();
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1800, { tz: 841 })));
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1800, { tz: -721 })));
  });

  it('the document ID is a yyyymmdd day', async () => {
    await assertFails(write(oneSession, '2025-01-02'));
    await assertFails(write(oneSession, '202501020'));
  });

  it("the session's key is its start time", async () => {
    const wrongKey = { ...oneSession, changed: String(START + 1), sessions: { [String(START + 1)]: first } };
    await assertFails(write(wrongKey));
  });

  it("the day's total is exactly the session's focus time", async () => {
    await assertFails(write({ ...oneSession, totalSeconds: 1801 }));
    await assertFails(write({ ...oneSession, totalSeconds: 0 }));
  });

  it('the count is one and the last end is the session end', async () => {
    await assertFails(write({ ...oneSession, sessionCount: 2 }));
    await assertFails(write({ ...oneSession, lastEnd: first.end + 1 }));
  });

  it('focus time fits inside the session, with a minute to spare', async () => {
    await assertSucceeds(newDayWith(session(START, 30 * MINUTE, 1860)));
    await env.clearFirestore();
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1861)));
  });

  it('focus time is a whole number of seconds, at least one', async () => {
    await assertFails(newDayWith(session(START, 30 * MINUTE, 0)));
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1799.5)));
    await assertFails(newDayWith(session(START, 30 * MINUTE, -5)));
  });

  it('a session ends after it starts', async () => {
    await assertFails(newDayWith({ ...first, end: first.start, credited: 1 }));
    await assertFails(newDayWith({ ...first, end: first.start - MINUTE, credited: 1 }));
  });

  it('nothing before 2024', async () => {
    const newYear2024 = Date.UTC(2024, 0, 1);
    await assertSucceeds(newDayWith(session(newYear2024, 30 * MINUTE, 1800, { tz: 0 })));
    await assertFails(newDayWith(session(newYear2024 - MINUTE, 30 * MINUTE, 1800, { tz: 0 })));
    await assertFails(newDayWith(session(Date.UTC(2023, 0, 2, 4, 30), 30 * MINUTE, 1800)));
  });

  it("ends at most 10 minutes from now (the phone's clock may be a little ahead)", async () => {
    const now = Date.now();
    await assertSucceeds(newDayWith(session(now - 25 * MINUTE, 30 * MINUTE, 1500, { tz: 0 })));
    await env.clearFirestore();
    await assertFails(newDayWith(session(now - 10 * MINUTE, 30 * MINUTE, 600, { tz: 0 })));
    await assertFails(newDayWith(session(now + HOUR, 30 * MINUTE, 1800, { tz: 0 })));
  });

  it('a day holds at most 24 hours of focus', async () => {
    const midnight = Date.UTC(2025, 0, 3);
    await assertSucceeds(newDayWith(session(midnight, DAY, 86400, { tz: 0 })));
    await env.clearFirestore();
    await assertFails(newDayWith(session(midnight, DAY + MINUTE, 86401, { tz: 0 })));
    await assertFails(newDayWith(session(midnight, 25 * HOUR, 90000, { tz: 0 })));
  });

  it('one session per write', async () => {
    const second = session(START + HOUR, 30 * MINUTE, 1800);
    await assertFails(write(withAdded(oneSession, second)));
  });

  it('a category has 1 to 40 characters', async () => {
    await assertSucceeds(newDayWith(session(START, 30 * MINUTE, 1800, { category: 'x'.repeat(40) })));
    await env.clearFirestore();
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1800, { category: '' })));
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1800, { category: 'x'.repeat(41) })));
    await assertFails(newDayWith(session(START, 30 * MINUTE, 1800, { category: 7 })));
  });

  it('only the listed fields: no titles, notes or anything else', async () => {
    await assertFails(write({ ...oneSession, name: 'x' }));
    const withTitle = { ...first, title: 'Chapter 4' };
    await assertFails(write({ ...oneSession, sessions: { [KEY]: withTitle } }));
  });

  it('every field is there, with the right type', async () => {
    const { changed, ...noChanged } = oneSession;
    await assertFails(write(noChanged));
    const { tz, ...noTz } = first;
    await assertFails(write({ ...oneSession, sessions: { [KEY]: noTz } }));
    await assertFails(write({ ...oneSession, sessions: { [KEY]: { ...first, start: String(first.start) } } }));
    await assertFails(write({ ...oneSession, totalSeconds: '1800' }));
  });
});

describe('an existing day', () => {
  beforeEach(async () => {
    await seed(env, (db) => setDoc(dayRef(db, 'alice', DAY_ID), oneSession));
  });

  it('only its owner reads it', async () => {
    await assertSucceeds(getDoc(dayRef(alice(), 'alice', DAY_ID)));
    await assertSucceeds(getDocs(collection(alice(), 'stats', 'alice', 'days')));
    await assertFails(getDoc(dayRef(as(env, 'bob'), 'alice', DAY_ID)));
    await assertFails(getDocs(collection(as(env, 'bob'), 'stats', 'alice', 'days')));
    await assertFails(getDoc(dayRef(env.unauthenticatedContext().firestore(), 'alice', DAY_ID)));
  });

  it('takes a later session (it may start the moment the last one ended)', async () => {
    const second = session(first.end, 20 * MINUTE, 1200);
    await assertSucceeds(write(withAdded(oneSession, second)));
  });

  it('refuses a session that overlaps the last one', async () => {
    const overlapping = session(first.end - MINUTE, 20 * MINUTE, 1200);
    await assertFails(write(withAdded(oneSession, overlapping)));
  });

  it("refuses a new session whose focus time isn't added to the total", async () => {
    const second = session(first.end + MINUTE, MINUTE, 60);
    await assertFails(write({ ...withAdded(oneSession, second), totalSeconds: oneSession.totalSeconds }));
    await assertFails(write({ ...withAdded(oneSession, second), totalSeconds: oneSession.totalSeconds + 61 }));
  });

  it("refuses a new session when 'changed' names another one", async () => {
    const second = session(first.end + MINUTE, MINUTE, 60);
    await assertFails(write({ ...withAdded(oneSession, second), changed: KEY }));
  });

  it('refuses two new sessions in one write', async () => {
    const second = session(first.end + MINUTE, MINUTE, 60);
    const third = session(second.end + MINUTE, MINUTE, 60);
    await assertFails(write(withAdded(withAdded(oneSession, second), third)));
  });

  it('refuses the total changed on its own', async () => {
    await assertFails(write({ ...oneSession, totalSeconds: oneSession.totalSeconds + 100, changed: KEY }));
  });

  it('keeps the day at or under 24 hours', async () => {
    // 23 hours already on 3 January (UTC), then one more hour fits and a second more doesn't.
    const midnight = Date.UTC(2025, 0, 3);
    const long = withAdded(emptyDay(), session(midnight, 23 * HOUR, 82800, { tz: 0 }));
    await seed(env, (db) => setDoc(dayRef(db, 'alice', 20250103), long));
    const tooMuch = session(midnight + 23 * HOUR, HOUR, 3601, { tz: 0 });
    await assertFails(write(withAdded(long, { ...tooMuch, end: tooMuch.end + MINUTE }), 20250103));
    const exactly = session(midnight + 23 * HOUR, HOUR - MINUTE, 3600, { tz: 0 });
    await assertSucceeds(write(withAdded(long, exactly), 20250103));
  });

  it('holds at most 200 sessions', async () => {
    let day = emptyDay();
    for (let i = 0; i < 199; i++) day = withAdded(day, session(START + i * 2 * MINUTE, MINUTE, 60));
    await seed(env, (db) => setDoc(dayRef(db, 'alice', DAY_ID), day));
    const s200 = session(START + 199 * 2 * MINUTE, MINUTE, 60);
    await assertSucceeds(write(withAdded(day, s200)));
    const s201 = session(START + 200 * 2 * MINUTE, MINUTE, 60);
    await assertFails(write(withAdded(withAdded(day, s200), s201)));
  });

  it('a session is removed with its focus time (the last end stays)', async () => {
    await assertSucceeds(write(withRemoved(oneSession, KEY)));
  });

  it('refuses a removal that keeps the focus time or the count', async () => {
    await assertFails(write({ ...withRemoved(oneSession, KEY), totalSeconds: oneSession.totalSeconds }));
    await assertFails(write({ ...withRemoved(oneSession, KEY), sessionCount: 1 }));
  });

  it('refuses a removal that moves the last end', async () => {
    await assertFails(write({ ...withRemoved(oneSession, KEY), lastEnd: 0 }));
  });

  it("refuses removing a session that isn't there", async () => {
    await assertFails(write({ ...oneSession, changed: String(START + 5) }));
  });

  it("changes a session's category", async () => {
    await assertSucceeds(write(withCategory(oneSession, KEY, 'Reading')));
  });

  it('refuses a new category with more focus time', async () => {
    const boosted = withCategory(oneSession, KEY, 'Other');
    boosted.sessions[KEY] = { ...boosted.sessions[KEY], credited: 1810 };
    await assertFails(write({ ...boosted, totalSeconds: 1810 }));
    await assertFails(write(boosted));
  });

  it('refuses a new category that moves the session', async () => {
    const moved = withCategory(oneSession, KEY, 'Other');
    moved.sessions[KEY] = { ...moved.sessions[KEY], end: first.end + MINUTE };
    await assertFails(write(moved));
  });

  it('refuses a category that is too long', async () => {
    await assertFails(write(withCategory(oneSession, KEY, 'x'.repeat(41))));
  });

  it('is deleted only by its owner (Delete account, step 18)', async () => {
    await assertFails(deleteDoc(dayRef(as(env, 'mallory'), 'alice', DAY_ID)));
    await assertSucceeds(deleteDoc(dayRef(alice(), 'alice', DAY_ID)));
  });

  it("nobody else can add to it", async () => {
    const second = session(first.end, 20 * MINUTE, 1200);
    await assertFails(setDoc(dayRef(as(env, 'mallory'), 'alice', DAY_ID), withAdded(oneSession, second)));
  });
});
