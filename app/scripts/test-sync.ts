// Two devices, one fake server. npx tsx scripts/test-sync.ts
import assert from "node:assert/strict";
import { applyPull, emptyOutbox, waitsForZeroLengthSql, push, settle, sinceFor, track, type LocalState, type Remote } from "../src/data/sync";
import type { DB } from "../src/data/types";

const USER = "11111111-1111-1111-1111-111111111111";
let clock = Date.parse("2026-11-03T00:00:00Z");
const now = () => new Date((clock += 1000)).toISOString();

function fakeServer(): Remote & { rows: Record<string, Map<string, Record<string, unknown>>>; noEventsTable: boolean; noImportantColumn: boolean } {
  const rows: Record<string, Map<string, Record<string, unknown>>> = { profiles: new Map(), categories: new Map(), routines: new Map(), todos: new Map(), ddays: new Map(), diaries: new Map(), reminders: new Map(), events: new Map() };
  let noEvents = false; // a server where SQL 20261118000000 has not been run
  let noImportant = false; // ... or 20261120000000
  return {
    rows,
    set noEventsTable(v: boolean) { noEvents = v; },
    set noImportantColumn(v: boolean) { noImportant = v; },
    async pull(since) {
      const tables: Record<string, Record<string, unknown>[]> = {};
      for (const [t, m] of Object.entries(rows)) tables[t] = [...m.values()].filter((r) => !since || (r.updated_at as string) > since);
      return { serverTime: now(), tables };
    },
    async upsert(t, list) {
      if (t === "events" && noEvents) return { error: "Could not find the table 'public.events' in the schema cache" };
      if (t === "todos" && noImportant && list.some((r) => "is_important" in r)) return { error: "Could not find the 'is_important' column of 'todos' in the schema cache" };
      for (const r of list) {
        if (t === "todos") {
          const cat = rows.categories.get(r.category_id as string);
          if (!cat) return { error: "category does not belong to user" };
          if (cat.ended_at && !rows.todos.has(r.id as string)) return { error: "category is ended" };
        }
      }
      for (const r of list) rows[t].set(r.id as string, { ...rows[t].get(r.id as string), ...r, updated_at: now(), deleted_at: null });
      return {};
    },
    async softDelete(t, ids) {
      for (const id of ids) { const r = rows[t].get(id); if (r) rows[t].set(id, { ...r, deleted_at: now(), updated_at: now() }); }
      return {};
    },
  };
}

const emptyDB = (): DB => ({ profile: { id: USER, nickname: "", bio: "" }, categories: [], todos: [], routines: [], ddays: [], diaries: [], reminders: [], events: [] });
const device = (): LocalState => ({ db: emptyDB(), outbox: emptyOutbox(), lastPulled: null });
function edit(s: LocalState, f: (db: DB) => DB) { const next = f(s.db); s.outbox = track(s.db, next, s.outbox); s.db = next; }
async function sync(s: LocalState, r: Remote) {
  const { sent, rejected } = await push(s, r, USER);
  s.outbox = settle(s.outbox, sent);
  const pulled = await r.pull(sinceFor(s.lastPulled));
  s.db = applyPull(s.db, s.outbox, pulled);
  s.lastPulled = pulled.serverTime;
  return rejected;
}
const t = async (name: string, fn: () => Promise<void>) => { await fn(); console.log("ok", name); };

