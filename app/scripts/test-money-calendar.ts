import assert from "node:assert/strict";
import { calendarPaydays, calendarSpendings, guessCategory, parseSpendMemo } from "../src/lib/moneyCalendar";
import { periodOf, summarize, planMonths, repeatLabel } from "../src/lib/money";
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
