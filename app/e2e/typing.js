// Typing Korean (composed letter by letter): the app must never write into a word field while it is being typed in
// (on Android that doubled the letters), and adding must still empty the field. Main app build (APP_VARIANT=design).
const { chromium } = require("playwright");
(async () => {
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 411, height: 891 } });
  const out = {}, errs = []; p.on("pageerror", (e) => errs.push(String(e)));
  const cdp = await p.context().newCDPSession(p);
  await p.addInitScript(() => {
    window.__writes = 0;
    for (const C of [HTMLInputElement, HTMLTextAreaElement]) for (const k of ["value", "defaultValue"]) {
      const d = Object.getOwnPropertyDescriptor(C.prototype, k);
      Object.defineProperty(C.prototype, k, { ...d, set(v) { if (document.activeElement === this && String(v) !== d.get.call(this)) window.__writes++; d.set.call(this, v); } });
    }
  });
  const compose = async (syllables) => {
    for (const steps of syllables) { for (const s of steps) await cdp.send("Input.imeSetComposition", { text: s, selectionStart: s.length, selectionEnd: s.length }); await cdp.send("Input.insertText", { text: steps.at(-1) }); }
  };
  const WORD = [["ㅎ", "하", "한"], ["ㄱ", "그", "글"], ["ㅇ", "이", "입"], ["ㄹ", "려", "력"]];
  const check = async (name, f) => {
    await f.click(); await p.waitForTimeout(250);
    const before = await f.inputValue(); await p.keyboard.press("End");
    await p.evaluate(() => { window.__writes = 0; });
    await compose(WORD); await p.waitForTimeout(150);
    out[name] = { ok: (await f.inputValue()) === before + "한글입력", writes: await p.evaluate(() => window.__writes) };
  };
  const base = process.argv[2] || "http://localhost:8765";
  const go = async (path) => { await p.goto(base + path, { waitUntil: "networkidle" }); await p.waitForTimeout(900); };
  await go("/");
  const quick = p.getByLabel("할 일 추가", { exact: true }).first();
  for (const n of [1, 2]) {
    await check(`quick${n}`, quick); await p.keyboard.press("Enter"); await p.waitForTimeout(400);
    out[`quick${n}`].emptied = (await quick.inputValue()) === ""; out[`quick${n}`].focused = await quick.evaluate((e) => document.activeElement === e);
  }
  out.added = await p.getByText("한글입력", { exact: true }).count();
  await go("/search"); const q = p.getByLabel("할 일과 일기 검색"); await check("search", q);
  await p.getByLabel("지우기", { exact: true }).first().click(); await p.waitForTimeout(200); out.searchCleared = (await q.inputValue()) === "";
  await go("/notes/new"); await check("noteTitle", p.getByLabel("메모 제목")); await check("noteBody", p.getByLabel("메모 내용"));
  await p.waitForTimeout(1800); await check("noteBodyAfterSave", p.getByLabel("메모 내용"));
  await go("/ddays/new"); await check("dday", p.getByPlaceholder(/무슨 날인가요|디데이 이름/));
  console.log(JSON.stringify({ ...out, errs }, null, 1)); await b.close();
})();
