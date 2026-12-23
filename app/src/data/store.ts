/**
 * Data layer. Screens use only the hooks and actions exported here.
 * Every change lands in this device's copy first (saved to AsyncStorage) and, when signed in, is pushed to
 * Supabase in the background; changes from other devices are pulled in. See ./sync.ts.
 */
import AsyncStorage from "@react-native-async-storage/async-storage";
import * as Crypto from "expo-crypto";
import { useSyncExternalStore } from "react";
import { AppState } from "react-native";
import { addDays, daysBetween, today, type Day } from "../lib/dates";
import { isUploaded, rememberLocal } from "../lib/photoPaths";
import { smoothLayout } from "../lib/motion";
import { moveSpan } from "../lib/spans";
import { refreshWidget, setWidgetSource, takeWidgetChecks } from "../lib/widget";
import { markWritten, readCopy, removeCopy, writeCopy } from "./localCopy";
import { rescheduleNotifications } from "./notifications";
import { applyRemoteSettings, getPrefs, settingsDirty, settingsSent } from "./prefs";
import { fromSettingsRow, toSettingsRow } from "./prefsRow";
import { seed } from "./seed";
import { applyPull, emptyOutbox, pendingCount, push, settle, sinceFor, track, upgradeOutbox, type Outbox, type Remote } from "./sync";
import type { CalEvent, Category, DB, DDay, Diary, Note, Profile, Reminder, Routine, Todo, Visibility, MoneyAccount, MoneyPlan, MoneyRecord } from "./types";
import { deleteEventIn, eventDoneDay, expandEvents, liftSpans, saveEventIn, seriesOf, shiftStart, type EventCategory, type EventScope } from "../lib/events";
import { sortNotes } from "../lib/notes";
import { normalizePlan, trimDone } from "../lib/money";

// ── session: demo (sample data, this device only) or cloud (signed in, synced) ──
type Session = { mode: "demo" } | { mode: "cloud"; userId: string; remote: Remote };
let session: Session = { mode: "demo" };
let db: DB = seed();
let outbox: Outbox = emptyOutbox();
let lastPulled: string | null = null;
const listeners = new Set<() => void>();
const notify = () => listeners.forEach((l) => l());

function set(next: DB) {
  if (session.mode === "cloud") outbox = track(db, next, outbox);
  db = next;
  notify();
  persistSoon();
  syncSoon();
  notificationsSoon();
}

let notifTimer: ReturnType<typeof setTimeout> | null = null;
function notificationsSoon() {
  if (notifTimer) clearTimeout(notifTimer);
  notifTimer = setTimeout(() => rescheduleNotifications(db), 1000);
}

const storageKey = () => (session.mode === "cloud" ? `todomate:${session.userId}` : "todomate:demo");
let persistTimer: ReturnType<typeof setTimeout> | null = null;
let widgetFrom: DB | null = null;
/** Saved a moment after the last change (only the tables that changed, see localCopy), and at once when the app is left. */
function persistNow() {
  if (persistTimer) { clearTimeout(persistTimer); persistTimer = null; }
  writeCopy(storageKey(), { db, outbox, lastPulled }).catch(() => {});
  // the home-screen widget follows the app (its to-dos and categories only)
  if (!widgetFrom || widgetFrom.todos !== db.todos || widgetFrom.categories !== db.categories || widgetFrom.routines !== db.routines) refreshWidget(db);
  widgetFrom = db;
}
function persistSoon() {
  if (persistTimer) clearTimeout(persistTimer);
  persistTimer = setTimeout(persistNow, 700);
}
AppState.addEventListener("change", (s) => { if (s !== "active" && persistTimer) persistNow(); });

const emptyDB = (userId: string): DB => ({ profile: { id: userId, nickname: "", bio: "" }, categories: [], todos: [], routines: [], ddays: [], diaries: [], reminders: [], event_categories: [], events: [], notes: [], money_accounts: [], money_plans: [], money_records: [] });

/** Loads this device's copy for the session, then (cloud) syncs. */
export async function startSession(next: Session) {
  stopSync();
  session = next;
  const parsed = await readCopy(storageKey()).catch(() => null);
  db = parsed?.db ?? (next.mode === "demo" ? seed() : emptyDB(next.userId));
  db = { ...db, routines: db.routines ?? [], diaries: db.diaries ?? [], reminders: db.reminders ?? [], event_categories: db.event_categories ?? [], events: db.events ?? [], notes: db.notes ?? [], money_accounts: db.money_accounts ?? [], money_plans: (db.money_plans ?? []).map(normalizePlan), money_records: db.money_records ?? [] }; // copies saved by older versions
  outbox = upgradeOutbox(parsed?.outbox as Parameters<typeof upgradeOutbox>[0]);
  liftOldSpans();
  lastPulled = parsed?.lastPulled ?? null;
  // A version 2 copy is already in storage: write a table again only when it changes. With no copy, or one in the
  // old one-entry form, every table is written at the next save (the old form is written in the new one right away).
  if (parsed?.v === 2) markWritten(storageKey(), db);
  else if (parsed) persistSoon();
  widgetFrom = null;
  notify();
  notificationsSoon();
  await setWidgetSource(storageKey());
  await applyWidgetChecks();
  refreshWidget(db);
  if (next.mode === "cloud") startSync();
  widgetWatch?.remove();
  widgetWatch = AppState.addEventListener("change", (s) => { if (s === "active") applyWidgetChecks(); });
}

/** To-dos checked on the home-screen widget while the app was closed: applied as if checked here, then synced. */
let widgetWatch: { remove: () => void } | null = null;
async function applyWidgetChecks() {
  const ids = await takeWidgetChecks();
  for (const id of ids) {
    const exists = id.startsWith("r:") || db.todos.some((t) => t.id === id);
    if (exists) toggleTodo(id);
  }
}

