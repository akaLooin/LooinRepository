// 지출 계좌 of a 지출 캘린더 event: a repeating spending, one time given another account ("이 일정만"), answered on home:
// the money leaves that account, not the 주 계좌. Main app build (APP_VARIANT=design); address, then a screenshot folder.
const { chromium } = require("playwright");
(async () => {
  const base = process.argv[2] || "http://localhost:8765", shots = process.argv[3];
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 411, height: 1200 } }); p.setDefaultTimeout(8000);
  const out = {}, errs = []; p.on("pageerror", (e) => errs.push(String(e)));
  const n = new Date(), pad = (x) => String(x).padStart(2, "0"), day = `${n.getFullYear()}-${pad(n.getMonth() + 1)}-${pad(n.getDate())}`;
  const go = async (path) => { await p.goto(base + path, { waitUntil: "networkidle" }); await p.waitForTimeout(1200); };
  const read = (t) => p.evaluate((t) => JSON.parse(localStorage.getItem("todomate:demo:" + t) || "[]"), t);
  try {
    await go("/");
    const f = p.getByLabel("할 일 추가", { exact: true }).first(); await f.fill("저장"); await f.press("Enter"); await p.waitForTimeout(1500);
    for (const scope of ["이 일정만", "모든 반복 일정"]) {
      await go("/");
      await p.evaluate(({ day }) => {
        const at = new Date(new Date().setHours(0, 0, 1)).toISOString();
        const acc = (id, name, isMain, sortOrder) => ({ id, name, amount: 100000, spendable: true, sortOrder, updatedAt: at, isMain });
        localStorage.setItem("todomate:demo:money_accounts", JSON.stringify([acc("a1", "월급통장", true, 0), acc("a2", "카드통장", false, 1)]));
        localStorage.setItem("todomate:demo:events", JSON.stringify([{ id: "e1", title: "점심값", startDate: day, endDate: day, allDay: false, startTime: "14:00", endTime: "15:00", color: "#4A90E2", memo: "", googleCalendarId: "money@cal", repeat: { kind: "daily" }, spendAmount: 8000 }]));
        const k = "todomate:prefs", pr = JSON.parse(localStorage.getItem(k) || "{}");
        const cal = { id: "money@cal", summary: "지출", color: "#4A90E2", canWrite: true };
        localStorage.setItem(k, JSON.stringify({ ...pr, moneyCalendarId: "money@cal", googleCalendars: [cal], googleAllCalendars: [cal] }));
      }, { day });
      await go(`/events/${day}`);
      await p.getByRole("button", { name: /^점심값/ }).first().click(); await p.waitForTimeout(500);
      await p.getByRole("button", { name: "일정 수정" }).click(); await p.waitForTimeout(700);
      const chip = p.getByRole("radio", { name: "지출 계좌 카드통장" }); await chip.scrollIntoViewIfNeeded(); await chip.click();
      await p.getByRole("button", { name: "일정 저장" }).click(); await p.waitForTimeout(500);
      await p.getByText(scope, { exact: true }).click(); await p.waitForTimeout(1500);
      await go("/");
      const card = p.getByLabel("매일 나가는 지출 확인"), text = await card.innerText();
      if (shots) { await card.scrollIntoViewIfNeeded(); await p.screenshot({ path: `${shots}/spend-home.png` }); }
      await p.getByLabel("점심값 오늘 나갔어요").click(); await p.waitForTimeout(1300);
      await go("/money");
      const bal = async (name) => (await p.getByRole("button", { name: new RegExp(`^${name}.*고치기$`) }).getAttribute("aria-label"));
      out[scope] = { cardNames: /카드통장/.test(text), main: await bal("월급통장"), card: await bal("카드통장"), events: (await read("events")).length };
      if (shots) await p.screenshot({ path: `${shots}/spend-money.png` });
    }
  } catch (e) { out.failed = String(e).slice(0, 400); if (shots) await p.screenshot({ path: `${shots}/fail.png` }); }
  console.log(JSON.stringify({ ...out, errs }, null, 1)); await b.close();
})();
