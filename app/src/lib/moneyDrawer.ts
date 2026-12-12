/**
 * 자산 as a side panel from the right (user, 2026-12-12: like 메모장, the other way: a swipe from right to left on
 * 홈/달력 pulls it in, following the finger). Its width is the app's (notesDrawer measures it).
 */
import { useSyncExternalStore } from "react";
import { Animated, Easing } from "react-native";
import { notesWidth } from "./notesDrawer";

export const moneyProgress = new Animated.Value(0); // 0 = closed, 1 = open
let shown = false;
let openNow = false;
const listeners = new Set<() => void>();
const setShown = (v: boolean) => { if (shown === v) return; shown = v; listeners.forEach((l) => l()); };
export const useMoneyShown = () => useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, () => shown, () => shown);
export const moneyOpen = () => openNow;

export function openMoney() {
  setShown(true);
  openNow = true;
  Animated.timing(moneyProgress, { toValue: 1, duration: 220, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start();
}
export function closeMoney() {
  openNow = false;
  Animated.timing(moneyProgress, { toValue: 0, duration: 200, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start(({ finished }) => {
    if (finished && !openNow) setShown(false);
  });
}
/** While a finger drags: `pull` = how far it moved toward opening (to the left), `from` = 0 closed or 1 open. */
export function dragMoney(pull: number, from: 0 | 1) {
  setShown(true);
  moneyProgress.setValue(Math.max(0, Math.min(1, from + pull / notesWidth())));
}
/** The finger let go: `pull`/`v` measured toward opening. */
export function releaseMoney(pull: number, v: number, from: 0 | 1) {
  const p = Math.max(0, Math.min(1, from + pull / notesWidth()));
  const open = v > 0.4 ? true : v < -0.4 ? false : p > 0.4;
  if (open) openMoney(); else closeMoney();
}
