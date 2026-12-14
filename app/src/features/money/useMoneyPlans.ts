import { useMemo } from "react";
import { usePrefs } from "../../data/prefs";
import { useDB } from "../../data/store";
import { today } from "../../lib/dates";
import type { Payday } from "../../lib/money";
import { calendarPaydays, calendarSpendings, isPaydayLabel, spendAccounts } from "../../lib/moneyCalendar";

/**
 * The spendings written in 자산 plus the ones read from the 지출 캘린더, and the 월급날 to count the month from: the
 * calendar's 월급날-label events when there are any and no month has two of them, else the day picked by hand
 * (user, 2026-12-12).
 */
export function useMoneyPlans() {
  const plans = useDB((d) => d.money_plans);
  const accounts = useDB((d) => d.money_accounts);
  const records = useDB((d) => d.money_records);
  const events = useDB((d) => d.events);
  const { moneyCalendarId, moneyCalDone, moneyCalSkip, moneyCalCategory, googleLabels, moneyPayday } = usePrefs();
  const day = today();
  return useMemo(() => {
    const labels = moneyCalendarId ? googleLabels[moneyCalendarId] ?? [] : [];
    const paydays = calendarPaydays(events, moneyCalendarId, labels, day);
    const calendar = calendarSpendings(events, moneyCalendarId, day, [...moneyCalDone, ...moneyCalSkip], moneyCalCategory, labels.filter((l) => isPaydayLabel(l.name)).map((l) => l.hex));
    const fromCalendar = paydays.dates.length > 0 && paydays.clashes.length === 0;
    const payday: Payday = fromCalendar ? { dates: paydays.dates, fallback: moneyPayday } : moneyPayday;
    // 지출 계좌: which account each calendar spending leaves, and the checked ones as money gone from it
    const { deductions, missing } = spendAccounts(calendar.plans, events, accounts);
    return { plans: [...plans, ...calendar.plans], calendar, paydays, payday, fromCalendar, records, deductions, missingAccounts: missing };
  }, [plans, accounts, records, events, moneyCalendarId, moneyCalDone, moneyCalSkip, moneyCalCategory, googleLabels, moneyPayday, day]);
}
