import { useEffect, useRef, useState } from "react";
import { Animated, BackHandler, PanResponder, Pressable, View } from "react-native";
import { AppText, X } from "../../components";
import { closeNotes, dragNotes, notesProgress, releaseNotes, setNotesWidth, useNotesShown, useNotesWidth } from "../../lib/notesDrawer";
import { tokens, useInsets, useTheme } from "../../theme";
import { NoteEditor } from "./NoteEditScreen";
import { NotesList } from "./NotesScreen";
import { closeMoney, dragMoney, moneyProgress, releaseMoney, useMoneyShown } from "../../lib/moneyDrawer";
import { MoneyBody, MoneyPanelHeader } from "../money/MoneyScreen";

/**
 * 메모장 (메인 앱, user 2026-12-07): a page as wide as the screen that comes in from the left while the app moves out
 * to the right, following the finger that swipes on 홈/달력, as if it were the tab beside them. The list and a note
 * open inside it. A swipe to the left, ✕ or the back button closes it (from a note, back first returns to the list).
 */
export function NotesDrawerHost() {
  const shown = useNotesShown();
  const width = useNotesWidth();
  if (!shown) return null;
  return <Panel width={width} />;
}

/**
 * The app itself, pushed to the right as the panel comes in (user, 2026-12-07: as if 메모장 were the tab to the
 * left). Wraps the screens in the root layout; also measures the width for the panel.
 */
export function NotesPushed({ children }: { children: React.ReactNode }) {
  const width = useNotesWidth();
  // 메모장 pushes it to the right, 자산 to the left: two plain transforms, one inside the other (no Animated.subtract,
  // which the phone's native animation driver did not follow)
  const notesX = notesProgress.interpolate({ inputRange: [0, 1], outputRange: [0, width] });
  const moneyX = moneyProgress.interpolate({ inputRange: [0, 1], outputRange: [0, -width] });
  return (
    <Animated.View style={{ flex: 1, transform: [{ translateX: notesX }] }} onLayout={(e) => setNotesWidth(e.nativeEvent.layout.width)}>
      <Animated.View style={{ flex: 1, transform: [{ translateX: moneyX }] }}>
        {children}
      </Animated.View>
    </Animated.View>
  );
}

function Panel({ width }: { width: number }) {
  const { c } = useTheme();
  const insets = useInsets();
  const [editing, setEditing] = useState<string | null>(null);
  const latest = useRef(editing);
  latest.current = editing;
  useEffect(() => {
    const sub = BackHandler.addEventListener("hardwareBackPress", () => {
      if (latest.current) setEditing(null); else closeNotes();
      return true;
    });
    return () => sub.remove();
  }, []);
  // a swipe to the left on the panel pushes it back (the note's own text keeps its sideways moves short of this)
  const swipe = useRef(PanResponder.create({
    // not while a note is open: there a sideways drag moves the caret or picks text (it used to pull the panel away
    // mid-typing); ✕, 완료 and back still leave the note
    onMoveShouldSetPanResponder: (_, g) => !latest.current && g.dx < -24 && Math.abs(g.dx) > Math.abs(g.dy) * 2,
    onPanResponderMove: (_, g) => dragNotes(g.dx, 1),
    onPanResponderRelease: (_, g) => releaseNotes(g.dx, g.vx, 1),
    onPanResponderTerminate: (_, g) => releaseNotes(g.dx, g.vx, 1),
  })).current.panHandlers;
  // the whole width, right beside the app that moves away to the right (no dark veil: it is the "tab" on the left)
  const translateX = notesProgress.interpolate({ inputRange: [0, 1], outputRange: [-width, 0] });
  return (
    <View pointerEvents="box-none" style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0 }}>
      <Animated.View {...swipe} style={{ position: "absolute", left: 0, top: 0, bottom: 0, width, backgroundColor: c.bg, transform: [{ translateX }], paddingTop: insets.top }}>
        {editing ? (
          <NoteEditor key={editing} noteId={editing} onDone={() => setEditing(null)} inPanel />
        ) : (
          <>
            <View style={{ height: tokens.layout.headerHeight + 4, flexDirection: "row", alignItems: "center", paddingHorizontal: tokens.layout.gutter }}>
              <AppText variant="screenTitle" accessibilityRole="header" style={{ flex: 1 }}>메모장</AppText>
              <Pressable onPress={closeNotes} hitSlop={10} accessibilityRole="button" accessibilityLabel="메모장 닫기"
                style={{ width: 36, height: 36, borderRadius: 18, backgroundColor: c.surface, alignItems: "center", justifyContent: "center" }}>
                <X size={20} color={c.text} />
              </Pressable>
            </View>
            <NotesList onOpen={setEditing} />
          </>
        )}
      </Animated.View>
    </View>
  );
}

/** 자산 from the right (user, 2026-12-12): the same kind of panel as 메모장, on the other side. */
export function MoneyDrawerHost() {
  const shown = useMoneyShown();
  const width = useNotesWidth();
  if (!shown) return null;
  return <MoneyPanel width={width} />;
}

function MoneyPanel({ width }: { width: number }) {
  const { c } = useTheme();
  const insets = useInsets();
  useEffect(() => {
    const sub = BackHandler.addEventListener("hardwareBackPress", () => { closeMoney(); return true; });
    return () => sub.remove();
  }, []);
  // a swipe to the right on the panel pushes it back
  const swipe = useRef(PanResponder.create({
    onMoveShouldSetPanResponder: (_, g) => g.dx > 24 && Math.abs(g.dx) > Math.abs(g.dy) * 2,
    onPanResponderMove: (_, g) => dragMoney(-g.dx, 1),
    onPanResponderRelease: (_, g) => releaseMoney(-g.dx, -g.vx, 1),
    onPanResponderTerminate: (_, g) => releaseMoney(-g.dx, -g.vx, 1),
  })).current.panHandlers;
  const translateX = moneyProgress.interpolate({ inputRange: [0, 1], outputRange: [width, 0] });
  return (
    <View pointerEvents="box-none" style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0 }}>
      <Animated.View {...swipe} style={{ position: "absolute", left: 0, top: 0, bottom: 0, width, backgroundColor: c.bg, transform: [{ translateX }], paddingTop: insets.top }}>
        <MoneyPanelHeader onClose={closeMoney} />
        <MoneyBody />
      </Animated.View>
    </View>
  );
}
