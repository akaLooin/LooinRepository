/**
 * 구글 캘린더 연동 (메인 앱, 2026-11-23; user's choice: two ways, through the server, calendars picked in 설정).
 * The server function `google-calendar` talks to Google; the app only connects, picks calendars and asks for a
 * sync. Events from Google arrive like any other change (the usual sync pulls them).
 */
import { Linking } from "react-native";
import { onSynced, syncNow } from "../data/store";
import { getPrefs, setPref } from "../data/prefs";
import { supabase } from "./supabase";

export type GoogleStatus = { connected: boolean; email?: string | null; last_sync_at?: string | null; last_error?: string | null; missing?: boolean };
export type GoogleCalendar = { calendar_id: string; summary: string; color: string; can_write: boolean; selected: boolean; is_default: boolean; category_id?: string | null };

const FN = "google-calendar";
/** "not_set_up": the server's Google keys are not in yet (a PC step); "no_sql": the SQL has not been run. */
export class GoogleError extends Error {}

async function call(action: string, extra: Record<string, unknown> = {}): Promise<Record<string, unknown>> {
  if (!supabase) throw new GoogleError("로그인이 필요해요");
  const { data, error } = await supabase.functions.invoke(FN, { body: { action, ...extra } });
  if (error) {
    const ctx = (error as { context?: Response }).context;
    const body = ctx ? await ctx.json().catch(() => null) : null;
    if (body?.error === "not_set_up") throw new GoogleError("서버에 구글 설정이 아직 없어요 (PC에서 할 일)");
    if (ctx?.status === 404) throw new GoogleError("서버에 연동 기능이 아직 없어요 (PC에서 할 일)");
    throw new GoogleError(body?.error ? String(body.error) : "서버에 닿지 않았어요");
  }
  return data ?? {};
}

export async function googleStatus(): Promise<GoogleStatus> {
  if (!supabase) return { connected: false };
  const { data, error } = await supabase.rpc("google_status");
  if (error) return { connected: false, missing: true };
  const s = data as GoogleStatus;
  if (getPrefs().googleLinked !== !!s.connected) setPref("googleLinked", !!s.connected);
  if (s.connected && s.email && getPrefs().googleEmail !== s.email) setPref("googleEmail", s.email);
  return s;
}

export async function googleCalendars(): Promise<GoogleCalendar[]> {
  if (!supabase) return [];
  const { data } = await supabase.from("google_calendars").select("calendar_id, summary, color, can_write, selected, is_default, category_id").order("summary");
  let list = (data ?? []) as GoogleCalendar[];
  // every calendar of the account is synced (user, 2026-11-23); hiding one is 달력 탭 → 관리 → 보기 설정
  const off = list.filter((k) => !k.selected).map((k) => k.calendar_id);
  if (off.length) {
    await supabase.from("google_calendars").update({ selected: true }).in("calendar_id", off);
    list = list.map((k) => ({ ...k, selected: true }));
    setTimeout(() => { syncGoogle().catch(() => {}); }, 0);
  }
  // with its 일정 카테고리, read-only ones too (보기 설정 showed such a calendar twice, user 2026-12-08)
  setPref("googleAllCalendars", list.map((k) => ({ id: k.calendar_id, summary: k.summary, color: k.color, categoryId: k.category_id ?? null })));
  // the event editor offers the picked ones it can write to
  setPref("googleCalendars", list.filter((k) => k.selected && k.can_write).map((k) => ({ id: k.calendar_id, summary: k.summary, color: k.color, categoryId: k.category_id ?? null })));
  setPref("googleReadOnlyCategoryIds", list.filter((k) => !k.can_write && k.category_id).map((k) => k.category_id!));
  setPref("googleReadOnlyCalendarIds", list.filter((k) => !k.can_write).map((k) => k.calendar_id));
  return list;
}

/** Opens Google's agreement page in the browser; Google sends it back to the server, which keeps the account. */
export async function connectGoogle() {
  const { url } = await call("auth-url");
  await Linking.openURL(String(url));
}

export async function pickCalendar(id: string, selected: boolean) {
  await supabase?.from("google_calendars").update({ selected }).eq("calendar_id", id);
  await googleCalendars();
}

