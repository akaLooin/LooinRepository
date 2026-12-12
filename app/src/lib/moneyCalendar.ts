/**
 * 지출 캘린더 (user, 2026-12-12): one Google calendar picked as the spending calendar. Its events with a line
 * "지출 금액: <금액>" in the description count as spendings, named by their title: an event without a repeat is a one-time spending, a repeating one a fixed
 * spending that follows the repeat. Read from the events already synced from Google; nothing is stored, so changing
 * the event in Google Calendar changes the spending. Pure, for tests.
 */
import { addDays, type Day } from "./dates";
import { eventDone, expandEvents, repeatLabel as eventRepeatLabel, type CalEvent } from "./events";
import type { MoneyPlan, MoneyRepeat } from "../data/types";

/** "17,000", "50만", "1.5만원", "4500원" → a whole number of won, or null. */
export function parseAmount(text: string): number | null {
  const m = /^([0-9][0-9,]*(?:\.[0-9]+)?)\s*(만)?\s*원?$/.exec(text.trim());
  if (!m) return null;
  let n = Number(m[1].replace(/,/g, ""));
  if (m[2]) n *= 10_000;
  return Number.isFinite(n) && n > 0 ? Math.round(n) : null;
}
/**
 * The amount in an event's description: a line "지출 금액: 17,000원" (user, 2026-12-12: the title stays the title).
 * Google sends descriptions as HTML at times, so tags are taken out first.
 */
export function parseSpendMemo(memo: string | undefined): number | null {
  if (!memo) return null;
  const text = memo.replace(/<br\s*\/?>/gi, "\n").replace(/<[^>]+>/g, " ").replace(/&nbsp;/g, " ");
  const m = /지출\s*금액\s*[:：]?\s*([0-9][0-9,]*(?:\.[0-9]+)?\s*(?:만)?\s*원?)/.exec(text);
  return m ? parseAmount(m[1]) : null;
}

const GUESS: [RegExp, string][] = [
  [/월세|관리비|전세|가스|전기|수도|이자/, "home"], [/통신|폰|휴대|인터넷|요금제/, "phone"],
  [/넷플릭스|유튜브|구독|멜론|스포티파이|디즈니|티빙|웨이브|쿠팡|애플|구글|icloud|chatgpt|claude|notion/i, "sub"],
  [/보험/, "insure"], [/카드|대출|할부|상환/, "loan"], [/교통|버스|지하철|택시|주유|기름|톨/, "move"],
  [/식비|밥|커피|점심|저녁|배달|간식|장보기/, "food"], [/축의|조의|부조|선물|생일|경조/, "gift"],
];
/** A first guess at the category from the name (the owner can change it). */
export const guessCategory = (name: string) => GUESS.find(([re]) => re.test(name))?.[1] ?? "etc";

const KIND: Record<string, MoneyRepeat> = { daily: "daily", weekly: "weekly", monthly: "monthly", yearly: "yearly" };

/** A label named like 월급날 (spaces ignored): its colour marks the payday events. */
export const isPaydayLabel = (name: string | undefined) => !!name && /월급/.test(name.replace(/\s/g, ""));
const sameColor = (a: string, b: string) => a.toLowerCase() === b.toLowerCase();

export type Paydays = { dates: Day[]; clashes: string[] };
/**
 * 월급날 from the 지출 캘린더 (user, 2026-12-12): its events coloured with a label named 월급날, with their times from
 * `today` − 70 to + 70 days. `clashes` lists the months ("2026-12") with more than one payday, which the caller warns
 * about (and then keeps the payday set by hand).
 */
export function calendarPaydays(events: CalEvent[], calendarId: string | null, labels: { hex: string; name?: string }[], today: Day): Paydays {
  const hexes = labels.filter((l) => isPaydayLabel(l.name)).map((l) => l.hex);
  if (!calendarId || !hexes.length) return { dates: [], clashes: [] };
  const from = addDays(today, -70), to = addDays(today, 70);
  const mine = events.filter((e) => e.googleCalendarId === calendarId && hexes.some((h) => sameColor(h, e.color)));
  const dates = [...new Set(expandEvents(mine, from, to).map((x) => x.startDate))].filter((d) => d >= from && d <= to).sort();
  const perMonth = new Map<string, number>();
  for (const d of dates) perMonth.set(d.slice(0, 7), (perMonth.get(d.slice(0, 7)) ?? 0) + 1);
  return { dates, clashes: [...perMonth].filter(([, n]) => n > 1).map(([m]) => m) };
}

export type CalendarSpendings = { plans: MoneyPlan[]; skipped: string[] };
/**
 * The spending calendar's events as spendings (id "cal:<event id>"), with their times from `today` − 70 to + 70 days
 * (enough for this period and the next week). `done` holds "<event id>|<period key>" marks; `categories` the owner's
 * choice per event. Events without the amount line are listed in `skipped`.
 */
export function calendarSpendings(events: CalEvent[], calendarId: string | null, today: Day, done: string[], categories: Record<string, string>, paydayHexes: string[] = []): CalendarSpendings {
  if (!calendarId) return { plans: [], skipped: [] };
  // payday events (the 월급날 label) are not spendings
  const mine = events.filter((e) => e.googleCalendarId === calendarId && !paydayHexes.some((h) => sameColor(h, e.color)));
  const from = addDays(today, -70), to = addDays(today, 70);
  const byId = new Map(mine.map((e) => [e.id, e]));
  const plans: MoneyPlan[] = [];
  const skipped: string[] = [];
  const extra = new Map<string, Day[]>(); // a time of a repeat changed on its own stays a time of that repeat
  const extraDone = new Map<string, Day[]>();
  for (const e of mine) {
    const series = e.instanceOf?.split("|")[0];
    if (!series || !byId.has(series)) continue;
    extra.set(series, [...(extra.get(series) ?? []), e.startDate]);
    if (eventDone(e)) extraDone.set(series, [...(extraDone.get(series) ?? []), e.startDate]);
  }
  for (const e of mine) {
    const series = e.instanceOf?.split("|")[0];
    if (series && byId.has(series)) continue;
    const amount = parseSpendMemo(e.memo);
    if (amount === null) { skipped.push(e.title); continue; }
    const parsed = { name: e.title.trim() || "이름 없음", amount };
    const times = expandEvents([e], from, to);
    const dates = [...new Set([...times.map((x) => x.startDate), ...(extra.get(e.id) ?? [])])].filter((d) => d >= from && d <= to).sort();
    // 하이브리드 모드: a time checked off on the calendar has gone out (user, 2026-12-12)
    const doneDates = [...times.filter((x) => eventDone(x)).map((x) => x.startDate), ...(extraDone.get(e.id) ?? [])];
    const r = e.repeat;
    plans.push({
      id: `cal:${e.id}`, title: parsed.name, amount: parsed.amount, direction: "out",
      repeat: r ? KIND[r.kind] : "once", every: r?.every ?? 1, start: e.startDate, noDate: false,
      doneMonths: done.filter((k) => k.startsWith(`${e.id}|`)).map((k) => k.slice(e.id.length + 1)),
      sortOrder: 0, category: categories[e.id] ?? guessCategory(parsed.name),
      dates, doneDates, eventId: e.id, label: r ? eventRepeatLabel(r, e.startDate) : undefined,
    });
  }
  return { plans, skipped };
}
