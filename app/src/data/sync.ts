/**
 * Offline-first sync. The app writes to its local copy first; this pushes what changed and pulls what other
 * devices changed. Pure functions over LocalState so two "devices" can be tested against a fake server.
 * Conflict rule: last write to reach the server wins, per row (see replica/architecture.md).
 */
import { fromRow, TABLES, toRow, type Table } from "./rows";
import type { DB } from "./types";

/** id -> change counter. A pushed id is cleared only if it did not change again while the push was in flight. */
export type Outbox = { upsert: Record<Table, Record<string, number>>; remove: Record<Table, Record<string, number>>; profile: number };
export type LocalState = { db: DB; outbox: Outbox; lastPulled: string | null };

export type PullResult = { serverTime: string; tables: Partial<Record<Table | "profiles", Record<string, unknown>[]>> };
export interface Remote {
  pull(since: string | null): Promise<PullResult>;
  upsert(table: Table | "profiles", rows: Record<string, unknown>[]): Promise<{ error?: string }>;
  softDelete(table: Table, ids: string[]): Promise<{ error?: string }>;
  /** Uploads a local photo to Storage; true when it worked. Optional so test servers can skip it. */
  uploadImage?(bucket: string, path: string, localUri: string): Promise<boolean>;
  /** Upserts this user's user_settings row; true when it worked. */
  upsertSettings?(row: Record<string, unknown>): Promise<boolean>;
}

export const emptyOutbox = (): Outbox => ({
  upsert: { categories: {}, routines: {}, todos: {}, ddays: {}, diaries: {}, reminders: {}, event_categories: {}, events: {}, notes: {}, money_accounts: {}, money_plans: {}, money_records: {} },
  remove: { categories: {}, routines: {}, todos: {}, ddays: {}, diaries: {}, reminders: {}, event_categories: {}, events: {}, notes: {}, money_accounts: {}, money_plans: {}, money_records: {} },
  profile: 0,
});

/** An outbox saved by an older version may lack newer tables. */
export function upgradeOutbox(o: Partial<Outbox> | undefined): Outbox {
  const e = emptyOutbox();
  if (!o) return e;
  return { upsert: { ...e.upsert, ...o.upsert }, remove: { ...e.remove, ...o.remove }, profile: o.profile ?? 0 };
}

let counter = 0;
const tick = () => ++counter;

/** Record what changed between two local snapshots (rows compared by reference). */
export function track(prev: DB, next: DB, outbox: Outbox): Outbox {
  const o: Outbox = { upsert: { ...outbox.upsert }, remove: { ...outbox.remove }, profile: outbox.profile };
  for (const t of TABLES) {
    if (prev[t] === next[t]) continue; // untouched table: nothing to look through
    const before = new Map(((prev[t] ?? []) as { id: string }[]).map((r) => [r.id, r]));
    const after = new Map(((next[t] ?? []) as { id: string }[]).map((r) => [r.id, r]));
    let up = o.upsert[t], rm = o.remove[t];
    for (const [id, row] of after) if (before.get(id) !== row) { up = { ...up, [id]: tick() }; if (rm[id]) { rm = { ...rm }; delete rm[id]; } }
    for (const id of before.keys()) if (!after.has(id)) { rm = { ...rm, [id]: tick() }; if (up[id]) { up = { ...up }; delete up[id]; } }
    o.upsert[t] = up;
    o.remove[t] = rm;
  }
  if (prev.profile !== next.profile) o.profile = tick();
  return o;
}

export const pendingCount = (o: Outbox) =>
  TABLES.reduce((s, t) => s + Object.keys(o.upsert[t]).length + Object.keys(o.remove[t]).length, 0) + (o.profile ? 1 : 0);

export type PushPlan = { profile: number; upsert: Record<Table, Record<string, number>>; remove: Record<Table, Record<string, number>> };

/** Supabase's answer for a table that is not there ("relation ... does not exist", "Could not find the table ... in the schema cache"). */
export const missingTable = (error: string) => /does not exist|schema cache/i.test(error) && !/column/i.test(error);

/** Supabase's answer for a column the server does not have yet ("Could not find the 'x' column of 't' in the schema cache"). */
/** An event that starts and ends at the same moment, refused by a server whose 20261221000000 SQL has not run yet: it waits too. */
export const waitsForZeroLengthSql = (table: string, row: unknown, error: string) => {
  const e = row as { startDate?: string; endDate?: string; allDay?: boolean; startTime?: string; endTime?: string };
  return table === "events" && /check constraint/i.test(error) && !e.allDay && e.startDate === e.endDate && !!e.startTime && e.startTime === e.endTime;
};
/** An 이체 or 예산 refused by a server whose 20261222000000 SQL has not run yet (only 지출/수입 allowed): it waits. */
export const waitsForMoneyPlanSql = (table: string, row: unknown, error: string) => {
  const d = (row as { direction?: string }).direction;
  return table === "money_plans" && /check constraint/i.test(error) && (d === "move" || d === "budget");
};
export const missingColumn = (error: string) => /column/i.test(error) && /does not exist|schema cache/i.test(error);

