import { useCallback, useEffect, useRef, useState } from "react";
import { TextInput, type TextInputInstance, type TextInputProps } from "react-native";
import { TypedEcho } from "../lib/typedEcho";

/**
 * The text field for words: use it like a TextInput with `value` + `onChangeText`.
 *
 * On Android, React Native rewrites the whole field whenever the text it is given changes, and that includes
 * `defaultValue`. Doing so while a Korean letter is being composed makes the keyboard lose its place, and what was
 * being typed is left in twice (user, 2026-12-22). So the field is only ever given its starting text; what is typed
 * is reported but never sent back. Only a change made by the app itself is written into the field.
 * Give `maxLength` for a limit; do not cut the text in onChangeText.
 */
export function TypingInput({ value = "", onChangeText, ref, ...rest }: Omit<TextInputProps, "defaultValue"> & { ref?: React.Ref<TextInputInstance> }) {
  const [start, setStart] = useState({ text: value, n: 0 });
  const [echo] = useState(() => new TypedEcho(value));
  const field = useRef<TextInputInstance | null>(null);
  const focusAgain = useRef(false);
  const setRef = useCallback((el: TextInputInstance | null) => {
    field.current = el;
    if (typeof ref === "function") ref(el);
    else if (ref) ref.current = el;
  }, [ref]);

  useEffect(() => {
    if (!echo.fromApp(value)) return;
    if (!value) { field.current?.clear(); return; } // keeps the keyboard open (adding one to-do after another)
    // another text from the app: a fresh field that starts with it
    focusAgain.current = !!field.current?.isFocused();
    setStart((s) => ({ text: value, n: s.n + 1 }));
  }, [value, echo]);
  useEffect(() => { if (focusAgain.current) { focusAgain.current = false; field.current?.focus(); } }, [start]);

  return <TextInput key={start.n} {...rest} ref={setRef} defaultValue={start.text} onChangeText={(s) => { echo.typed(s); onChangeText?.(s); }} />;
}
