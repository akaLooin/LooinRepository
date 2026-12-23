// Pure: which local notifications the phone should have scheduled right now. No React Native imports.
import { isVirtual, todosForDay } from "../data/occurrences";
import type { DB } from "../data/types";
import { addDays, toDay } from "./dates";
import { alarmTimes, clock, expandEvents } from "./events";
import type { MoneyPlan } from "../data/types";
import { dailyIds, occurrences, won } from "./money";

export type PlannedNotification = { key: string; at: Date; title: string; body: string };

const DAYS_AHEAD = 7; // reminders are re-planned whenever the app opens or data changes
const MAX = 60; // stay well under Android's limit on scheduled alarms

/**
 * Daily reminders (S22) for the next week, with that day's count in the text, plus each to-do alarm (S05 시간 알림)
 * that is in the future and not done. Re-run after every change; the scheduler replaces everything it scheduled before.
 */
/** When in the day a 하루 알림 rings, for its title and the screen's label (아침 / 점심 / 오후 / 저녁). */
export function partOfDay(hhmm: string): "아침" | "점심" | "오후" | "저녁" {
  const h = Number(hhmm.split(":")[0]);
  return h < 11 ? "아침" : h < 14 ? "점심" : h < 18 ? "오후" : "저녁";
}
const REMINDER_TITLE = { 아침: "좋은 아침, 오늘 할 일", 점심: "점심 체크, 오늘 할 일", 오후: "오후 체크, 오늘 할 일", 저녁: "하루 마무리, 오늘 할 일" } as const;

export type PlanOptions = { reminders?: boolean; paused?: string[];
  /** 매일 묻기 (user, 2026-12-14): the spendings (written + read from the 지출 캘린더) and the time ("HH:MM") to ask */
  moneyDaily?: { plans: MoneyPlan[]; at: string } };

/** The daily fixed spendings of a day not answered yet (for the evening question). */
export function dailyLeftOn(plans: MoneyPlan[], day: string): MoneyPlan[] {
  const [y, m, d] = day.split("-").map(Number);
  const daily = dailyIds(plans, new Date(y, m - 1, d));
  return plans.filter((p) => daily.has(p.id) && occurrences(p, y, m).includes(d) && !p.doneMonths.includes(`d:${day}`) && !p.doneMonths.includes(`x:${day}`) && !p.doneDates?.includes(day));
}

export function planNotifications(db: DB, now: Date, opts: PlanOptions = {}): PlannedNotification[] {
  const remindersOn = opts.reminders !== false;
  const paused = new Set(opts.paused ?? []);
  const out: PlannedNotification[] = [];
  const todayDay = toDay(now.getFullYear(), now.getMonth() + 1, now.getDate());
  for (let i = 0; i < DAYS_AHEAD; i++) {
    const day = addDays(todayDay, i);
    const [y, m, d] = day.split("-").map(Number);
    const todos = todosForDay(db, day);
    const left = todos.filter((t) => !t.isDone).length;
    // routine occurrences with a time that have no row yet ring too (rows are covered below)
    for (const t of todos) {
      if (!isVirtual(t.id) || !t.remindAt) continue;
      const at = new Date(t.remindAt);
      if (at > now) out.push({ key: `todo:${t.id}`, at, title: "", body: t.title });
    }
    for (const r of remindersOn ? db.reminders : []) {
      if (paused.has(r.id)) continue;
      const [hh, mm] = r.timeOfDay.split(":").map(Number);
      const at = new Date(y, m - 1, d, hh, mm);
      if (at <= now) continue;
      const body = left > 0 ? `아직 ${left}개 남았어요` : todos.length ? "오늘 할 일을 모두 끝냈어요" : "오늘 할 일을 적어 볼까요?";
      out.push({ key: `reminder:${r.id}:${day}`, at, title: REMINDER_TITLE[partOfDay(r.timeOfDay)], body });
    }
  }
  for (const t of db.todos) {
    if (!t.remindAt || t.isDone || t.isSkipped) continue;
    const at = new Date(t.remindAt);
    if (at <= now) continue;
    out.push({ key: `todo:${t.id}`, at, title: "", body: t.title });
  }
  // 일정 alarms (n분 전): the title is the event, the body its time
  // a repeating event rings for each of its times in the next weeks
  const nowDay = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, "0")}-${String(now.getDate()).padStart(2, "0")}`;
  for (const e of expandEvents(db.events ?? [], nowDay, addDays(nowDay, 45))) {
    // 알림 여러 개: one notice per alarm (the first keeps the old key)
    alarmTimes(e).forEach((at, i) => {
      if (at <= now) return;
      out.push({ key: i ? `event:${e.id}:${i}` : `event:${e.id}`, at, title: e.title, body: e.allDay ? "오늘 종일 일정" : `${clock(e.startTime ?? "00:00", false)} 시작` });
    });
  }
  // 매일 묻기: one evening notice a day while a daily fixed spending of that day is not answered
  if (opts.moneyDaily) {
    const [hh, mm] = opts.moneyDaily.at.split(":").map(Number);
    for (let i = 0; i < DAYS_AHEAD; i++) {
      const day = addDays(todayDay, i);
      const left = dailyLeftOn(opts.moneyDaily.plans, day);
      if (!left.length) continue;
      const [y, m, d] = day.split("-").map(Number);
      const at = new Date(y, m - 1, d, hh, mm);
      if (at <= now) continue;
      const first = `${left[0].title} ${won(left[0].amount)}`;
      out.push({ key: `money:${day}`, at, title: "오늘 나간 돈 확인", body: `${first}${left.length > 1 ? ` 외 ${left.length - 1}개` : ""}, 오늘 나갔나요?` });
    }
  }
  return out.sort((a, b) => +a.at - +b.at).slice(0, MAX);
}
