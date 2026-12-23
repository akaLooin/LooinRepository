// 자산 · 이번 달 여유 자금 (메인 앱, user 2026-12-12). Pure: no React Native imports.
import type { MoneyAccount, MoneyPlan, MoneyRecord, MoneyRepeat } from "../data/types";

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
  const direction: MoneyPlan["direction"] = p.direction === "in" || p.direction === "move" || p.direction === "budget" ? p.direction : "out";
  const base = { id: p.id, title: p.title ?? "", amount: Number(p.amount ?? 0), direction,
    ...(direction === "move" && typeof p.toAccountId === "string" && p.toAccountId ? { toAccountId: p.toAccountId } : {}),
    doneMonths: Array.isArray(p.doneMonths) ? p.doneMonths : [], sortOrder: Number(p.sortOrder ?? 0), category: typeof p.category === "string" && p.category ? p.category : "etc",
    // 나가는 계좌: kept through a restart and a pull (it was dropped here, so the spending fell back to the 주 계좌)
    ...(typeof p.accountId === "string" && p.accountId ? { accountId: p.accountId } : {}) };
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
  if (p.dates) { const pre = `${y}-${pad(m)}-`; return p.dates.filter((d) => d.startsWith(pre)).map((d) => Number(d.slice(8, 10))); }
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
  if (p.label) return p.label;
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

/**
 * 이번 달 = from payday to the day before the next payday (user, 2026-12-12: 월급날을 기준으로 한 달). Payday 1 is the
 * calendar month. A payday past the month's end (31 in February) falls on its last day. `key` (the start's month,
 * "YYYY-MM") marks a plan as gone out for the period, so payday 1 keeps the marks of the first version.
 */
export type Period = { start: string; end: string; key: string; startDate: Date; endDate: Date; days: number };
/** 월급날: a day of the month, or the paydays read from the 지출 캘린더 (with the day to fall back on). */
export type Payday = number | { dates: string[]; fallback: number };
const payOn = (y: number, m: number, payday: number) => Math.min(Math.max(1, payday), dim(y, m));
const toDate = (k: string) => { const { y, m, d } = ymd(k); return new Date(y, m - 1, d); };
const keyOf = (d: Date) => dayKey(d.getFullYear(), d.getMonth() + 1, d.getDate());
const make = (startDate: Date, endDate: Date, key: string): Period => ({
  start: keyOf(startDate), end: keyOf(endDate), key, startDate, endDate,
  days: dayNo(endDate.getFullYear(), endDate.getMonth() + 1, endDate.getDate()) - dayNo(startDate.getFullYear(), startDate.getMonth() + 1, startDate.getDate()) + 1,
});
/**
 * From the paydays on the calendar: the last one up to today to the day before the next one (a month later on the
 * same day when the next is not on the calendar yet). Marks use the payday's date as the key. Null before the first.
 */
export function periodFromDates(now: Date, dates: string[]): Period | null {
  const t = keyOf(now);
  const past = dates.filter((d) => d <= t).sort();
  if (!past.length) return null;
  const last = past[past.length - 1];
  const next = dates.filter((d) => d > t).sort()[0];
  const s = toDate(last);
  const end = next ? toDate(next) : new Date(s.getFullYear(), s.getMonth() + 1, Math.min(s.getDate(), dim(s.getFullYear(), s.getMonth() + 2)));
  end.setDate(end.getDate() - 1);
  return make(s, end, last);
}
export function periodOf(now: Date, payday: Payday = 1): Period {
  if (typeof payday === "object") return periodFromDates(now, payday.dates) ?? periodOf(now, payday.fallback);
  let y = now.getFullYear(), m = now.getMonth() + 1;
  if (now.getDate() < payOn(y, m, payday)) { m -= 1; if (m < 1) { m = 12; y -= 1; } }
  const startDate = new Date(y, m - 1, payOn(y, m, payday));
  const ny = m === 12 ? y + 1 : y, nm = m === 12 ? 1 : m + 1;
  const endDate = new Date(ny, nm - 1, payOn(ny, nm, payday) - 1);
  return make(startDate, endDate, `${y}-${pad(m)}`);
}
/** "12월", or "12월 25일 ~ 1월 24일" with a payday. */
export function periodLabel(pr: Period): string {
  const a = pr.startDate, b = pr.endDate;
  return a.getDate() === 1 && b.getDate() === daysInMonth(b) && a.getMonth() === b.getMonth()
    ? `${a.getMonth() + 1}월` : `${a.getMonth() + 1}월 ${a.getDate()}일 ~ ${b.getMonth() + 1}월 ${b.getDate()}일`;
}