/** Signing out forgets this device's copy (the server keeps everything). */
export async function endSession() {
  stopSync();
  if (session.mode === "cloud") await removeCopy(storageKey());
  await setWidgetSource(null);
  refreshWidget(null);
  session = { mode: "demo" };
  db = emptyDB("signed-out");
  outbox = emptyOutbox();
  lastPulled = null;
  notify();
}

// ── sync runner ────────────────────────────────────────────
export type SyncStatus = { state: "idle" | "syncing" | "offline"; pending: number; lastSyncedAt?: string; rejected: { table: string; id: string; error: string }[] };
let status: SyncStatus = { state: "idle", pending: 0, rejected: [] };
const statusListeners = new Set<() => void>();
function setStatus(s: Partial<SyncStatus>) {
  status = { ...status, ...s, pending: pendingCount(outbox) };
  statusListeners.forEach((l) => l());
}
export function useSyncStatus() {
  return useSyncExternalStore((l) => { statusListeners.add(l); return () => statusListeners.delete(l); }, () => status, () => status);
}

let running = false;
let again = false;
/** Told after each sync that went through (구글 캘린더 runs its own sync after the app's). */
const synced = new Set<(info: { eventsSent: boolean }) => void>();
export const onSynced = (f: (info: { eventsSent: boolean }) => void) => { synced.add(f); return () => { synced.delete(f); }; };

export async function syncNow() {
  if (session.mode !== "cloud") return;
  if (running) { again = true; return; }
  running = true;
  const s = session;
  setStatus({ state: "syncing" });
  try {
    await uploadPendingPhotos(s.remote, s.userId);
    if (session !== s) return;
    const pending = settingsDirty();
    if (pending && s.remote.upsertSettings && (await s.remote.upsertSettings(toSettingsRow(getPrefs(), s.userId)))) settingsSent(pending);
    const pendingBefore = pendingCount(outbox);
    const { sent, rejected } = await push({ db, outbox, lastPulled }, s.remote, s.userId);
    if (session !== s) return; // signed out meanwhile
    outbox = settle(outbox, sent);
    const pulled = await s.remote.pull(sinceFor(lastPulled));
    if (session !== s) return;
    const before = db;
    db = applyPull(db, outbox, pulled);
    liftOldSpans();
    const remoteSettings = (pulled.tables as Record<string, Record<string, unknown>[] | undefined>).user_settings?.[0];
    if (remoteSettings) applyRemoteSettings(fromSettingsRow(remoteSettings));
    lastPulled = pulled.serverTime;
    // nothing new from the server: no redraw and no new notices; the copy is saved when something was sent
    if (db !== before) { notify(); notificationsSoon(); }
    if (db !== before || pendingCount(outbox) !== pendingBefore) persistSoon();
    setStatus({ state: "idle", lastSyncedAt: new Date().toISOString(), rejected: [...status.rejected, ...rejected].slice(-20) });
    const eventsSent = Object.keys(sent.upsert.events).length + Object.keys(sent.remove.events).length + Object.keys(sent.upsert.event_categories).length > 0;
    synced.forEach((f) => { try { f({ eventsSent }); } catch { /* a listener's trouble is its own */ } });
  } catch {
    setStatus({ state: "offline" });
  } finally {
    running = false;
    if (again) { again = false; syncSoon(); }
  }
}

let soon: ReturnType<typeof setTimeout> | null = null;
function syncSoon() {
  if (session.mode !== "cloud") return;
  if (soon) clearTimeout(soon);
  soon = setTimeout(syncNow, 1000); // 1 s (was 2): a change reaches the server, and Google, sooner
}
let interval: ReturnType<typeof setInterval> | null = null;
let appState: { remove: () => void } | null = null;
function startSync() {
  syncNow();
  interval = setInterval(syncNow, 60000);
  appState = AppState.addEventListener("change", (s) => { if (s === "active") syncNow(); });
}
function stopSync() {
  if (interval) clearInterval(interval);
  if (soon) clearTimeout(soon);
  appState?.remove();
  interval = null; soon = null; appState = null;
}
function subscribe(l: () => void) {
  listeners.add(l);
  return () => listeners.delete(l);
}

const snapshot = () => db;
export function useDB<T>(select: (db: DB) => T): T {
  return select(useSyncExternalStore(subscribe, snapshot, snapshot));
}

export function newId() {
  return Crypto.randomUUID();
}

const now = () => new Date().toISOString();
const byOrder = <T extends { sortOrder: number }>(a: T, b: T) => a.sortOrder - b.sortOrder;
const nextOrder = (xs: { sortOrder: number }[]) => (xs.length ? Math.max(...xs.map((x) => x.sortOrder)) + 1 : 1);

// ── selectors ──────────────────────────────────────────────
export const selectCategories = (d: DB) => [...d.categories].sort(byOrder);
export const selectActiveCategories = (d: DB) => selectCategories(d).filter((c) => !c.endedAt);
export const selectTodosOn = (day: Day) => (d: DB) => d.todos.filter((t) => t.date === day).sort(byOrder);
export const selectDDays = (d: DB) => [...d.ddays].sort(byOrder);
export const selectRoutines = (d: DB) => [...d.routines].sort(byOrder);

export { isVirtual, manualRoutinesOn, todosForDay, virtualId } from "./occurrences";
import { isVirtual, routineAlarm, todosForDay } from "./occurrences";
import { DESIGN_TRIAL } from "../lib/variant";

// ── profile ────────────────────────────────────────────────
export function updateProfile(patch: Partial<Profile>) {
  set({ ...db, profile: { ...db.profile, ...patch } });
}

