import assert from "node:assert/strict";
import { calendarPaydays, calendarSpendings, findAccount, guessCategory, parseSpendAccount, parseSpendMemo, spendAccounts } from "../src/lib/moneyCalendar";
import { accountBalance, mainAccount, dailyIds, periodOf, summarize, planMonths, repeatLabel } from "../src/lib/money";
import type { CalEvent } from "../src/lib/events";

const t = (n: string, f: () => void) => { f(); console.log("ok", n); };
// "넷플릭스: 17,000" here is shorthand for an event titled 넷플릭스 with "지출 금액: 17,000원" in its description
const ev = (id: string, title: string, startDate: string, extra: Partial<CalEvent> = {}): CalEvent => {
  const m = /^(.+?): (.+)$/.exec(title);
  return { id, title: m ? m[1] : title, startDate, endDate: startDate, allDay: true, color: "#000000", memo: m ? `메모\n지출 금액: ${m[2]}원` : "", googleCalendarId: "money@cal", ...extra };
};

t("지출 캘린더: the amount from the description line 지출 금액", () => {
  assert.equal(parseSpendMemo("지출 금액: 17,000원"), 17_000);
  assert.equal(parseSpendMemo("자동이체\n지출 금액 : 50만\n카드 결제"), 500_000);
  assert.equal(parseSpendMemo("<p>메모</p><p>지출금액：1.5만원</p>"), 15_000);
  assert.equal(parseSpendMemo("지출 금액 4500"), 4_500);
  assert.equal(parseSpendMemo("지출 금액: 미정"), null);
  assert.equal(parseSpendMemo("17,000원"), null);
  assert.equal(parseSpendMemo(undefined), null);
  assert.equal(guessCategory("넷플릭스"), "sub");
  assert.equal(guessCategory("동생 생일 선물"), "gift");
  assert.equal(guessCategory("무언가"), "etc");
});
t("지출 캘린더: no repeat = once, a repeat = fixed, other calendars and other titles left out", () => {
  const events = [
    ev("a", "넷플릭스: 17,000", "2026-01-20", { repeat: { kind: "monthly" } }),
    ev("b", "친구 생일 선물: 5만", "2026-12-20"),
    ev("c", "헬스: 30000", "2026-12-01", { repeat: { kind: "weekly", weekdays: [1, 3] } }), // 월·수
    ev("d", "팀 회의", "2026-12-15"),
    ev("e", "월세: 500000", "2026-12-25", { googleCalendarId: "other@cal" }),
  ];
  const { plans, skipped } = calendarSpendings(events, "money@cal", "2026-12-12", ["a|2026-12"], { b: "life" });
  assert.deepEqual(plans.map((p) => [p.title, p.amount, p.repeat, p.category]), [["넷플릭스", 17_000, "monthly", "sub"], ["친구 생일 선물", 50_000, "once", "life"], ["헬스", 30_000, "weekly", "etc"]]);
  assert.deepEqual(skipped, ["팀 회의"]);
  assert.equal(repeatLabel(plans[2]), "매주 월·수");
  const now = new Date(2026, 11, 12);
  const pm = planMonths(plans, now, null);
  // 헬스: every Monday and Wednesday of December = 2,7,9,14,16,21,23,28,30
  assert.equal(pm.find((x) => x.plan.title === "헬스")!.days.length, 9);
  assert.equal(pm.find((x) => x.plan.title === "넷플릭스")!.done, true); // marked on this phone
  const s = summarize([{ id: "x", name: "통장", amount: 1_000_000, spendable: true, sortOrder: 0, updatedAt: new Date(2026, 11, 12, 9).toISOString() }], plans, now);
  // after the 12th: 넷플릭스 marked, 선물 50,000 on the 20th, 헬스 14·16·21·23·28·30 = 6 × 30,000
  assert.equal(s.leftOut, 50_000 + 6 * 30_000);
  assert.deepEqual(calendarSpendings(events, null, "2026-12-12", [], {}).plans, []);
});
t("지출 캘린더: a time of a repeat changed on its own stays a time of that repeat", () => {
  const events = [ev("a", "보험: 30000", "2026-11-05", { repeat: { kind: "monthly" }, skipDates: ["2026-12-05"] }), ev("a2", "보험: 30000", "2026-12-07", { instanceOf: "a|2026-12-05" })];
  const { plans } = calendarSpendings(events, "money@cal", "2026-12-12", [], {});
  assert.equal(plans.length, 1);
  assert.ok(plans[0].dates!.includes("2026-12-07") && !plans[0].dates!.includes("2026-12-05"));
});
t("지출 캘린더: 월급날 from the events with the 월급날 label; two in a month is a clash", () => {
  const cs = calendarSpendings, sum = summarize;
  const labels = [{ hex: "#7986CB", name: "월급날" }, { hex: "#E67C73", name: "구독" }];
  const pay = (id: string, d: string, extra: Partial<CalEvent> = {}) => ev(id, "월급", d, { color: "#7986cb", ...extra });
  // 25th each month, but December's moved to the 24th (a Friday before the weekend)
  const events = [pay("p1", "2026-11-25"), pay("p2", "2026-12-24"), pay("p3", "2027-01-25"), ev("n", "넷플릭스: 17000", "2026-01-26", { repeat: { kind: "monthly" }, color: "#E67C73" })];
  const p = calendarPaydays(events, "money@cal", labels, "2026-12-12");
  assert.deepEqual(p, { dates: ["2026-11-25", "2026-12-24", "2027-01-25"], clashes: [] });
  const pr = periodOf(new Date(2026, 11, 12), { dates: p.dates, fallback: 1 });
  assert.deepEqual([pr.start, pr.end, pr.key], ["2026-11-25", "2026-12-23", "2026-11-25"]);
  const pr2 = periodOf(new Date(2026, 11, 30), { dates: p.dates, fallback: 1 });
  assert.deepEqual([pr2.start, pr2.end], ["2026-12-24", "2027-01-24"]);
  // after the last payday on the calendar: a month later on the same day
  assert.deepEqual([periodOf(new Date(2027, 0, 26), { dates: p.dates, fallback: 1 }).end], ["2027-02-24"]);
  // before the first one: the day picked by hand
  assert.equal(periodOf(new Date(2026, 10, 1), { dates: p.dates, fallback: 1 }).start, "2026-11-01");
  // the payday events are not spendings; 넷플릭스 on the 26th falls in the next period (24 Dec ~ 24 Jan)
  const sp = cs(events, "money@cal", "2026-12-12", [], {}, ["#7986CB"]);
  assert.deepEqual(sp.plans.map((x) => x.title), ["넷플릭스"]);
  assert.deepEqual(sp.skipped, []);
  const s = sum([{ id: "x", name: "통장", amount: 100_000, spendable: true, sortOrder: 0, updatedAt: new Date(2026, 11, 12).toISOString() }], sp.plans, new Date(2026, 11, 12), { dates: p.dates, fallback: 1 });
  assert.equal(s.leftOut, 0); // 26 Nov already before; 26 Dec is in the next period
  assert.equal(s.daysLeft, 12); // 12th .. 23rd
  // a repeating payday plus a one-off bonus day in the same month
  const clash = calendarPaydays([...events, pay("b", "2026-12-10")], "money@cal", labels, "2026-12-12");
  assert.deepEqual(clash.clashes, ["2026-12"]);
  assert.deepEqual(calendarPaydays(events, "money@cal", [{ hex: "#7986CB", name: "급여" }], "2026-12-12").dates, []);
  assert.equal(calendarPaydays(events, "money@cal", [{ hex: "#7986CB", name: "월급 날" }], "2026-12-12").dates.length, 3);
});
t("지출 캘린더: a time checked off on the calendar (하이브리드 모드) has gone out", () => {
  const events = [
    ev("c", "헬스: 30000", "2026-12-01", { repeat: { kind: "weekly", weekdays: [1, 3] }, doneDates: ["2026-12-14"] }),
    ev("b", "선물: 5만", "2026-12-12", { doneDates: ["2026-12-12"] }),
    ev("s", "보험: 30000", "2026-11-05", { repeat: { kind: "monthly" }, skipDates: ["2026-12-15"] }),
    ev("s2", "보험: 30000", "2026-12-14", { instanceOf: "s|2026-12-15", doneDates: ["2026-12-14"] }),
  ];
  const { plans } = calendarSpendings(events, "money@cal", "2026-12-12", [], {});
  const at = new Date(2026, 11, 15);
  const s = summarize([{ id: "x", name: "통장", amount: 1_000_000, spendable: true, sortOrder: 0, updatedAt: new Date(2026, 11, 12).toISOString() }], plans, at);
  // 헬스 left: 16,21,23,28,30 (the 14th checked) = 5 × 30,000; 선물 checked; 보험's moved time checked
  assert.equal(s.leftOut, 5 * 30_000);
  const pm = planMonths(plans, at, s.baseDate);
  assert.equal(pm.find((x) => x.plan.title === "선물")!.left.length, 0);
});
t("자산 기록: a balance = the amount written by hand ± the records after it − calendar checks from that day", () => {
  const a = { id: "A", name: "월급 통장", amount: 1_000_000, spendable: true, sortOrder: 1, updatedAt: "2026-12-10T09:00:00.000Z", isMain: true };
  const b = { id: "B", name: "적금", amount: 0, spendable: false, sortOrder: 2, updatedAt: "2026-12-10T09:00:00.000Z" };
  const rec = (kind: "out" | "in" | "move", amount: number, at: string, accountId = "A", toAccountId: string | null = null) =>
    ({ id: at + kind, kind, amount, accountId, toAccountId, title: "", category: "etc", day: at.slice(0, 10), planId: null, planPeriod: null, recordedAt: at });
  const records = [rec("out", 5_000, "2026-12-09T10:00:00.000Z"), rec("out", 12_000, "2026-12-11T10:00:00.000Z"), rec("in", 300_000, "2026-12-12T10:00:00.000Z"), rec("move", 100_000, "2026-12-12T11:00:00.000Z", "A", "B")];
  const ded = [{ accountId: "A", amount: 17_000, date: "2026-12-10" }, { accountId: "A", amount: 9_000, date: "2026-12-05" }];
  assert.equal(accountBalance(a, records, ded), 1_000_000 - 12_000 + 300_000 - 100_000 - 17_000);
  assert.equal(accountBalance(b, records, ded), 100_000);
  assert.equal(mainAccount([b, a])!.id, "A");
  assert.equal(mainAccount([{ ...a, isMain: false }, b])!.id, "A"); // none marked: the first by order
});
t("지출 계좌: the account named in the description, else the 주 계좌; checks become money gone from it", () => {
  assert.equal(parseSpendAccount("지출 금액: 17,000원\n지출 계좌: 카드 통장"), "카드 통장");
  assert.equal(parseSpendAccount("<p>지출계좌：토스</p><p>메모</p>"), "토스");
  assert.equal(parseSpendAccount("지출 금액: 1000"), null);
  const accounts = [
    { id: "A", name: "월급 통장", amount: 0, spendable: true, sortOrder: 1, updatedAt: "2026-12-01T00:00:00.000Z", isMain: true },
    { id: "C", name: "카드 통장", amount: 0, spendable: true, sortOrder: 2, updatedAt: "2026-12-01T00:00:00.000Z" },
  ];
  assert.equal(findAccount("카드통장", accounts)!.id, "C");
  assert.equal(findAccount("카드", accounts)!.id, "C");
  assert.equal(findAccount("없는 계좌", accounts), null);
  const events = [
    ev("n", "넷플릭스: 17000", "2026-01-20", { repeat: { kind: "monthly" }, memo: "지출 금액: 17000\n지출 계좌: 카드 통장", doneDates: ["2026-11-20", "2026-12-20", "2026-12-21"] }),
    ev("g", "선물: 5만", "2026-12-12", { doneDates: ["2026-12-12"] }),
    ev("x", "헬스: 30000", "2026-12-01", { memo: "지출 금액: 30000\n지출 계좌: 없는 계좌" }),
  ];
  const { plans } = calendarSpendings(events, "money@cal", "2026-12-12", [], {});
  const { deductions, missing } = spendAccounts(plans, events, accounts);
  assert.deepEqual(plans.map((p) => p.accountId), ["C", "A", "A"]);
  assert.deepEqual(missing, ["없는 계좌"]);
  // 21 Dec is not a time of the repeat: left out
  assert.deepEqual(deductions, [{ accountId: "C", amount: 17_000, date: "2026-11-20" }, { accountId: "C", amount: 17_000, date: "2026-12-20" }, { accountId: "A", amount: 50_000, date: "2026-12-12" }]);
});

