import assert from "node:assert";
import { readFileSync, readdirSync } from "node:fs";
import { join } from "node:path";
import { TypedEcho } from "../src/lib/typedEcho";

let n = 0;
const test = (name: string, fn: () => void) => { fn(); n++; console.log(`ok - ${name}`); };

test("typing that comes back is not written again", () => {
  const e = new TypedEcho("");
  assert.equal(e.fromApp(""), false);
  for (const s of ["ㅎ", "하", "한"]) { e.typed(s); assert.equal(e.fromApp(s), false); }
});
test("typing that comes back late or skips steps is not written again", () => {
  const e = new TypedEcho("");
  e.typed("ㅎ"); e.typed("하"); e.typed("한");
  assert.equal(e.fromApp("ㅎ"), false);
  assert.equal(e.fromApp("한"), false);
});
test("a reset after adding clears the field, again and again", () => {
  const e = new TypedEcho("");
  for (let i = 0; i < 2; i++) { e.typed("우유"); assert.equal(e.fromApp("우유"), false); assert.equal(e.fromApp(""), true); }
});
test("a text loaded by the app is written, even back to the first one", () => {
  const e = new TypedEcho("처음");
  assert.equal(e.fromApp("처음"), false);
  e.typed("처음!"); assert.equal(e.fromApp("처음!"), false);
  assert.equal(e.fromApp("처음"), true);
});
// a plain TextInput for words brings the doubled Korean letters back: only digits, codes and sign-in may use it
test("word fields use TypingInput", () => {
  const plain = ["TypingInput.tsx", "ColorCodeInput.tsx", "TimeGrid.tsx", "LoginScreen.tsx", "NewPasswordScreen.tsx", "SpendFields.tsx", "RoutineEditScreen.tsx", "MoneyScreen.tsx"];
  const src = join(process.cwd(), "src");
  const bad = (readdirSync(src, { recursive: true }) as string[]).filter((f) => f.endsWith(".tsx") && !plain.some((p) => f.endsWith(p)) && /<TextInput\b/.test(readFileSync(join(src, f), "utf8")));
  assert.deepEqual(bad, []);
});
console.log(`${n} checks passed`);
