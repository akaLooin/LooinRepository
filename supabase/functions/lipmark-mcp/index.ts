// Edge Function: 립마크 MCP server, so Claude can read the owner's to-dos and add or check them off
// (user, 2026-12-11: "립마크는 직접 연결로"). Steps for the user: README.md next to this file.
//
// Deploy: GitHub Actions (.github/workflows/deploy-lipmark-mcp.yml) on push, or by hand:
// supabase functions deploy lipmark-mcp --no-verify-jwt   (Claude sends no Supabase sign-in; this function
// checks its own secret instead and answers 404 to anyone without it)
// Secrets (Dashboard → Edge Functions → Secrets):
//   LIPMARK_MCP_TOKEN    a long random text (at least 32 characters). It is part of the connector address, so treat
//                        the whole address like a password. Change it to cut every connection at once.
//   LIPMARK_MCP_USER_ID  the owner's user id (Authentication → Users). The only person whose rows this function touches.
//   LIPMARK_TIME_ZONE    optional, default Asia/Seoul: what "today" means.
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided by Supabase. The service key skips row security, so every
// query below filters on the owner's id itself.
//
// Address to give Claude: https://<ref>.supabase.co/functions/v1/lipmark-mcp/<LIPMARK_MCP_TOKEN>
import { createClient } from "jsr:@supabase/supabase-js@2";
import { type Ctx, handleRpc, isDay, sameSecret, secretsOf, type Store, type TodoRow, whyRefused } from "./core.ts";

// trimmed: a secret pasted with a space or a line break at the end still works
const env = (k: string) => (Deno.env.get(k) ?? "").trim();
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const TODO_COLS = "id,category_id,title,date,end_date,sort_order,is_done,done_at,memo,remind_at,routine_id,routine_date,is_skipped,is_important";

function ownerStore(owner: string): Store {
  const db = createClient(env("SUPABASE_URL"), env("SUPABASE_SERVICE_ROLE_KEY"), { auth: { persistSession: false } });
  const must = <T>({ data, error }: { data: T | null; error: unknown }): T => {
    if (error) throw error;
    return data as T;
  };
  const todos = () => db.from("todos").select(TODO_COLS).eq("user_id", owner).is("deleted_at", null);
  return {
    categories: async () => must(await db.from("categories").select("id,title,sort_order,ended_at").eq("user_id", owner).is("deleted_at", null)),
    routines: async () => must(await db.from("routines")
      .select("id,category_id,title,start_date,end_date,repeat_type,interval_days,weekdays,month_days,year_month,year_day,time_of_day,manual_add,sort_order")
      .eq("user_id", owner).is("deleted_at", null)),
    todosBetween: async (from, to) => {
      if (!isDay(from) || !isDay(to)) throw new Error("bad range");
      const [onDays, routineDays] = await Promise.all([
        todos().lte("date", to).or(`date.gte.${from},end_date.gte.${from}`),
        todos().gte("routine_date", from).lte("routine_date", to),
      ]);
      const byId = new Map<string, TodoRow>();
      for (const t of [...must<TodoRow[]>(onDays), ...must<TodoRow[]>(routineDays)]) byId.set(t.id, t);
      return [...byId.values()];
    },
    inbox: async () => must(await todos().is("date", null)),
    todo: async (id) => must(await todos().eq("id", id).maybeSingle()),
    routineDay: async (routineId, day) => must(await todos().eq("routine_id", routineId).eq("routine_date", day).maybeSingle()),
    maxSortOrder: async (categoryId, date) => {
      let q = todos().eq("category_id", categoryId);
      q = date === null ? q.is("date", null) : q.eq("date", date);
      const rows = must<{ sort_order: number }[]>(await q.order("sort_order", { ascending: false }).limit(1));
      return rows.length ? rows[0].sort_order : null;
    },
    insertTodo: async (row) => {
      const res = await db.from("todos").insert({ ...row, user_id: owner }).select(TODO_COLS).single();
      // the same routine day made at the same moment by the phone: use the phone's row
      if (res.error && (res.error as { code?: string }).code === "23505" && row.routine_id && row.routine_date) {
        return must(await todos().eq("routine_id", row.routine_id).eq("routine_date", row.routine_date).single());
      }
      return must(res);
    },
    setDone: async (id, done, at) => must(await db.from("todos").update({ is_done: done, done_at: at })
      .eq("user_id", owner).eq("id", id).is("deleted_at", null).select(TODO_COLS).maybeSingle()),
  };
}

const cors = {
  "access-control-allow-origin": "*",
  "access-control-allow-methods": "POST, GET, OPTIONS, DELETE",
  "access-control-allow-headers": "authorization, content-type, accept, mcp-session-id, mcp-protocol-version, last-event-id",
  "access-control-expose-headers": "mcp-session-id",
};
const notFound = () => new Response("not found", { status: 404, headers: cors });
// Lines in Dashboard → Edge Functions → lipmark-mcp → Logs, so a failed connection can be traced. Never the key.
const note = (...xs: unknown[]) => console.log("lipmark-mcp:", ...xs);

Deno.serve(async (req) => {
  if (req.method === "OPTIONS") return new Response(null, { status: 204, headers: cors });
  const token = env("LIPMARK_MCP_TOKEN");
  const owner = env("LIPMARK_MCP_USER_ID");
  const url = new URL(req.url);
  // fail closed: with no secret or owner set up, nobody gets in
  if (token.length < 32 || !UUID_RE.test(owner)) {
    note("refused: not set up.", token.length < 32 ? `LIPMARK_MCP_TOKEN is ${token ? "shorter than 32 characters" : "missing"}.` : "",
      !UUID_RE.test(owner) ? `LIPMARK_MCP_USER_ID is ${owner ? "not a user id (UID)" : "missing"}.` : "");
    return notFound();
  }
  const given = secretsOf(url.pathname, req.headers.get("authorization"));
  if (!given.some((g) => sameSecret(g, token))) {
    note(`refused ${req.method}: ${whyRefused(url.pathname, given, token)}`);
    return notFound();
  }

  if (req.method !== "POST") {
    note(`${req.method} answered 405 (normal: this server only takes POST)`);
    return new Response("method not allowed", { status: 405, headers: { ...cors, allow: "POST, OPTIONS" } });
  }
  let body: unknown;
  try {
    body = await req.json();
  } catch {
    note("refused: body is not JSON");
    return Response.json({ jsonrpc: "2.0", id: null, error: { code: -32700, message: "Parse error" } }, { status: 400, headers: cors });
  }
  if (Array.isArray(body)) {
    return Response.json({ jsonrpc: "2.0", id: null, error: { code: -32600, message: "Batches are not supported" } }, { status: 400, headers: cors });
  }
  const method = (body as { method?: unknown })?.method;
  note(`ok: ${typeof method === "string" ? method : "?"}`);
  const ctx: Ctx = {
    store: ownerStore(owner),
    timeZone: env("LIPMARK_TIME_ZONE") || "Asia/Seoul",
    now: () => new Date(),
    newId: () => crypto.randomUUID(),
  };
  const answer = await handleRpc(body, ctx, (e) => console.error("lipmark-mcp", e instanceof Error ? e.message : e));
  if (answer === null) return new Response(null, { status: 202, headers: cors });
  return Response.json(answer, { headers: cors });
});
