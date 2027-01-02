import { useMemo } from "react";
import { usePrefs } from "../../data/prefs";
import { useDB } from "../../data/store";
import { today } from "../../lib/dates";
import { calendarSpendings, isPaydayLabel, spendAccounts } from "../../lib/moneyCalendar";
import { monthBack, recordLines } from "../../lib/moneyRecords";
import type { useMoneyPlans } from "./useMoneyPlans";

/**
 * 기록 of the calendar month `back` before this one (user, 2027-01-02: from the 1st to the last day, not from payday). The 지출 캘린더 is read only some 70 days around a day
 * (useMoneyPlans), so an older month reads it again around that month.
 */
export function useRecordMonth(back: number, { plans, records }: ReturnType<typeof useMoneyPlans>) {
  const events = useDB((d) => d.events);
  const accounts = useDB((d) => d.money_accounts);
  const { moneyCalendarId, moneyCalCategory, googleLabels } = usePrefs();
  const day = today();
  const oldest = useMemo(() => {
    let min = day;
    for (const r of records) if (r.day < min) min = r.day;
    if (moneyCalendarId) for (const e of events) if (e.googleCalendarId === moneyCalendarId) for (const d of e.doneDates ?? []) if (d < min) min = d;
    return min;
  }, [records, events, moneyCalendarId, day]);
  return useMemo(() => {
    const labels = moneyCalendarId ? googleLabels[moneyCalendarId] ?? [] : [];
    const period = monthBack(new Date(), back);
    let from = plans;
    if (back) {
      from = calendarSpendings(events, moneyCalendarId, period.start, [], moneyCalCategory, labels.filter((l) => isPaydayLabel(l.name)).map((l) => l.hex)).plans;
      spendAccounts(from, events, accounts); // fills in each one's account
    }
    return { period, lines: recordLines(records, from, events, period.start, period.end), hasOlder: oldest < period.start };
  }, [back, plans, records, events, accounts, moneyCalendarId, moneyCalCategory, googleLabels, day, oldest]);
}
