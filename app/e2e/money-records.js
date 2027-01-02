// 자산 기록: the month calendar (amounts on days, a day opens its records, adding on that day, the month before), then
// 목록: a card a day (newest first, latest time first), day totals, 지출 / 수입 / 옮김 filters, 더 보기, a row opens its
// sheet. Main app build (APP_VARIANT=design); address, then a folder for screenshots.
const { chromium } = require("playwright");
(async () => {
  const base = process.argv[2] || "http://localhost:8765", shots = process.argv[3];
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 411, height: 891 } }); p.setDefaultTimeout(8000);
  const NOW = new Date(2027, 0, 20, 23, 30); await p.clock.setFixedTime(NOW); // mid-month, the payday on the 21st
  const out = {}, errs = []; p.on("pageerror", (e) => errs.push(String(e)));
  const go = async (path) => { await p.goto(base + path, { waitUntil: "networkidle" }); await p.waitForTimeout(1200); };
  try {
    await go("/");
    const f = p.getByLabel("할 일 추가", { exact: true }).first(); await f.fill("저장"); await f.press("Enter"); await p.waitForTimeout(1500);
    await p.evaluate(() => {
      const pad = (x) => String(x).padStart(2, "0"), key = (d) => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
      const ago = (n, h = 0, m = 0) => { const d = new Date(); d.setDate(d.getDate() - n); d.setHours(h, m, 0, 0); return d; };
      const set = (k, v) => localStorage.setItem("todomate:demo:" + k, JSON.stringify(v));
      const acc = (id, name, isMain, sortOrder) => ({ id, name, amount: 2000000, spendable: true, sortOrder, updatedAt: ago(28).toISOString(), isMain });
      set("money_accounts", [acc("a1", "월급통장", true, 0), acc("a2", "카드통장", false, 1)]);
      let i = 0; const r = (n, h, m, title, amount, category = "food", extra = {}) => ({ id: `r${9 - (i % 9)}${i++}`, kind: "out", amount, accountId: "a1", toAccountId: null, title, category, day: key(ago(n)), planId: null, planPeriod: null, recordedAt: ago(n, h, m).toISOString(), ...extra });
      set("money_records", [r(1, 8, 40, "버스", 1500, "move"), r(1, 19, 20, "이마트 장보기", 48200), r(1, 9, 5, "용돈", 50000, "etc", { kind: "in" }), r(1, 21, 0, "적금", 300000, "etc", { kind: "move", toAccountId: "a2" }),
        r(2, 13, 0, "점심", 9000, "food", { accountId: "a2" }), r(2, 15, 0, "친구 생일 선물로 산 아주 긴 이름의 물건 세트", 1234567, "gift"), ...[4, 5, 6, 8, 9, 11, 12, 15].map((n) => r(n, 12, 30, "점심", 8000 + n * 100))]);
      set("money_plans", []);
      set("events", [{ id: "e1", title: "커피 구독", startDate: key(ago(2)), endDate: key(ago(2)), allDay: false, startTime: "18:30", endTime: "19:00", color: "#4A90E2", memo: "", googleCalendarId: "money@cal", spendAmount: 4500, spendAccountId: "a2", doneDates: [key(ago(2))] },
        { id: "e2", title: "지난달 구독", startDate: key(ago(40)), endDate: key(ago(40)), allDay: true, color: "#4A90E2", memo: "", googleCalendarId: "money@cal", spendAmount: 7700, spendAccountId: "a2", doneDates: [key(ago(40))] }]);
      const k = "todomate:prefs", pr = JSON.parse(localStorage.getItem(k) || "{}");
      localStorage.setItem(k, JSON.stringify({ ...pr, moneyCalendarId: "money@cal", moneyPayday: ago(-1).getDate() }));
    });
    await go("/money");
    const rows = () => p.evaluate(() => [...document.querySelectorAll('[role="button"]')].map((e) => e.getAttribute("aria-label") || "").filter((l) => /(지출|수입|옮김) [\d,]+원, /.test(l)).map((l) => l.replace(/ (지출|수입|옮김) .*/, "")));
    const cell = (n) => { const d = new Date(NOW); d.setDate(d.getDate() - n); return p.getByRole("button", { name: new RegExp(`^${d.getMonth() + 1}월 ${d.getDate()}일(,|$)(?!에)`) }); };
    const shot = async (n) => { if (shots) { await p.getByRole("button", { name: "이전 달 기록" }).evaluate((e) => e.scrollIntoView({ block: "start" })); await p.waitForTimeout(300); await p.screenshot({ path: `${shots}/${n}.png` }); } };
    out.todayEmpty = await p.getByText("기록이 없어요. 눌러서 추가하기").count();
    out.cell = await cell(1).getAttribute("aria-label");
    await cell(1).click(); await p.waitForTimeout(300); out.dayRows = await rows(); await shot("records-calendar");
    await cell(3).click(); await p.getByRole("button", { name: /일에 기록 추가$/ }).click(); await p.waitForTimeout(500);
    { const d = new Date(NOW); d.setDate(d.getDate() - 3); out.addsOnDay = await p.getByRole("button", { name: `날짜 ${d.getMonth() + 1}월 ${d.getDate()}일`, exact: true }).count() === 1; }
    if (shots) await p.screenshot({ path: `${shots}/records-add.png` });
    await p.keyboard.press("Escape"); await go("/money");
    out.month = await p.getByText(/^1월$/).count(); out.cells = await p.getByRole("button", { name: /^\d+월 \d+일, / }).count();
    out.nextOff = await p.getByRole("button", { name: "다음 달 기록" }).isDisabled();
    await p.getByRole("button", { name: "이전 달 기록" }).click(); await p.waitForTimeout(400); out.monthBefore = [await p.getByText("2026년 12월").count(), await rows()]; await shot("records-before");
    out.olderOff = await p.getByRole("button", { name: "이전 달 기록" }).isDisabled();
    await p.getByRole("button", { name: "다음 달 기록" }).click();
    await p.getByRole("radio", { name: "목록" }).click(); await p.waitForTimeout(300);
    out.order = (await rows()).slice(0, 7);
    const snap = async (n) => { if (shots) { await p.getByText("기록", { exact: true }).last().scrollIntoViewIfNeeded(); await p.getByText("1월 나간 돈").evaluate((e) => e.scrollIntoView({ block: "start" })); await p.waitForTimeout(300); await p.screenshot({ path: `${shots}/${n}.png` }); } };
    await snap("records");
    const before = (await rows()).length; await p.getByText(/^이전 기록 \d+개 더 보기$/).click(); await p.waitForTimeout(300); out.more = (await rows()).length > before;
    await p.getByRole("radio", { name: "옮김 1" }).click(); await p.waitForTimeout(300); out.onlyMoves = await rows(); await snap("records-moves");
    await p.getByRole("button", { name: /^적금 옮김/ }).click(); await p.waitForTimeout(500); out.opens = await p.getByText(/기록 고치기/).count(); if (shots) await p.screenshot({ path: `${shots}/records-open.png` });
  } catch (e) { out.failed = String(e).slice(0, 400); }
  console.log(JSON.stringify({ ...out, errs }, null, 1)); await b.close();
})();