// ── categories ─────────────────────────────────────────────
export function saveCategory(input: { id?: string; title: string; color: string; visibility: Visibility }) {
  if (input.id && db.categories.some((c) => c.id === input.id)) {
    set({ ...db, categories: db.categories.map((c) => (c.id === input.id ? { ...c, ...input } : c)) });
    return input.id;
  }
  const id = input.id ?? newId();
  set({ ...db, categories: [...db.categories, { id, title: input.title, color: input.color, visibility: input.visibility, sortOrder: nextOrder(db.categories) }] });
  return id;
}

export function endCategory(id: string, ended: boolean) {
  set({ ...db, categories: db.categories.map((c) => (c.id === id ? { ...c, endedAt: ended ? now() : undefined } : c)) });
}

/** Deletes the category and every to-do in it (the original's stated behaviour). */
export function deleteCategory(id: string) {
  set({ ...db, categories: db.categories.filter((c) => c.id !== id), todos: db.todos.filter((t) => t.categoryId !== id), routines: db.routines.filter((r) => r.categoryId !== id) });
}

/** Moves every to-do to another category. */
export function moveCategoryTodos(fromId: string, toId: string) {
  set({ ...db, todos: db.todos.map((t) => (t.categoryId === fromId ? { ...t, categoryId: toId } : t)), routines: db.routines.map((r) => (r.categoryId === fromId ? { ...r, categoryId: toId } : r)) });
}

/** New sortOrder for the listed ids (1, 2, 3…); rows not listed keep theirs. Unchanged rows keep their object, so sync sends only what moved. */
function reorderRows<T extends { id: string; sortOrder: number }>(rows: T[], ids: string[]): T[] {
  return rows.map((r) => { const i = ids.indexOf(r.id); return i < 0 || r.sortOrder === i + 1 ? r : { ...r, sortOrder: i + 1 }; });
}

export function reorderCategories(ids: string[]) {
  set({ ...db, categories: reorderRows(db.categories, ids) });
}

export function reorderRoutines(ids: string[]) {
  set({ ...db, routines: reorderRows(db.routines, ids) });
}

export function reorderDDays(ids: string[]) {
  set({ ...db, ddays: reorderRows(db.ddays, ids) });
}

/** To-dos within one category on one day. Routine occurrences become real rows first so their place sticks. */
export function reorderTodos(ids: string[]) {
  const real = ids.map((id) => materialize(id));
  set({ ...db, todos: reorderRows(db.todos, real) });
}

/**
 * After a drag across the day's list: each to-do takes the category it now sits under and its place there.
 * An ended category takes no new to-dos (as with adding), so a to-do dropped there stays where it was.
 * Returns false if a move was refused.
 */
export function arrangeTodos(entries: { id: string; categoryId: string }[]): boolean {
  const real = entries.map((e) => ({ ...e, id: materialize(e.id) }));
  const ended = new Set(db.categories.filter((c) => c.endedAt).map((c) => c.id));
  let ok = true;
  const target = new Map<string, string>();
  for (const e of real) {
    const cur = db.todos.find((t) => t.id === e.id);
    if (!cur) continue;
    if (cur.categoryId !== e.categoryId && ended.has(e.categoryId)) { ok = false; target.set(e.id, cur.categoryId); }
    else target.set(e.id, e.categoryId);
  }
  const order = new Map<string, number>();
  const counters = new Map<string, number>();
  for (const e of real) {
    const cat = target.get(e.id);
    if (!cat) continue;
    const n = (counters.get(cat) ?? 0) + 1;
    counters.set(cat, n);
    order.set(e.id, n);
  }
  set({
    ...db,
    todos: db.todos.map((t) => {
      const cat = target.get(t.id);
      const o = order.get(t.id);
      if (cat === undefined || o === undefined || (t.categoryId === cat && t.sortOrder === o)) return t;
      return { ...t, categoryId: cat, sortOrder: o };
    }),
  });
  return ok;
}

// ── to-dos ─────────────────────────────────────────────────
export class EndedCategoryError extends Error {}

export function addTodo(categoryId: string, date: Day | null, title: string) {
  smoothLayout();
  const cat = db.categories.find((c) => c.id === categoryId);
  if (cat?.endedAt) throw new EndedCategoryError("종료한 카테고리에는 할 일을 추가할 수 없어요.");
  const same = db.todos.filter((t) => t.categoryId === categoryId && t.date === date);
  const todo: Todo = {
    id: newId(), categoryId, title: title.trim(), date, sortOrder: nextOrder(same), isDone: false,
    memo: "", memoIsPrivate: false, timerSeconds: 0, createdAt: now(),
  };
  set({ ...db, todos: [...db.todos, todo] });
  return todo.id;
}

/** Turns a virtual routine occurrence into a real row and returns its id. Real ids pass through. */
export function materialize(id: string): string {
  if (!isVirtual(id)) return id;
  const [, routineId, day] = id.split(":");
  const existing = db.todos.find((t) => t.routineId === routineId && t.routineDate === day);
  if (existing) return existing.id;
  const v = todosForDay(db, day).find((t) => t.id === id);
  if (!v) return id;
  const row: Todo = { ...v, id: newId(), createdAt: now() };
  set({ ...db, todos: [...db.todos, row] });
  return row.id;
}

export function updateTodo(id: string, patch: Partial<Todo>) {
  set({ ...db, todos: db.todos.map((t) => (t.id === id ? { ...t, ...patch } : t)) });
}

/** A to-do of a day after today cannot be checked off yet (메인 앱, user 2026-11-23). */
export const isFutureDay = (date: Day | null | undefined) => DESIGN_TRIAL && !!date && date > today();