/**
 * The times of a plan in a period, as "YYYY-MM-DD" ("" = some time in the plan's month, no date: it belongs to the
 * period that holds that month's 15th).
 */
export function occurrencesIn(p: MoneyPlan, pr: Period): string[] {
  const out: string[] = [];
  const a = pr.startDate;
  for (let i = 0; i < 2; i++) {
    const d0 = new Date(a.getFullYear(), a.getMonth() + i, 1);
    const y = d0.getFullYear(), m = d0.getMonth() + 1;
    for (const d of occurrences(p, y, m)) {
      if (d === 0) { const mid = dayKey(y, m, 15); if (mid >= pr.start && mid <= pr.end) out.push(""); continue; }
      const k = dayKey(y, m, d);
      if (k >= pr.start && k <= pr.end) out.push(k);
    }
  }
  return out;
}

export type OccurrenceState = "left" | "done" | "before" | "skip";
/**
 * One time of a plan in the period:
 * - "done": the plan's times in this period were marked as gone out;
 * - "before": its day came before the day the amounts were last set (in this period), so it is already out of them;
 * - "left": still to go out (counted against the free money). A time with no date is left until marked.
 */
export function occurrenceState(p: MoneyPlan, date: string, pr: Period, baseDate: Date | null): OccurrenceState {
  if (p.doneMonths.includes(pr.key)) return "done";
  if (date && p.doneDates?.includes(date)) return "done"; // checked off on the calendar (하이브리드 모드)
  // 매일 묻기 (user, 2026-12-14): one day answered "나갔어요" (d:) or "안 나갔어요" (x:)
  if (date && p.doneMonths.includes(`d:${date}`)) return "done";
  if (date && p.doneMonths.includes(`x:${date}`)) return "skip";
  if (date && baseDate) {
    const b = dayKey(baseDate.getFullYear(), baseDate.getMonth() + 1, baseDate.getDate());
    if (b >= pr.start && date < b) return "before";
  }
  return "left";
}

export type PlanMonth = { plan: MoneyPlan; days: string[]; left: string[]; next: string; amountMonth: number; amountLeft: number; done: boolean };
/** Every plan with times in the period, how many are still to go out, the next one, and the money for them. */
export function planMonths(plans: MoneyPlan[], now: Date, baseDate: Date | null, payday: Payday = 1): PlanMonth[] {
  const pr = periodOf(now, payday);
  const out: PlanMonth[] = [];
  for (const p of plans) {
    const days = occurrencesIn(p, pr);
    if (!days.length) continue;
    const left = days.filter((d) => occurrenceState(p, d, pr, baseDate) === "left");
    const next = left.find((d) => d !== "") ?? (left.length ? "" : days[days.length - 1]);
    out.push({ plan: p, days, left, next, amountMonth: p.amount * days.length, amountLeft: p.amount * left.length, done: p.doneMonths.includes(pr.key) });
  }
  // still to go first, by the next day (no date last); then the ones already out
  const rank = (x: PlanMonth) => (x.left.length ? 0 : 1);
  return out.sort((a, b) => rank(a) - rank(b) || (a.next || "9").localeCompare(b.next || "9") || a.plan.sortOrder - b.plan.sortOrder);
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
  leftOut: number; // planned outflows still to go this period
  leftIn: number; // (later) expected income still to come
  free: number; // spendable + leftIn - leftOut
  daysLeft: number; // today included, to the period's end
  perDay: number; // free / daysLeft, 0 when nothing is free
  monthOut: number; // everything planned to go out this period
  budgets: BudgetState[]; // 예산, each with what is spent and left this period
  budgetLeft: number; // what the budgets still keep aside (not free)
  baseDate: Date | null;
  period: Period;
};

