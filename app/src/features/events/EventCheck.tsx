import { View } from "react-native";
import { Clover } from "../../components";
import { usePrefs } from "../../data/prefs";
import { toggleEventDone } from "../../data/store";
import { eventDone, type CalEvent } from "../../lib/events";
import { DESIGN_TRIAL } from "../../lib/variant";
import { onColor } from "../../theme";

/** 하이브리드 모드 (실험실) is on: events have a star check. */
export const useHybrid = () => DESIGN_TRIAL && usePrefs().hybridMode;

/**
 * 하이브리드 모드: an event's star check, the one a to-do has (user, 2026-12-08: on the 달력 list, the timeline and
 * 홈's week card). `onLater` is told when the day is still to come.
 */
/** `on`: the colour it sits on (inside a coloured block the done star takes a colour that shows on it). */
export function EventCheck({ e, size, onLater, on }: { e: CalEvent; size: number; onLater?: () => void; on?: string }) {
  const done = eventDone(e);
  // the to-do's star, in a square box of its own so it always sits centred in its row (user, 2026-12-08)
  return (
    <View style={{ width: size, height: size, alignItems: "center", justifyContent: "center" }}>
      <Clover size={size} state={done ? { kind: "todoDone", color: on ? onColor(on) : e.color } : { kind: "todoOpen" }} label={done ? `${e.title} 끝냄 취소` : `${e.title} 끝냄`}
        onPress={() => { if (!toggleEventDone(e)) onLater?.(); }} />
    </View>
  );
}
