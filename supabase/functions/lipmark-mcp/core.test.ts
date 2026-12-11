// Tests for the 립마크 MCP core with a pretend database. Run: node supabase/functions/lipmark-mcp/core.test.ts
// (Node 22.18 or newer reads TypeScript directly.)
import assert from "node:assert/strict";
import {
  addDays, type CategoryRow, type Ctx, handleRpc, isDay, occursOn, type RoutineRow, sameSecret, secretsOf, type Store,
  type TodoRow, todayIn, virtualId, whyRefused, zonedMoment,
} from "./core.ts";

const CAT_A = "11111111-1111-4111-8111-111111111111";
const CAT_B = "22222222-2222-4222-8222-222222222222";
const CAT_END = "33333333-3333-4333-8333-333333333333";
const R_DAILY = "44444444-4444-4444-8444-444444444444";
const R_MANUAL = "55555555-5555-4555-8555-555555555555";
const T1 = "66666666-6666-4666-8666-666666666666";
const T_FUTURE = "77777777-7777-4777-8777-777777777777";
const T_INBOX = "88888888-8888-4888-8888-888888888888";

const todo = (p: Partial<TodoRow> & Pick<TodoRow, "id" | "title">): TodoRow => ({
  category_id: CAT_A, date: "2026-12-11", end_date: null, sort_order: 1, is_done: false, done_at: null, memo: "",
  remind_at: null, routine_id: null, routine_date: null, is_skipped: false, ...p,
});
const routine = (p: Partial<RoutineRow> & Pick<RoutineRow, "id" | "title">): RoutineRow => ({
  category_id: CAT_B, start_date: "2026-12-01", end_date: null, repeat_type: "daily", interval_days: null, weekdays: null,
  month_days: null, year_month: null, year_day: null, time_of_day: null, manual_add: false, sort_order: 1, ...p,
});

function fakeStore() {
  const cats: CategoryRow[] = [
    { id: CAT_B, title: "운동", sort_order: 2, ended_at: null },
    { id: CAT_A, title: "To Do", sort_order: 1, ended_at: null },
    { id: CAT_END, title: "지난 일", sort_order: 0, ended_at: "2026-11-01T00:00:00Z" },
  ];
  const routines: RoutineRow[] = [
    routine({ id: R_DAILY, title: "스트레칭", time_of_day: "07:30" }),
    routine({ id: R_MANUAL, title: "수동 루틴", manual_add: true }),
  ];
  const todos: TodoRow[] = [
    todo({ id: T1, title: "로고 시안", sort_order: 2, memo: "3D", remind_at: "2026-12-11T05:00:00Z" }),
    todo({ id: T_FUTURE, title: "내일 일", date: "2026-12-12" }),
    todo({ id: T_INBOX, title: "언젠가", date: null }),
  ];
  const inRange = (t: TodoRow, from: string, to: string) =>
    (t.date !== null && t.date <= to && (t.date >= from || (!!t.end_date && t.end_date >= from))) ||
    (!!t.routine_date && t.routine_date >= from && t.routine_date <= to);
  const store: Store = {
    categories: async () => cats.map((c) => ({ ...c })),
    routines: async () => routines.map((r) => ({ ...r })),
    todosBetween: async (from, to) => todos.filter((t) => inRange(t, from, to)).map((t) => ({ ...t })),
    inbox: async () => todos.filter((t) => t.date === null),
    todo: async (id) => todos.find((t) => t.id === id) ?? null,
    routineDay: async (rid, day) => todos.find((t) => t.routine_id === rid && t.routine_date === day) ?? null,
    maxSortOrder: async (cid, date) => {
      const xs = todos.filter((t) => t.category_id === cid && t.date === date).map((t) => t.sort_order);
      return xs.length ? Math.max(...xs) : null;
    },
    insertTodo: async (row) => {
      const t = { end_date: null, done_at: null, ...row } as TodoRow;
      todos.push(t);
      return { ...t };
    },
    setDone: async (id, done, at) => {
      const t = todos.find((x) => x.id === id);
      if (!t) return null;
      t.is_done = done;
      t.done_at = at;
      return { ...t };
    },
  };
  return { store, todos };
}