/** A 지출 캘린더 time checked off on the calendar: it left this account on that day. */
export type Deduction = { accountId: string; amount: number; date: string };
const dayOfIso = (iso: string) => { const d = new Date(iso); return dayKey(d.getFullYear(), d.getMonth() + 1, d.getDate()); };
/**
 * 계좌 잔액 (user, 2026-12-12): the amount last written by hand, plus the records written after it (지출 −, 수입 +,
 * 옮김 from − / to +), minus the calendar spendings checked off from that day on. Writing the amount by hand again
 * starts it over.
 */
export function accountBalance(a: MoneyAccount, records: MoneyRecord[] = [], deductions: Deduction[] = []): number {
  let n = a.amount;
  for (const r of records) {
    if (r.recordedAt <= a.updatedAt) continue;
    if (r.kind === "out" && r.accountId === a.id) n -= r.amount;
    else if (r.kind === "in" && r.accountId === a.id) n += r.amount;
    else if (r.kind === "move") { if (r.accountId === a.id) n -= r.amount; if (r.toAccountId === a.id) n += r.amount; }
  }
  const from = dayOfIso(a.updatedAt);
  for (const d of deductions) if (d.accountId === a.id && d.date >= from) n -= d.amount;
  return n;
}
/** The 주 계좌, or the first account when none is marked. */
export function mainAccount(accounts: MoneyAccount[]): MoneyAccount | null {
  return accounts.find((a) => a.isMain) ?? [...accounts].sort((a, b) => a.sortOrder - b.sortOrder)[0] ?? null;
}

/**
 * Whether a spending (or income) counts toward the free money (user, 2026-12-14): its account (none picked = the 주
 * 계좌) must be one that counts (spendable). Money leaving a savings account does not take from this month's money.
 */
export function inFreeMoney(p: Pick<MoneyPlan, "accountId">, accounts: MoneyAccount[]): boolean {
  const acc = (p.accountId ? accounts.find((a) => a.id === p.accountId) : undefined) ?? mainAccount(accounts);
  return !acc || acc.spendable;
}

/**
 * What a plan does to the free money: -1 takes from it, +1 adds to it, 0 leaves it. A spending takes from it when
 * its account counts (inFreeMoney). An 이체 (user, 2026-12-21) takes from it when it leaves a counted account for one
 * that is not (savings), adds to it the other way round, and between two counted (or two uncounted) accounts changes
 * nothing. A 예산 is never a plan of its own here (see budgetStates).
 */
export function freeSign(p: Pick<MoneyPlan, "direction" | "accountId" | "toAccountId">, accounts: MoneyAccount[]): -1 | 0 | 1 {
  if (p.direction === "budget") return 0;
  if (p.direction === "move") {
    const to = p.toAccountId ? accounts.find((a) => a.id === p.toAccountId) : undefined;
    const d = (to?.spendable ? 1 : 0) - (inFreeMoney(p, accounts) ? 1 : 0);
    return d < 0 ? -1 : d > 0 ? 1 : 0;
  }
  if (!inFreeMoney(p, accounts)) return 0;
  return p.direction === "in" ? 1 : -1;
}
export const isBudget = (p: Pick<MoneyPlan, "direction">) => p.direction === "budget";

/**
 * 예산 (user, 2026-12-21): money kept aside this month for a kind of spending (식비 40만원...). It is not free money;
 * 지출 기록 of that kind written this month (from an account that counts) use it up first, and only what goes past
 * it comes out of the free money. Starts again each month. Fixed spendings (a plan marked as gone out, a calendar
 * check) are not taken from it: they are counted as 이번 달 지출 already.
 */
export type BudgetState = { plan: MoneyPlan; spent: number; left: number; over: number };
export function budgetStates(plans: MoneyPlan[], records: MoneyRecord[], accounts: MoneyAccount[], period: Pick<Period, "start" | "end">): BudgetState[] {
  return plans.filter(isBudget).map((plan) => {
    const spent = records.filter((r) => r.kind === "out" && !r.planId && r.category === plan.category && r.day >= period.start && r.day <= period.end
      && inFreeMoney({ accountId: r.accountId }, accounts)).reduce((n, r) => n + r.amount, 0);
    return { plan, spent, left: Math.max(0, plan.amount - spent), over: Math.max(0, spent - plan.amount) };
  });
}

