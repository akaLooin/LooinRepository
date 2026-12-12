// 자산 · 이번 달 여유 자금 (메인 앱, user 2026-12-12). Pure: no React Native imports.
import type { MoneyAccount, MoneyPlan } from "../data/types";

const pad = (n: number) => String(n).padStart(2, "0");
export const monthKey = (d: Date) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}`;
export const daysInMonth = (d: Date) => new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();

/** "1,234,000원" */
export const won = (n: number) => `${n < 0 ? "-" : ""}${Math.abs(Math.round(n)).toLocaleString("en-US")}원`;
/** What was typed ("12,000", "1만 2천" not supported: digits only) → a whole number, or null. */
export const parseWon = (s: string): number | null => {
  const digits = s.replace(/[^0-9]/g, "");
  return digits ? Math.min(Number(digits), 999_999_999_999) : null;
};

export type PlanState = "left" | "done" | "before";
/**
 * Where a plan stands this month:
 * - "done": marked as gone out this month;
 * - "before": its day this month came before the day the amounts were last set, so it is taken as already out of them;
 * - "left": still to go out (counted against the free money).
 */
export function planState(p: MoneyPlan, now: Date, baseDate: Date | null): PlanState {
  const m = monthKey(now);
  if (p.doneMonths.includes(m)) return "done";
  if (p.day != null && baseDate && monthKey(baseDate) === m) {
    const due = Math.min(p.day, daysInMonth(now));
    if (due < baseDate.getDate()) return "before";
  }
  return "left";
}

/** The plans that belong to this month: 고정 (every month) and this month's 예상. */
export const plansOf = (plans: MoneyPlan[], now: Date) => {
  const m = monthKey(now);
  return plans.filter((p) => p.month === null || p.month === m);
};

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
  fixedTotal: number; // every 고정 지출 of a month
  baseDate: Date | null;
};

export function summarize(accounts: MoneyAccount[], plans: MoneyPlan[], now: Date): MonthSummary {
  const baseDate = baseDateOf(accounts);
  const total = accounts.reduce((s, a) => s + a.amount, 0);
  const spendable = accounts.filter((a) => a.spendable).reduce((s, a) => s + a.amount, 0);
  let leftOut = 0, leftIn = 0;
  for (const p of plansOf(plans, now)) {
    if (planState(p, now, baseDate) !== "left") continue;
    if (p.direction === "in") leftIn += p.amount; else leftOut += p.amount;
  }
  const free = spendable + leftIn - leftOut;
  const daysLeft = daysInMonth(now) - now.getDate() + 1;
  const fixedTotal = plans.filter((p) => p.month === null && p.direction === "out").reduce((s, p) => s + p.amount, 0);
  return { total, spendable, leftOut, leftIn, free, daysLeft, perDay: free > 0 ? Math.floor(free / daysLeft) : 0, fixedTotal, baseDate };
}
