// Mirrors replica/schema.sql (phase 1). Field names are camelCase versions of the columns.
import type { Day } from "../lib/dates";
import type { RepeatRule } from "../lib/routines";
import type { CalEvent, EventCategory } from "../lib/events";

export type { CalEvent, EventCategory };

export type Visibility = "public" | "followers" | "partial" | "private";

export type Gender = "male" | "female" | "nonbinary";
export type Profile = {
  id: string; nickname: string; bio: string; avatarUri?: string; statusEmoji?: string;
  /** 설정 → 프로필 (original): ID for friends to find you (phase 2), interests (up to 10) */
  handle?: string; interests?: string[];
  /** 설정 → 계정 (original) */
  gender?: Gender; birthMonth?: string; // "YYYY-MM"
};

export type Category = {
  id: string;
  title: string;
  color: string; // #RRGGBB, typed by the user
  visibility: Visibility;
  sortOrder: number;
  endedAt?: string;
};

export type Todo = {
  id: string;
  categoryId: string;
  title: string;
  date: Day | null; // null = 보관함 (no date yet)
  /** 여러 날 할 일 (2026-11-12) became 일정 (2026-11-18): an old row with an end date is turned into an event on load */
  endDate?: Day | null;
  sortOrder: number;
  isDone: boolean;
  doneAt?: string;
  memo: string;
  memoIsPrivate: boolean;
  remindAt?: string;
  photoUri?: string;
  timerSeconds: number;
  timerStartedAt?: string;
  routineId?: string;
  routineDate?: Day;
  isSkipped?: boolean; // a routine occurrence the user deleted
  /** 중요한 날 (user's feature): long-press the check; its day glows on the calendar */
  isImportant?: boolean;
  createdAt: string;
};

export type Routine = RepeatRule & {
  id: string;
  categoryId: string;
  title: string;
  startDate: Day;
  endDate?: Day;
  timeOfDay?: string; // "HH:MM"
  memo: string;
  manualAdd: boolean; // guess: when on, the routine is offered when adding, not shown automatically
  sortOrder: number;
};

export type DDay = { id: string; title: string; type: "fixed" | "repeat"; targetDate: Day; repeatUnit?: "yearly" | "monthly"; isPrivate: boolean; sortOrder: number;
  /** 당일 포함: the target day itself counts as day 1 (D+1 on the day), for counting days since a start */
  includeToday?: boolean };

export type Diary = {
  id: string;
  date: Day; // one per day
  emoji?: string; // 오늘의 기분: a sticker id ("clover.best") or an emoji
  moodTemp?: number | null; // 기분 온도 0–100° (null = taken away, undefined = never set)
  body: string;
  visibility: Visibility;
  backgroundColor?: string; // #RRGGBB
  imagePaths: string[];
  /** 오늘의 노래 (메인 앱, user 2026-12-09): the song of the day; null = taken away, undefined = never set */
  song?: DiarySong | null;
};
/** a song: its title, singer and, if given, a link to play it (YouTube, Melon, Spotify ...) */
export type DiarySong = { title: string; artist?: string; url?: string };

export type Reminder = { id: string; timeOfDay: string }; // "HH:MM", every day

/** 메모장 (메인 앱, 2026-12-07): notes of one's own, many of them; pinned ones first, then the latest changed. */
export type Note = { id: string; title: string; body: string; pinned?: boolean; color?: string | null; updatedAt: string; createdAt?: string };

/**
 * 자산 (메인 앱, user 2026-12-12; only the owner sees it): money where it is now (an account, cash, savings...). Only
 * `spendable` ones count toward this month's free money. `updatedAt` = when its amount was last set.
 */
export type MoneyAccount = { id: string; name: string; amount: number; spendable: boolean; sortOrder: number; updatedAt: string; isMain?: boolean };
/** 자산 기록 (user, 2026-12-12): 지출 / 수입 / 옮김. A plan marked as gone out leaves one (planId + planPeriod). */
export type MoneyRecord = { id: string; kind: "out" | "in" | "move"; amount: number; accountId: string | null; toAccountId: string | null; title: string; category: string; day: string; planId: string | null; planPeriod: string | null; recordedAt: string };
/**
 * A planned outflow. `repeat` + `every` (user, 2026-12-12: every day, every few weeks, every year...): "once" on
 * `start` (or, with `noDate`, some time in that month), "daily"/"weekly" every `every` days/weeks from `start`,
 * "monthly" on `start`'s day every `every` months, "yearly" on `start`'s day and month. `doneMonths` = months whose
 * times were marked as gone out. `direction` "in" is kept for later (expected income).
 */
export type MoneyRepeat = "once" | "daily" | "weekly" | "monthly" | "yearly";
/**
 * `direction` "move" = 이체: money moved from `accountId` (none = the 주 계좌) to `toAccountId` on its dates (user,
 * 2026-12-21). "budget" = 예산: `amount` kept aside each month for spendings of `category` (user, 2026-12-21); its
 * dates and repeat are not used.
 */
export type MoneyPlan = { id: string; title: string; amount: number; direction: "out" | "in" | "move" | "budget"; toAccountId?: string | null; repeat: MoneyRepeat; every: number; start: string; noDate: boolean; doneMonths: string[]; sortOrder: number; category: string;
  /** the account it goes out of (none = the 주 계좌) */
  accountId?: string | null;
  /** 지출 캘린더 (read from a Google event, never stored): its times, the event, and the event's repeat in words */
  dates?: string[]; doneDates?: string[]; eventId?: string; label?: string;
  /** 지출 캘린더: "지출 계좌" as written, and the event behind each time (a time changed on its own is its own event) */
  accountName?: string; dateIds?: Record<string, string> };

export type DB = { profile: Profile; categories: Category[]; todos: Todo[]; routines: Routine[]; ddays: DDay[]; diaries: Diary[]; reminders: Reminder[]; event_categories: EventCategory[]; events: CalEvent[]; notes: Note[]; money_accounts: MoneyAccount[]; money_plans: MoneyPlan[]; money_records: MoneyRecord[] };