export function summarize(accounts: MoneyAccount[], plans: MoneyPlan[], now: Date, payday: Payday = 1, records: MoneyRecord[] = [], deductions: Deduction[] = []): MonthSummary {
  const baseDate = baseDateOf(accounts);
  const period = periodOf(now, payday);
  const bal = (a: MoneyAccount) => accountBalance(a, records, deductions);
  const total = accounts.reduce((s, a) => s + bal(a), 0);
  const spendable = accounts.filter((a) => a.spendable).reduce((s, a) => s + bal(a), 0);
  let leftOut = 0, leftIn = 0, monthOut = 0;
  for (const pm of planMonths(plans.filter((p) => !isBudget(p) && freeSign(p, accounts) !== 0), now, baseDate, payday)) {
    if (freeSign(pm.plan, accounts) > 0) leftIn += pm.amountLeft;
    else { leftOut += pm.amountLeft; monthOut += pm.amountMonth; }
  }
  const budgets = budgetStates(plans, records, accounts, period);
  const budgetLeft = budgets.reduce((n, b) => n + b.left, 0);
  const free = spendable + leftIn - leftOut - budgetLeft;
  const e = period.endDate;
  const daysLeft = dayNo(e.getFullYear(), e.getMonth() + 1, e.getDate()) - dayNo(now.getFullYear(), now.getMonth() + 1, now.getDate()) + 1;
  return { total, spendable, leftOut, leftIn, free, daysLeft, perDay: free > 0 ? Math.floor(free / daysLeft) : 0, monthOut, baseDate, period, budgets, budgetLeft };
}

export type Upcoming = { plan: MoneyPlan; date: string; inDays: number };
/**
 * 곧 빠져나갈 돈: times from today over the next `days` days (ones marked or already out of the amounts skipped). Given
 * `accounts`, only spendings counted in the free money (see inFreeMoney).
 */
export function upcoming(plans: MoneyPlan[], now: Date, baseDate: Date | null, days = 7, payday: Payday = 1, accounts?: MoneyAccount[]): Upcoming[] {
  const out: Upcoming[] = [];
  if (accounts) plans = plans.filter((p) => freeSign(p, accounts) < 0);
  const nowPr = periodOf(now, payday);
  for (let i = 0; i <= days; i++) {
    const t = new Date(now.getFullYear(), now.getMonth(), now.getDate() + i);
    const y = t.getFullYear(), m = t.getMonth() + 1, d = t.getDate();
    const pr = periodOf(t, payday);
    for (const p of plans) {
      if ((p.direction !== "out" && p.direction !== "move") || !occurrences(p, y, m).includes(d)) continue;
      if (occurrenceState(p, dayKey(y, m, d), pr, pr.key === nowPr.key ? baseDate : null) !== "left") continue;
      out.push({ plan: p, date: dayKey(y, m, d), inDays: i });
    }
  }
  return out;
}

/** When the evening question rings (매일 묻기). */
export const MONEY_ASK_AT = "21:00";
/**
 * The spendings and 이체 that go out (nearly) every day, asked about each day (user, 2026-12-14). Not only the ones
 * set to repeat 매일 (user, 2026-12-23: some were never asked): also those that fall on 3 or more days of a week
 * around `now`, such as 매주 월~금, or a one-time event written again for each day under the same title.
 */
export function dailyIds(plans: MoneyPlan[], now: Date): Set<string> {
  const ids = new Set<string>();
  const groups = new Map<string, { ids: string[]; days: Set<number> }>(); // days from today, -6..6
  const around = Array.from({ length: 13 }, (_, i) => new Date(now.getFullYear(), now.getMonth(), now.getDate() + i - 6));
  for (const p of plans) {
    if ((p.direction !== "out" && p.direction !== "move") || p.noDate) continue;
    if (p.repeat === "daily") { ids.add(p.id); continue; }
    if (p.repeat === "monthly" || p.repeat === "yearly") continue;
    const name = p.title.replace(/\s/g, "");
    const key = name ? `${p.direction}|${name}` : p.id;
    const g = groups.get(key) ?? { ids: [], days: new Set<number>() };
    g.ids.push(p.id);
    around.forEach((t, i) => { if (occurrences(p, t.getFullYear(), t.getMonth() + 1).includes(t.getDate())) g.days.add(i - 6); });
    groups.set(key, g);
  }
  for (const g of groups.values()) {
    const within = (a: number) => [...g.days].filter((d) => d >= a && d <= a + 6).length;
    if ([-6, -3, 0].some((a) => within(a) >= 3)) g.ids.forEach((id) => ids.add(id));
  }
  return ids;
}