(async () => {
  const server = fakeServer();
  const A = device(), B = device();
  const cat = { id: "c1", title: "To Do", color: "#00FF7F", visibility: "followers" as const, sortOrder: 1 };
  const todo = { id: "t1", categoryId: "c1", title: "운동하기", date: "2026-11-03", sortOrder: 1, isDone: false, memo: "", memoIsPrivate: false, timerSeconds: 0, createdAt: "" };

  await t("A adds a category and a to-do; B sees them", async () => {
    edit(A, (d) => ({ ...d, categories: [cat], todos: [todo] }));
    assert.deepEqual(await sync(A, server), []);
    await sync(B, server);
    assert.equal(B.db.todos[0]?.title, "운동하기");
    assert.equal(B.db.categories[0]?.color, "#00FF7F");
  });
  await t("syncing again changes nothing and leaves the outbox empty", async () => {
    await sync(A, server); await sync(B, server);
    assert.equal(Object.keys(A.outbox.upsert.todos).length, 0);
    assert.equal(server.rows.todos.size, 1);
  });
  await t("B checks it, A gets the check", async () => {
    edit(B, (d) => ({ ...d, todos: d.todos.map((x) => ({ ...x, isDone: true, doneAt: "2026-11-03T11:43:00Z" })) }));
    await sync(B, server); await sync(A, server);
    assert.equal(A.db.todos[0].isDone, true);
  });
  await t("offline edits on A wait in the outbox and win when they arrive later", async () => {
    edit(A, (d) => ({ ...d, todos: d.todos.map((x) => ({ ...x, title: "운동하기: 어깨" })) }));
    edit(B, (d) => ({ ...d, todos: d.todos.map((x) => ({ ...x, title: "운동하기: 등" })) }));
    await sync(B, server); // B first
    await sync(A, server); // A last: last write wins, and A's pending edit was not overwritten by the pull
    assert.equal(A.db.todos[0].title, "운동하기: 어깨");
    await sync(B, server);
    assert.equal(B.db.todos[0].title, "운동하기: 어깨");
  });
  await t("delete on B removes it on A", async () => {
    edit(B, (d) => ({ ...d, todos: [] }));
    await sync(B, server); await sync(A, server);
    assert.equal(A.db.todos.length, 0);
    assert.ok(server.rows.todos.get("t1")?.deleted_at);
  });
  await t("a row the server refuses is reported and does not block others", async () => {
    edit(A, (d) => ({ ...d, categories: d.categories.map((c) => ({ ...c, endedAt: "2026-11-03T12:00:00Z" })) }));
    await sync(A, server);
    server.rows.categories.get("c1")!.ended_at = "2026-11-03T12:00:00Z";
    edit(B, (d) => ({ ...d, ddays: [{ id: "d1", title: "시험", type: "fixed", targetDate: "2026-11-15", isPrivate: false, sortOrder: 1 }], todos: [{ ...todo, id: "t2" }] }));
    const rejected = await sync(B, server);
    assert.deepEqual(rejected.map((r) => r.id), ["t2"]);
    assert.ok(server.rows.ddays.get("d1"));
    assert.equal(Object.keys(B.outbox.upsert.todos).length, 0);
  });
  await t("a diary written on B reaches A", async () => {
    edit(B, (d) => ({ ...d, diaries: [{ id: "y1", date: "2026-11-03", emoji: "😊", body: "좋은 하루", visibility: "private", imagePaths: [] }] }));
    await sync(B, server); await sync(A, server);
    assert.equal(A.db.diaries[0]?.body, "좋은 하루");
    assert.equal(A.db.diaries[0]?.emoji, "😊");
  });
  await t("an outbox saved before diaries existed still works", async () => {
    const { upgradeOutbox } = await import("../src/data/sync");
    const old = { upsert: { categories: {}, routines: {}, todos: { x: 1 }, ddays: {} }, remove: { categories: {}, routines: {}, todos: {}, ddays: {} }, profile: 0 };
    const o = upgradeOutbox(old as never);
    assert.deepEqual(o.upsert.diaries, {});
    assert.equal(o.upsert.todos.x, 1);
  });
  await t("일정 wait on the phone until the server has the events table, then go through", async () => {
    server.noEventsTable = true;
    const e = { id: "e1", title: "회의", startDate: "2026-11-18", endDate: "2026-11-18", allDay: false, startTime: "09:00", endTime: "10:00", color: "#3DA5F4", memo: "", alarmMinutes: null };
    edit(A, (d) => ({ ...d, events: [e] }));
    assert.deepEqual(await sync(A, server), [], "not reported as refused");
    assert.ok(A.outbox.upsert.events.e1, "still waiting");
    server.noEventsTable = false;
    await sync(A, server);
    assert.equal(Object.keys(A.outbox.upsert.events).length, 0);
    await sync(B, server);
    assert.deepEqual(B.db.events, [e]);
  });
  await t("a to-do marked 중요 waits until the server has the column, then goes", async () => {
    edit(A, (d) => ({ ...d, categories: [...d.categories, { ...cat, id: "c9" }], todos: [...d.todos, { ...todo, id: "t9", categoryId: "c9" }] }));
    await sync(A, server);
    server.noImportantColumn = true;
    edit(A, (d) => ({ ...d, todos: d.todos.map((x) => (x.id === "t9" ? { ...x, isImportant: true } : x)) }));
    assert.deepEqual(await sync(A, server), [], "not reported as refused");
    assert.ok(A.outbox.upsert.todos.t9, "the important one waits");
    server.noImportantColumn = false;
    await sync(A, server);
    assert.equal(server.rows.todos.get("t9")?.is_important, true);
    await sync(B, server);
    assert.equal(B.db.todos.find((x) => x.id === "t9")?.isImportant, true);
  });
  await t("a pull with nothing new keeps the same data (no redraw); a row sent and pulled back keeps this phone's object", async () => {
    const srv = fakeServer();
    const C = device();
    edit(C, (db) => ({ ...db, categories: [cat], todos: [{ ...todo, id: "same1" }] }));
    const mine = C.db.todos[0];
    await sync(C, srv);
    assert.equal(C.db.todos[0], mine);
    const before = C.db;
    await sync(C, srv);
    assert.equal(C.db, before);
    // a real change from another phone still comes in
    srv.rows.todos.set("same1", { ...srv.rows.todos.get("same1")!, title: "바뀜", updated_at: now() });
    await sync(C, srv);
    assert.equal(C.db.todos[0].title, "바뀜");
    assert.notEqual(C.db, before);
  });
  // an event starting and ending at the same moment waits on the phone until the server's SQL allows it (2026-12-21)
  {
    const zero = { startDate: "2026-12-21", endDate: "2026-12-21", allDay: false, startTime: "12:00", endTime: "12:00" };
    const err = 'new row for relation "events" violates check constraint "events_check2"';
    assert.equal(waitsForZeroLengthSql("events", zero, err), true);
    assert.equal(waitsForZeroLengthSql("events", { ...zero, endTime: "11:00" }, err), false);
    assert.equal(waitsForZeroLengthSql("todos", zero, err), false);
    console.log("ok a same-moment event waits for the server's SQL instead of being dropped");
  }
})().catch((e) => { console.error(e); process.exit(1); });