/** Returns false when nothing changed (a future day's to-do in the main app). */
export function toggleTodo(id: string): boolean {
  // no layout animation here: it made the clover's lobes jump on the phone (user's video); the original just flips
  const before = db.todos.find((x) => x.id === id) ?? todosForDay(db, id.split(":")[2] ?? "").find((x) => x.id === id);
  if (before && !before.isDone && isFutureDay(before.date)) return false;
  id = materialize(id);
  const t = db.todos.find((x) => x.id === id);
  if (!t) return false;
  updateTodo(id, t.isDone ? { isDone: false, doneAt: undefined } : { isDone: true, doneAt: now() });
  return true;
}

export function deleteTodo(id: string) {
  smoothLayout();
  const t = db.todos.find((x) => x.id === id);
  // A routine occurrence is kept as a skipped row so the routine does not bring it back. A manual-add routine's
  // to-do is removed instead, so the day shows the routine's "+" line again (user, 2026-11-23).
  const manual = !!t?.routineId && !!db.routines.find((r) => r.id === t.routineId)?.manualAdd;
  if (t?.routineId && !manual) set({ ...db, todos: db.todos.map((x) => (x.id === id ? { ...x, isSkipped: true } : x)) });
  else set({ ...db, todos: db.todos.filter((x) => x.id !== id) });
}

/** Add a manual-add routine as that day's to-do, titled like the routine (the user can edit it after, e.g. "운동하기: 어깨"). */
export function addRoutineTodo(routineId: string, day: Day, title?: string) {
  smoothLayout();
  const r = db.routines.find((x) => x.id === routineId);
  if (!r) return;
  const row: Todo = { id: newId(), categoryId: r.categoryId, title: title ?? r.title, date: day, sortOrder: nextOrder(db.todos.filter((x) => x.date === day)), isDone: false,
    memo: "", memoIsPrivate: false, timerSeconds: 0, routineId, routineDate: day, createdAt: now(), remindAt: routineAlarm(r.timeOfDay, day) };
  set({ ...db, todos: [...db.todos, row] });
}

// ── routines ───────────────────────────────────────────────
export function saveRoutine(input: Omit<Routine, "id" | "sortOrder"> & { id?: string }) {
  if (input.id && db.routines.some((r) => r.id === input.id)) {
    set({ ...db, routines: db.routines.map((r) => (r.id === input.id ? { ...r, ...input, id: r.id } : r)) });
    return input.id;
  }
  const id = newId();
  const same = db.routines.filter((r) => r.categoryId === input.categoryId);
  set({ ...db, routines: [...db.routines, { ...input, id, sortOrder: nextOrder(same) }] });
  return id;
}

/** Past rows stay (they keep their title and state); only the rule goes away. */
export function deleteRoutine(id: string) {
  set({ ...db, routines: db.routines.filter((r) => r.id !== id), todos: db.todos.map((t) => (t.routineId === id ? { ...t, routineId: undefined, routineDate: undefined } : t)) });
}

/** 날짜 바꾸기 */
export function moveTodo(id: string, date: Day) {
  id = materialize(id);
  const t = db.todos.find((x) => x.id === id);
  if (!t) return;
  const same = db.todos.filter((x) => x.categoryId === t.categoryId && x.date === date);
  updateTodo(id, { ...moveSpan(t, date), sortOrder: nextOrder(same) });
}

/** 여러 날 할 일 (user's feature): the last day of the to-do, or null to make it a one-day to-do again. */

/** 내일 또 하기 / 다른 날 또 하기: a fresh, unchecked copy on another day. */
export function copyTodo(id: string, date: Day) {
  smoothLayout();
  id = materialize(id);
  const t = db.todos.find((x) => x.id === id);
  if (!t) return;
  const same = db.todos.filter((x) => x.categoryId === t.categoryId && x.date === date);
  const copy: Todo = { ...t, id: newId(), ...moveSpan(t, date), isDone: false, doneAt: undefined, isImportant: undefined, timerSeconds: 0, timerStartedAt: undefined,
    photoUri: undefined, routineId: undefined, routineDate: undefined, sortOrder: nextOrder(same), createdAt: now() };
  set({ ...db, todos: [...db.todos, copy] });
}

// ── timer ──────────────────────────────────────────────────
/** Seconds recorded so far, including a running session. Survives the app being closed (only the start time is stored). */
export function timerTotal(t: Pick<Todo, "timerSeconds" | "timerStartedAt">, nowMs = Date.now()) {
  const running = t.timerStartedAt ? Math.max(0, Math.floor((nowMs - Date.parse(t.timerStartedAt)) / 1000)) : 0;
  return t.timerSeconds + running;
}

/** Starts this to-do's timer and stops any other running one (one timer at a time). */
export function startTimer(id: string) {
  id = materialize(id);
  const stamp = now();
  set({
    ...db,
    todos: db.todos.map((t) =>
      t.id === id ? { ...t, timerStartedAt: stamp } : t.timerStartedAt ? { ...t, timerSeconds: timerTotal(t), timerStartedAt: undefined } : t,
    ),
  });
}

export function pauseTimer(id: string) {
  set({ ...db, todos: db.todos.map((t) => (t.id === id && t.timerStartedAt ? { ...t, timerSeconds: timerTotal(t), timerStartedAt: undefined } : t)) });
}

export function resetTimer(id: string) {
  updateTodo(id, { timerSeconds: 0, timerStartedAt: undefined });
}

export const copyTodoTomorrow = (id: string) => {
  id = materialize(id);
  const t = db.todos.find((x) => x.id === id);
  if (t) copyTodo(id, addDays(t.date ?? today(), 1));
};

