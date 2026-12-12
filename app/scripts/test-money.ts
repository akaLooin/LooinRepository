import assert from "node:assert/strict";
import { commaDigits, normalizePlan, occurrences, parseWon, repeatLabel, summarize, upcoming, won } from "../src/lib/money";
import type { MoneyAccount, MoneyPlan, MoneyRepeat } from "../src/data/types";

const t = (n: string, f: () => void) => { f(); console.log("ok", n); };
const now = new Date(2026, 11, 12, 10, 0); // Sat 12 Dec 2026 (31 days)
const acc = (id: string, amount: number, spendable = true, at = new Date(2026, 11, 10, 9).toISOString()): MoneyAccount =>
  ({ id, name: id, amount, spendable, sortOrder: 0, updatedAt: at });
const plan = (id: string, amount: number, repeat: MoneyRepeat, start: string, every = 1, extra: Partial<MoneyPlan> = {}): MoneyPlan =>
  ({ id, title: id, amount, direction: "out", repeat, every, start, noDate: false, doneMonths: [], sortOrder: 0, ...extra });

t("자산: repeats — daily, every 2 weeks, monthly on the 31st, yearly, once", () => {
  assert.equal(occurrences(plan("a", 1, "daily", "2026-12-01"), 2026, 12).length, 31);
  assert.deepEqual(occurrences(plan("a", 1, "daily", "2026-12-01", 10), 2026, 12), [1, 11, 21, 31]);
  assert.deepEqual(occurrences(plan("b", 1, "weekly", "2026-11-26", 2), 2026, 12), [10, 24]);
  assert.deepEqual(occurrences(plan("c", 1, "monthly", "2026-01-31"), 2027, 2), [28]);
  assert.deepEqual(occurrences(plan("c", 1, "monthly", "2026-11-05", 3), 2026, 12), []);
  assert.deepEqual(occurrences(plan("c", 1, "monthly", "2026-11-05", 3), 2027, 2), [5]);
  assert.deepEqual(occurrences(plan("d", 1, "yearly", "2025-12-24"), 2026, 12), [24]);
  assert.deepEqual(occurrences(plan("e", 1, "once", "2026-12-20", 1, { noDate: true }), 2026, 12), [0]);
  assert.deepEqual(occurrences(plan("f", 1, "daily", "2027-01-01"), 2026, 12), []);
  assert.equal(repeatLabel(plan("b", 1, "weekly", "2026-11-26", 2)), "2주마다 목요일");
});
t("자산: free money = spendable accounts minus what is still to go out this month", () => {
  const s = summarize([acc("통장", 1_500_000), acc("적금", 3_000_000, false)], [
    plan("월세", 500_000, "monthly", "2026-01-25"),
    plan("통신비", 50_000, "monthly", "2026-01-05"), // before the 10th: already out of the amounts
    plan("교통비", 3_000, "daily", "2026-12-01"), // 10th..31st left = 22 days
    plan("선물", 200_000, "once", "2026-12-01", 1, { noDate: true }),
  ], now);
  assert.equal(s.leftOut, 500_000 + 66_000 + 200_000);
  assert.equal(s.free, 1_500_000 - 766_000);
  assert.equal(s.monthOut, 500_000 + 50_000 + 93_000 + 200_000);
  assert.equal(s.daysLeft, 20);
  assert.equal(s.perDay, Math.floor(734_000 / 20));
});
t("자산: marked as gone out, and below zero", () => {
  const p = plan("월세", 500_000, "monthly", "2026-01-25", 1, { doneMonths: ["2026-12"] });
  assert.equal(summarize([acc("통장", 100_000)], [p], now).leftOut, 0);
  const s = summarize([acc("통장", 100_000)], [plan("월세", 500_000, "monthly", "2026-01-25")], now);
  assert.equal(s.free, -400_000);
  assert.equal(s.perDay, 0);
  assert.equal(won(s.free), "-400,000원");
});
t("자산: 곧 빠져나갈 돈 over the next week, into next month too", () => {
  const plans = [plan("넷플릭스", 17_000, "monthly", "2026-01-15"), plan("월세", 500_000, "monthly", "2026-01-25"), plan("헬스", 30_000, "monthly", "2026-01-02")];
  const u = upcoming(plans, new Date(2026, 11, 28), null);
  assert.deepEqual(u.map((x) => [x.plan.title, x.date, x.inDays]), [["헬스", "2027-01-02", 5]]);
  assert.deepEqual(upcoming(plans, now, null).map((x) => x.plan.title), ["넷플릭스"]);
});
t("자산: amounts typed with commas; plans of the first version become repeats", () => {
  assert.equal(parseWon("1,200,000"), 1_200_000);
  assert.equal(commaDigits("1500000"), "1,500,000");
  assert.equal(commaDigits(""), "");
  assert.deepEqual(normalizePlan({ id: "x", title: "월세", amount: 1, month: null, day: 25 }).start, "2026-01-25");
  const once = normalizePlan({ id: "y", title: "선물", amount: 1, month: "2026-12", day: null });
  assert.equal(once.repeat, "once"); assert.equal(once.noDate, true);
});
