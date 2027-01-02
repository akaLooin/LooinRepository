/**
 * 지출 캘린더 (user, 2026-12-12): one Google calendar picked as the spending calendar. Its events with a 지출 금액
 * (written under the description in the event sheet; older ones: a line "지출 금액: <금액>" in the description) count
 * as spendings, named by their title: an event without a repeat is a one-time spending, a repeating one a fixed
 * spending that follows the repeat. Read from the events already synced from Google; nothing is stored, so changing
 * the event in Google Calendar changes the spending. Pure, for tests.
 */
import { addDays, type Day } from "./dates";
import { eventDone, expandEvents, repeatLabel as eventRepeatLabel, repeatsOn, type CalEvent } from "./events";
import type { MoneyAccount } from "../data/types";
import { mainAccount, type Deduction } from "./money";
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
  const text = plain(memo);
  const m = /지출\s*금액\s*[:：]?\s*([0-9][0-9,]*(?:\.[0-9]+)?\s*(?:만)?\s*원?)/.exec(text);
  return m ? parseAmount(m[1]) : null;
}

const plain = (memo: string) => memo.replace(/<br\s*\/?>/gi, "\n").replace(/<\/(p|div|li)>/gi, "\n").replace(/<[^>]+>/g, " ").replace(/&nbsp;/g, " ");
/** "지출 계좌: 월급 통장" in the description → "월급 통장" (to the end of that line). */
export function parseSpendAccount(memo: string | undefined): string | null {
  if (!memo) return null;
  const m = /지출\s*계좌\s*[:：]?\s*([^\n]+)/.exec(plain(memo));
  const name = m?.[1].trim();
  return name ? name.slice(0, 40) : null;
}
const norm = (s: string) => s.replace(/\s/g, "").toLowerCase();
/** The account a name means: the same name (spaces and case aside), else one that contains it; null when none. */
export function findAccount(name: string, accounts: MoneyAccount[]): MoneyAccount | null {
  const n = norm(name);
  return accounts.find((a) => norm(a.name) === n) ?? accounts.find((a) => norm(a.name).includes(n) || (n.includes(norm(a.name)) && norm(a.name).length > 1)) ?? null;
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
 * `today` − `back` to + 70 days. `clashes` lists the months ("2026-12") with more than one payday, which the caller warns
 * about (and then keeps the payday set by hand).
 */
export function calendarPaydays(events: CalEvent[], calendarId: string | null, labels: { hex: string; name?: string }[], today: Day, back = 70): Paydays {
  const hexes = labels.filter((l) => isPaydayLabel(l.name)).map((l) => l.hex);
  if (!calendarId || !hexes.length) return { dates: [], clashes: [] };
  const from = addDays(today, -back), to = addDays(today, 70);
  const mine = events.filter((e) => e.googleCalendarId === calendarId && hexes.some((h) => sameColor(h, e.color)));
  const dates = [...new Set(expandEvents(mine, from, to).map((x) => x.startDate))].filter((d) => d >= from && d <= to).sort();
  const perMonth = new Map<string, number>();
  for (const d of dates) perMonth.set(d.slice(0, 7), (perMonth.get(d.slice(0, 7)) ?? 0) + 1);
  return { dates, clashes: [...perMonth].filter(([, n]) => n > 1).map(([m]) => m) };
}

/**
 * What an event spends and from which account. A time of a repeat changed on its own ("이 일정만") keeps what was
 * written for that time, and takes the rest from its repeat (user, 2026-12-24: its account was ignored).
 */
export function spendOf(e: CalEvent, series?: CalEvent): { amount: number | null; accountId?: string; accountName?: string } {
  const own = e.spendAmount && e.spendAmount > 0 ? e.spendAmount : null;
  const base = series ? spendOf(series) : null;
  // the old description lines count only while nothing was picked in the event sheet, here or on the repeat
  const amount = own ?? (series?.spendAmount ? base!.amount : parseSpendMemo(e.memo) ?? base?.amount ?? null);
  const accountId = e.spendAccountId || base?.accountId || undefined;
  return { amount, accountId, accountName: accountId ? undefined : parseSpendAccount(e.memo) ?? base?.accountName };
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
  const extraIds = new Map<string, Record<string, string>>();
  const apart = new Map<string, CalEvent>(); // ...unless its amount or account differs: then a spending of its own
  for (const e of mine) {
    const series = e.instanceOf?.split("|")[0];
    if (!series || !byId.has(series)) continue;
    const a = spendOf(e, byId.get(series)), b = spendOf(byId.get(series)!);
    if (a.amount !== b.amount || a.accountId !== b.accountId || a.accountName !== b.accountName) { apart.set(e.id, byId.get(series)!); continue; }
    extra.set(series, [...(extra.get(series) ?? []), e.startDate]);
    extraIds.set(series, { ...(extraIds.get(series) ?? {}), [e.startDate]: e.id });
    if (eventDone(e)) extraDone.set(series, [...(extraDone.get(series) ?? []), e.startDate]);
  }
  for (const e of mine) {
    const series = e.instanceOf?.split("|")[0];
    const from1 = apart.get(e.id);
    if (series && byId.has(series) && !from1) continue;
    const { amount, accountId, accountName } = spendOf(e, from1);
    if (amount === null) { skipped.push(e.title); continue; }
    const parsed = { name: e.title.trim() || "이름 없음", amount };
    const times = expandEvents([e], from, to);
    const dates = [...new Set([...times.map((x) => x.startDate), ...(extra.get(e.id) ?? [])])].filter((d) => d >= from && d <= to).sort();
    // 하이브리드 모드: a time checked off on the calendar has gone out (user, 2026-12-12)
    const doneDates = [...times.filter((x) => eventDone(x)).map((x) => x.startDate), ...(extraDone.get(e.id) ?? [])];
    const r = e.repeat ?? from1?.repeat; // a time kept apart still belongs to a daily / weekly spending (매일 묻기)
    plans.push({
      id: `cal:${e.id}`, title: parsed.name, amount: parsed.amount, direction: "out",
      repeat: r ? KIND[r.kind] : "once", every: r?.every ?? 1, start: e.startDate, noDate: false,
      doneMonths: done.filter((k) => k.startsWith(`${e.id}|`)).map((k) => k.slice(e.id.length + 1)),
      sortOrder: 0, category: categories[e.id] ?? (from1 ? categories[from1.id] : undefined) ?? guessCategory(parsed.name),
      dates, doneDates, eventId: e.id, label: from1 ? "반복 중 이날만 따로" : r ? eventRepeatLabel(r, e.startDate) : undefined,
      ...(accountId ? { accountId } : {}),
      accountName, dateIds: extraIds.get(e.id),
    });
  }
  return { plans, skipped };
}

/**
 * 지출 계좌 (user, 2026-12-12): each calendar spending's account — the one picked in the event sheet, else the one an
 * older description names, else the 주 계좌 (also when the picked account was deleted) —
 * and every time checked off on the calendar as money that left that account (all checks, not only this period's).
 * `missing` lists names that match no account (those go to the 주 계좌).
 */
export function spendAccounts(plans: MoneyPlan[], events: CalEvent[], accounts: MoneyAccount[]): { deductions: Deduction[]; missing: string[] } {
  const main = mainAccount(accounts);
  const byId = new Map(events.map((e) => [e.id, e]));
  const deductions: Deduction[] = [];
  const missing = new Set<string>();
  for (const p of plans) {
    if (!p.eventId) continue;
    const picked = p.accountId ? accounts.find((a) => a.id === p.accountId) ?? null : null;
    const named = !picked && p.accountName ? findAccount(p.accountName, accounts) : null;
    if (!picked && p.accountName && !named) missing.add(p.accountName);
    const acc = picked ?? named ?? main;
    p.accountId = acc?.id ?? null;
    if (!acc) continue;
    const e = byId.get(p.eventId);
    const days = new Set<string>();
    if (e) for (const d of e.doneDates ?? []) if (e.repeat ? repeatsOn(e, d) : d === e.startDate) days.add(d);
    for (const [d, id] of Object.entries(p.dateIds ?? {})) { const x = byId.get(id); if (x && eventDone(x)) days.add(d); }
    for (const d of days) deductions.push({ accountId: acc.id, amount: p.amount, date: d });
  }
  return { deductions, missing: [...missing] };
}
