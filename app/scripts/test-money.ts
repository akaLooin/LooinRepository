import assert from "node:assert/strict";
import { categoryOf, dailyAsks, inFreeMoney, trimDone, commaDigits, normalizePlan, occurrences, parseWon, periodLabel, periodOf, planMonths, repeatLabel, summarize, upcoming, won } from "../src/lib/money";
import type { MoneyAccount, MoneyPlan, MoneyRepeat } from "../src/data/types";
import { planNotifications } from "../src/lib/notificationPlan";

const t = (n: string, f: () => void) => { f(); console.log("ok", n); };
const now = new Date(2026, 11, 12, 10, 0); // Sat 12 Dec 2026 (31 days)
const acc = (id: string, amount: number, spendable = true, at = new Date(2026, 11, 10, 9).toISOString()): MoneyAccount =>
  ({ id, name: id, amount, spendable, sortOrder: 0, updatedAt: at });
const plan = (id: string, amount: number, repeat: MoneyRepeat, start: string, every = 1, extra: Partial<MoneyPlan> = {}): MoneyPlan =>
  ({ id, title: id, amount, direction: "out", repeat, every, start, noDate: false, doneMonths: [], sortOrder: 0, category: "etc", ...extra });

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
t("자산: 한 달 = from payday to the day before the next one (1 = the calendar month)", () => {
  const p1 = periodOf(now, 1);
  assert.deepEqual([p1.start, p1.end, p1.key, p1.days], ["2026-12-01", "2026-12-31", "2026-12", 31]);
  assert.equal(periodLabel(p1), "12월");
  const p25 = periodOf(now, 25); // the 12th is before the 25th: the period began on 25 Nov
  assert.deepEqual([p25.start, p25.end, p25.key], ["2026-11-25", "2026-12-24", "2026-11"]);
  assert.deepEqual([periodOf(new Date(2026, 11, 25), 25).start, periodOf(new Date(2026, 11, 25), 25).end], ["2026-12-25", "2027-01-24"]);
  assert.equal(periodLabel(p25), "11월 25일 ~ 12월 24일");
  const feb = periodOf(new Date(2027, 1, 28), 31); // no 31 Feb: payday falls on the 28th
  assert.deepEqual([feb.start, feb.end], ["2027-02-28", "2027-03-30"]);
  assert.deepEqual([periodOf(new Date(2027, 0, 5), 10).start, periodOf(new Date(2027, 0, 5), 10).end], ["2026-12-10", "2027-01-09"]);
});
t("자산: payday month — plans across two calendar months, days left to the next payday", () => {
  const plans = [plan("월세", 500_000, "monthly", "2026-01-01"), plan("넷플릭스", 17_000, "monthly", "2026-01-20"), plan("커피", 1_000, "daily", "2026-12-01")];
  const at = new Date(2026, 11, 26); // payday 25: 25 Dec .. 24 Jan
  const s = summarize([acc("통장", 2_000_000, true, new Date(2026, 11, 25, 9).toISOString())], plans, at, 25);
  // 월세 on 1 Jan, 넷플릭스 on 20 Jan; 26 Dec .. 24 Jan = 30 days left
  assert.equal(s.daysLeft, 30);
  assert.equal(s.leftOut, 500_000 + 17_000 + 31 * 1_000); // coffee from the 25th (the base day itself counts as left)
  const pm = planMonths(plans, at, s.baseDate, 25);
  assert.deepEqual(pm.map((x) => x.plan.title), ["커피", "월세", "넷플릭스"]); // by the next day
  assert.equal(pm.find((x) => x.plan.title === "월세")!.next, "2027-01-01");
  // marked for the period under its key (the start's month)
  const marked = summarize([acc("통장", 2_000_000)], [plan("월세", 500_000, "monthly", "2026-01-01", 1, { doneMonths: ["2026-12"] })], at, 25);
  assert.equal(marked.leftOut, 0);
  assert.equal(categoryOf("zzz").id, "etc");
});

