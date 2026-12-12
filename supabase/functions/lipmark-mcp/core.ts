// 립마크 MCP: the part with no Supabase or Deno in it, so it can be tested with plain Node
// (`node supabase/functions/lipmark-mcp/core.test.ts`). index.ts wires it to the database.
//
// It speaks MCP (Model Context Protocol) over "streamable HTTP", answering each POST with one JSON body and keeping no
// session: initialize, ping, tools/list and tools/call. Every read and write goes through a Store that index.ts limits
// to the one owner (LIPMARK_MCP_USER_ID), so the tools can only ever see or change that person's rows.
//
// Routine to-dos follow the app: a routine's day has no row until it is touched (checked, edited, moved, skipped), and
// the app shows it as a "virtual" to-do (app/src/data/occurrences.ts). The rule for which days a routine falls on is
// copied from app/src/lib/routines.ts (occursOn) and must stay the same as there.

export type Day = string; // "YYYY-MM-DD"

export type CategoryRow = { id: string; title: string; sort_order: number; ended_at: string | null };
export type RoutineRow = {
  id: string; category_id: string; title: string; start_date: Day; end_date: Day | null;
  repeat_type: "daily" | "interval" | "weekly" | "biweekly" | "monthly" | "yearly";
  interval_days: number | null; weekdays: number[] | null; month_days: number[] | null;
  year_month: number | null; year_day: number | null; time_of_day: string | null; manual_add: boolean; sort_order: number;
};
export type TodoRow = {
  id: string; category_id: string; title: string; date: Day | null; end_date?: Day | null; sort_order: number;
  is_done: boolean; done_at: string | null; memo: string; remind_at: string | null;
  routine_id: string | null; routine_date: Day | null; is_skipped: boolean; is_important?: boolean;
};
export type NewTodo = Omit<TodoRow, "done_at" | "end_date"> & { done_at?: string | null };

/** Every call is already limited to the owner by whoever builds the Store (index.ts). Rows with deleted_at are left out. */
export interface Store {
  categories(): Promise<CategoryRow[]>;
  routines(): Promise<RoutineRow[]>;
  /** to-dos on any day from `from` to `to` (a multi-day one counts when it overlaps), plus routine rows whose
   *  routine_date is in the range (a moved routine day must not come back as a virtual one) */
  todosBetween(from: Day, to: Day): Promise<TodoRow[]>;
  inbox(): Promise<TodoRow[]>;
  todo(id: string): Promise<TodoRow | null>;
  routineDay(routineId: string, day: Day): Promise<TodoRow | null>;
  maxSortOrder(categoryId: string, date: Day | null): Promise<number | null>;
  insertTodo(row: NewTodo): Promise<TodoRow>;
  setDone(id: string, done: boolean, at: string | null): Promise<TodoRow | null>;
}

export class ToolError extends Error {}

// ───────────────────────── dates ─────────────────────────

const DAY_MS = 86400000;
const DAY_RE = /^\d{4}-\d{2}-\d{2}$/;

export function isDay(s: unknown): s is Day {
  if (typeof s !== "string" || !DAY_RE.test(s)) return false;
  const t = Date.parse(s + "T00:00:00Z");
  return !Number.isNaN(t) && new Date(t).toISOString().slice(0, 10) === s;
}
export const serial = (d: Day) => Math.round(Date.parse(d + "T00:00:00Z") / DAY_MS);
export const addDays = (d: Day, n: number): Day => new Date((serial(d) + n) * DAY_MS).toISOString().slice(0, 10);
const weekday = (d: Day) => new Date(serial(d) * DAY_MS).getUTCDay();
const weekSerial = (d: Day) => Math.floor((serial(d) + 4) / 7); // Sunday-based weeks; 1970-01-01 was a Thursday

/** Today's date where the user lives. */
export function todayIn(timeZone: string, now = new Date()): Day {
  return new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" }).format(now);
}

/** "HH:MM" of a moment, where the user lives. */
export function clockIn(timeZone: string, iso: string): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone, hour: "2-digit", minute: "2-digit", hourCycle: "h23" }).format(new Date(iso));
}