export type DailyAsk = { plan: MoneyPlan; date: string };
/**
 * 매일 묻기 (user, 2026-12-14): the times of daily fixed spendings from the last `back` days up to today that are not
 * answered yet (checked, or "안 나갔어요"), newest first. Days before the balances were last written are not asked
 * (they are already in them).
 */
export function dailyAsks(plans: MoneyPlan[], now: Date, baseDate: Date | null, payday: Payday = 1, back = 7): DailyAsk[] {
  const out: DailyAsk[] = [];
  const daily = dailyIds(plans, now);
  const b = baseDate ? dayKey(baseDate.getFullYear(), baseDate.getMonth() + 1, baseDate.getDate()) : null;
  for (let i = 0; i <= back; i++) {
    const t = new Date(now.getFullYear(), now.getMonth(), now.getDate() - i);
    const y = t.getFullYear(), m = t.getMonth() + 1, d = t.getDate();
    const date = dayKey(y, m, d);
    if (b && date < b) break;
    const pr = periodOf(t, payday);
    for (const p of plans) {
      if (!daily.has(p.id) || !occurrences(p, y, m).includes(d)) continue;
      if (occurrenceState(p, date, pr, null) === "left") out.push({ plan: p, date });
    }
  }
  return out;
}

/** How today stands for a daily fixed spending: not answered, answered, or its whole month was marked as gone out. */
export type DailyToday = { plan: MoneyPlan; date: string; state: "ask" | "gone" | "notGone" | "month" };
/** Every daily fixed spending that falls on today, answered or not, so home can keep showing it (user, 2026-12-23). */
export function dailyToday(plans: MoneyPlan[], now: Date, payday: Payday = 1): DailyToday[] {
  const y = now.getFullYear(), m = now.getMonth() + 1, d = now.getDate(), date = dayKey(y, m, d), pr = periodOf(now, payday);
  const daily = dailyIds(plans, now);
  return plans.filter((p) => daily.has(p.id) && occurrences(p, y, m).includes(d)).map((plan) => {
    const s = occurrenceState(plan, date, pr, null);
    return { plan, date, state: plan.doneMonths.includes(pr.key) ? "month" : s === "done" ? "gone" : s === "skip" ? "notGone" : "ask" };
  });
}

/** doneMonths kept short: the last 24 month keys and the day answers of the last 100 days. */
export function trimDone(keys: string[], todayKey: string): string[] {
  const [y, m, d] = todayKey.split("-").map(Number);
  const t = new Date(y, m - 1, d - 100);
  const from = dayKey(t.getFullYear(), t.getMonth() + 1, t.getDate());
  const months = keys.filter((k) => !/^[dx]:/.test(k)).sort().slice(-24);
  const days = keys.filter((k) => /^[dx]:/.test(k) && k.slice(2) >= from).sort();
  return [...months, ...days];
}

/** 지출 분류 (user, 2026-12-12: categories and filters so a long list stays readable). */
export const MONEY_CATEGORIES = [
  { id: "home", label: "주거" }, { id: "phone", label: "통신" }, { id: "sub", label: "구독" }, { id: "insure", label: "보험" },
  { id: "loan", label: "대출·카드" }, { id: "move", label: "교통" }, { id: "food", label: "식비" }, { id: "life", label: "생활" },
  { id: "gift", label: "경조사" }, { id: "etc", label: "기타" },
] as const;
export type MoneyCategoryId = (typeof MONEY_CATEGORIES)[number]["id"];
export const categoryOf = (id: string | undefined) => MONEY_CATEGORIES.find((c) => c.id === id) ?? MONEY_CATEGORIES[MONEY_CATEGORIES.length - 1];
