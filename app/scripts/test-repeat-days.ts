import assert from "node:assert/strict";
import { addDays } from "../src/lib/dates";
import { eventsOn, repeatDays, repeatsOn, type CalEvent } from "../src/lib/events";

// repeatDays must give exactly the days repeatsOn says yes to (it replaced a day-by-day scan for speed)
let seed = 7;
const rnd = (n: number) => { seed = (seed * 1103515245 + 12345) % 2147483648; return seed % n; };
let cases = 0;
for (let i = 0; i < 600; i++) {
  const start = addDays("2024-01-01", rnd(900));
  const kind = (["daily", "weekly", "monthly", "yearly"] as const)[rnd(4)];
  const repeat: CalEvent["repeat"] = { kind, every: rnd(3) ? 1 : 1 + rnd(4), ...(kind === "weekly" && rnd(2) ? { weekdays: [rnd(7), rnd(7)] } : {}), ...(rnd(3) ? {} : { until: addDays(start, rnd(500)) }) };
  const startDate = start; // month ends (29–31) come up among these too
  const e = { startDate, repeat };
  const first = addDays("2024-06-01", rnd(400) - 200), last = addDays(first, rnd(800));
  const want: string[] = [];
  for (let d = first; d <= last; d = addDays(d, 1)) if (repeatsOn(e, d)) want.push(d);
  assert.deepEqual(repeatDays(e, first, last), want, JSON.stringify({ e, first, last }));
  cases++;
}
console.log(`ok repeatDays matches repeatsOn (${cases} random repeats)`);

// eventsOn with its by-day index gives the same days' events as looking through the list
{
  const evs: CalEvent[] = [];
  for (let i = 0; i < 400; i++) {
    const start = addDays("2026-01-01", rnd(300));
    evs.push({ id: `e${i}`, title: `t${i}`, startDate: start, endDate: addDays(start, rnd(10) === 0 ? 70 + rnd(100) : rnd(4)), allDay: rnd(2) === 0, startTime: `${String(8 + rnd(10)).padStart(2, "0")}:00`, color: "#000000", memo: "" });
  }
  const plain = (day: string) => evs.filter((e) => e.startDate <= day && day <= e.endDate).map((e) => e.id).sort();
  for (let k = 0; k < 3; k++) for (let i = 0; i < 400; i += 7) {
    const day = addDays("2026-01-01", i);
    assert.deepEqual(eventsOn(evs, day).map((e) => e.id).sort(), plain(day), day);
  }
  // the order of a day stays the sorted one, and changing the returned list does not change the next answer
  const a = eventsOn(evs, "2026-03-01"); a.reverse();
  assert.notDeepEqual(eventsOn(evs, "2026-03-01"), a.length > 1 ? a : [null]);
  console.log("ok eventsOn by-day index matches looking through every event");
}