/** The moment (UTC ISO) of a wall-clock time on a day in a time zone, like the app's routineAlarm on the phone. */
export function zonedMoment(day: Day, time: string, timeZone: string): string {
  const [y, m, d] = day.split("-").map(Number);
  const [hh, mm] = time.split(":").map(Number);
  const guess = Date.UTC(y, m - 1, d, hh, mm);
  const parts = Object.fromEntries(new Intl.DateTimeFormat("en-US", {
    timeZone, hourCycle: "h23", year: "numeric", month: "numeric", day: "numeric", hour: "numeric", minute: "numeric",
  }).formatToParts(new Date(guess)).map((p) => [p.type, p.value]));
  const shown = Date.UTC(+parts.year, +parts.month - 1, +parts.day, +parts.hour, +parts.minute);
  return new Date(guess - (shown - guess)).toISOString();
}

// ───────────────────────── routines (same rule as app/src/lib/routines.ts) ─────────────────────────

export function occursOn(r: RoutineRow, day: Day): boolean {
  if (day < r.start_date) return false;
  if (r.end_date && day > r.end_date) return false;
  const [, m, d] = day.split("-").map(Number);
  switch (r.repeat_type) {
    case "daily": return true;
    case "interval": return (serial(day) - serial(r.start_date)) % Math.max(1, r.interval_days ?? 1) === 0;
    case "weekly": return (r.weekdays ?? []).includes(weekday(day));
    case "biweekly": return (r.weekdays ?? []).includes(weekday(day)) && (weekSerial(day) - weekSerial(r.start_date)) % 2 === 0;
    case "monthly": return (r.month_days ?? []).includes(d);
    case "yearly": return m === r.year_month && d === r.year_day;
  }
  return false;
}

export const virtualId = (routineId: string, day: Day) => `r:${routineId}:${day}`;
const VIRTUAL_RE = /^r:([0-9a-f-]{36}):(\d{4}-\d{2}-\d{2})$/i;
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Is the to-do on this day (a multi-day one: any day from its start to its end)? Same as app/src/lib/spans.ts onDay. */
const onDay = (t: TodoRow, day: Day) => (t.date && t.end_date && t.end_date > t.date ? t.date <= day && day <= t.end_date : t.date === day);

// ───────────────────────── what the tools return ─────────────────────────

export type ShownTodo = {
  id: string; title: string; category: string; done: boolean; date: Day | null;
  time?: string; memo?: string; important?: true; routine?: true;
};

function shown(t: TodoRow, cats: Map<string, CategoryRow>, tz: string): ShownTodo {
  const out: ShownTodo = { id: t.id, title: t.title, category: cats.get(t.category_id)?.title ?? "", done: t.is_done, date: t.date };
  if (t.remind_at) out.time = clockIn(tz, t.remind_at);
  if (t.memo) out.memo = t.memo;
  if (t.is_important) out.important = true;
  if (t.routine_id) out.routine = true;
  return out;
}

const catOrder = (cats: Map<string, CategoryRow>, id: string) => cats.get(id)?.sort_order ?? Number.MAX_SAFE_INTEGER;

/** The to-dos of each day from `start` for `days` days, routine days without a row included (as the app shows them). */
export async function todosByDay(store: Store, start: Day, days: number, tz: string, includeDone: boolean) {
  const end = addDays(start, days - 1);
  const [catRows, routines, rows] = await Promise.all([store.categories(), store.routines(), store.todosBetween(start, end)]);
  const cats = new Map(catRows.map((c) => [c.id, c]));
  const out: { date: Day; todos: ShownTodo[] }[] = [];
  for (let day = start; day <= end; day = addDays(day, 1)) {
    const real = rows.filter((t) => onDay(t, day) && !t.is_skipped);
    const touched = new Set(rows.filter((t) => t.routine_id && t.routine_date === day).map((t) => t.routine_id));
    const virtual: TodoRow[] = routines
      .filter((r) => !r.manual_add && !touched.has(r.id) && occursOn(r, day))
      .map((r) => ({
        id: virtualId(r.id, day), category_id: r.category_id, title: r.title, date: day, sort_order: 1000 + r.sort_order,
        is_done: false, done_at: null, memo: "", remind_at: r.time_of_day ? zonedMoment(day, r.time_of_day, tz) : null,
        routine_id: r.id, routine_date: day, is_skipped: false,
      }));
    const list = [...real, ...virtual]
      .filter((t) => includeDone || !t.is_done)
      .sort((a, b) => catOrder(cats, a.category_id) - catOrder(cats, b.category_id) || a.sort_order - b.sort_order);
    out.push({ date: day, todos: list.map((t) => shown(t, cats, tz)) });
  }
  return out;
}

// ───────────────────────── the tools ─────────────────────────

export type Ctx = { store: Store; timeZone: string; now: () => Date; newId: () => string };

