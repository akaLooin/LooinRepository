import { useMemo } from "react";
import { usePrefs } from "../../data/prefs";
import { useDB } from "../../data/store";
import { today } from "../../lib/dates";
import type { Payday } from "../../lib/money";
import { calendarPaydays, calendarSpendings, isPaydayLabel } from "../../lib/moneyCalendar";

/**
 * The spendings written in 자산 plus the ones read from the 지출 캘린더, and the 월급날 to count the month from: the
 * calendar's 월급날-label events when there are any and no month has two of them, else the day picked by hand
 * (user, 2026-12-12).
 */
export function useMoneyPlans() {
  const plans = useDB((d) => d.money_plans);
  const events = useDB((d) => d.events);
  const { moneyCalendarId, moneyCalDone, moneyCalCategory, googleLabels, moneyPayday } = usePrefs();
  const day = today();
  return useMemo(() => {
    const labels = moneyCalendarId ? googleLabels[moneyCalendarId] ?? [] : [];
    const paydays = calendarPaydays(events, moneyCalendarId, labels, day);
    const calendar = calendarSpendings(events, moneyCalendarId, day, moneyCalDone, moneyCalCategory, labels.filter((l) => isPaydayLabel(l.name)).map((l) => l.hex));
    const fromCalendar = paydays.dates.length > 0 && paydays.clashes.length === 0;
    const payday: Payday = fromCalendar ? { dates: paydays.dates, fallback: moneyPayday } : moneyPayday;
    return { plans: [...plans, ...calendar.plans], calendar, paydays, payday, fromCalendar };
  }, [plans, events, moneyCalendarId, moneyCalDone, moneyCalCategory, googleLabels, moneyPayday, day]);
}
