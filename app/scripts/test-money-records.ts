import assert from "node:assert/strict";
import type { MoneyPlan, MoneyRecord } from "../src/data/types";
import type { CalEvent } from "../src/lib/events";
import { recordDays, recordLines } from "../src/lib/moneyRecords";

const at = (d: number, h: number, m = 0) => new Date(2026, 11, d, h, m).toISOString();
const rec = (id: string, day: string, recordedAt: string, extra: Partial<MoneyRecord> = {}): MoneyRecord =>
  ({ id, kind: "out", amount: 1000, accountId: "A", toAccountId: null, title: id, category: "food", day, planId: null, planPeriod: null, recordedAt, ...extra });
const ev = (id: string, startTime?: string) => ({ id, title: id, startDate: "2026-12-29", endDate: "2026-12-29", allDay: !startTime, startTime, color: "#000000", memo: "" }) as CalEvent;
const cal = (id: string, extra: Partial<MoneyPlan> = {}): MoneyPlan =>
  ({ id: `cal:${id}`, eventId: id, title: id, amount: 500, direction: "out", repeat: "daily", every: 1, start: "2026-12-01", noDate: false, doneMonths: [], sortOrder: 0, category: "food", accountId: "A", doneDates: ["2026-12-29"], ...extra });

const lines = recordLines([
  rec("morning", "2026-12-29", at(29, 9)), rec("evening", "2026-12-29", at(29, 20, 5)),
  rec("written later", "2026-12-29", at(30, 8)), rec("written later still", "2026-12-29", at(30, 9)),
  rec("fixed", "2026-12-29", at(29, 21), { planId: "p", planPeriod: "d:2026-12-29" }),
  rec("today", "2026-12-30", at(30, 7), { kind: "in", amount: 9000 }), rec("moved", "2026-12-30", at(30, 10), { kind: "move", toAccountId: "B" }),
  rec("before the period", "2026-11-30", at(1, 1)),
], [cal("lunch"), cal("all day"), cal("changed", { dateIds: { "2026-12-29": "own" } })], [ev("lunch", "12:30"), ev("all day"), ev("changed", "08:00"), ev("own", "18:00")], "2026-12-01", "2026-12-31");
const days = recordDays(lines);
assert.deepEqual(days.map((d) => d.day), ["2026-12-30", "2026-12-29"]);
assert.deepEqual(days[0].lines.map((l) => l.title), ["moved", "today"]);
assert.deepEqual([days[0].in, days[0].out], [9000, 0]); // 옮김 counts in neither
assert.deepEqual(days[1].lines.map((l) => [l.title, l.time]), [["evening", "20:05"], ["changed", "18:00"], ["lunch", "12:30"], ["morning", "09:00"],
  ["written later still", null], ["written later", null], ["fixed", null], ["all day", null]]);
assert.equal(days[1].out, 5 * 1000 + 3 * 500);
console.log("ok 자산 기록: newest day first, latest time first, then the ones without a time");