type Tool = {
  name: string; title: string; description: string; inputSchema: Record<string, unknown>;
  annotations: Record<string, boolean>; run: (args: Record<string, unknown>, ctx: Ctx) => Promise<unknown>;
};

const str = (v: unknown, what: string, max: number): string => {
  if (typeof v !== "string" || !v.trim()) throw new ToolError(`${what}이(가) 필요해요.`);
  if (v.trim().length > max) throw new ToolError(`${what}은(는) ${max}자까지예요.`);
  return v.trim();
};
const dayArg = (v: unknown, ctx: Ctx): Day => {
  if (v === undefined || v === null || v === "") return todayIn(ctx.timeZone, ctx.now());
  if (!isDay(v)) throw new ToolError("날짜는 YYYY-MM-DD 모양으로 주세요.");
  return v;
};

async function pickCategory(store: Store, name: unknown): Promise<CategoryRow> {
  const cats = (await store.categories()).sort((a, b) => a.sort_order - b.sort_order);
  if (name === undefined || name === null || name === "") {
    const first = cats.find((c) => !c.ended_at);
    if (!first) throw new ToolError("할 일을 넣을 수 있는 카테고리가 없어요.");
    return first;
  }
  const want = str(name, "카테고리", 30).toLowerCase();
  const found = cats.find((c) => c.title.trim().toLowerCase() === want);
  if (!found) throw new ToolError(`'${String(name)}' 카테고리를 찾지 못했어요. 있는 카테고리: ${cats.map((c) => c.title).join(", ")}`);
  if (found.ended_at) throw new ToolError(`'${found.title}'는 종료한 카테고리라 할 일을 더할 수 없어요.`);
  return found;
}

