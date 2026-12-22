import { useEffect, useMemo, useRef, useState } from "react";
import { router, useIsFocused } from "expo-router";
import { Keyboard, PanResponder, Pressable, TextInput, View } from "react-native";
import { AppText, BottomSheet, Check, ChevronRight, Clover, GlowTint, KeyboardSpacer, useGlowOf, TypingInput } from "../../components";
import { setPref, usePrefs } from "../../data/prefs";
import { addTodo, ddayLabel, EndedCategoryError, nextOccurrence, selectActiveCategories, selectDDays, todosForDay, useDB } from "../../data/store";
import { addDays, parseDay, today, WEEKDAY_LABELS, weekday, weekStart, type Day } from "../../lib/dates";
import { importantDayColors, importantDays } from "../../lib/events";
import { isHoliday } from "../../lib/holidays";
import { useNumber, useT } from "../../lib/appConfig";
import { fontFamily, tokens, useInsets, useTheme, visibleOn } from "../../theme";
import { dayState } from "../home/dayState";
import { useEventMarks } from "../../lib/calendarView";

const G = tokens.layout.gutter;
/** "11월 20일 금요일" */
export const dayTitle = (d: Day) => { const { m, d: dd } = parseDay(d); return `${m}월 ${dd}일 ${WEEKDAY_LABELS[weekday(d)]}요일`; };

/**
 * Seven days with their stars; swipe left/right for another week, tap a day to show it. `onDouble` (홈): a second tap
 * within 0.3 s opens the day elsewhere. `big` (홈 card): larger stars so the numbers read easily (user).
 */
export function WeekStrip({ day, onPick, onDouble, big }: { day: Day; onPick: (d: Day) => void; onDouble?: (d: Day) => void; big?: boolean }) {
  const { c } = useTheme();
  const prefs = usePrefs();
  const db = useDB((d) => d);
  const cats = useDB(selectActiveCategories);
  const start = weekStart(day, prefs.weekStartsSunday);
  const days = Array.from({ length: 7 }, (_, i) => addDays(start, i));
  const lit = useMemo(() => importantDays(db.todos, [], start, addDays(start, 6)), [db.todos, start]);
  const glowOf = useGlowOf();
  const litColor = importantDayColors(db.todos, cats, start, addDays(start, 6), glowOf);
  const now = today();
  const starBig = useNumber("weekStarSize"); // 홈 card's star size, from the admin app
  const latest = useRef({ day, onPick });
  latest.current = { day, onPick };
  const lastTap = useRef<{ d: Day; at: number } | null>(null);
  const tap = (d: Day) => {
    const t = Date.now(), prev = lastTap.current;
    lastTap.current = { d, at: t };
    if (onDouble && prev && prev.d === d && t - prev.at < 300) { lastTap.current = null; onDouble(d); return; }
    onPick(d);
  };
  const marksOf = useEventMarks(); // 하이브리드 모드
  const swipe = useRef(PanResponder.create({
    onMoveShouldSetPanResponder: (_, g) => Math.abs(g.dx) > 16 && Math.abs(g.dx) > Math.abs(g.dy) * 1.5,
    onPanResponderRelease: (_, g) => { if (Math.abs(g.dx) > 40) latest.current.onPick(addDays(latest.current.day, g.dx < 0 ? 7 : -7)); },
  })).current;
  return (
    <View {...swipe.panHandlers} style={{ flexDirection: "row", justifyContent: "space-between", marginTop: 16, marginHorizontal: -6 }} accessibilityLabel="한 주">
      {days.map((d) => {
        const sel = d === day, wd = weekday(d);
        const list = todosForDay(db, d);
        return (
          <Pressable key={d} onPress={() => tap(d)} accessibilityRole="button" accessibilityState={{ selected: sel }} accessibilityHint={onDouble ? "두 번 누르면 달력에서 열기" : undefined} accessibilityLabel={`${parseDay(d).m}월 ${parseDay(d).d}일${isHoliday(d) ? ", 공휴일" : ""}${lit.has(d) ? ", 중요한 날" : ""}`}
            style={{ flex: 1, alignItems: "center", gap: 6, paddingVertical: 8, borderRadius: 14, backgroundColor: sel ? c.surfaceStrong : "transparent" }}>
            <AppText variant="small" weight={600} color={wd === 0 || isHoliday(d) ? "sunday" : wd === 6 ? "saturday" : "textMuted"}>{WEEKDAY_LABELS[wd]}</AppText>
            {/* today stays green even when picked; Sundays and 공휴일 red, Saturdays blue (user) */}
            <AppText variant={big ? "bodyLg" : "body"} weight={700} color={d === now ? "accent" : wd === 0 || isHoliday(d) ? "sunday" : wd === 6 ? "saturday" : "text"}>{String(parseDay(d).d)}</AppText>
            <GlowTint color={litColor.get(d)}><Clover size={big ? starBig : 16} state={dayState(list, cats, prefs.calendarCategoryCount, marksOf(d))} glow={lit.has(d)} /></GlowTint>
          </Pressable>
        );
      })}
    </View>
  );
}