let n = 0;
const ctxOf = (store: Store): Ctx => ({
  store, timeZone: "Asia/Seoul", now: () => new Date("2026-12-11T03:00:00Z"),
  newId: () => `aaaaaaaa-aaaa-4aaa-8aaa-${String(++n).padStart(12, "0")}`,
});
const call = async (ctx: Ctx, name: string, args: Record<string, unknown> = {}) => {
  const res = (await handleRpc({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name, arguments: args } }, ctx)) as {
    result: { content: { text: string }[]; isError: boolean };
  };
  const text = res.result.content[0].text;
  return { isError: res.result.isError, text, data: res.result.isError ? null : JSON.parse(text) };
};

const tests: [string, () => Promise<void> | void][] = [
  ["dates", () => {
    assert.equal(isDay("2026-12-11"), true);
    assert.equal(isDay("2026-02-30"), false);
    assert.equal(isDay("2026-1-1"), false);
    assert.equal(addDays("2026-12-31", 1), "2027-01-01");
    assert.equal(todayIn("Asia/Seoul", new Date("2026-12-11T15:30:00Z")), "2026-12-12"); // 00:30 in Seoul
    assert.equal(zonedMoment("2026-12-11", "07:30", "Asia/Seoul"), "2026-12-10T22:30:00.000Z");
  }],
  ["routine rule matches the app", () => {
    const r = routine({ id: R_DAILY, title: "x", start_date: "2026-12-01" });
    assert.equal(occursOn({ ...r, repeat_type: "interval", interval_days: 3 }, "2026-12-04"), true);
    assert.equal(occursOn({ ...r, repeat_type: "interval", interval_days: 3 }, "2026-12-05"), false);
    assert.equal(occursOn({ ...r, repeat_type: "weekly", weekdays: [5] }, "2026-12-11"), true); // a Friday
    assert.equal(occursOn({ ...r, repeat_type: "biweekly", weekdays: [2] }, "2026-12-01"), true);
    assert.equal(occursOn({ ...r, repeat_type: "biweekly", weekdays: [2] }, "2026-12-08"), false);
    assert.equal(occursOn({ ...r, repeat_type: "biweekly", weekdays: [2] }, "2026-12-15"), true);
    assert.equal(occursOn({ ...r, repeat_type: "monthly", month_days: [11] }, "2026-12-11"), true);
    assert.equal(occursOn({ ...r, repeat_type: "yearly", year_month: 12, year_day: 25 }, "2026-12-25"), true);
    assert.equal(occursOn({ ...r, end_date: "2026-12-10" }, "2026-12-11"), false);
    assert.equal(occursOn(r, "2026-11-30"), false);
  }],
  ["MCP handshake and tool list", async () => {
    const ctx = ctxOf(fakeStore().store);
    const init = (await handleRpc({ jsonrpc: "2.0", id: 0, method: "initialize", params: { protocolVersion: "2025-03-26" } }, ctx)) as any;
    assert.equal(init.result.protocolVersion, "2025-03-26");
    assert.ok(init.result.capabilities.tools);
    const odd = (await handleRpc({ jsonrpc: "2.0", id: 0, method: "initialize", params: { protocolVersion: "1999-01-01" } }, ctx)) as any;
    assert.equal(odd.result.protocolVersion, "2025-06-18");
    const newer = (await handleRpc({ jsonrpc: "2.0", id: 0, method: "initialize", params: { protocolVersion: "2025-11-25" } }, ctx)) as any;
    assert.equal(newer.result.protocolVersion, "2025-11-25");
    assert.equal(await handleRpc({ jsonrpc: "2.0", method: "notifications/initialized" }, ctx), null);
    const list = (await handleRpc({ jsonrpc: "2.0", id: 2, method: "tools/list" }, ctx)) as any;
    assert.deepEqual(list.result.tools.map((t: any) => t.name), ["list_todos", "list_inbox", "list_categories", "add_todo", "set_todo_done"]);
    const missing = (await handleRpc({ jsonrpc: "2.0", id: 3, method: "resources/list" }, ctx)) as any;
    assert.equal(missing.error.code, -32601);
    const bad = (await handleRpc({ id: 4, method: "ping" }, ctx)) as any;
    assert.equal(bad.error.code, -32600);
  }],
  ["today's list: categories in order, routine day included, done filter", async () => {
    const { store } = fakeStore();
    const ctx = ctxOf(store);
    const { data } = await call(ctx, "list_todos");
    assert.equal(data.today, "2026-12-11");
    const day = data.days[0];
    assert.equal(day.date, "2026-12-11");
    assert.deepEqual(day.todos.map((t: any) => t.title), ["로고 시안", "스트레칭"]);
    assert.equal(day.todos[0].time, "14:00");
    assert.equal(day.todos[0].memo, "3D");
    assert.equal(day.todos[1].id, virtualId(R_DAILY, "2026-12-11"));
    assert.equal(day.todos[1].time, "07:30");
    assert.equal(day.todos[1].routine, true);
    const week = await call(ctx, "list_todos", { start_date: "2026-12-11", days: 3 });
    assert.deepEqual(week.data.days.map((d: any) => d.todos.length), [2, 2, 1]);
    assert.equal((await call(ctx, "list_todos", { days: 40 })).isError, true);
    assert.equal((await call(ctx, "list_todos", { start_date: "12/11" })).isError, true);
  }],
  ["inbox and categories", async () => {
    const ctx = ctxOf(fakeStore().store);
    assert.deepEqual((await call(ctx, "list_inbox")).data.map((t: any) => t.title), ["언젠가"]);
    assert.deepEqual((await call(ctx, "list_categories")).data, [
      { name: "지난 일", ended: true }, { name: "To Do", ended: false }, { name: "운동", ended: false },
    ]);
  }],
  ["add a to-do", async () => {
    const { store, todos } = fakeStore();
    const ctx = ctxOf(store);
    const a = await call(ctx, "add_todo", { title: "  우유 사기 " });
    assert.equal(a.isError, false);
    assert.equal(a.data.title, "우유 사기");
    assert.equal(a.data.date, "2026-12-11");
    assert.equal(a.data.category, "To Do"); // first category that is not ended
    assert.equal(todos.at(-1)!.sort_order, 3); // after 로고 시안 (2)
    const b = await call(ctx, "add_todo", { title: "팔굽혀펴기", category: "운동", date: "2026-12-20" });
    assert.equal(b.data.category, "운동");
    assert.equal(b.data.date, "2026-12-20");
    const c = await call(ctx, "add_todo", { title: "책 정리", inbox: true });
    assert.equal(c.data.date, null);
    assert.equal((await call(ctx, "add_todo", { title: "x", category: "지난 일" })).isError, true);
    assert.equal((await call(ctx, "add_todo", { title: "x", category: "없는 것" })).isError, true);
    assert.equal((await call(ctx, "add_todo", { title: "   " })).isError, true);
    assert.equal((await call(ctx, "add_todo", { title: "x".repeat(201) })).isError, true);
  }],
  ["check off: plain, routine day, future, unknown", async () => {
    const { store, todos } = fakeStore();
    const ctx = ctxOf(store);
    const a = await call(ctx, "set_todo_done", { id: T1 });
    assert.equal(a.data.done, true);
    assert.equal(todos.find((t) => t.id === T1)!.done_at, "2026-12-11T03:00:00.000Z");
    const undo = await call(ctx, "set_todo_done", { id: T1, done: false });
    assert.equal(undo.data.done, false);
    assert.equal(todos.find((t) => t.id === T1)!.done_at, null);

    const vid = virtualId(R_DAILY, "2026-12-11");
    const r = await call(ctx, "set_todo_done", { id: vid });
    assert.equal(r.data.done, true);
    const row = todos.find((t) => t.routine_id === R_DAILY && t.routine_date === "2026-12-11")!;
    assert.equal(row.title, "스트레칭");
    assert.equal(row.remind_at, "2026-12-10T22:30:00.000Z");
    // the list now shows the real row, once, not the virtual one
    const day = (await call(ctx, "list_todos")).data.days[0].todos;
    assert.deepEqual(day.filter((t: any) => t.title === "스트레칭").map((t: any) => [t.id, t.done]), [[row.id, true]]);
    // checking it again finds the same row
    await call(ctx, "set_todo_done", { id: vid });
    assert.equal(todos.filter((t) => t.routine_id === R_DAILY).length, 1);

    assert.equal((await call(ctx, "set_todo_done", { id: T_FUTURE })).isError, true);
    assert.equal((await call(ctx, "set_todo_done", { id: virtualId(R_DAILY, "2026-12-12") })).isError, true);
    assert.equal((await call(ctx, "set_todo_done", { id: virtualId(R_MANUAL, "2026-12-11") })).isError, true);
    assert.equal((await call(ctx, "set_todo_done", { id: virtualId(R_DAILY, "2026-11-01") })).isError, true);
    assert.equal((await call(ctx, "set_todo_done", { id: "99999999-9999-4999-8999-999999999999" })).isError, true);
    assert.equal((await call(ctx, "set_todo_done", { id: "drop table todos" })).isError, true);
  }],
  ["a database failure does not leak details", async () => {
    const { store } = fakeStore();
    const logged: unknown[] = [];
    const broken: Store = { ...store, categories: async () => { throw new Error("secret connection string"); } };
    const res = (await handleRpc({ jsonrpc: "2.0", id: 1, method: "tools/call", params: { name: "list_categories" } }, ctxOf(broken), (e) => logged.push(e))) as any;
    assert.equal(res.result.isError, true);
    assert.ok(!res.result.content[0].text.includes("secret"));
    assert.equal(logged.length, 1);
  }],
  ["secret checks", () => {
    const s = "x".repeat(40);
    assert.equal(sameSecret(s, s), true);
    assert.equal(sameSecret("x".repeat(39) + "y", s), false);
    assert.equal(sameSecret("short", "short"), false); // a secret under 32 characters is never accepted
    assert.equal(sameSecret("", ""), false);
    assert.deepEqual(secretsOf("/lipmark-mcp/abc", null), ["abc"]);
    assert.deepEqual(secretsOf("/functions/v1/lipmark-mcp/abc", null), ["abc"]);
    assert.deepEqual(secretsOf("/lipmark-mcp/abc/", null), ["abc"]);
    assert.deepEqual(secretsOf("/lipmark-mcp", null), []);
    assert.deepEqual(secretsOf("/lipmark-mcp/abc/extra", null), []);
    assert.deepEqual(secretsOf("/lipmark-mcp", "Bearer tok"), ["tok"]);
    // another Authorization header does not hide the key in the address
    assert.deepEqual(secretsOf("/lipmark-mcp/abc", "Bearer other"), ["other", "abc"]);
    // leftovers from the README's "<key>" and stray spaces
    assert.deepEqual(secretsOf("/lipmark-mcp/%3Cabc%3E", null), ["abc"]);
    assert.deepEqual(secretsOf("/lipmark-mcp/%20abc%20", null), ["abc"]);
    assert.deepEqual(secretsOf("/lipmark-mcp/%E0%A4%A", null), ["%E0%A4%A"]); // bad escape does not crash
    assert.match(whyRefused("/lipmark-mcp", [], s), /key is missing/);
    assert.match(whyRefused("/lipmark-mcp/a/b", [], s), /extra parts/);
    assert.match(whyRefused("/lipmark-mcp/abc", ["abc"], s), /given length 3, expected length 40/);
    assert.ok(!whyRefused("/lipmark-mcp/abc", ["abc"], s).includes(s));
  }],
];

let failed = 0;
for (const [name, fn] of tests) {
  try {
    await fn();
    console.log(`ok   ${name}`);
  } catch (e) {
    failed++;
    console.log(`FAIL ${name}\n${e instanceof Error ? e.stack : e}`);
  }
}
console.log(failed ? `${failed} failed` : `all ${tests.length} passed`);
if (failed) process.exit(1);