export const TOOLS: Tool[] = [
  {
    name: "list_todos",
    title: "할 일 보기",
    description: "립마크의 할 일을 날짜별로 보여줍니다. 루틴으로 생기는 할 일도 앱과 똑같이 포함됩니다. " +
      "start_date를 비우면 오늘(사용자 시간대)부터, days로 며칠치를 볼지 정합니다(1~31, 기본 1).",
    inputSchema: {
      type: "object",
      properties: {
        start_date: { type: "string", description: "첫날, YYYY-MM-DD. 비우면 오늘" },
        days: { type: "integer", minimum: 1, maximum: 31, description: "며칠치 (기본 1)" },
        include_done: { type: "boolean", description: "끝낸 할 일도 보여줄지 (기본 true)" },
      },
      additionalProperties: false,
    },
    annotations: { readOnlyHint: true, openWorldHint: false },
    run: async (a, ctx) => {
      const start = dayArg(a.start_date, ctx);
      const days = a.days === undefined ? 1 : Number(a.days);
      if (!Number.isInteger(days) || days < 1 || days > 31) throw new ToolError("days는 1에서 31 사이로 주세요.");
      return { today: todayIn(ctx.timeZone, ctx.now()), days: await todosByDay(ctx.store, start, days, ctx.timeZone, a.include_done !== false) };
    },
  },
  {
    name: "list_inbox",
    title: "보관함 보기",
    description: "날짜가 아직 없는 할 일(보관함)을 보여줍니다.",
    inputSchema: { type: "object", properties: {}, additionalProperties: false },
    annotations: { readOnlyHint: true, openWorldHint: false },
    run: async (_a, ctx) => {
      const [catRows, rows] = await Promise.all([ctx.store.categories(), ctx.store.inbox()]);
      const cats = new Map(catRows.map((c) => [c.id, c]));
      return rows.filter((t) => !t.is_skipped)
        .sort((a, b) => catOrder(cats, a.category_id) - catOrder(cats, b.category_id) || a.sort_order - b.sort_order)
        .map((t) => shown(t, cats, ctx.timeZone));
    },
  },
  {
    name: "list_categories",
    title: "카테고리 보기",
    description: "할 일 카테고리 목록입니다. ended가 true인 카테고리에는 새 할 일을 넣을 수 없습니다.",
    inputSchema: { type: "object", properties: {}, additionalProperties: false },
    annotations: { readOnlyHint: true, openWorldHint: false },
    run: async (_a, ctx) => (await ctx.store.categories()).sort((a, b) => a.sort_order - b.sort_order)
      .map((c) => ({ name: c.title, ended: !!c.ended_at })),
  },
  {
    name: "add_todo",
    title: "할 일 더하기",
    description: "립마크에 할 일을 하나 더합니다. date를 비우면 오늘, inbox가 true면 날짜 없이 보관함에 넣습니다. " +
      "category를 비우면 맨 위 카테고리에 들어갑니다.",
    inputSchema: {
      type: "object",
      properties: {
        title: { type: "string", minLength: 1, maxLength: 200, description: "할 일 내용" },
        date: { type: "string", description: "YYYY-MM-DD. 비우면 오늘" },
        inbox: { type: "boolean", description: "true면 날짜 없이 보관함에" },
        category: { type: "string", description: "카테고리 이름 (list_categories에 나온 그대로)" },
      },
      required: ["title"],
      additionalProperties: false,
    },
    annotations: { readOnlyHint: false, destructiveHint: false, idempotentHint: false, openWorldHint: false },
    run: async (a, ctx) => {
      const title = str(a.title, "할 일 내용", 200);
      const date = a.inbox === true ? null : dayArg(a.date, ctx);
      const cat = await pickCategory(ctx.store, a.category);
      const max = await ctx.store.maxSortOrder(cat.id, date);
      const row = await ctx.store.insertTodo({
        id: ctx.newId(), category_id: cat.id, title, date, sort_order: max === null ? 1 : max + 1, is_done: false, memo: "",
        remind_at: null, routine_id: null, routine_date: null, is_skipped: false,
      });
      return shown(row, new Map([[cat.id, cat]]), ctx.timeZone);
    },
  },
  {
    name: "set_todo_done",
    title: "할 일 끝내기",
    description: "할 일을 끝냄으로 표시하거나(done: true, 기본) 다시 안 끝냄으로 돌립니다(done: false). " +
      "id는 list_todos나 list_inbox에 나온 그대로 씁니다. 앱처럼 내일 이후의 할 일은 아직 끝낼 수 없습니다.",
    inputSchema: {
      type: "object",
      properties: {
        id: { type: "string", description: "할 일 id" },
        done: { type: "boolean", description: "기본 true" },
      },
      required: ["id"],
      additionalProperties: false,
    },
    annotations: { readOnlyHint: false, destructiveHint: false, idempotentHint: true, openWorldHint: false },
    run: async (a, ctx) => {
      const done = a.done !== false;
      const id = typeof a.id === "string" ? a.id.trim() : "";
      const today = todayIn(ctx.timeZone, ctx.now());
      let row: TodoRow | null;
      const v = VIRTUAL_RE.exec(id);
      if (v) {
        const [, routineId, day] = v;
        row = await ctx.store.routineDay(routineId, day);
        if (!row) {
          const r = (await ctx.store.routines()).find((x) => x.id === routineId);
          if (!r || r.manual_add || !occursOn(r, day)) throw new ToolError("그 루틴 할 일을 찾지 못했어요.");
          if (!done) return { id, done: false, note: "이미 안 끝낸 상태예요." };
          if (day > today) throw new ToolError("내일 이후의 할 일은 아직 끝낼 수 없어요.");
          row = await ctx.store.insertTodo({
            id: ctx.newId(), category_id: r.category_id, title: r.title, date: day, sort_order: 1000 + r.sort_order,
            is_done: false, memo: "", remind_at: r.time_of_day ? zonedMoment(day, r.time_of_day, ctx.timeZone) : null,
            routine_id: r.id, routine_date: day, is_skipped: false,
          });
        }
      } else {
        if (!UUID_RE.test(id)) throw new ToolError("할 일 id가 올바르지 않아요.");
        row = await ctx.store.todo(id);
      }
      if (!row || row.is_skipped) throw new ToolError("그 할 일을 찾지 못했어요.");
      if (done && row.date && row.date > today) throw new ToolError("내일 이후의 할 일은 아직 끝낼 수 없어요.");
      const updated = await ctx.store.setDone(row.id, done, done ? ctx.now().toISOString() : null);
      if (!updated) throw new ToolError("그 할 일을 찾지 못했어요.");
      const cats = new Map((await ctx.store.categories()).map((c) => [c.id, c]));
      return shown(updated, cats, ctx.timeZone);
    },
  },
];

// ───────────────────────── MCP over JSON-RPC ─────────────────────────

export const SERVER_INFO = { name: "lipmark", title: "립마크", version: "1.0.0" };
const VERSIONS = ["2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05"];

type Rpc = { jsonrpc?: string; id?: string | number | null; method?: string; params?: Record<string, unknown> };
const ok = (id: Rpc["id"], result: unknown) => ({ jsonrpc: "2.0", id, result });
const fail = (id: Rpc["id"], code: number, message: string) => ({ jsonrpc: "2.0", id: id ?? null, error: { code, message } });