t("지출 계좌: one time of a repeat changed on its own uses its own account and amount, else the repeat's", () => {
  const accounts = [
    { id: "A", name: "월급 통장", amount: 0, spendable: true, sortOrder: 1, updatedAt: "2026-12-01T00:00:00.000Z", isMain: true },
    { id: "C", name: "카드 통장", amount: 0, spendable: true, sortOrder: 2, updatedAt: "2026-12-01T00:00:00.000Z" },
  ];
  const one = (id: string, day: string, extra: Partial<CalEvent>, of = "s") => ev(id, "점심", day, { instanceOf: `${of}|${day}`, doneDates: [day], ...extra });
  const s = ev("s", "점심", "2026-12-08", { repeat: { kind: "daily" }, spendAmount: 8_000, skipDates: ["2026-12-09", "2026-12-10", "2026-12-11"], doneDates: ["2026-12-08"] });
  const run = (events: CalEvent[]) => { const { plans } = calendarSpendings(events, "money@cal", "2026-12-12", [], {}); return { plans, ...spendAccounts(plans, events, accounts) }; };
  const r = run([s, one("o1", "2026-12-09", { spendAmount: 8_000, spendAccountId: "C" }), one("o2", "2026-12-10", {}), one("o3", "2026-12-11", { spendAmount: 9_500 })]);
  const by = (d: string) => r.deductions.filter((x) => x.date === d).map((x) => [x.accountId, x.amount]);
  assert.deepEqual([by("2026-12-08"), by("2026-12-09"), by("2026-12-10"), by("2026-12-11")], [[["A", 8_000]], [["C", 8_000]], [["A", 8_000]], [["A", 9_500]]]);
  assert.deepEqual([...dailyIds(r.plans, new Date(2026, 11, 11))].sort(), ["cal:o1", "cal:o3", "cal:s"]); // still asked daily
  // the repeat goes from the card, one time from the 주 계좌 (written by its id), one says nothing
  const q = run([{ ...s, spendAccountId: "C" }, one("o1", "2026-12-09", { spendAccountId: "A" }), one("o2", "2026-12-10", {})]);
  assert.deepEqual(q.deductions.map((x) => `${x.accountId} ${x.date}`).sort(), ["A 2026-12-09", "C 2026-12-08", "C 2026-12-10"]);
  // only the one time has an amount
  assert.deepEqual(run([{ ...s, spendAmount: undefined }, one("o1", "2026-12-09", { spendAmount: 3_000 })]).deductions, [{ accountId: "A", amount: 3_000, date: "2026-12-09" }]);
});