// ── photos ─────────────────────────────────────────────────
export function setTodoPhoto(id: string, uri: string | null) {
  id = materialize(id);
  updateTodo(id, { photoUri: uri ?? undefined });
}

/**
 * Uploads photos that are still only on this device and swaps their local URI for the stored path, so other devices
 * can show them. Runs at the start of each sync; a failed upload is retried next time.
 */
async function uploadPendingPhotos(remote: Remote, userId: string) {
  if (!remote.uploadImage) return;
  const up = remote.uploadImage;
  const stamp = Date.now();
  for (const t of db.todos.filter((x) => x.photoUri && !isUploaded(x.photoUri))) {
    const path = `${userId}/${t.id}-${stamp}.jpg`;
    if (await up("todo-photos", path, t.photoUri!)) {
      const cur = db.todos.find((x) => x.id === t.id);
      rememberLocal(`todo-photos/${path}`, t.photoUri!);
      if (cur?.photoUri === t.photoUri) updateTodo(t.id, { photoUri: `todo-photos/${path}` });
    }
  }
  const avatar = db.profile.avatarUri;
  if (avatar && !isUploaded(avatar)) {
    const path = `${userId}/avatar-${stamp}.jpg`;
    if (await up("avatars", path, avatar) && db.profile.avatarUri === avatar && rememberLocal(`avatars/${path}`, avatar)) updateProfile({ avatarUri: `avatars/${path}` });
  }
  for (const d of db.diaries.filter((x) => x.imagePaths.some((u) => !isUploaded(u)))) {
    const next: string[] = [];
    for (const [i, u] of d.imagePaths.entries()) {
      if (isUploaded(u)) { next.push(u); continue; }
      const path = `${userId}/${d.id}-${stamp}-${i}.jpg`;
      const ok = await up("diary-images", path, u);
      if (ok) rememberLocal(`diary-images/${path}`, u);
      next.push(ok ? `diary-images/${path}` : u);
    }
    const cur = db.diaries.find((x) => x.id === d.id);
    if (cur && cur.imagePaths.join() === d.imagePaths.join()) set({ ...db, diaries: db.diaries.map((x) => (x.id === d.id ? { ...x, imagePaths: next } : x)) });
  }
}

// ── many at once (리스트 메뉴, 할 일 선택) ─────────────────
/** 보관함: to-dos without a date. */
export const selectInbox = (d: DB) => d.todos.filter((t) => t.date === null && !t.isSkipped);

/** Moves to-dos to a day (null = 보관함). Routine occurrences become real rows first. */
export function moveTodos(ids: string[], date: Day | null) {
  smoothLayout();
  const real = new Set(ids.map((id) => materialize(id)));
  let order = nextOrder(db.todos.filter((x) => x.date === date));
  set({ ...db, todos: db.todos.map((t) => (real.has(t.id) ? { ...t, ...moveSpan(t, date), sortOrder: order++ } : t)) });
}

/** Fresh, unchecked copies on another day. */
export function copyTodos(ids: string[], date: Day) {
  smoothLayout();
  const real = ids.map((id) => materialize(id));
  let order = nextOrder(db.todos.filter((x) => x.date === date));
  const copies: Todo[] = db.todos.filter((t) => real.includes(t.id)).map((t) => ({
    ...t, id: newId(), ...moveSpan(t, date), isDone: false, doneAt: undefined, isImportant: undefined, timerSeconds: 0, timerStartedAt: undefined, photoUri: undefined,
    routineId: undefined, routineDate: undefined, isSkipped: undefined, sortOrder: order++, createdAt: now(),
  }));
  set({ ...db, todos: [...db.todos, ...copies] });
}

export function deleteTodos(ids: string[]) {
  smoothLayout();
  for (const id of ids) deleteTodo(materialize(id));
}

// ── 일정 (events) ──────────────────────────────────────────
/**
 * The events as shown: a repeating event drawn out into its times (id `series~day`), a few years either side of
 * today. Worked out again only when the events change.
 */
let shownFrom: CalEvent[] | null = null;
let shown: CalEvent[] = [];
// each event's times are worked out once and kept while that event is the same object: checking one event off
// (하이브리드 모드) redraws only its own times, not every repeat of every calendar (user, 2026-12-08: slow check)
let expanded = new WeakMap<CalEvent, CalEvent[]>();
let expandedFor = "";
export const selectEvents = (d: DB): CalEvent[] => {
  if (d.events !== shownFrom) {
    shownFrom = d.events;
    const from = addDays(today(), -3 * 366), to = addDays(today(), 5 * 366);
    if (expandedFor !== from) { expanded = new WeakMap(); expandedFor = from; }
    shown = d.events.flatMap((e) => { let v = expanded.get(e); if (!v) { v = expandEvents([e], from, to); expanded.set(e, v); } return v; });
  }
  return shown;
};
/** A shown event by its id (a time of a repeating event too). */
export const findEvent = (d: DB, id: string | null | undefined) => (id ? selectEvents(d).find((e) => e.id === id) ?? d.events.find((e) => e.id === id) : undefined);
export type { EventScope };

/** 여러 날 할 일 from before 일정 (this phone, or pulled from the server) become events; see liftSpans. */
function liftOldSpans() {
  if (!db.todos.some((t) => t.endDate)) return;
  const color = new Map(db.categories.map((x) => [x.id, x.color]));
  const { events, lifted } = liftSpans(db.todos, (id) => color.get(id) ?? "#4A90E2");
  if (!lifted.size) {
    // ends set to "one day again" (null): just drop the field
    db = { ...db, todos: db.todos.map((t) => (t.endDate === undefined ? t : (({ endDate: _, ...rest }) => rest)(t))) };
    return;
  }
  const have = new Set(db.events.map((e) => e.id));
  const next: DB = { ...db, todos: db.todos.filter((t) => !lifted.has(t.id)), events: [...db.events, ...events.filter((e) => !have.has(e.id))] };
  if (session.mode === "cloud") outbox = track(db, next, outbox);
  db = next;
  persistSoon();
  syncSoon();
}

