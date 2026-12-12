import assert from "node:assert/strict";
import { parseWon, planState, summarize, won } from "../src/lib/money";
import type { MoneyAccount, MoneyPlan } from "../src/data/types";

const t = (n: string, f: () => void) => { f(); console.log("ok", n); };
const now = new Date(2026, 11, 12, 10, 0); // 12 Dec 2026 (31 days)
const acc = (id: string, amount: number, spendable = true, at = new Date(2026, 11, 10, 9).toISOString()): MoneyAccount =>
  ({ id, name: id, amount, spendable, sortOrder: 0, updatedAt: at });
const plan = (id: string, amount: number, day: number | null, month: string | null = null, doneMonths: string[] = []): MoneyPlan =>
  ({ id, title: id, amount, direction: "out", month, day, doneMonths, sortOrder: 0 });

t("자산: free money = spendable accounts minus what is still to go out this month", () => {
  const s = summarize([acc("통장", 1_500_000), acc("적금", 3_000_000, false)],
    [plan("월세", 500_000, 25), plan("통신비", 50_000, 5), plan("여행", 200_000, null, "2026-12"), plan("다음달", 99, null, "2027-01")], now);
  assert.equal(s.total, 4_500_000);
  assert.equal(s.spendable, 1_500_000);
  // 통신비 (5th) came before the amounts were set on the 10th: already out of them; 다음달 is not this month
  assert.equal(s.leftOut, 700_000);
  assert.equal(s.free, 800_000);
  assert.equal(s.daysLeft, 20);
  assert.equal(s.perDay, 40_000);
  assert.equal(s.fixedTotal, 550_000);
});
t("자산: a plan marked as gone out no longer counts; amounts set last month assume nothing", () => {
  const p = plan("월세", 500_000, 25, null, ["2026-12"]);
  assert.equal(planState(p, now, new Date(2026, 11, 10)), "done");
  assert.equal(planState(plan("통신비", 1, 5), now, new Date(2026, 10, 30)), "left");
  assert.equal(planState(plan("말일", 1, 31), new Date(2027, 1, 27), new Date(2027, 1, 28, 12)), "left"); // 31 → 28 Feb, not before the 28th
});
t("자산: less money than plans shows below zero and no daily amount", () => {
  const s = summarize([acc("통장", 100_000)], [plan("월세", 500_000, 25)], now);
  assert.equal(s.free, -400_000);
  assert.equal(s.perDay, 0);
  assert.equal(won(s.free), "-400,000원");
});
t("자산: typed amounts", () => {
  assert.equal(parseWon("1,200,000"), 1_200_000);
  assert.equal(parseWon("원"), null);
});
