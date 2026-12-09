import { KeyboardEvents } from "react-native-keyboard-controller";

/** The keyboard is about to open (its final height, in dp) or about to close. Android's insets, before the slide. */
export function onKeyboard(show: (height: number) => void, hide: () => void, shown?: () => void) {
  const subs = [
    KeyboardEvents.addListener("keyboardWillShow", (e) => show(e.height)),
    KeyboardEvents.addListener("keyboardWillHide", () => hide()),
    KeyboardEvents.addListener("keyboardDidShow", () => shown?.()),
  ];
  return () => subs.forEach((s) => s.remove());
}
