import { router } from "expo-router";
import { useRef } from "react";
import { PanResponder } from "react-native";

/**
 * 메모장 (user, 2026-12-07): a swipe from left to right on 홈 or 달력 (not on the calendar itself, which pages months)
 * opens the notes. Only a clearly sideways move to the right counts, so scrolling and dragging stay as they are.
 */
export function useNotesSwipe() {
  return useRef(PanResponder.create({
    onMoveShouldSetPanResponder: (_, g) => g.dx > 24 && Math.abs(g.dx) > Math.abs(g.dy) * 2,
    onPanResponderRelease: (_, g) => { if (g.dx > 70) router.push("/notes" as never); },
    onPanResponderTerminationRequest: () => true,
  })).current.panHandlers;
}
