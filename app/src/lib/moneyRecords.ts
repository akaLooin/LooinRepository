/**
 * 기록 as shown in 자산 (user, 2026-12-30: easier to read, dates and order in line). Newest day first; within a day the
 * latest time first, then the ones without a known time, last written first. Pure, for tests.
 */
import type { MoneyPlan, MoneyRecord } from "../data/types";
import { addDays, daysBetween, weekStart, type Day } from "./dates";
import type { CalEvent } from "./events";
import { periodLabel, periodOf, type Payday, type Period } from "./money";

export type RecordKind = MoneyRecord["kind"];
export type RecordLine = {
  key: string; day: string; time: string | null; at: string; kind: RecordKind; title: string; amount: number; category: string;
  accountId: string | null; toAccountId: string | null;
  /** what it opens: a written record, or the 지출 캘린더 spending it was checked off from */
  record?: MoneyRecord; plan?: MoneyPlan;
};
export type RecordDay = { day: string; lines: RecordLine[]; out: number; in: number; moved: number };

const pad = (n: number) => String(n).padStart(2, "0");
/**
 * When a record was written, as its time, if that was on its own day. One left by a fixed spending (the circle, 매일
 * 묻기) has none: the moment it was answered says nothing about when the money went.
 */
export function recordTime(r: Pick<MoneyRecord, "day" | "recordedAt" | "planId">): string | null {
  if (r.planId) return null;
  const d = new Date(r.recordedAt);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}` === r.day ? `${pad(d.getHours())}:${pad(d.getMinutes())}` : null;
}

/** The written records and the calendar spendings checked off from `start` to `end`. */
export function recordLines(records: MoneyRecord[], plans: MoneyPlan[], events: CalEvent[], start: string, end: string): RecordLine[] {
  const within = (d: string) => d >= start && d <= end;
  const byId = new Map(events.map((e) => [e.id, e]));
  const calTime = (p: MoneyPlan, day: string) => { const e = byId.get(p.dateIds?.[day] ?? p.eventId!); return e && !e.allDay && e.startTime ? e.startTime : null; };
  return [
    ...records.filter((r) => within(r.day)).map((r): RecordLine => ({ key: r.id, day: r.day, time: recordTime(r), at: r.recordedAt, kind: r.kind, amount: r.amount, category: r.category,
      title: r.title || (r.kind === "move" ? "옮김" : r.kind === "in" ? "수입" : "지출"), accountId: r.accountId, toAccountId: r.toAccountId, record: r })),
    ...plans.filter((p) => p.eventId).flatMap((p) => (p.doneDates ?? []).filter(within).map((day): RecordLine => ({ key: `${p.id}|${day}`, day, time: calTime(p, day), at: "", kind: "out", amount: p.amount,
      category: p.category, title: p.title, accountId: p.accountId ?? null, toAccountId: null, plan: p }))),
  ];
}

/** By day, in the order above. 옮김 is in neither total: the money only changed places. */
export function recordDays(lines: RecordLine[]): RecordDay[] {
  const days = new Map<string, RecordLine[]>();
  for (const l of lines) days.set(l.day, [...(days.get(l.day) ?? []), l]);
  const sum = (xs: RecordLine[], k: RecordKind) => xs.reduce((n, l) => (l.kind === k ? n + l.amount : n), 0);
  return [...days].sort(([a], [b]) => (a < b ? 1 : -1)).map(([day, xs]) => ({
    day, out: sum(xs, "out"), in: sum(xs, "in"), moved: sum(xs, "move"),
    lines: xs.sort((a, b) => Number(!a.time) - Number(!b.time) || (b.time ?? "").localeCompare(a.time ?? "") || b.at.localeCompare(a.at) || a.title.localeCompare(b.title) || a.key.localeCompare(b.key)),
  }));
}

/**
 * 기록 as a calendar (user, 2027-01-02). The month counted from payday, `back` of them before this one; each ends the
 * day before the next begins, so no day is left out or shown twice where the paydays move.
 */
export function periodBack(now: Date, payday: Payday, back: number): Period {
  let p = periodOf(now, payday);
  for (let i = 0; i < back; i++) {
    const s = p.startDate, endDate = new Date(s.getFullYear(), s.getMonth(), s.getDate() - 1), end = addDays(p.start, -1);
    const q = periodOf(endDate, payday);
    p = { ...q, end, endDate, days: daysBetween(q.start, end) + 1 };
  }
  return p;
}
/** The label with its year when that is not this year's. */
export const recordPeriodLabel = (p: Period, now: Date) => `${p.endDate.getFullYear() === now.getFullYear() ? "" : `${p.endDate.getFullYear()}년 `}${periodLabel(p)}`;

/** The period's days as weeks of 7; cells before its start and after its end are null. */
export function periodGrid(start: Day, end: Day, sundayFirst = true): (Day | null)[][] {
  const rows: (Day | null)[][] = [];
  for (let w = weekStart(start, sundayFirst); w <= end; w = addDays(w, 7))
    rows.push(Array.from({ length: 7 }, (_, i) => addDays(w, i)).map((d) => (d >= start && d <= end ? d : null)));
  return rows;
}

/** An amount short enough for a calendar cell: "48,200", "12.3만", "123만", "1.2억". Cut, never rounded up. */
export function shortWon(n: number): string {
  const unit = (x: number, u: string) => `${x < 100 ? Math.floor(x * 10) / 10 : Math.floor(x).toLocaleString("en-US")}${u}`;
  return n < 100_000 ? n.toLocaleString("en-US") : n < 100_000_000 ? unit(n / 10_000, "만") : unit(n / 100_000_000, "억");
}