export function saveEvent(input: Omit<CalEvent, "id"> & { id?: string }, scope: EventScope = "all"): string {
  const r = saveEventIn(db.events, input, scope, newId);
  set({ ...db, events: r.events });
  return r.id;
}

/** 중요한 날: long-pressing a to-do's check turns it on and off (a routine day becomes a real row first). */
export function toggleImportant(id: string): boolean {
  id = materialize(id);
  const t = db.todos.find((x) => x.id === id);
  if (!t) return false;
  updateTodo(id, { isImportant: !t.isImportant });
  return !t.isImportant;
}

/** 강조: an event's glow on and off. */
export function toggleEventImportant(id: string): boolean {
  id = seriesOf(id); // a repeating event: all its times
  const e = db.events.find((x) => x.id === id);
  if (!e) return false;
  set({ ...db, events: db.events.map((x) => (x.id === id ? { ...x, important: !x.important } : x)) });
  return !e.important;
}

export function moveEvent(id: string, start: Day) {
  const occ = id.includes("~") ? findEvent(db, id) : undefined;
  if (occ) { saveEvent({ ...occ, ...shiftStart(occ, start) }, "one"); return; } // one time of a repeat, moved on its own
  set({ ...db, events: db.events.map((e) => (e.id === id ? { ...e, ...shiftStart(e, start) } : e)) });
}

export function deleteEvent(id: string, scope: EventScope = "all") {
  set({ ...db, events: deleteEventIn(db.events, id, scope) });
}

// ── 일정 카테고리 (event categories) ───────────────────────
let ecFrom: EventCategory[] | null = null;
let ecSorted: EventCategory[] = [];
/** 일정 카테고리 in their order (the order also decides which events show first, user 2026-12-08). */
export const selectEventCategories = (d: DB) => {
  if (d.event_categories !== ecFrom) { ecFrom = d.event_categories; ecSorted = [...d.event_categories].sort((a, b) => a.sortOrder - b.sortOrder); }
  return ecSorted;
};
/** One place up (-1) or down (+1) in the 일정 카테고리 order. */
export function moveEventCategory(id: string, by: -1 | 1) {
  const list = [...db.event_categories].sort((a, b) => a.sortOrder - b.sortOrder);
  const i = list.findIndex((k) => k.id === id);
  const j = i + by;
  if (i < 0 || j < 0 || j >= list.length) return;
  [list[i], list[j]] = [list[j], list[i]];
  const order = new Map(list.map((k, n) => [k.id, n + 1]));
  set({ ...db, event_categories: db.event_categories.map((k) => (k.sortOrder === order.get(k.id) ? k : { ...k, sortOrder: order.get(k.id)! })) });
}
export function saveEventCategory(input: Omit<EventCategory, "id" | "sortOrder"> & { id?: string }): string {
  if (input.id && db.event_categories.some((k) => k.id === input.id)) {
    set({ ...db, event_categories: db.event_categories.map((k) => (k.id === input.id ? { ...k, ...input, id: k.id } : k)) });
    return input.id;
  }
  const id = newId();
  const sortOrder = Math.max(0, ...db.event_categories.map((k) => k.sortOrder)) + 1;
  set({ ...db, event_categories: [...db.event_categories, { title: input.title, color: input.color, id, sortOrder }] });
  return id;
}
/** Removing a category leaves its events without one (as the server does). */
export function deleteEventCategory(id: string) {
  set({
    ...db,
    event_categories: db.event_categories.filter((k) => k.id !== id),
    events: db.events.map((e) => (e.categoryId === id ? { ...e, categoryId: null } : e)),
  });
}

// ── d-days ─────────────────────────────────────────────────
export { ddayLabel, isDDayOn, isDDayToday, nextOccurrence } from "./dday";

export function saveDDay(input: Omit<DDay, "id" | "sortOrder"> & { id?: string }) {
  if (input.id && db.ddays.some((d) => d.id === input.id)) {
    set({ ...db, ddays: db.ddays.map((d) => (d.id === input.id ? { ...d, ...input, id: d.id } : d)) });
    return input.id;
  }
  const id = newId();
  set({ ...db, ddays: [...db.ddays, { ...input, id, sortOrder: nextOrder(db.ddays) }] });
  return id;
}

export function deleteDDay(id: string) {
  set({ ...db, ddays: db.ddays.filter((d) => d.id !== id) });
}

// ── diary ──────────────────────────────────────────────────
export const selectDiary = (day: Day) => (d: DB) => d.diaries.find((x) => x.date === day);

/** One diary per day: creates it on first save, updates it after. Saving an empty one removes it. */
export function saveDiary(day: Day, patch: Partial<Omit<Diary, "id" | "date">>) {
  const existing = db.diaries.find((x) => x.date === day);
  const next: Diary = { id: existing?.id ?? newId(), date: day, body: "", visibility: "private", imagePaths: [], ...existing, ...patch };
  const empty = !next.body.trim() && !next.emoji && !next.imagePaths.length && !next.song;
  if (empty) {
    if (existing) set({ ...db, diaries: db.diaries.filter((x) => x.id !== existing.id) });
    return;
  }
  set({ ...db, diaries: existing ? db.diaries.map((x) => (x.id === existing.id ? next : x)) : [...db.diaries, next] });
}

