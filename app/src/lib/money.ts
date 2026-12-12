// 자산 · 이번 달 여유 자금 (메인 앱, user 2026-12-12). Pure: no React Native imports.
import type { MoneyAccount, MoneyPlan, MoneyRepeat } from "../data/types";

const pad = (n: number) => String(n).padStart(2, "0");
export const monthKey = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}`;
export const daysInMonth = (d: Date) => new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();
const dim = (y: number, m: number) => new Date(y, m, 0).getDate(); // m 1..12
const ymd = (s: string) => { const [y, m, d] = s.split("-").map(Number); return { y, m, d }; };
const dayNo = (y: number, m: number, d: number) => Math.round(Date.UTC(y, m - 1, d) / 86400000);
export const dayKey = (y: number, m: number, d: number) => `${y}-${pad(m)}-${pad(d)}`;

/** "1,234,000원" */
export const won = (n: number) => `${n < 0 ? "-" : ""}${Math.abs(Math.round(n)).toLocaleString("en-US")}원`;
/** Digits typed with or without commas → a whole number, or null. */
export const parseWon = (s: string): number | null => {
  const digits = s.replace(/[^0-9]/g, "");
  return digits ? Math.min(Number(digits), 999_999_999_999) : null;
};
/** As typed into an amount field: digits with commas ("1500000" → "1,500,000"). */
export const commaDigits = (s: string) => {
  const n = parseWon(s);
  return n === null ? "" : n.toLocaleString("en-US");
};

const REPEATS: MoneyRepeat[] = ["once", "daily", "weekly", "monthly", "yearly"];
/** Plans kept by the first version (month + day) become repeats: every month on that day, or once in that month. */
// eslint-disable-next-line @typescript-eslint/no-explicit-any
export function normalizePlan(p: any): MoneyPlan {
  const base = { id: p.id, title: p.title ?? "", amount: Number(p.amount ?? 0), direction: p.direction === "in" ? "in" as const : "out" as const,
    doneMonths: Array.isArray(p.doneMonths) ? p.doneMonths : [], sortOrder: Number(p.sortOrder ?? 0) };
  if (REPEATS.includes(p.repeat) && typeof p.start === "string" && /^\d{4}-\d{2}-\d{2}/.test(p.start)) {
    return { ...base, repeat: p.repeat, every: Math.max(1, Number(p.every) || 1), start: p.start.slice(0, 10), noDate: !!p.noDate };
  }
  const day = p.day == null ? null : Math.min(31, Math.max(1, Number(p.day)));
  if (typeof p.month === "string" && /^\d{4}-\d{2}$/.test(p.month)) {
    const { y, m } = ymd(`${p.month}-01`);
    return { ...base, repeat: "once", every: 1, start: dayKey(y, m, Math.min(day ?? 1, dim(y, m))), noDate: day == null };
  }
  return { ...base, repeat: "monthly", every: 1, start: `2026-01-${pad(day ?? 1)}`, noDate: false }; // January has every day 1..31
}

/** The days (1..31) of month `m` of year `y` on which a plan goes out; 0 = some time that month (no date). */
export function occurrences(p: MoneyPlan, y: number, m: number): number[] {
  const s = ymd(p.start);
  const n = dim(y, m);
  const every = Math.max(1, p.every);
  const months = (y * 12 + m) - (s.y * 12 + s.m);
  switch (p.repeat) {
    case "once": return months === 0 ? [p.noDate ? 0 : s.d] : [];
    case "monthly": return months >= 0 && months % every === 0 ? [Math.min(s.d, n)] : [];
    case "yearly": return m === s.m && y >= s.y && (y - s.y) % every === 0 ? [Math.min(s.d, n)] : [];
    case "daily":
    case "weekly": {
      const step = p.repeat === "daily" ? every : every * 7;
      const s0 = dayNo(s.y, s.m, s.d), out: number[] = [];
      for (let d = 1; d <= n; d++) {
        const k = dayNo(y, m, d) - s0;
        if (k >= 0 && k % step === 0) out.push(d);
      }
      return out;
    }
  }
}

/** "매달 25일", "2주마다 (월)", "매년 3월 5일", "한 번 · 12월 24일", "이번 달 중" */
export function repeatLabel(p: MoneyPlan): string {
  const s = ymd(p.start);
  const wd = "일월화수목금토"[new Date(s.y, s.m - 1, s.d).getDay()];
  const e = p.every;
  switch (p.repeat) {
    case "once": return p.noDate ? `${s.m}월 중 한 번` : `한 번 · ${s.m}월 ${s.d}일`;
    case "daily": return e === 1 ? "매일" : `${e}일마다`;
    case "weekly": return e === 1 ? `매주 ${wd}요일` : `${e}주마다 ${wd}요일`;
    case "monthly": return e === 1 ? `매달 ${s.d}일` : `${e}달마다 ${s.d}일`;
    case "yearly": return e === 1 ? `매년 ${s.m}월 ${s.d}일` : `${e}년마다 ${s.m}월 ${s.d}일`;
  }
}

export type OccurrenceState = "left" | "done" | "before";
/**
 * One time of a plan this month:
 * - "done": the plan's times this month were marked as gone out;
 * - "before": its day came before the day the amounts were last set (the same month), so it is already out of them;
 * - "left": still to go out (counted against the free money). A time with no date is left until marked.
 */
export function occurrenceState(p: MoneyPlan, day: number, now: Date, baseDate: Date | null): OccurrenceState {
  if (p.doneMonths.includes(monthKey(now))) return "done";
  if (day > 0 && baseDate && monthKey(baseDate) === monthKey(now) && day < baseDate.getDate()) return "before";
  return "left";
}

export type PlanMonth = { plan: MoneyPlan; days: number[]; left: number[]; amountMonth: number; amountLeft: number; done: boolean };
/** Every plan with times this month, how many of them are still to go out, and the money for them. */
export function planMonths(plans: MoneyPlan[], now: Date, baseDate: Date | null): PlanMonth[] {
  const y = now.getFullYear(), m = now.getMonth() + 1;
  const out: PlanMonth[] = [];
  for (const p of plans) {
    const days = occurrences(p, y, m);
    if (!days.length) continue;
    const left = days.filter((d) => occurrenceState(p, d, now, baseDate) === "left");
    out.push({ plan: p, days, left, amountMonth: p.amount * days.length, amountLeft: p.amount * left.length, done: p.doneMonths.includes(monthKey(now)) });
  }
  return out.sort((a, b) => (a.days[0] || 99) - (b.days[0] || 99) || a.plan.sortOrder - b.plan.sortOrder);
}

/** The day the amounts were last set (the latest change of any account), or null with no accounts. */
export function baseDateOf(accounts: MoneyAccount[]): Date | null {
  let best: string | null = null;
  for (const a of accounts) if (!best || a.updatedAt > best) best = a.updatedAt;
  return best ? new Date(best) : null;
}

export type MonthSummary = {
  total: number; // every account
  spendable: number; // accounts that count toward free money
  leftOut: number; // planned outflows still to go this month
  leftIn: number; // (later) expected income still to come
  free: number; // spendable + leftIn - leftOut
  daysLeft: number; // today included
  perDay: number; // free / daysLeft, 0 when nothing is free
  monthOut: number; // everything planned to go out this month
  baseDate: Date | null;
};

export function summarize(accounts: MoneyAccount[], plans: MoneyPlan[], now: Date): MonthSummary {
  const baseDate = baseDateOf(accounts);
  const total = accounts.reduce((s, a) => s + a.amount, 0);
  const spendable = accounts.filter((a) => a.spendable).reduce((s, a) => s + a.amount, 0);
  let leftOut = 0, leftIn = 0, monthOut = 0;
  for (const pm of planMonths(plans, now, baseDate)) {
    if (pm.plan.direction === "in") leftIn += pm.amountLeft;
    else { leftOut += pm.amountLeft; monthOut += pm.amountMonth; }
  }
  const free = spendable + leftIn - leftOut;
  const daysLeft = daysInMonth(now) - now.getDate() + 1;
  return { total, spendable, leftOut, leftIn, free, daysLeft, perDay: free > 0 ? Math.floor(free / daysLeft) : 0, monthOut, baseDate };
}

export type Upcoming = { plan: MoneyPlan; date: string; inDays: number };
/** 곧 빠져나갈 돈: times from today over the next `days` days (this month's marked or already-out ones skipped). */
export function upcoming(plans: MoneyPlan[], now: Date, baseDate: Date | null, days = 7): Upcoming[] {
  const out: Upcoming[] = [];
  const t0 = dayNo(now.getFullYear(), now.getMonth() + 1, now.getDate());
  for (let i = 0; i < 2; i++) {
    const d0 = new Date(now.getFullYear(), now.getMonth() + i, 1);
    const y = d0.getFullYear(), m = d0.getMonth() + 1;
    const ref = i === 0 ? now : d0;
    for (const p of plans) {
      if (p.direction !== "out") continue;
      for (const d of occurrences(p, y, m)) {
        if (d === 0) continue;
        const k = dayNo(y, m, d) - t0;
        if (k < 0 || k > days) continue;
        if (occurrenceState(p, d, ref, i === 0 ? baseDate : null) !== "left") continue;
        out.push({ plan: p, date: dayKey(y, m, d), inDays: k });
      }
    }
  }
  return out.sort((a, b) => a.inDays - b.inDays);
}
