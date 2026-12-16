// The saved copy (src/data/localCopy.ts): a first save writes every table, a reload brings everything back,
// and a copy in the old one-entry form (version 1) still loads and is written in the new form.
const { chromium } = require("playwright");
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 411, height: 891 } });
  const errs = [];
  p.on("pageerror", (e) => errs.push(String(e)));
  await p.goto("http://localhost:8765/", { waitUntil: "networkidle" });
  await p.waitForTimeout(800);
  await p.getByLabel("To Do에 할 일 추가").click();
  await p.getByLabel("할 일 입력").fill("저장 확인");
  await p.getByLabel("할 일 입력").press("Enter");
  await p.waitForTimeout(1500); // saved a moment after the last change
  const r = {};
  r.version = await p.evaluate(() => JSON.parse(localStorage.getItem("todomate:demo")).v);
  r.categoriesSaved = await p.evaluate(() => JSON.parse(localStorage.getItem("todomate:demo:categories") || "[]").length > 0);
  await p.reload({ waitUntil: "networkidle" }); await p.waitForTimeout(1000);
  r.afterReload = await p.getByText("저장 확인").count();
  // back to the old form by hand
  await p.evaluate(() => {
    const m = JSON.parse(localStorage.getItem("todomate:demo")); const db = { profile: m.profile };
    for (const k of Object.keys(localStorage)) if (k.startsWith("todomate:demo:")) { db[k.slice(14)] = JSON.parse(localStorage.getItem(k)); localStorage.removeItem(k); }
    localStorage.setItem("todomate:demo", JSON.stringify({ db, outbox: m.outbox, lastPulled: m.lastPulled }));
  });
  await p.reload({ waitUntil: "networkidle" }); await p.waitForTimeout(1500);
  r.fromOldForm = await p.getByText("저장 확인").count();
  r.rewritten = await p.evaluate(() => JSON.parse(localStorage.getItem("todomate:demo")).v === 2 && JSON.parse(localStorage.getItem("todomate:demo:todos") || "[]").some((t) => t.title === "저장 확인"));
  await p.reload({ waitUntil: "networkidle" }); await p.waitForTimeout(1000);
  r.afterSecondReload = await p.getByText("저장 확인").count();
  console.log(JSON.stringify({ ...r, errs }, null, 1));
  await b.close();
})();
