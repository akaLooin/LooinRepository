import { useEffect, useRef, useState } from "react";
import { Animated, BackHandler, PanResponder, Pressable, View } from "react-native";
import { AppText, X } from "../../components";
import { closeNotes, dragNotes, notesProgress, notesWidth, releaseNotes, setNotesWidth, useNotesShown } from "../../lib/notesDrawer";
import { tokens, useInsets, useTheme } from "../../theme";
import { NoteEditor } from "./NoteEditScreen";
import { NotesList } from "./NotesScreen";

/**
 * 메모장 side panel (메인 앱, user 2026-12-07): slides in from the left over the app, following the finger that swipes
 * on 홈/달력; the list and a note open inside it. A tap on the dark side, a swipe to the left or the back button
 * closes it (from a note, back first returns to the list).
 */
export function NotesDrawerHost() {
  const shown = useNotesShown();
  const [w, setW] = useState(0);
  if (!shown) return <View pointerEvents="none" style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0 }} onLayout={(e) => { setW(e.nativeEvent.layout.width); setNotesWidth(Math.min(440, e.nativeEvent.layout.width * 0.9)); }} />;
  return <Panel width={w ? Math.min(440, w * 0.9) : notesWidth()} />;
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
    onMoveShouldSetPanResponder: (_, g) => g.dx < -24 && Math.abs(g.dx) > Math.abs(g.dy) * 2,
    onPanResponderMove: (_, g) => dragNotes(g.dx, 1),
    onPanResponderRelease: (_, g) => releaseNotes(g.dx, g.vx, 1),
    onPanResponderTerminate: (_, g) => releaseNotes(g.dx, g.vx, 1),
  })).current.panHandlers;
  const translateX = notesProgress.interpolate({ inputRange: [0, 1], outputRange: [-width, 0] });
  const scrim = notesProgress.interpolate({ inputRange: [0, 1], outputRange: [0, 0.55] });
  return (
    <View style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0 }}>
      <Animated.View style={{ position: "absolute", left: 0, right: 0, top: 0, bottom: 0, backgroundColor: "#000", opacity: scrim }}>
        <Pressable style={{ flex: 1 }} onPress={closeNotes} accessibilityRole="button" accessibilityLabel="메모장 닫기" />
      </Animated.View>
      <Animated.View {...swipe} style={{ position: "absolute", left: 0, top: 0, bottom: 0, width, backgroundColor: c.bg, transform: [{ translateX }],
        borderTopRightRadius: tokens.radius.lg, borderBottomRightRadius: tokens.radius.lg, borderRightWidth: 1, borderColor: c.divider, overflow: "hidden", paddingTop: insets.top }}>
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
