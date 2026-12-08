/**
 * 보기 설정 (달력 탭, user 2026-11-23): Google calendars can be hidden from the 달력 tab (its month and day list);
 * the event editor still offers every calendar.
 */
import { useMemo } from "react";
import { selectEvents, useDB } from "../data/store";
import { usePrefs } from "../data/prefs";
import { eventDone, eventsOn, shownOnCalendar, type CalEvent } from "./events";


export function useCalendarEvents(): CalEvent[] {
  const events = useDB(selectEvents);
  const hidden = usePrefs().hiddenGoogleCalendarIds;
  return useMemo(() => shownOnCalendar(events, hidden), [events, hidden]);
}

/**
 * 하이브리드 모드 (실험실, user 2026-12-08): a day's events as checks that count with its to-dos (done or not, and
 * their colour). Nothing when the mode is off.
 */
export function useEventMarks(): (d: string) => { done: boolean; color: string }[] {
  const events = useCalendarEvents();
  const on = usePrefs().hybridMode;
  return useMemo(() => {
    if (!on) return () => [];
    const cache = new Map<string, { done: boolean; color: string }[]>();
    return (d: string) => {
      let v = cache.get(d);
      if (!v) { v = eventsOn(events, d).map((e) => ({ done: eventDone(e, d), color: e.color })); cache.set(d, v); }
      return v;
    };
  }, [events, on]);
}