/** The bar at the bottom: type a to-do, it goes to the shown day in the chosen category (tap the chip to change it). */
/** `day` null = 보관함 (no date). */
/** The text field that has the cursor, if any (not on the web). */
const focusedField = () => (TextInput.State?.currentlyFocusedInput?.() ?? null);

export function QuickAdd({ day, cats, lastId, notice }: { day: Day | null; cats: ReturnType<typeof selectActiveCategories>; lastId: string | null; notice: (m: string) => void }) {
  const t = useT();
  const { c, skin } = useTheme();
  const insets = useInsets();
  const [text, setText] = useState("");
  const [picking, setPicking] = useState(false);
  const cat = cats.find((x) => x.id === lastId) ?? cats[0];
  const input = useRef<React.ElementRef<typeof TextInput>>(null);
  // The keyboard comes back by itself only if it was open (user, 2026-11-23). `want` = the user is typing here.
  // - The user closes the keyboard (back key) while the field still has the cursor: the cursor goes too, so
  //   nothing reopens it later.
  // - Another field took over (a memo sheet) and closed, or the user comes back from another screen or tab while
  //   typing here: the field takes the cursor again and the keyboard opens.
  const want = useRef(false);
  const selfBlur = useRef(false); // the field put away on purpose (leaving the screen or tab): the wish stays
  const blurQuietly = () => { if (input.current?.isFocused()) { selfBlur.current = true; input.current.blur(); } };
  // the cursor left the field: if no other field took it over (a tap somewhere else closed the keyboard), the
  // keyboard stays closed from now on (user, 2026-11-23: it came back and would not close)
  const onBlur = () => {
    if (selfBlur.current) { selfBlur.current = false; return; }
    setTimeout(() => { if (!focusedField()) want.current = false; }, 60);
  };
  const screenFocused = useIsFocused();
  const focusedRef = useRef(screenFocused);
  focusedRef.current = screenFocused;
  useEffect(() => {
    const sub = Keyboard.addListener("keyboardDidHide", () => {
      // wait a moment: a screen opening on top hides the keyboard at the same time as it takes the focus
      setTimeout(() => {
        if (!focusedRef.current) return; // another screen opened on top: keep the wish for the way back
        const holder = focusedField();
        if (holder) {
          want.current = false; // closed by the user
          if (input.current?.isFocused()) input.current.blur();
        } else if (want.current && !Keyboard.isVisible()) {
          input.current?.focus();
        }
      }, 80);
    });
    // shown again (a tab coming back): reopen if it was open; hidden (another tab): put the cursor away for now
    if (want.current) setTimeout(() => input.current?.focus(), 120);
    return () => { sub.remove(); blurQuietly(); };
  }, []);
  // back from a screen opened on top (시간표, 일기 …)
  useEffect(() => {
    if (!screenFocused) { blurQuietly(); return; } // leaving: put the cursor away, keep the wish
    if (want.current) { const t = setTimeout(() => input.current?.focus(), 150); return () => clearTimeout(t); }
  }, [screenFocused]);
  const submit = () => {
    const title = text.trim();
    if (!title || !cat) return;
    try {
      addTodo(cat.id, day, title);
      setText("");
    } catch (e) {
      if (e instanceof EndedCategoryError) notice(e.message); else throw e;
    }
  };
  if (!cats.length) return null;
  const col = visibleOn(cat.color, c.bg, c.text);
  return (
    <View style={{ paddingHorizontal: G, paddingTop: 8, paddingBottom: 10, backgroundColor: c.bg }}>
      <View style={{ height: 48, borderRadius: skin.square ? 3 : 24, backgroundColor: c.surface, flexDirection: "row", alignItems: "center", paddingLeft: 18, paddingRight: 6, gap: 8, ...(skin.square ? { borderWidth: 2, borderColor: c.text } : {}) }}>
        <TypingInput ref={input} onFocus={() => { want.current = true; }} onBlur={onBlur} value={text} onChangeText={setText} onSubmitEditing={submit} blurOnSubmit={false} returnKeyType="done"
          placeholder={day ? t("quickadd.placeholder", { date: `${parseDay(day).m}월 ${parseDay(day).d}일` }) : "날짜 없이 보관할 할 일"} placeholderTextColor={c.textPlaceholder} accessibilityLabel="할 일 추가"
          style={{ flex: 1, minWidth: 0, color: c.text, fontSize: tokens.type.bodyLg.size, fontFamily: fontFamily(400), paddingVertical: 0, outlineStyle: "none" as never }} />
        <Pressable onPress={() => setPicking(true)} accessibilityRole="button" accessibilityLabel={`카테고리 ${cat.title}, 바꾸기`}
          style={{ flexDirection: "row", alignItems: "center", gap: 6, height: 36, paddingHorizontal: 12, borderRadius: 18, backgroundColor: col + "22" }}>
          <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: col }} />
          <AppText variant="small" weight={700} raw={col} numberOfLines={1} style={{ maxWidth: 90 }}>{cat.title}</AppText>
        </Pressable>
      </View>
      {/* the tab bar under it already leaves its height (and the safe area) */}
      <KeyboardSpacer already={tokens.layout.bottomNavHeight + insets.bottom} />
      <BottomSheet visible={picking} onClose={() => setPicking(false)} title="어느 카테고리에 넣을까요?">
        {cats.map((x) => (
          <Pressable key={x.id} onPress={() => { setPref("quickAddCategory", x.id); setPicking(false); input.current?.focus(); }} accessibilityRole="radio" accessibilityState={{ checked: x.id === cat.id }}
            style={{ flexDirection: "row", alignItems: "center", gap: 12, height: 52 }}>
            <View style={{ width: 12, height: 12, borderRadius: 6, backgroundColor: visibleOn(x.color, c.bg, c.text) }} />
            <AppText variant="bodyLg" style={{ flex: 1 }}>{x.title}</AppText>
            {x.id === cat.id ? <Check size={20} color={c.text} /> : null}
          </Pressable>
        ))}
      </BottomSheet>
    </View>
  );
}

