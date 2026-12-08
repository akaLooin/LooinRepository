import { useEffect, useState } from "react";
import { View } from "react-native";
import { Clover } from "../../components";
import { usePrefs } from "../../data/prefs";
import { isFutureDay, toggleEventDone } from "../../data/store";
import { eventDone, eventDoneDay, type CalEvent } from "../../lib/events";
import { DESIGN_TRIAL } from "../../lib/variant";
import { onColor } from "../../theme";

/** 하이브리드 모드 (실험실) is on: events have a star check. */
export const useHybrid = () => DESIGN_TRIAL && usePrefs().hybridMode;

/**
 * 하이브리드 모드: an event's star check, the one a to-do has (user, 2026-12-08: on the 달력 list, the timeline and
 * 홈's week card). `onLater` is told when the day is still to come.
 */
/** `on`: the colour it sits on (inside a coloured block the done star takes a colour that shows on it). */
export function EventCheck({ e, day, size, onLater, on }: { e: CalEvent; day: string; size: number; onLater?: () => void; on?: string }) {
  const real = eventDone(e, day);
  // the star flips at once, and the save (which redraws the calendar's stars and counts) follows a frame later, so a
  // check feels as quick as a to-do's (user, 2026-12-08)
  const [flipped, setFlipped] = useState<boolean | null>(null);
  useEffect(() => { if (flipped !== null && flipped === real) setFlipped(null); }, [real, flipped]);
  const done = flipped ?? real;
  const press = () => {
    if (isFutureDay(eventDoneDay(e, day))) { onLater?.(); return; }
    setFlipped(!done);
    requestAnimationFrame(() => setTimeout(() => { if (!toggleEventDone(e, day)) setFlipped(null); }, 0));
  };
  // the to-do's star, in a square box of its own so it always sits centred in its row (user, 2026-12-08)
  return (
    <View style={{ width: size, height: size, alignItems: "center", justifyContent: "center" }}>
      <Clover size={size} state={done ? { kind: "todoDone", color: on ? onColor(on) : e.color } : { kind: "todoOpen" }} label={done ? `${e.title} 끝냄 취소` : `${e.title} 끝냄`}
        onPress={press} />
    </View>
  );
}
