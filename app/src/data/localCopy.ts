/**
 * This device's copy of the data in AsyncStorage (speed, user 2026-12-16). Version 2 keeps each table under its own
 * key ("<key>:<table>") next to a small meta entry ("<key>"), so a change writes only the tables it touched instead of
 * turning everything into one long text after every tap (and no entry grows past Android's size limit for one item).
 * Version 1 (everything in "<key>") is still read.
 */
import AsyncStorage from "@react-native-async-storage/async-storage";
import type { DB } from "./types";

export const COPY_TABLES = ["categories", "todos", "routines", "ddays", "diaries", "reminders", "event_categories", "events", "notes", "money_accounts", "money_plans", "money_records"] as const;
type CopyTable = (typeof COPY_TABLES)[number];
export type Copy = { db: DB; outbox: unknown; lastPulled: string | null };
/** What was read, and in which form (1 = the old single entry). */
export type ReadCopy = Copy & { v: 1 | 2 };

const tableKey = (key: string, t: string) => `${key}:${t}`;

export async function readCopy(key: string): Promise<ReadCopy | null> {
  const raw = await AsyncStorage.getItem(key).catch(() => null);
  if (!raw) return null;
  let meta: { v?: number; db?: DB; profile?: DB["profile"]; outbox?: unknown; lastPulled?: string | null };
  try { meta = JSON.parse(raw); } catch { return null; }
  if (meta.v !== 2) return meta.db ? { db: meta.db, outbox: meta.outbox, lastPulled: meta.lastPulled ?? null, v: 1 } : null;
  const pairs = await AsyncStorage.multiGet(COPY_TABLES.map((t) => tableKey(key, t))).catch(() => [] as readonly [string, string | null][]);
  const db = { profile: meta.profile } as DB;
  COPY_TABLES.forEach((t, i) => {
    let rows: unknown[] = [];
    try { rows = pairs[i]?.[1] ? JSON.parse(pairs[i][1]!) : []; } catch { rows = []; }
    (db as unknown as Record<string, unknown[]>)[t] = Array.isArray(rows) ? rows : [];
  });
  return { db, outbox: meta.outbox, lastPulled: meta.lastPulled ?? null, v: 2 };
}

/** What was written last, by reference: a table is written again only when its array changed. */
const written = new Map<string, { tables: Partial<Record<CopyTable, unknown>>; meta: string }>();

export async function writeCopy(key: string, copy: Copy): Promise<void> {
  const last = written.get(key) ?? { tables: {}, meta: "" };
  const pairs: [string, string][] = [];
  const tables = { ...last.tables };
  for (const t of COPY_TABLES) {
    const rows = (copy.db as unknown as Record<string, unknown[]>)[t] ?? [];
    if (last.tables[t] === rows) continue;
    pairs.push([tableKey(key, t), JSON.stringify(rows)]);
    tables[t] = rows;
  }
  // the tables first, the meta (which says "version 2") after them, so an old copy is never read as a broken new one
  const meta = JSON.stringify({ v: 2, profile: copy.db.profile, outbox: copy.outbox, lastPulled: copy.lastPulled });
  // noted before writing, so a second save right after this one does not write the same tables again
  written.set(key, { tables, meta });
  try {
    if (pairs.length) await AsyncStorage.multiSet(pairs);
    if (meta !== last.meta || pairs.length) await AsyncStorage.setItem(key, meta);
  } catch (e) {
    written.delete(key); // write everything next time
    throw e;
  }
}

export async function removeCopy(key: string): Promise<void> {
  written.delete(key);
  await AsyncStorage.multiRemove([key, ...COPY_TABLES.map((t) => tableKey(key, t))]).catch(() => {});
}

/** After loading a version 2 copy: the tables as read count as written (nothing to write again until they change). */
export function markWritten(key: string, db: DB) {
  written.set(key, { tables: Object.fromEntries(COPY_TABLES.map((t) => [t, (db as unknown as Record<string, unknown>)[t]])), meta: "" });
}