/** Sends the outbox. Returns which ids went through (with the counter they had) and which the server refused. */
export async function push(state: LocalState, remote: Remote, userId: string) {
  const sent: PushPlan = { profile: 0, upsert: emptyOutbox().upsert, remove: emptyOutbox().remove };
  const rejected: { table: string; id: string; error: string }[] = [];
  if (state.outbox.profile) {
    const r = await remote.upsert("profiles", [toRow.profiles(state.db.profile)]);
    if (!r.error) sent.profile = state.outbox.profile;
  }
  for (const t of TABLES) {
    const ids = Object.keys(state.outbox.upsert[t]);
    if (!ids.length) continue;
    const rows = (state.db[t] as { id: string }[]).filter((x) => ids.includes(x.id));
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    const conv = (x: any) => (toRow[t] as (v: unknown, u: string) => Record<string, unknown>)(x, userId);
    const r = await remote.upsert(t, rows.map(conv));
    // a table the server does not have yet (its SQL not run): keep the rows waiting instead of giving up on them
    if (r.error && missingTable(r.error)) continue;
    if (!r.error) for (const x of rows) sent.upsert[t][x.id] = state.outbox.upsert[t][x.id];
    else
      for (const x of rows) {
        // one bad row (for example a to-do in an ended category) must not block the rest
        const one = await remote.upsert(t, [conv(x)]);
        // a newer column the server lacks (its SQL not run yet): the row waits on the phone and goes later
        if (one.error && missingColumn(one.error)) continue;
        if (one.error && waitsForZeroLengthSql(t, x, one.error)) continue;
        if (one.error && waitsForMoneyPlanSql(t, x, one.error)) continue;
        if (one.error) rejected.push({ table: t, id: x.id, error: one.error });
        sent.upsert[t][x.id] = state.outbox.upsert[t][x.id];
      }
    // rows that vanished locally before the push are no longer pending
    for (const id of ids) if (!rows.some((x) => x.id === id)) sent.upsert[t][id] = state.outbox.upsert[t][id];
  }
  for (const t of [...TABLES].reverse()) {
    const ids = Object.keys(state.outbox.remove[t]);
    if (!ids.length) continue;
    const r = await remote.softDelete(t, ids);
    if (r.error && missingTable(r.error)) continue;
    if (!r.error) for (const id of ids) sent.remove[t][id] = state.outbox.remove[t][id];
  }
  return { sent, rejected };
}

/** Removes what was sent from the *current* outbox, unless the row changed again meanwhile. */
export function settle(outbox: Outbox, sent: PushPlan): Outbox {
  const o: Outbox = { upsert: { ...outbox.upsert }, remove: { ...outbox.remove }, profile: outbox.profile === sent.profile ? 0 : outbox.profile };
  for (const t of TABLES) {
    const up = { ...o.upsert[t] }, rm = { ...o.remove[t] };
    for (const [id, c] of Object.entries(sent.upsert[t])) if (up[id] === c) delete up[id];
    for (const [id, c] of Object.entries(sent.remove[t])) if (rm[id] === c) delete rm[id];
    o.upsert[t] = up;
    o.remove[t] = rm;
  }
  return o;
}

/** Nothing set: a missing field reads like null, false or an empty list (rows from the server vs this phone's). */
const unset = (v: unknown) => v == null || v === false || (Array.isArray(v) && v.length === 0);
/** Same content, with a missing field counted as the same as null, false or [] (see unset). */
export function sameValue(a: unknown, b: unknown): boolean {
  if (a === b) return true;
  if (a === undefined || b === undefined) return unset(a) && unset(b);
  if (a == null || b == null) return a == b; // eslint-disable-line eqeqeq
  if (typeof a !== "object" || typeof b !== "object") return false;
  if (Array.isArray(a) !== Array.isArray(b)) return false;
  if (Array.isArray(a)) {
    const y = b as unknown[];
    return a.length === y.length && a.every((v, i) => sameValue(v, y[i]));
  }
  const x = a as Record<string, unknown>, y = b as Record<string, unknown>;
  for (const k in x) if (!sameValue(x[k], y[k])) return false;
  for (const k in y) if (!(k in x) && !unset(y[k])) return false;
  return true;
}

/**
 * Applies pulled rows. Rows with local changes still waiting to be pushed are left alone. A pulled row with the same
 * content as this phone's keeps the phone's object, and a table with nothing new keeps its array, and nothing new at all
 * returns `db` itself (speed, user 2026-12-16: every pull, once a minute and after each change, gave the whole app
 * new data to redraw, save and plan notices for, even when the rows were the ones just sent).
 */
export function applyPull(db: DB, outbox: Outbox, pulled: PullResult): DB {
  let next: DB | null = null;
  for (const t of TABLES) {
    const rows = pulled.tables[t];
    if (!rows?.length) continue;
    const list = (db[t] ?? []) as { id: string }[];
    const map = new Map(list.map((r) => [r.id, r as unknown]));
    let changed = false;
    for (const raw of rows) {
      const id = raw.id as string;
      if (outbox.upsert[t][id] || outbox.remove[t][id]) continue;
      if (raw.deleted_at) { if (map.delete(id)) changed = true; continue; }
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      const row = (fromRow[t] as (r: any) => unknown)(raw);
      const had = map.get(id);
      if (had !== undefined && sameValue(had, row)) continue;
      map.set(id, row);
      changed = true;
    }
    if (!changed) continue;
    next = next ?? { ...db };
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    (next as any)[t] = [...map.values()];
  }
  const p = pulled.tables.profiles?.[0];
  if (p && !outbox.profile) {
    const profile = fromRow.profiles(p);
    if (!sameValue(profile, db.profile)) { next = next ?? { ...db }; next.profile = profile; }
  }
  return next ?? db;
}

/** Ask a little earlier than the last pull so rows committed during it are not missed. Upserts make repeats harmless. */
export const sinceFor = (lastPulled: string | null) => (lastPulled ? new Date(Date.parse(lastPulled) - 5000).toISOString() : null);