/** The colours this account's Google Calendar offers (kept on the phone for the event editor). */
export async function googleColors() {
  const r = (await call("colors")) as { event?: Record<string, string>; calendar?: Record<string, string>; labels?: Record<string, Record<string, string>>; labelNames?: Record<string, Record<string, string>> };
  // each label with the name given it in Google, when the server sends one (user, 2026-12-08)
  setPref("googleLabels", Object.fromEntries(Object.entries(r.labels ?? {}).map(([cal, l]) => [cal, Object.entries(l).map(([id, hex]) => {
    const name = r.labelNames?.[cal]?.[id];
    return name ? { id, hex, name } : { id, hex };
  })])));
  const event = Object.entries(r.event ?? {}).map(([id, hex]) => ({ id, hex })).sort((a, b) => Number(a.id) - Number(b.id));
  if (event.length) setPref("googleEventColors", event);
  setPref("googleCalendarColorCount", Object.keys(r.calendar ?? {}).length);
  return event;
}

let lastSync = 0;
let syncing: Promise<unknown> | null = null;
/** Both ways now: the app's changes first (the usual sync), then the server with Google, then pull what came. */
export async function syncGoogle(): Promise<{ pulled?: number; pushed?: number; failed?: number; error?: string | null }> {
  if (syncing) await syncing;
  const run = (async () => {
    await syncNow();
    const r = await call("sync");
    lastSync = Date.now();
    await googleCalendars();
    await googleColors().catch(() => {});
    listsAt = Date.now();
    if (r.changed) await syncNow();
    return r;
  })();
  syncing = run;
  try { return (await run) as { pulled?: number; pushed?: number; failed?: number; error?: string | null }; } finally { syncing = null; }
}

export async function disconnectGoogle() {
  await call("disconnect");
  setPref("googleLinked", false);
  setPref("googleCalendars", []);
  setPref("googleEmail", null);
  setPref("googleEventColors", []);
  await syncNow();
}

/**
 * The account's calendars and each calendar's event labels (with their names), refreshed on their own: on the first
 * automatic sync after the app opens, then at most every 10 minutes (user, 2026-12-08: a label made in Google showed
 * only after 지금 맞추기). The events' colours need no refresh: the server reads the labels when it syncs.
 */
let listsAt = 0;
async function refreshLists() {
  if (Date.now() - listsAt < 10 * 60000) return;
  listsAt = Date.now();
  await googleCalendars().catch(() => {});
  await googleColors().catch(() => {});
}

/** After the app's own sync: if connected, let the server sync with Google when events changed or a while passed. */
let started = false;
export function startGoogleAutoSync() {
  if (started) return;
  started = true;
  // a change made while a Google sync runs goes right after it, not at the next timer (user, 2026-11-23: a colour
  // changed in 립마크 did not reach Google at once)
  let again = false;
  // quick: a change made in 립마크 goes straight up (user, 2026-11-23: a colour reached Google slowly); Google's own
  // changes come by its notice to the server
  let quickNext = false;
  const run = () => {
    lastSync = Date.now();
    const quick = quickNext;
    quickNext = false;
    syncing = call("sync", quick ? { quick: true } : {}).then((r) => (r.changed ? syncNow() : undefined)).then(refreshLists).catch(() => {}).finally(() => {
      syncing = null;
      if (again) { again = false; run(); }
    });
  };
  live();
  onSynced(({ eventsSent }) => {
    live();
    if (!getPrefs().googleLinked) return;
    if (eventsSent) quickNext = true;
    if (syncing) { if (eventsSent) again = true; return; }
    if (!eventsSent && Date.now() - lastSync < 3 * 60000) return;
    run();
  });
}

/**
 * 실시간 (user, 2026-11-23: changes in Google show at once): when Google tells the server a calendar changed, the
 * server writes the events; the open app hears that through Supabase Realtime and pulls them (a moment later, so a
 * burst of changes is one pull).
 */
let channel: ReturnType<NonNullable<typeof supabase>["channel"]> | null = null;
let pullSoon: ReturnType<typeof setTimeout> | null = null;
function live() {
  if (!supabase) return;
  const want = getPrefs().googleLinked;
  if (!want && channel) { supabase.removeChannel(channel); channel = null; return; }
  if (!want || channel) return;
  channel = supabase.channel("events-live")
    .on("postgres_changes", { event: "*", schema: "public", table: "events" }, () => {
      if (pullSoon) clearTimeout(pullSoon);
      pullSoon = setTimeout(() => { pullSoon = null; syncNow().catch(() => {}); }, 1500);
    })
    .subscribe();
}
