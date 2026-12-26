// Shared helpers for the rules tests (Part C step 17).
//
// Every helper here writes exactly what the Android app writes (FirestoreGroupRepository,
// DayDocumentMapper), so "the app's own write is allowed" is tested with the app's real shapes.
// The people are made-up user IDs: alice, bob, carol (friends) and mallory (someone who tries
// to cheat or snoop).

import { readFileSync } from 'node:fs';
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import {
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  increment,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  setLogLevel,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';

export const MINUTE = 60_000;
export const HOUR = 60 * MINUTE;
export const DAY = 24 * HOUR;

/**
 * Starts a test environment with the repo's firestore.rules loaded into the emulator.
 * RULES_FILE (optional) loads another file instead: a deliberately weakened copy should make
 * some test fail, which shows the tests really check that rule.
 */
export async function rulesEnv() {
  // Refused writes are the point of most tests: keep the SDK from printing a warning for each.
  setLogLevel('error');
  const file = process.env.RULES_FILE ?? new URL('../../firestore.rules', import.meta.url);
  return initializeTestEnvironment({
    projectId: 'demo-stoic',
    firestore: { rules: readFileSync(file, 'utf8') },
  });
}

/** The Firestore of a signed-in person (their user ID is [uid]). */
export function as(env, uid) {
  return env.authenticatedContext(uid).firestore();
}

/** Writes documents with the rules switched off, to set up a test. */
export function seed(env, write) {
  return env.withSecurityRulesDisabled((context) => write(context.firestore()));
}

/** Reads with the rules switched off, to check what is really stored. */
export async function peek(env, read) {
  let result;
  await env.withSecurityRulesDisabled(async (context) => {
    result = await read(context.firestore());
  });
  return result;
}

// ---- Dates as the rules see them ----

/** yyyymmdd of a moment, in a UTC offset given in minutes (the rules' dayNumber when tz = 0). */
export function dayNumber(ms, tzMinutes = 0) {
  const d = new Date(ms + tzMinutes * MINUTE);
  return d.getUTCFullYear() * 10000 + (d.getUTCMonth() + 1) * 100 + d.getUTCDate();
}

/** Today in UTC, as yyyymmdd. */
export function today() {
  return dayNumber(Date.now());
}

/** This week's Monday in UTC, as yyyymmdd. */
export function thisMonday() {
  const now = new Date();
  const back = (now.getUTCDay() + 6) % 7; // days since Monday
  return dayNumber(Date.now() - back * DAY);
}

// ---- Day documents: stats/{uid}/days/{yyyymmdd} ----

/** One session as the app stores it: times in ms, focus time in seconds, tz = UTC offset in minutes. */
export function session(start, lengthMs, credited, { category = 'Maths', tz = 330 } = {}) {
  return { start, end: start + lengthMs, credited, category, tz };
}

/** The day [day] of [uid]. */
export function dayRef(db, uid, day) {
  return doc(db, 'stats', uid, 'days', String(day));
}

/** An empty day, as the app starts one. */
export function emptyDay() {
  return { totalSeconds: 0, sessionCount: 0, lastEnd: 0, sessions: {}, changed: '' };
}

/** [before] with session [s] added, as DayRules.add writes it. */
export function withAdded(before, s) {
  const key = String(s.start);
  return {
    totalSeconds: before.totalSeconds + s.credited,
    sessionCount: before.sessionCount + 1,
    lastEnd: s.end,
    changed: key,
    sessions: { ...before.sessions, [key]: s },
  };
}

/** [before] without the session [key], as DayRules.remove writes it (the last end stays). */
export function withRemoved(before, key) {
  const sessions = { ...before.sessions };
  const old = sessions[key];
  delete sessions[key];
  return {
    totalSeconds: before.totalSeconds - old.credited,
    sessionCount: before.sessionCount - 1,
    lastEnd: before.lastEnd,
    changed: key,
    sessions,
  };
}

/** [before] with the session [key] in a new category, as DayRules.recategorize writes it. */
export function withCategory(before, key, category) {
  return {
    ...before,
    changed: key,
    sessions: { ...before.sessions, [key]: { ...before.sessions[key], category } },
  };
}

// ---- Study groups (FirestoreGroupRepository) ----

/** A new member line (newMember in the app). */
export function memberLine(name, code, overrides = {}) {
  return {
    name,
    code,
    joinedAt: serverTimestamp(),
    weekStart: thisMonday(),
    weekSeconds: 0,
    todayDate: today(),
    todaySeconds: 0,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

/** Making a group: the group, its invite code, the maker's line and their list entry, in one batch. */
export async function makeGroup(db, uid, { gid, code, name = 'Night Owls', me = 'Alice' }) {
  // The app first checks the code isn't taken (a read anyone signed in may do).
  await getDoc(doc(db, 'inviteCodes', code));
  const batch = writeBatch(db);
  batch.set(doc(db, 'groups', gid), {
    name,
    code,
    createdBy: uid,
    createdAt: serverTimestamp(),
    memberCount: 1,
  });
  batch.set(doc(db, 'inviteCodes', code), { groupId: gid, name });
  batch.set(doc(db, 'groups', gid, 'members', uid), memberLine(me, code));
  batch.set(doc(db, 'users', uid, 'groups', gid), { joinedAt: serverTimestamp() });
  return batch.commit();
}

/** Joining: one more member, the new line (carrying the code) and the list entry, in one batch. */
export function joinGroup(db, uid, gid, code, me) {
  const batch = writeBatch(db);
  batch.update(doc(db, 'groups', gid), { memberCount: increment(1) });
  batch.set(doc(db, 'groups', gid, 'members', uid), memberLine(me, code));
  batch.set(doc(db, 'users', uid, 'groups', gid), { joinedAt: serverTimestamp() });
  return batch.commit();
}

/** Looking a code up, as the Join dialog does: the group's ID and name, or null. */
export async function findByCode(db, code) {
  const snapshot = await getDoc(doc(db, 'inviteCodes', code));
  return snapshot.exists() ? snapshot.data() : null;
}

/**
 * Leaving, as the app does: first the notes (the last member takes all of them, anyone else the
 * ones they sent and got), then one transaction for the count (or the group and its code), the
 * line and the list entry.
 */
export async function leaveGroup(db, uid, gid) {
  const ref = doc(db, 'groups', gid);
  const notes = collection(db, 'groups', gid, 'notes');
  const count = (await getDoc(ref)).data()?.memberCount ?? 1;
  const old =
    count <= 1
      ? (await getDocs(notes)).docs
      : [
          ...(await getDocs(query(notes, where('to', '==', uid)))).docs,
          ...(await getDocs(query(notes, where('from', '==', uid)))).docs,
        ];
  const ids = [...new Set(old.map((d) => d.id))];
  if (ids.length > 0) {
    const batch = writeBatch(db);
    ids.forEach((id) => batch.delete(doc(notes, id)));
    await batch.commit();
  }
  return runTransaction(db, async (tx) => {
    const snapshot = await tx.get(ref);
    const now = snapshot.data()?.memberCount ?? 1;
    if (now <= 1) {
      tx.delete(ref);
      const code = snapshot.data()?.code;
      if (code) tx.delete(doc(db, 'inviteCodes', code));
    } else {
      tx.update(ref, { memberCount: increment(-1) });
    }
    tx.delete(doc(db, 'groups', gid, 'members', uid));
    tx.delete(doc(db, 'users', uid, 'groups', gid));
  });
}

/** A cheer or nudge, as StudyGroups.send writes it (the ID makes it one of each a day per pair). */
export function noteId(type, from, to, day) {
  return `${type}_${from}_${to}_${day}`;
}

export function noteRef(db, gid, id) {
  return doc(db, 'groups', gid, 'notes', id);
}

export function note(type, from, fromName, to, day = today()) {
  return { type, from, fromName, to, day, at: serverTimestamp() };
}

// ---- Following (FirestoreFollowRepository, Tier 2 S1) ----

/** A person's card: users/{uid}. */
export function card(name, code, approve = true) {
  return { name, approve, code, updatedAt: serverTimestamp() };
}

/** The first card, made with its follow code in one batch (the app first checks the code is free). */
export async function makeCard(db, uid, { name, code, approve = true }) {
  await getDoc(doc(db, 'followCodes', code));
  const batch = writeBatch(db);
  batch.set(doc(db, 'users', uid), card(name, code, approve));
  batch.set(doc(db, 'followCodes', code), { uid });
  return batch.commit();
}

/** A later card: a new name or approve setting, the same code. */
export function updateCard(db, uid, { name, code, approve = true }) {
  return setDoc(doc(db, 'users', uid), card(name, code, approve));
}

export function followRef(db, from, to) {
  return doc(db, 'follows', `${from}_${to}`);
}

/** Following, or asking to: the state the target's card calls for, as Following.follow writes it. */
export async function follow(db, from, to) {
  const target = await getDoc(doc(db, 'users', to));
  const state = target.data()?.approve === false ? 'following' : 'requested';
  await setDoc(followRef(db, from, to), { from, to, state, at: serverTimestamp() });
  return state;
}

/** Accepting a request. */
export function accept(db, from, to) {
  return updateDoc(followRef(db, from, to), { state: 'following', at: serverTimestamp() });
}

/** What FollowPublisher writes for followers. */
export function followStats(overrides = {}) {
  return {
    weekStart: thisMonday(),
    weekSeconds: 3 * 3600,
    streakDays: 4,
    streakDay: today(),
    totalSeconds: 80 * 3600,
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

export { deleteDoc };

// ---- Feed (Tier 2 S2): what FirestoreFeedRepository writes ----

/** A card ID as the app makes them: 20 letters and digits. */
export function cardId(n) {
  return `card${String(n).padStart(16, '0')}`;
}

/** One shared session as the app stores it (no clock time, the focus chart in whole percents). */
export function feedCard(rev, overrides = {}) {
  return {
    rev,
    day: today(),
    part: 'evening',
    title: 'Evening Study',
    category: 'Study',
    focusSeconds: 2400,
    pauses: 1,
    breakMinutes: 5,
    blocks: [100, 100, 90, 100, 0, 40, 100, 100, 100, 85, 100, 100],
    ...overrides,
  };
}

/**
 * FirestoreFeedRepository.publish: one transaction that reads the header, writes the changed cards
 * at the new revision, deletes the ones gone and writes the header listing them.
 */
export function publishFeed(db, uid, name, { write = [], remove = [], cardOverrides = {} } = {}) {
  return runTransaction(db, async (tx) => {
    const headerRef = doc(db, 'feeds', uid);
    const old = (await tx.get(headerRef)).data();
    const rev = (old?.rev ?? 0) + 1;
    const cards = { ...(old?.cards ?? {}) };
    remove.forEach((id) => delete cards[id]);
    write.forEach((id) => (cards[id] = rev));
    tx.set(headerRef, { name, rev, cards });
    write.forEach((id) => tx.set(doc(db, 'feeds', uid, 'cards', id), feedCard(rev, cardOverrides)));
    remove.forEach((id) => tx.delete(doc(db, 'feeds', uid, 'cards', id)));
  });
}

// ---- Kudos (Tier 2 S3): what FirestoreFeedRepository writes ----

/** feeds/{author}/cards/{card}/kudos/{giver} */
export function kudosRef(db, author, card, giver) {
  return doc(db, 'feeds', author, 'cards', card, 'kudos', giver);
}

/** feeds/{author}/tally/kudos */
export function tallyRef(db, author) {
  return doc(db, 'feeds', author, 'tally', 'kudos');
}

/** Giving kudos: the kudos and the count one up, in one batch (FirestoreFeedRepository.giveKudos). */
export function giveKudos(db, giver, author, card, name, overrides = {}) {
  const batch = writeBatch(db);
  batch.set(kudosRef(db, author, card, giver), { giver, author, name, at: serverTimestamp(), ...overrides });
  batch.set(tallyRef(db, author), { cards: { [card]: increment(1) }, last: card }, { merge: true });
  return batch.commit();
}

/** Taking kudos back (also Delete account): the kudos gone and the count one down. */
export function takeBackKudos(db, giver, author, card) {
  const batch = writeBatch(db);
  batch.delete(kudosRef(db, author, card, giver));
  batch.set(tallyRef(db, author), { cards: { [card]: increment(-1) }, last: card }, { merge: true });
  return batch.commit();
}

/** The author clears cards that left the feed: their kudos, then their counts (FirestoreFeedRepository.clearKudos). */
export async function clearKudos(db, author, cards) {
  const batch = writeBatch(db);
  for (const card of cards) {
    const given = await getDocs(collection(db, 'feeds', author, 'cards', card, 'kudos'));
    given.docs.forEach((d) => batch.delete(d.ref));
  }
  const tally = (await getDoc(tallyRef(db, author))).data();
  if (tally) {
    const left = { ...tally.cards };
    cards.forEach((c) => delete left[c]);
    batch.set(tallyRef(db, author), { cards: left, last: tally.last });
  }
  return batch.commit();
}

/** What 0.7.0 does when sharing goes off: every card, then the header (no kudos, no count). */
export async function deleteFeedLikeVersion070(db, uid) {
  const cards = await getDocs(collection(db, 'feeds', uid, 'cards'));
  const batch = writeBatch(db);
  cards.docs.forEach((d) => batch.delete(d.ref));
  await batch.commit();
  return deleteDoc(doc(db, 'feeds', uid));
}
