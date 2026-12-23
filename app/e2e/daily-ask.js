// 매일 나가는 지출 on home and 자산: asked, answered (stays on the card), 바꾸기, the circle in 자산 answers only the days
// up to today, a spending marked for the whole month can be asked daily again. Main app build (APP_VARIANT=design).
const { chromium } = require("playwright");
(async () => {
  const base = process.argv[2] || "http://localhost:8765", shots = process.argv[3];
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 411, height: 891 } });
  const out = {}, errs = []; p.on("pageerror", (e) => errs.push(String(e)));
  const n = new Date(), pad = (x) => String(x).padStart(2, "0");
  const key = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`, day = key(n), month = day.slice(0, 7);
  const go = async (path) => { await p.goto(base + path, { waitUntil: "networkidle" }); await p.waitForTimeout(1200); };
  const read = (t) => p.evaluate((t) => JSON.parse(localStorage.getItem("todomate:demo:" + t) || "[]"), t);
  await go("/");
  const f = p.getByLabel("할 일 추가", { exact: true }).first(); await f.fill("저장"); await f.press("Enter"); await p.waitForTimeout(1500);
  const seed = async (doneMonths) => { await p.evaluate(({ day, doneMonths }) => {
    const at = new Date(new Date().setHours(0, 0, 1)).toISOString();
    localStorage.setItem("todomate:demo:money_accounts", JSON.stringify([{ id: "a1", name: "통장", amount: 100000, spendable: true, sortOrder: 0, updatedAt: at, isMain: true }]));
    localStorage.setItem("todomate:demo:money_records", "[]");
    localStorage.setItem("todomate:demo:money_plans", JSON.stringify([{ id: "p1", title: "점심", amount: 8000, direction: "out", repeat: "daily", every: 1, start: day.slice(0, 8) + "01", noDate: false, doneMonths, sortOrder: 0, category: "food" }]));
  }, { day, doneMonths }); await go("/"); };
  const card = p.getByLabel("매일 나가는 지출 확인");
  await seed([]);
  out.asked = await p.getByLabel("점심 오늘 나갔어요").count();
  if (shots) { await card.scrollIntoViewIfNeeded(); await p.screenshot({ path: `${shots}/daily-asked.png` }); }
  await p.getByLabel("점심 오늘 나갔어요").click(); await p.waitForTimeout(1200);
  out.staysAnswered = /오늘 나갔어요/.test(await card.innerText()); out.record = (await read("money_records")).map((r) => r.amount);
  if (shots) await p.screenshot({ path: `${shots}/daily-answered.png` });
  await p.getByLabel("점심 오늘 답 바꾸기").click(); await p.waitForTimeout(1200);
  out.askedAgain = await p.getByLabel("점심 오늘 나갔어요").count(); out.recordGone = (await read("money_records")).length === 0;
  await go("/money");
  const circle = p.getByRole("checkbox", { name: "점심 이번 달 나갔어요" });
  await circle.click(); await p.waitForTimeout(1200);
  const done = (await read("money_plans"))[0].doneMonths; out.circleOnlyDays = done.includes(`d:${day}`) && !done.includes(month); out.circleRecords = (await read("money_records")).map((r) => r.amount);
  await circle.click(); await p.waitForTimeout(1200); out.circleBack = !(await read("money_plans"))[0].doneMonths.includes(`d:${day}`);
  if (shots) { await p.getByText("매일 지출 확인 알림").first().scrollIntoViewIfNeeded(); await p.screenshot({ path: `${shots}/daily-money.png` }); }
  await seed([month]);
  out.monthShown = /이번 달치 모두 나감/.test(await card.innerText());
  await p.getByLabel("점심 매일 묻기").click(); await p.waitForTimeout(1300); out.monthAsksAgain = await p.getByLabel("점심 오늘 나갔어요").count();
  // a daily 이체 is asked too, and leaves an 옮김 record
  await p.evaluate(({ day }) => {
    const at = new Date(new Date().setHours(0, 0, 1)).toISOString();
    localStorage.setItem("todomate:demo:money_accounts", JSON.stringify([{ id: "a1", name: "통장", amount: 100000, spendable: true, sortOrder: 0, updatedAt: at, isMain: true }, { id: "a2", name: "적금", amount: 0, spendable: false, sortOrder: 1, updatedAt: at }]));
    localStorage.setItem("todomate:demo:money_records", "[]");
    localStorage.setItem("todomate:demo:money_plans", JSON.stringify([{ id: "m1", title: "매일 적금", amount: 5000, direction: "move", toAccountId: "a2", repeat: "daily", every: 1, start: day.slice(0, 8) + "01", noDate: false, doneMonths: [], sortOrder: 0, category: "etc" }]));
  }, { day }); await go("/");
  await p.getByLabel("매일 적금 오늘 옮겼어요").click(); await p.waitForTimeout(1200);
  out.moveRecord = (await read("money_records")).map((r) => `${r.kind} ${r.amount} ${r.accountId}>${r.toAccountId}`);
  if (shots) await p.screenshot({ path: `${shots}/daily-move.png` });
  console.log(JSON.stringify({ ...out, errs }, null, 1)); await b.close();
})();