export function deleteDiary(day: Day) {
  set({ ...db, diaries: db.diaries.filter((x) => x.date !== day) });
}

// ── reminders and alarms ───────────────────────────────────
export const selectReminders = (d: DB) => [...d.reminders].sort((a, b) => a.timeOfDay.localeCompare(b.timeOfDay));

export function addReminder(timeOfDay: string) {
  if (db.reminders.some((r) => r.timeOfDay === timeOfDay)) return false;
  set({ ...db, reminders: [...db.reminders, { id: newId(), timeOfDay }] });
  return true;
}

/** 하루 알림: change a time (false when that time is already there). */
export function setReminderTime(id: string, timeOfDay: string) {
  if (db.reminders.some((r) => r.timeOfDay === timeOfDay && r.id !== id)) return false;
  set({ ...db, reminders: db.reminders.map((r) => (r.id === id ? { ...r, timeOfDay } : r)) });
  return true;
}

export function deleteReminder(id: string) {
  set({ ...db, reminders: db.reminders.filter((r) => r.id !== id) });
}

/** Alarm at a time on the to-do's own day; null clears it. */
export function setTodoAlarm(id: string, timeOfDay: string | null) {
  id = materialize(id);
  const t = db.todos.find((x) => x.id === id);
  if (!t) return;
  if (!timeOfDay) return updateTodo(id, { remindAt: undefined });
  const [y, m, d] = (t.date ?? today()).split("-").map(Number);
  const [hh, mm] = timeOfDay.split(":").map(Number);
  updateTodo(id, { remindAt: new Date(y, m - 1, d, hh, mm).toISOString() });
}

export type { Category, DDay, Diary, Profile, Reminder, Routine, Todo };

/** 개인정보 보호 → 모든 일기의 공개설정 변경 (original): one visibility for every diary at once. */
export function setAllDiaryVisibility(visibility: Diary["visibility"]) {
  set({ ...db, diaries: db.diaries.map((d) => (d.visibility === visibility ? d : { ...d, visibility })) });
}

/** The signed-in user's id, or null in demo mode (friends features then run on sample people). */
export const sessionUserId = () => (session.mode === "cloud" ? session.userId : null);

/** This device's data right now (outside React). */
export const getDB = () => db;

// ───────── 메모장 (메인 앱, 2026-12-07) ─────────
/** Pinned first, then the latest changed. */
let notesFrom: Note[] | null = null;
let notesSorted: Note[] = [];
export const selectNotes = (d: DB): Note[] => {
  if (d.notes !== notesFrom) { notesFrom = d.notes; notesSorted = sortNotes(d.notes ?? []); }
  return notesSorted;
};
export function saveNote(input: Partial<Note> & { id?: string }): string {
  const at = now();
  if (input.id && db.notes.some((n) => n.id === input.id)) {
    set({ ...db, notes: db.notes.map((n) => (n.id === input.id ? { ...n, ...input, id: n.id, updatedAt: at } : n)) });
    return input.id;
  }
  const id = input.id ?? newId();
  set({ ...db, notes: [...db.notes, { title: "", body: "", pinned: false, color: null, ...input, id, updatedAt: at, createdAt: at }] });
  return id;
}
// 자산 (메인 앱, user 2026-12-12)
export function saveMoneyAccount(input: Partial<MoneyAccount> & { id?: string }): string {
  const at = now();
  const old = input.id ? db.money_accounts.find((a) => a.id === input.id) : undefined;
  // 주 계좌 (user, 2026-12-12): just one; the first account is it until another is picked
  const mainOff = (xs: MoneyAccount[], keep: string) => (input.isMain ? xs.map((a) => (a.id !== keep && a.isMain ? { ...a, isMain: false } : a)) : xs);
  if (old) {
    // the day the amounts were last set moves only when the amount itself changes
    const amountChanged = input.amount !== undefined && input.amount !== old.amount;
    set({ ...db, money_accounts: mainOff(db.money_accounts.map((a) => (a.id === old.id ? { ...a, ...input, id: a.id, updatedAt: amountChanged ? at : a.updatedAt } : a)), old.id) });
    return old.id;
  }
  const id = input.id ?? newId();
  const sortOrder = Math.max(0, ...db.money_accounts.map((a) => a.sortOrder)) + 1;
  const isMain = input.isMain ?? !db.money_accounts.some((a) => a.isMain);
  set({ ...db, money_accounts: mainOff([...db.money_accounts, { name: "", amount: 0, spendable: true, sortOrder, ...input, isMain, id, updatedAt: at }], id) });
  return id;
}
export function deleteMoneyAccount(id: string) {
  const gone = db.money_accounts.find((a) => a.id === id);
  let rest = db.money_accounts.filter((a) => a.id !== id);
  // the 주 계좌 deleted: the first one left takes over
  if (gone?.isMain && rest.length && !rest.some((a) => a.isMain)) {
    const first = [...rest].sort((a, b) => a.sortOrder - b.sortOrder)[0];
    rest = rest.map((a) => (a.id === first.id ? { ...a, isMain: true } : a));
  }
  set({ ...db, money_accounts: rest });
}
/** 계좌 순서 (user, 2026-12-12): one place up (-1) or down (+1). */
export function moveMoneyAccount(id: string, dir: -1 | 1) {
  const xs = [...db.money_accounts].sort((a, b) => a.sortOrder - b.sortOrder);
  const i = xs.findIndex((a) => a.id === id), j = i + dir;
  if (i < 0 || j < 0 || j >= xs.length) return;
  [xs[i], xs[j]] = [xs[j], xs[i]];
  const order = new Map(xs.map((a, k) => [a.id, k + 1]));
  set({ ...db, money_accounts: db.money_accounts.map((a) => (a.sortOrder === order.get(a.id) ? a : { ...a, sortOrder: order.get(a.id)! })) });
}
export function saveMoneyRecord(input: Partial<MoneyRecord> & { id?: string }): string {
  const old = input.id ? db.money_records.find((r) => r.id === input.id) : undefined;
  if (old) {
    set({ ...db, money_records: db.money_records.map((r) => (r.id === old.id ? { ...r, ...input, id: r.id } : r)) });
    return old.id;
  }
  const id = input.id ?? newId();
  set({ ...db, money_records: [...db.money_records, { kind: "out", amount: 0, accountId: null, toAccountId: null, title: "", category: "etc", day: today(), planId: null, planPeriod: null, recordedAt: now(), ...input, id }] });
  return id;
}
export function deleteMoneyRecord(id: string) {
  set({ ...db, money_records: db.money_records.filter((r) => r.id !== id) });
}
export function saveMoneyPlan(input: Partial<MoneyPlan> & { id?: string }): string {
  const old = input.id ? db.money_plans.find((p) => p.id === input.id) : undefined;
  if (old) {
    set({ ...db, money_plans: db.money_plans.map((p) => (p.id === old.id ? { ...p, ...input, id: p.id } : p)) });
    return old.id;
  }
  const id = input.id ?? newId();
  const sortOrder = Math.max(0, ...db.money_plans.map((p) => p.sortOrder)) + 1;
  set({ ...db, money_plans: [...db.money_plans, { title: "", amount: 0, direction: "out", repeat: "monthly", every: 1, start: today(), noDate: false, doneMonths: [], sortOrder, category: "etc", ...input, id }] });
  return id;
}
export function deleteMoneyPlan(id: string) {
  set({ ...db, money_plans: db.money_plans.filter((p) => p.id !== id) });
}
/**
 * Mark a plan as gone out this period, or not. Marking it leaves a 지출 record for what was still to go out (`out`:
 * the amount and its account), so the money leaves that account (user, 2026-12-12); unmarking takes the record away.
 */
