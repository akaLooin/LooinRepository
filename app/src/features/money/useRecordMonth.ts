import { useMemo } from "react";
import { usePrefs } from "../../data/prefs";
import { useDB } from "../../data/store";
import { today } from "../../lib/dates";
import type { Payday } from "../../lib/money";
import { calendarPaydays, calendarSpendings, isPaydayLabel, spendAccounts } from "../../lib/moneyCalendar";
import { periodBack, recordLines } from "../../lib/moneyRecords";
import type { useMoneyPlans } from "./useMoneyPlans";

/**
 * 기록 of the month `back` before this one (user, 2027-01-02). The 지출 캘린더 is read only some 70 days around a day
 * (useMoneyPlans), so an older month reads it again around that month.
 */
export function useRecordMonth(back: number, { plans, payday, fromCalendar, records }: ReturnType<typeof useMoneyPlans>) {
  const events = useDB((d) => d.events);
  const accounts = useDB((d) => d.money_accounts);
  const { moneyCalendarId, moneyCalCategory, googleLabels, moneyPayday } = usePrefs();
  const day = today();
  const oldest = useMemo(() => {
    let min = day;
    for (const r of records) if (r.day < min) min = r.day;
    if (moneyCalendarId) for (const e of events) if (e.googleCalendarId === moneyCalendarId) for (const d of e.doneDates ?? []) if (d < min) min = d;
    return min;
  }, [records, events, moneyCalendarId, day]);
  return useMemo(() => {
    const now = new Date();
    const labels = moneyCalendarId ? googleLabels[moneyCalendarId] ?? [] : [];
    const rule: Payday = back && fromCalendar ? { dates: calendarPaydays(events, moneyCalendarId, labels, day, 101 + 31 * back).dates, fallback: moneyPayday } : payday;
    const period = periodBack(now, rule, back);
    let from = plans;
    if (back) {
      from = calendarSpendings(events, moneyCalendarId, period.start, [], moneyCalCategory, labels.filter((l) => isPaydayLabel(l.name)).map((l) => l.hex)).plans;
      spendAccounts(from, events, accounts); // fills in each one's account
    }
    return { period, lines: recordLines(records, from, events, period.start, period.end), hasOlder: oldest < period.start };
  }, [back, plans, payday, fromCalendar, records, events, accounts, moneyCalendarId, moneyCalCategory, googleLabels, moneyPayday, day, oldest]);
}