/**
 * 디데이 안내 (user, 2026-11-23): the nearest D-day at the very top of 달력 and 홈 (same place on both); tapping it
 * opens 디데이.
 */
export function DDayNotice() {
  const { c } = useTheme();
  const ddays = useDB(selectDDays);
  const now = today();
  const upcoming = useMemo(() => ddays.map((d) => ({ d, at: nextOccurrence(d, now) })).filter((x) => x.at >= now).sort((a, b) => (a.at < b.at ? -1 : a.at > b.at ? 1 : 0)), [ddays, now]);
  const nextDDay = upcoming[0]?.d;
  const moreDDays = Math.max(0, upcoming.length - 1);
  return (
    <Pressable onPress={() => router.push("/ddays" as never)} accessibilityRole="button"
      accessibilityLabel={nextDDay ? `디데이 ${nextDDay.title} ${ddayLabel(nextDDay, now)}${moreDDays ? `, 외 ${moreDDays}개` : ""}, 디데이 보기` : ddays.length ? `디데이 ${ddays.length}개, 디데이 보기` : "디데이 추가하기"}
      style={{ flex: 1, flexDirection: "row", alignItems: "center", gap: 8, height: 36, paddingHorizontal: 12, borderRadius: 18, backgroundColor: c.surface, minWidth: 0 }}>
      {nextDDay ? <AppText variant="small" weight={800} color="dday">{ddayLabel(nextDDay, now)}</AppText> : null}
      <AppText variant="small" weight={600} numberOfLines={1} color={nextDDay ? "text" : "textMuted"} style={{ flexShrink: 1 }}>{nextDDay ? nextDDay.title : ddays.length ? `디데이 ${ddays.length}개 · 다가오는 디데이 없음` : "디데이 추가하기"}</AppText>
      {moreDDays ? <AppText variant="small" color="textMuted">{`외 ${moreDDays}`}</AppText> : null}
      <ChevronRight size={14} color={c.textMuted} />
    </Pressable>
  );
}