t("지출 금액 · 지출 계좌 written in the event sheet win over the description; a deleted account falls back to the 주 계좌", () => {
  const accounts = [
    { id: "A", name: "월급 통장", amount: 0, spendable: true, sortOrder: 1, updatedAt: "2026-12-01T00:00:00.000Z", isMain: true },
    { id: "C", name: "카드 통장", amount: 0, spendable: true, sortOrder: 2, updatedAt: "2026-12-01T00:00:00.000Z" },
  ];
  const events = [
    ev("s", "적금", "2026-12-10", { spendAmount: 100_000, spendAccountId: "C", doneDates: ["2026-12-10"] }),
    ev("o", "옛 방식: 9000", "2026-12-11", { spendAmount: 12_000, memo: "지출 금액: 9000\n지출 계좌: 카드" }),
    ev("d", "지운 계좌", "2026-12-12", { spendAmount: 3_000, spendAccountId: "gone" }),
    ev("z", "금액 없음", "2026-12-12"),
  ];
  const { plans, skipped } = calendarSpendings(events, "money@cal", "2026-12-12", [], {});
  assert.deepEqual(plans.map((p) => [p.title, p.amount]), [["적금", 100_000], ["옛 방식", 12_000], ["지운 계좌", 3_000]]);
  assert.deepEqual(skipped, ["금액 없음"]);
  const { deductions, missing } = spendAccounts(plans, events, accounts);
  assert.deepEqual(plans.map((p) => p.accountId), ["C", "C", "A"]);
  assert.deepEqual(missing, []);
  assert.deepEqual(deductions, [{ accountId: "C", amount: 100_000, date: "2026-12-10" }]);
});
