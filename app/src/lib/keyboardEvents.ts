/** Web: no on-screen keyboard to follow (see keyboardEvents.native.ts). */
export function onKeyboard(_show: (height: number) => void, _hide: () => void, _shown?: () => void) {
  return () => {};
}
