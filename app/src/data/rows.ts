// Local objects (camelCase) <-> Supabase rows (snake_case). Field lists follow supabase/migrations.
import type { CalEvent, Category, EventCategory, DDay, Diary, MoneyAccount, MoneyPlan, MoneyRecord, Note, Profile, Reminder, Routine, Todo } from "./types";

export type Table = "categories" | "routines" | "todos" | "ddays" | "diaries" | "reminders" | "event_categories" | "events" | "notes" | "money_accounts" | "money_plans" | "money_records";
export const TABLES: Table[] = ["categories", "routines", "todos", "ddays", "diaries", "reminders", "event_categories", "events", "notes", "money_accounts", "money_plans", "money_records"]; // push order (parents first)

import { normalizePlan } from "../lib/money";

type Row = Record<string, unknown>;
const n = (v: unknown) => (v === undefined ? null : v);
const u = <T,>(v: T | null | undefined) => (v === null ? undefined : v) as T | undefined;

export const toRow = {
  // the newer columns (migration 20261107000000) are sent only once set, so a project without them keeps syncing
  profiles: (p: Profile): Row => ({
    id: p.id, nickname: p.nickname, bio: p.bio, avatar_path: n(p.avatarUri), status_emoji: n(p.statusEmoji),
    ...(p.handle !== undefined ? { handle: p.handle || null } : {}),
    ...(p.interests !== undefined ? { interests: p.interests } : {}),
    ...(p.gender !== undefined ? { gender: p.gender } : {}),
    ...(p.birthMonth !== undefined ? { birth_month: p.birthMonth || null } : {}),
  }),
  categories: (c: Category, user_id: string): Row => ({ id: c.id, user_id, title: c.title, color: c.color, visibility: c.visibility, sort_order: c.sortOrder, ended_at: n(c.endedAt) }),
  routines: (r: Routine, user_id: string): Row => ({
    id: r.id, user_id, category_id: r.categoryId, title: r.title, start_date: r.startDate, end_date: n(r.endDate), repeat_type: r.repeatType,
    interval_days: n(r.intervalDays), weekdays: n(r.weekdays), month_days: n(r.monthDays), year_month: n(r.yearMonth), year_day: n(r.yearDay),
    time_of_day: n(r.timeOfDay), memo: r.memo, manual_add: r.manualAdd, sort_order: r.sortOrder,
  }),
  todos: (t: Todo, user_id: string): Row => ({
    id: t.id, user_id, category_id: t.categoryId, title: t.title, date: t.date, sort_order: t.sortOrder, is_done: t.isDone, done_at: n(t.doneAt),
    memo: t.memo, memo_is_private: t.memoIsPrivate, remind_at: n(t.remindAt), photo_path: n(t.photoUri), timer_seconds: t.timerSeconds,
    timer_started_at: n(t.timerStartedAt), routine_id: n(t.routineId), routine_date: n(t.routineDate), is_skipped: t.isSkipped ?? false,
    // sent only once used, so syncing keeps working before 20261112000000 is run
    ...(t.endDate !== undefined ? { end_date: t.endDate } : {}),
    // 중요한 날 (SQL 20261120000000): sent only once set
    ...(t.isImportant !== undefined ? { is_important: t.isImportant } : {}),
  }),
  reminders: (r: Reminder, user_id: string): Row => ({ id: r.id, user_id, time_of_day: r.timeOfDay }),
  diaries: (d: Diary, user_id: string): Row => ({
    id: d.id, user_id, date: d.date, emoji: n(d.emoji), body: d.body, visibility: d.visibility, background_color: n(d.backgroundColor), image_paths: d.imagePaths,
    // only once set: a server without the column (SQL 20261109000100 not run yet) still takes the diary
    ...(d.moodTemp !== undefined ? { mood_temp: d.moodTemp } : {}),
    // 오늘의 노래 (SQL 20261204000000): only once set, like the mood temperature
    ...(d.song !== undefined ? { song: d.song } : {}),
  }),
  ddays: (d: DDay, user_id: string): Row => ({ id: d.id, user_id, title: d.title, type: d.type, target_date: d.targetDate, repeat_unit: n(d.type === "repeat" ? d.repeatUnit ?? "yearly" : undefined), is_private: d.isPrivate, sort_order: d.sortOrder,
    // only once set: a server without the column (SQL 20261112000000 not run yet) still takes the D-day
    ...(d.includeToday !== undefined ? { include_today: d.includeToday } : {}) }),
  // 일정 (SQL 20261118000000)
  events: (e: CalEvent, user_id: string): Row => ({
    id: e.id, user_id, title: e.title, start_date: e.startDate, end_date: e.endDate, all_day: e.allDay,
    start_time: e.allDay ? null : n(e.startTime), end_time: e.allDay ? null : n(e.endTime), color: e.color, memo: e.memo, alarm_minutes: n(e.alarmMinutes),
    ...(e.important !== undefined ? { important: e.important } : {}),
    // 일정 카테고리 · 반복 (SQL 20261124000000): sent only once used, so other events keep syncing before it is run
    ...(e.categoryId !== undefined ? { category_id: e.categoryId } : {}),
    ...(e.repeat !== undefined ? { repeat: e.repeat } : {}),
    ...(e.skipDates !== undefined ? { skip_dates: e.skipDates } : {}),
    // 구글 캘린더 (SQL 20261125000000): sent once picked (null = back to 립마크 only)
    ...(e.googleCalendarId !== undefined ? { google_calendar_id: e.googleCalendarId } : {}),
    // 장소 (SQL 20261126000000): sent once written; the meeting link is the server's
    ...(e.location !== undefined ? { location: e.location } : {}),
    // 알림 여러 개 · 참석자 · 시간대 · 화상 회의 (SQL 20261127000000): sent once used. A changed single alarm (an editor
    // that only knows alarmMinutes) wins over an older list.
    ...(e.alarms !== undefined ? { alarms: e.alarms[0] === (e.alarmMinutes ?? undefined) ? e.alarms : e.alarmMinutes != null ? [e.alarmMinutes] : [] } : {}),
    ...(e.attendees !== undefined ? { attendees: e.attendees } : {}),
    ...(e.timeZone !== undefined ? { time_zone: e.timeZone } : {}),
    ...(e.instanceOf !== undefined ? { instance_of: e.instanceOf } : {}),
    // 하이브리드 모드 (SQL 20261201000000): sent once something is checked
    ...(e.doneDates !== undefined ? { done_dates: e.doneDates } : {}),
    // 날마다 따로 체크 (SQL 20261203000000): sent once set
    ...(e.doneEachDay !== undefined ? { done_each_day: e.doneEachDay } : {}),
    // 지출 금액 · 지출 계좌 (SQL 20261215000000): sent once written
    ...(e.spendAmount !== undefined ? { spend_amount: e.spendAmount } : {}),
    ...(e.spendAccountId !== undefined ? { spend_account_id: e.spendAccountId } : {}),
    // "new" = make a meeting, "" = take it off (the server asks Google and keeps the link it makes)
    ...(e.meetLink !== undefined ? { meet_link: e.meetLink } : {}),
  }),
  event_categories: (k: EventCategory, user_id: string): Row => ({ id: k.id, user_id, title: k.title, color: k.color, sort_order: k.sortOrder,
    // 공개 범위 (SQL 20261129000000): sent once set
    ...(k.visibility ? { visibility: k.visibility } : {}) }),
  // 메모장 (SQL 20261130000000); the server keeps its own updated_at
  notes: (n: Note, user_id: string): Row => ({ id: n.id, user_id, title: n.title.slice(0, 100), body: n.body.slice(0, 20000), pinned: !!n.pinned, color: n.color ?? null }),
  // 자산 (SQL 20261212000000): only the owner reads them
  money_accounts: (a: MoneyAccount, user_id: string): Row => ({ id: a.id, user_id, name: a.name.slice(0, 40), amount: Math.round(a.amount), spendable: a.spendable,
    sort_order: a.sortOrder, amount_at: a.updatedAt, is_main: !!a.isMain }),
  money_plans: (p: MoneyPlan, user_id: string): Row => ({ id: p.id, user_id, title: p.title.slice(0, 60), amount: Math.max(0, Math.round(p.amount)), direction: p.direction,
    repeat: p.repeat, every: Math.max(1, Math.round(p.every)), start: p.start, no_date: p.noDate, done_months: p.doneMonths, sort_order: p.sortOrder, category: p.category, account_id: p.accountId ?? null,
    ...(p.direction === "move" ? { to_account_id: p.toAccountId ?? null } : {}) }),
  money_records: (r: MoneyRecord, user_id: string): Row => ({ id: r.id, user_id, kind: r.kind, amount: Math.max(0, Math.round(r.amount)), account_id: r.accountId, to_account_id: r.toAccountId,
    title: r.title.slice(0, 60), category: r.category || "etc", day: r.day, plan_id: r.planId, plan_period: r.planPeriod, recorded_at: r.recordedAt }),
};