t("자산: spendings from an account not counted as spendable money stay out of the free money and 곧 나갈 돈", () => {
  const accounts = [
    { id: "A", name: "월급 통장", amount: 1_000_000, spendable: true, sortOrder: 1, updatedAt: "2026-12-01T00:00:00.000Z", isMain: true },
    { id: "S", name: "적금", amount: 500_000, spendable: false, sortOrder: 2, updatedAt: "2026-12-01T00:00:00.000Z" },
  ];
  const plan = (id: string, accountId: string | null) => ({ id, title: id, amount: 100_000, direction: "out" as const, repeat: "once" as const, every: 1, start: "2026-12-20", noDate: false, doneMonths: [], sortOrder: 0, category: "etc", accountId });
  const plans = [plan("main", null), plan("saving", "S"), plan("gone-account", "X")];
  assert.equal(inFreeMoney(plans[1], accounts), false);
  assert.equal(inFreeMoney(plans[2], accounts), true); // a deleted account: the 주 계좌
  const now = new Date(2026, 11, 14);
  const s = summarize(accounts, plans, now, 1);
  assert.equal(s.leftOut, 200_000);
  assert.equal(s.free, 800_000);
  const soon = upcoming(plans, now, s.baseDate, 7, 1, accounts).map((u) => u.plan.id);
  assert.deepEqual(soon, ["main", "gone-account"]);
  assert.equal(upcoming(plans, now, s.baseDate, 7, 1).length, 3);
});

t("자산: a spending keeps its account (나가는 계좌) through normalizePlan (restart, pull)", () => {
  const p = normalizePlan({ id: "x", title: "t", amount: 1, direction: "out", repeat: "monthly", every: 1, start: "2026-12-01", noDate: false, doneMonths: [], sortOrder: 0, category: "etc", accountId: "S" });
  assert.equal(p.accountId, "S");
  assert.equal(normalizePlan({ ...p, accountId: null }).accountId, undefined);
});

t("자산 매일 묻기: unanswered days of daily spendings, newest first; answered ones (d: / x:) drop out of the asks and of what is left", () => {
  const lunch: MoneyPlan = { id: "l", title: "점심", amount: 8_000, direction: "out", repeat: "daily", every: 1, start: "2026-12-01", noDate: false, doneMonths: ["d:2026-12-13", "x:2026-12-12"], sortOrder: 0, category: "food" };
  const rent: MoneyPlan = { ...lunch, id: "r", title: "월세", repeat: "monthly", doneMonths: [] };
  const now = new Date(2026, 11, 14);
  const asks = dailyAsks([lunch, rent], now, null, 1, 3);
  assert.deepEqual(asks.map((a) => a.date), ["2026-12-14", "2026-12-11"]);
  // balances written on the 12th: days before are not asked
  assert.deepEqual(dailyAsks([lunch], now, new Date(2026, 11, 12, 10), 1, 7).map((a) => a.date), ["2026-12-14"]);
  const pm = planMonths([lunch], now, null, 1)[0];
  assert.equal(pm.left.includes("2026-12-12"), false);
  assert.equal(pm.left.includes("2026-12-13"), false);
  assert.equal(pm.left.includes("2026-12-14"), true);
  const kept = trimDone(["2026-11", "d:2026-01-01", "x:2026-12-01", "2026-12"], "2026-12-14");
  assert.deepEqual(kept, ["2026-11", "2026-12", "x:2026-12-01"]);
  const bell = planNotifications({ todos: [], reminders: [], events: [], categories: [], routines: [] } as never, new Date(2026, 11, 14, 10), { reminders: false, moneyDaily: { plans: [lunch, rent], at: "21:00" } }).filter((n) => n.key.startsWith("money:"));
  assert.equal(bell[0].key, "money:2026-12-14");
  assert.equal(bell[0].body, "점심 8,000원, 오늘 나갔나요?");
  assert.equal(bell[0].at.getHours(), 21);
  assert.equal(planNotifications({ todos: [], reminders: [], events: [], categories: [], routines: [] } as never, new Date(2026, 11, 14, 10), { moneyDaily: { plans: [{ ...lunch, doneMonths: ["x:2026-12-14"] }], at: "21:00" } }).filter((n) => n.key === "money:2026-12-14").length, 0);
});
