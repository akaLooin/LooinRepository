/**
 * 메모장 as a side panel (user, 2026-12-07: it should slide in from the side, following the finger). One panel for
 * the whole app; the swipe on 홈/달력 drags it, a tap on the dark side or a swipe back closes it.
 */
import { useSyncExternalStore } from "react";
import { Animated, Easing } from "react-native";

export const notesProgress = new Animated.Value(0); // 0 = closed, 1 = open
let width = 360;
let shown = false;
let openNow = false;
const listeners = new Set<() => void>();
const setShown = (v: boolean) => { if (shown === v) return; shown = v; listeners.forEach((l) => l()); };
export const useNotesShown = () => useSyncExternalStore((l) => { listeners.add(l); return () => listeners.delete(l); }, () => shown, () => shown);
const widthListeners = new Set<() => void>();
export const setNotesWidth = (w: number) => { if (w > 0 && w !== width) { width = w; widthListeners.forEach((l) => l()); } };
/** The app's width: the panel is as wide as the screen and pushes the app this far to the right. */
export const useNotesWidth = () => useSyncExternalStore((l) => { widthListeners.add(l); return () => widthListeners.delete(l); }, () => width, () => width);
export const notesWidth = () => width;
export const notesOpen = () => openNow;

export function openNotes() {
  setShown(true);
  openNow = true;
  Animated.timing(notesProgress, { toValue: 1, duration: 220, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start();
}
export function closeNotes() {
  openNow = false;
  Animated.timing(notesProgress, { toValue: 0, duration: 200, easing: Easing.out(Easing.cubic), useNativeDriver: true }).start(({ finished }) => {
    if (finished && !openNow) setShown(false);
  });
}
/** While a finger drags: `from` is where the panel was when the drag began (0 or 1). */
export function dragNotes(dx: number, from: 0 | 1) {
  setShown(true);
  notesProgress.setValue(Math.max(0, Math.min(1, from + dx / width)));
}
/** The finger let go: open or closed by how far and how fast it went. */
export function releaseNotes(dx: number, vx: number, from: 0 | 1) {
  const p = Math.max(0, Math.min(1, from + dx / width));
  const open = vx > 0.4 ? true : vx < -0.4 ? false : p > 0.4;
  if (open) openNotes(); else closeNotes();
}