// eslint-disable-next-line @typescript-eslint/no-explicit-any
type R = any;
export const fromRow = {
  profiles: (r: R): Profile => ({
    id: r.id, nickname: r.nickname, bio: r.bio ?? "", avatarUri: u(r.avatar_path), statusEmoji: u(r.status_emoji),
    handle: u(r.handle), interests: Array.isArray(r.interests) ? r.interests.map(String) : undefined,
    gender: r.gender === "male" || r.gender === "female" || r.gender === "nonbinary" ? r.gender : undefined, birthMonth: u(r.birth_month),
  }),
  categories: (r: R): Category => ({ id: r.id, title: r.title, color: r.color, visibility: r.visibility, sortOrder: Number(r.sort_order), endedAt: u(r.ended_at) }),
  routines: (r: R): Routine => ({
    id: r.id, categoryId: r.category_id, title: r.title, startDate: r.start_date, endDate: u(r.end_date), repeatType: r.repeat_type,
    intervalDays: u(r.interval_days), weekdays: u(r.weekdays), monthDays: u(r.month_days), yearMonth: u(r.year_month), yearDay: u(r.year_day),
    timeOfDay: r.time_of_day ? String(r.time_of_day).slice(0, 5) : undefined, memo: r.memo ?? "", manualAdd: !!r.manual_add, sortOrder: Number(r.sort_order),
  }),
  todos: (r: R): Todo => ({
    id: r.id, categoryId: r.category_id, title: r.title, date: r.date, sortOrder: Number(r.sort_order), isDone: !!r.is_done, doneAt: u(r.done_at),
    memo: r.memo ?? "", memoIsPrivate: !!r.memo_is_private, remindAt: u(r.remind_at), photoUri: u(r.photo_path), timerSeconds: r.timer_seconds ?? 0,
    timerStartedAt: u(r.timer_started_at), routineId: u(r.routine_id), routineDate: u(r.routine_date), isSkipped: !!r.is_skipped, createdAt: r.created_at ?? "",
    ...(r.end_date ? { endDate: r.end_date } : {}),
    ...(r.is_important ? { isImportant: true } : {}),
  }),
  reminders: (r: R): Reminder => ({ id: r.id, timeOfDay: String(r.time_of_day).slice(0, 5) }),
  diaries: (r: R): Diary => ({
    id: r.id, date: r.date, emoji: u(r.emoji), body: r.body ?? "", visibility: r.visibility, backgroundColor: u(r.background_color), imagePaths: r.image_paths ?? [],
    ...(typeof r.mood_temp === "number" ? { moodTemp: r.mood_temp } : {}),
    ...(r.song && typeof r.song === "object" && typeof r.song.title === "string" && r.song.title.trim()
      ? { song: { title: String(r.song.title), ...(r.song.artist ? { artist: String(r.song.artist) } : {}), ...(r.song.url ? { url: String(r.song.url) } : {}) } } : {}),
  }),
  ddays: (r: R): DDay => ({ id: r.id, title: r.title, type: r.type, targetDate: r.target_date, repeatUnit: u(r.repeat_unit), isPrivate: !!r.is_private, sortOrder: Number(r.sort_order),
    ...(typeof r.include_today === "boolean" ? { includeToday: r.include_today } : {}) }),
  events: (r: R): CalEvent => ({
    id: r.id, title: r.title, startDate: r.start_date, endDate: r.end_date ?? r.start_date, allDay: !!r.all_day,
    startTime: r.start_time ? String(r.start_time).slice(0, 5) : undefined, endTime: r.end_time ? String(r.end_time).slice(0, 5) : undefined,
    color: r.color ?? "#4A90E2", memo: r.memo ?? "", alarmMinutes: typeof r.alarm_minutes === "number" ? r.alarm_minutes : null,
    ...(r.important ? { important: true } : {}),
    ...(r.category_id ? { categoryId: r.category_id } : {}),
    ...(r.repeat && typeof r.repeat === "object" && r.repeat.kind ? { repeat: r.repeat } : {}),
    ...(Array.isArray(r.skip_dates) && r.skip_dates.length ? { skipDates: r.skip_dates.map(String) } : {}),
    ...(r.google_calendar_id ? { googleCalendarId: String(r.google_calendar_id) } : {}),
    ...(r.location ? { location: String(r.location) } : {}),
    ...(r.meet_link ? { meetLink: String(r.meet_link) } : {}),
    ...(Array.isArray(r.alarms) ? { alarms: r.alarms.filter((m: unknown) => typeof m === "number") } : {}),
    ...(Array.isArray(r.attendees) && r.attendees.length ? { attendees: r.attendees.filter((g: R) => g && typeof g.email === "string") } : {}),
    ...(r.time_zone ? { timeZone: String(r.time_zone) } : {}),
    ...(Array.isArray(r.attachments) && r.attachments.length ? { attachments: r.attachments.filter((a: R) => a && a.url).map((a: R) => ({ title: String(a.title ?? "첨부파일"), url: String(a.url) })) } : {}),
    ...(r.instance_of ? { instanceOf: String(r.instance_of) } : {}),
    ...(Array.isArray(r.done_dates) && r.done_dates.length ? { doneDates: r.done_dates.map(String) } : {}),
    ...(r.done_each_day ? { doneEachDay: true } : {}),
    ...(r.spend_amount != null && Number(r.spend_amount) > 0 ? { spendAmount: Number(r.spend_amount) } : {}),
    ...(r.spend_account_id ? { spendAccountId: String(r.spend_account_id) } : {}),
  }),
  event_categories: (r: R): EventCategory => ({ id: r.id, title: r.title, color: r.color ?? "#4A90E2", sortOrder: Number(r.sort_order ?? 0),
    ...(r.visibility === "public" || r.visibility === "followers" || r.visibility === "friends" || r.visibility === "private" ? { visibility: r.visibility } : {}) }),
  notes: (r: R): Note => ({ id: r.id, title: r.title ?? "", body: r.body ?? "", pinned: !!r.pinned, color: r.color ?? null, updatedAt: r.updated_at ?? new Date().toISOString(), createdAt: r.created_at ?? undefined }),
  money_accounts: (r: R): MoneyAccount => ({ id: r.id, name: r.name ?? "", amount: Number(r.amount ?? 0), spendable: r.spendable !== false, sortOrder: Number(r.sort_order ?? 0),
    updatedAt: r.amount_at ?? r.updated_at ?? new Date().toISOString(), isMain: !!r.is_main }),
  money_plans: (r: R): MoneyPlan => normalizePlan({ id: r.id, title: r.title ?? "", amount: Number(r.amount ?? 0), direction: r.direction,
    repeat: r.repeat, every: r.every, start: r.start, noDate: !!r.no_date, month: r.month, day: r.day,
    doneMonths: Array.isArray(r.done_months) ? r.done_months.map(String) : [], sortOrder: Number(r.sort_order ?? 0), category: r.category, accountId: r.account_id ?? null, toAccountId: r.to_account_id ?? null }),
  money_records: (r: R): MoneyRecord => ({ id: r.id, kind: r.kind === "in" || r.kind === "move" ? r.kind : "out", amount: Number(r.amount ?? 0), accountId: r.account_id ?? null,
    toAccountId: r.to_account_id ?? null, title: r.title ?? "", category: r.category ?? "etc", day: String(r.day ?? "").slice(0, 10), planId: r.plan_id ?? null, planPeriod: r.plan_period ?? null,
    recordedAt: r.recorded_at ?? r.created_at ?? new Date().toISOString() }),
};