/** One JSON-RPC message in, one answer out (null for a notification, which gets no answer). */
export async function handleRpc(msg: unknown, ctx: Ctx, log: (e: unknown) => void = () => {}): Promise<unknown | null> {
  if (!msg || typeof msg !== "object" || Array.isArray(msg)) return fail(null, -32600, "Invalid Request");
  const m = msg as Rpc;
  if (m.jsonrpc !== "2.0" || typeof m.method !== "string") return fail(m.id, -32600, "Invalid Request");
  const isNotice = m.id === undefined;
  if (isNotice) return null; // notifications/initialized, notifications/cancelled …: nothing to answer
  switch (m.method) {
    case "initialize": {
      const asked = String(m.params?.protocolVersion ?? "");
      return ok(m.id, {
        protocolVersion: VERSIONS.includes(asked) ? asked : "2025-06-18",
        capabilities: { tools: { listChanged: false } },
        serverInfo: SERVER_INFO,
        instructions: "루인의 립마크(할 일 앱) 할 일을 읽고, 더하고, 끝냄 표시를 합니다. 날짜는 YYYY-MM-DD, 사용자 시간대 기준입니다.",
      });
    }
    case "ping":
      return ok(m.id, {});
    case "tools/list":
      return ok(m.id, {
        tools: TOOLS.map(({ name, title, description, inputSchema, annotations }) => ({ name, title, description, inputSchema, annotations })),
      });
    case "tools/call": {
      const name = m.params?.name;
      const tool = TOOLS.find((t) => t.name === name);
      if (!tool) return fail(m.id, -32602, `Unknown tool: ${String(name)}`);
      const args = (m.params?.arguments ?? {}) as Record<string, unknown>;
      if (typeof args !== "object" || Array.isArray(args)) return fail(m.id, -32602, "arguments must be an object");
      try {
        const result = await tool.run(args, ctx);
        return ok(m.id, { content: [{ type: "text", text: JSON.stringify(result, null, 2) }], isError: false });
      } catch (e) {
        const text = e instanceof ToolError ? e.message : "립마크 서버에서 문제가 생겼어요. 잠시 뒤 다시 해 주세요.";
        if (!(e instanceof ToolError)) log(e);
        return ok(m.id, { content: [{ type: "text", text }], isError: true });
      }
    }
    default:
      return fail(m.id, -32601, `Method not found: ${m.method}`);
  }
}

// ───────────────────────── who may call ─────────────────────────

/** Same-length strings compared without stopping early, so the time taken does not tell how much of a guess was right. */
export function sameSecret(given: string, expected: string): boolean {
  if (!expected || expected.length < 32 || given.length !== expected.length) return false;
  let diff = 0;
  for (let i = 0; i < expected.length; i++) diff |= given.charCodeAt(i) ^ expected.charCodeAt(i);
  return diff === 0;
}

/** The keys a request offers: the last part of the address (…/lipmark-mcp/<key>) and "Authorization: Bearer <key>".
 *  Either one may match, so a client that sends some other Authorization header still gets in by the address.
 *  Spaces and angle brackets left over from the README's "<key>" are dropped. */
export function secretsOf(pathname: string, authorization: string | null): string[] {
  const out: string[] = [];
  const bearer = /^Bearer\s+(\S+)$/i.exec(authorization ?? "")?.[1];
  if (bearer) out.push(bearer);
  const parts = pathname.split("/").filter(Boolean);
  const at = parts.lastIndexOf("lipmark-mcp");
  if (at >= 0 && parts.length === at + 2) {
    let raw = parts[at + 1];
    try { raw = decodeURIComponent(raw); } catch { /* keep it as it came */ }
    out.push(raw.replace(/[\s<>]/g, ""));
  }
  return out;
}

/** Why a request was turned away, for the function's log (never the key itself). */
export function whyRefused(pathname: string, given: string[], expected: string): string {
  const parts = pathname.split("/").filter(Boolean);
  const at = parts.lastIndexOf("lipmark-mcp");
  if (at < 0) return "address has no lipmark-mcp part";
  if (parts.length === at + 1 && !given.length) return "address ends at lipmark-mcp: the key is missing after a /";
  if (parts.length > at + 2) return "address has extra parts after the key";
  const lens = given.map((g) => g.length).join(",");
  return `key does not match (given length ${lens || 0}, expected length ${expected.length})`;
}
