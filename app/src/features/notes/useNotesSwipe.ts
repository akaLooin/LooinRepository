import { useRef } from "react";
import { PanResponder } from "react-native";
import { dragNotes, releaseNotes } from "../../lib/notesDrawer";
import { dragMoney, releaseMoney } from "../../lib/moneyDrawer";

/**
 * 메모장 (user, 2026-12-07): a swipe from left to right on 홈 or 달력 (not on the calendar itself, which pages months)
 * pulls the notes panel in from the side, following the finger. 자산 (user, 2026-12-12): a swipe from right to left
 * pulls the money panel in from the other side. Only a clearly sideways move counts, so scrolling and dragging stay
 * as they are; the direction is set by the start of the move.
 */
export function useNotesSwipe() {
  const side = useRef<"notes" | "money">("notes");
  return useRef(PanResponder.create({
    // the side is picked here: on the phone PanResponder sets dx back to 0 when it grants (React Native's
    // onResponderGrant), so a grant-time check always said 메모장 (user, 2026-12-12: the 자산 swipe did nothing)
    onMoveShouldSetPanResponder: (_, g) => {
      const ok = Math.abs(g.dx) > 18 && Math.abs(g.dx) > Math.abs(g.dy) * 2;
      if (ok) side.current = g.dx >= 0 ? "notes" : "money";
      return ok;
    },
    onPanResponderMove: (_, g) => (side.current === "notes" ? dragNotes(Math.max(0, g.dx), 0) : dragMoney(Math.max(0, -g.dx), 0)),
    onPanResponderRelease: (_, g) => (side.current === "notes" ? releaseNotes(g.dx, g.vx, 0) : releaseMoney(-g.dx, -g.vx, 0)),
    onPanResponderTerminate: (_, g) => (side.current === "notes" ? releaseNotes(g.dx, g.vx, 0) : releaseMoney(-g.dx, -g.vx, 0)),
    onPanResponderTerminationRequest: () => false,
  })).current.panHandlers;
}