export function toggleMoneyPlanDone(id: string, month: string, out?: { amount: number; accountId: string | null; toAccountId?: string | null }) {
  const p = db.money_plans.find((x) => x.id === id);
  if (!p) return;
  const on = !p.doneMonths.includes(month);
  const done = new Set(p.doneMonths);
  if (on) done.add(month); else done.delete(month);
  const plans = db.money_plans.map((x) => (x.id === id ? { ...x, doneMonths: trimDone([...done], today()) } : x));
  let records = db.money_records.filter((r) => !(r.planId === id && r.planPeriod === month));
  if (on && out && out.amount > 0) {
    // an 이체 marked as done leaves an 옮김 record: out of one account, into the other (user, 2026-12-21)
    const move = p.direction === "move";
    records = [...records, { id: newId(), kind: move ? "move" : "out", amount: out.amount, accountId: out.accountId, toAccountId: move ? out.toAccountId ?? p.toAccountId ?? null : null, title: p.title, category: p.category, day: today(), planId: id, planPeriod: month, recordedAt: now() }];
  }
  set({ ...db, money_plans: plans, money_records: records });
}

/**
 * 매일 묻기 (user, 2026-12-14): one day of a daily fixed spending answered. "나갔어요" leaves a 지출 record from its
 * account on that day; "안 나갔어요" only marks the day, so it no longer counts as still to go out.
 */
export function answerDailySpend(id: string, date: string, gone: boolean, accountId: string | null) {
  const p = db.money_plans.find((x) => x.id === id);
  if (!p) return;
  const keys = p.doneMonths.filter((k) => k !== `d:${date}` && k !== `x:${date}`);
  keys.push(`${gone ? "d" : "x"}:${date}`);
  const plans = db.money_plans.map((x) => (x.id === id ? { ...x, doneMonths: trimDone(keys, today()) } : x));
  let records = db.money_records.filter((r) => !(r.planId === id && r.planPeriod === `d:${date}`));
  const move = p.direction === "move"; // a daily 이체 leaves an 옮김 record
  if (gone && p.amount > 0) records = [...records, { id: newId(), kind: move ? "move" : "out", amount: p.amount, accountId, toAccountId: move ? p.toAccountId ?? null : null, title: p.title, category: p.category, day: date, planId: id, planPeriod: `d:${date}`, recordedAt: now() }];
  set({ ...db, money_plans: plans, money_records: records });
}

/** Take back one day's answer: it is asked again, and the record it left is gone. */
export function unanswerDailySpend(id: string, date: string) {
  set({ ...db,
    money_plans: db.money_plans.map((x) => (x.id === id ? { ...x, doneMonths: x.doneMonths.filter((k) => k !== `d:${date}` && k !== `x:${date}`) } : x)),
    money_records: db.money_records.filter((r) => !(r.planId === id && r.planPeriod === `d:${date}`)) });
}

export function deleteNote(id: string) {
  set({ ...db, notes: db.notes.filter((n) => n.id !== id) });
}

/** 하이브리드 모드: check an event (that day's time of a repeat) off, or back on. Returns false for a day still to come. */
export function toggleEventDone(e: Pick<CalEvent, "id" | "occurrence" | "startDate" | "doneEachDay">, shownOn?: Day): boolean {
  const day = eventDoneDay(e, shownOn);
  if (isFutureDay(day)) return false;
  const id = seriesOf(e.id);
  set({ ...db, events: db.events.map((x) => {
    if (x.id !== id) return x;
    const done = new Set(x.doneDates ?? []);
    if (done.has(day)) done.delete(day); else done.add(day);
    return { ...x, doneDates: [...done].sort() };
  }) });
  return true;
}
