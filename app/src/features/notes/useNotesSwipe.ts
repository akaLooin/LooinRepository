import { useRef } from "react";
import { PanResponder } from "react-native";
import { dragNotes, releaseNotes } from "../../lib/notesDrawer";

/**
 * 메모장 (user, 2026-12-07): a swipe from left to right on 홈 or 달력 (not on the calendar itself, which pages months)
 * pulls the notes panel in from the side, following the finger. Only a clearly sideways move to the right counts,
 * so scrolling and dragging stay as they are.
 */
export function useNotesSwipe() {
  return useRef(PanResponder.create({
    onMoveShouldSetPanResponder: (_, g) => g.dx > 18 && Math.abs(g.dx) > Math.abs(g.dy) * 2,
    onPanResponderMove: (_, g) => dragNotes(g.dx, 0),
    onPanResponderRelease: (_, g) => releaseNotes(g.dx, g.vx, 0),
    onPanResponderTerminate: (_, g) => releaseNotes(g.dx, g.vx, 0),
    onPanResponderTerminationRequest: () => false,
  })).current.panHandlers;
}
