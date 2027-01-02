import { useState } from "react";
import { Pressable, View } from "react-native";
import { AppText, ArrowRight, CalendarDays, ChevronDown, ChevronLeft, ChevronRight, Plus } from "../../components";
import { setPref, usePrefs } from "../../data/prefs";
import { addDays, parseDay, today, weekday, weekdayLabels, type Day } from "../../lib/dates";
import { clock } from "../../lib/events";
import { categoryOf, won, type Period } from "../../lib/money";
import { periodGrid, recordDays, recordPeriodLabel, shortWon, type RecordDay, type RecordKind, type RecordLine } from "../../lib/moneyRecords";
import { tokens, useTheme } from "../../theme";
import { CATEGORY_ICONS, Chip, WD } from "./parts";

const DAYS_FIRST = 7; // days shown before 더 보기
const KINDS: [RecordKind, string][] = [["out", "지출"], ["in", "수입"], ["move", "옮김"]];
const digits = { fontVariant: ["tabular-nums" as const] };

/**
 * 기록 (redesign, user 2026-12-30): what went out and came in this month, 지출 / 수입 / 옮김 filters, then one card a day
 * with its date and total on top and its records under it, latest first (see lib/moneyRecords).
 * As a calendar first (user, 2027-01-02): the month's weeks with what went out and came in on each day, the picked
 * day's card under it, and ‹ › to the months before; 목록 keeps the cards one under another.
 */
export function RecordList({ lines, period, back, hasOlder, onBack, accountName, onOpen, onAdd }: {
  lines: RecordLine[]; period: Period; /** months before this one */ back: number; hasOlder: boolean; onBack: (back: number) => void;
  accountName: (id: string | null) => string; onOpen: (l: RecordLine) => void; onAdd: (day: Day) => void;
}) {
  const { c } = useTheme();
  const { moneyRecordView: view } = usePrefs();
  const [day, setDay] = useState<Day | null>(null);
  const [kind, setKind] = useState<RecordKind | null>(null);
  const [all, setAll] = useState(false);
  const count = (k: RecordKind) => lines.filter((l) => l.kind === k).length;
  const total = (k: RecordKind) => lines.reduce((n, l) => (l.kind === k ? n + l.amount : n), 0);
  const picked = kind && count(kind) ? kind : null;
  const days = recordDays(picked ? lines.filter((l) => l.kind === picked) : lines);
  const shown = all ? days : days.slice(0, DAYS_FIRST);
  const hidden = days.slice(shown.length).reduce((n, d) => n + d.lines.length, 0);
  const kinds = KINDS.filter(([k]) => count(k));
  const sum = (label: string, value: string, color: "text" | "accent") => (
    <View style={{ flex: 1, gap: 2 }}>
      <AppText variant="small" color="textMuted">{label}</AppText>
      <AppText variant="bodyLg" weight={800} color={color} numberOfLines={1} adjustsFontSizeToFit style={digits}>{value}</AppText>
    </View>
  );
  const inPeriod = (d: Day | null) => !!d && d >= period.start && d <= period.end;
  // the day picked, else today, else (a month before) the last day with a record
  const at = inPeriod(day) ? day! : inPeriod(today()) ? today() : days[0]?.day ?? null;
  const atDay = days.find((d) => d.day === at);
  const go = (n: number) => { setDay(null); setAll(false); onBack(n); };
  const turn = (label: string, n: number, on: boolean, I: typeof ChevronLeft) => (
    <Pressable onPress={() => go(n)} disabled={!on} hitSlop={4} accessibilityRole="button" accessibilityLabel={label} accessibilityState={{ disabled: !on }}
      style={({ pressed }) => ({ width: 36, height: 36, borderRadius: 18, alignItems: "center", justifyContent: "center", backgroundColor: pressed ? c.surfaceRow : c.surface, opacity: on ? 1 : 0.35 })}>
      <I size={20} color={c.text} />
    </Pressable>
  );
  return (
    <View style={{ gap: 10 }}>
      <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
        {turn("이전 달 기록", back + 1, hasOlder, ChevronLeft)}
        <AppText variant="body" weight={800} numberOfLines={1} adjustsFontSizeToFit style={{ flex: 1, textAlign: "center" }}>{recordPeriodLabel(period, new Date())}</AppText>
        {turn("다음 달 기록", back - 1, back > 0, ChevronRight)}
        <View accessibilityRole="radiogroup" style={{ flexDirection: "row", gap: 4, marginLeft: 4 }}>
          <Chip label="달력" on={view === "calendar"} onPress={() => setPref("moneyRecordView", "calendar")} />
          <Chip label="목록" on={view === "list"} onPress={() => setPref("moneyRecordView", "list")} />
        </View>
      </View>
      <View style={{ flexDirection: "row", gap: 12, padding: 14, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
        {sum(back ? "나간 돈" : "이번 달 나간 돈", won(total("out")), "text")}
        <View style={{ width: 1, backgroundColor: c.sectionLine }} />
        {sum(back ? "들어온 돈" : "이번 달 들어온 돈", won(total("in")), total("in") ? "accent" : "text")}
      </View>
      {kinds.length > 1 ? (
        <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
          <Chip label={`전체 ${lines.length}`} on={!picked} onPress={() => setKind(null)} />
          {kinds.map(([k, label]) => <Chip key={k} label={`${label} ${count(k)}`} on={picked === k} onPress={() => setKind(k)} />)}
        </View>
      ) : null}
      {view === "calendar" ? (
        <>
          <MonthGrid period={period} days={days} picked={at} onPick={setDay} />
          {atDay ? <DayCard d={atDay} accountName={accountName} onOpen={onOpen} onAdd={onAdd} />
            : at ? <DayCard d={{ day: at, lines: [], out: 0, in: 0, moved: 0 }} accountName={accountName} onOpen={onOpen} onAdd={onAdd} />
            : <AppText variant="body" color="textMuted">이 달에는 기록이 없어요</AppText>}
        </>
      ) : !lines.length ? <AppText variant="body" color="textMuted">{back ? "이 달에는 기록이 없어요" : "아직 이번 달 기록이 없어요. 지출을 동그라미로 표시하거나 달력에서 체크해도 여기에 남아요."}</AppText>
        : shown.map((d) => <DayCard key={d.day} d={d} accountName={accountName} onOpen={onOpen} />)}
      {view === "list" && (hidden || all) ? (
        days.length > DAYS_FIRST ? (
          <Pressable onPress={() => setAll(!all)} accessibilityRole="button"
            style={({ pressed }) => ({ height: 44, flexDirection: "row", alignItems: "center", justifyContent: "center", gap: 6, borderRadius: tokens.radius.md, backgroundColor: pressed ? c.surfaceRow : c.surface })}>
            <AppText variant="helper" weight={700} color="textSecondary">{all ? "최근 기록만 보기" : `이전 기록 ${hidden}개 더 보기`}</AppText>
            <View style={{ transform: [{ rotate: all ? "180deg" : "0deg" }] }}><ChevronDown size={16} color={c.textSecondary} /></View>
          </Pressable>
        ) : null
      ) : null}
    </View>
  );
}

/** The month as weeks: on each day what went out (plain), came in (+, accent) and a mark for 옮김. */
function MonthGrid({ period, days, picked, onPick }: { period: Period; days: RecordDay[]; picked: Day | null; onPick: (d: Day) => void }) {
  const { c } = useTheme();
  const { weekStartsSunday } = usePrefs();
  const byDay = new Map(days.map((d) => [d.day, d]));
  const t = today();
  const amount = (text: string, color: "text" | "accent" | "textMuted") => (
    <AppText variant="small" weight={700} color={color} numberOfLines={1} adjustsFontSizeToFit minimumFontScale={0.7} style={[digits, { fontSize: 10, lineHeight: 13 }]}>{text}</AppText>
  );
  return (
    <View style={{ paddingVertical: 8, paddingHorizontal: 4, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
      <View style={{ flexDirection: "row", paddingBottom: 4 }}>
        {weekdayLabels(weekStartsSunday).map((w) => (
          <AppText key={w} variant="small" weight={700} color={w === "일" ? "sunday" : w === "토" ? "saturday" : "textMuted"} style={{ flex: 1, textAlign: "center" }}>{w}</AppText>
        ))}
      </View>
      {periodGrid(period.start, period.end, weekStartsSunday).map((row, i) => (
        <View key={i} style={{ flexDirection: "row" }}>
          {row.map((day, k) => {
            if (!day) return <View key={k} style={{ flex: 1 }} />;
            const d = byDay.get(day), p = parseDay(day), wd = weekday(day), on = day === picked;
            const first = day === period.start || p.d === 1; // the month's number where one begins
            const label = [`${p.m}월 ${p.d}일`, day === t ? "오늘" : null, d?.out ? `나간 돈 ${won(d.out)}` : null, d?.in ? `들어온 돈 ${won(d.in)}` : null, d?.moved ? `옮긴 돈 ${won(d.moved)}` : null, d ? null : "기록 없음"].filter(Boolean).join(", ");
            return (
              <Pressable key={k} onPress={() => onPick(day)} accessibilityRole="button" accessibilityLabel={label} accessibilityState={{ selected: on }}
                style={({ pressed }) => ({ flex: 1, minWidth: 0, height: 58, alignItems: "center", paddingTop: 3, borderRadius: tokens.radius.md, backgroundColor: on || pressed ? c.surfaceRow : "transparent" })}>
                <View style={{ height: 22, minWidth: 22, paddingHorizontal: 4, borderRadius: 11, alignItems: "center", justifyContent: "center", backgroundColor: on ? c.selectedBg : day === t ? c.surfaceStrong : "transparent" }}>
                  <AppText variant="small" weight={d || on ? 800 : 500} color={on ? "onSelected" : wd === 0 ? "sunday" : wd === 6 ? "saturday" : d ? "text" : "textMuted"}>{first ? `${p.m}/${p.d}` : String(p.d)}</AppText>
                </View>
                {d?.out ? amount(shortWon(d.out), "text") : null}
                {d?.in ? amount(`+${shortWon(d.in)}`, "accent") : null}
                {d && !d.out && !d.in && d.moved ? <View style={{ flexDirection: "row", alignItems: "center", gap: 1 }}><ArrowRight size={9} color={c.info} />{amount(shortWon(d.moved), "textMuted")}</View> : null}
              </Pressable>
            );
          })}
        </View>
      ))}
    </View>
  );
}

function DayCard({ d, accountName, onOpen, onAdd }: { d: RecordDay; accountName: (id: string | null) => string; onOpen: (l: RecordLine) => void; /** under the calendar: write one on this day */ onAdd?: (day: Day) => void }) {
  const { c } = useTheme();
  const { y, m, d: dd } = parseDay(d.day);
  const wd = new Date(y, m - 1, dd).getDay();
  const near = d.day === today() ? "오늘" : d.day === addDays(today(), -1) ? "어제" : null;
  return (
    <View style={{ borderRadius: tokens.radius.lg, backgroundColor: c.surface, overflow: "hidden" }}>
      <View style={{ flexDirection: "row", alignItems: "center", gap: 6, paddingHorizontal: 14, paddingVertical: 10, borderBottomWidth: 1, borderBottomColor: c.sectionLine }} accessibilityRole="header">
        <AppText variant="body" weight={800}>{`${m}월 ${dd}일`}</AppText>
        <AppText variant="body" weight={700} color={wd === 0 ? "sunday" : wd === 6 ? "saturday" : "textMuted"}>{WD[wd]}</AppText>
        {near ? <View style={{ paddingHorizontal: 7, paddingVertical: 1, borderRadius: 8, backgroundColor: c.surfaceStrong }}><AppText variant="small" weight={700}>{near}</AppText></View> : null}
        <View style={{ flex: 1 }} />
        {d.in ? <AppText variant="helper" weight={700} color="accent" style={digits}>{`+${won(d.in)}`}</AppText> : null}
        {d.out ? <AppText variant="helper" weight={700} color="textSecondary" style={digits}>{`-${won(d.out)}`}</AppText> : null}
      </View>
      {d.lines.map((l) => <Row key={l.key} l={l} accountName={accountName} onPress={() => onOpen(l)} />)}
      {onAdd ? (
        <Pressable onPress={() => onAdd(d.day)} accessibilityRole="button" accessibilityLabel={`${m}월 ${dd}일에 기록 추가`}
          style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 6, minHeight: 46, paddingHorizontal: 14, backgroundColor: pressed ? c.surfaceRow : "transparent", borderTopWidth: d.lines.length ? 1 : 0, borderTopColor: c.sectionLine })}>
          <Plus size={15} color={c.textSecondary} strokeWidth={2.4} />
          <AppText variant="helper" weight={700} color="textSecondary">{d.lines.length ? "이날 기록 추가" : "기록이 없어요. 눌러서 추가하기"}</AppText>
        </Pressable>
      ) : null}
    </View>
  );
}

function Row({ l, accountName, onPress }: { l: RecordLine; accountName: (id: string | null) => string; onPress: () => void }) {
  const { c } = useTheme();
  const { use24h } = usePrefs();
  const Icon = l.kind === "in" ? Plus : l.kind === "move" ? ArrowRight : CATEGORY_ICONS[categoryOf(l.category).id];
  const account = l.kind === "move" ? `${accountName(l.accountId)} → ${accountName(l.toAccountId)}` : accountName(l.accountId);
  const what = l.kind === "in" ? "수입" : l.kind === "move" ? "옮김" : categoryOf(l.category).label;
  return (
    <Pressable onPress={onPress} accessibilityRole="button" accessibilityLabel={`${l.title} ${l.kind === "in" ? "수입" : l.kind === "move" ? "옮김" : "지출"} ${won(l.amount)}, ${account}${l.plan ? ", 달력에서 체크" : ""}`}
      style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 12, minHeight: 56, paddingHorizontal: 14, paddingVertical: 8, backgroundColor: pressed ? c.surfaceRow : "transparent" })}>
      <View style={{ width: 34, height: 34, borderRadius: 17, alignItems: "center", justifyContent: "center", backgroundColor: c.surfaceStrong }}>
        <Icon size={17} color={l.kind === "in" ? c.accent : l.kind === "move" ? c.info : c.text} strokeWidth={2.2} />
      </View>
      <View style={{ flex: 1, minWidth: 0 }}>
        <AppText variant="body" weight={700} numberOfLines={1}>{l.title}</AppText>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 4 }}>
          {l.plan ? <CalendarDays size={11} color={c.textMuted} /> : null}
          <AppText variant="small" color="textMuted" numberOfLines={1} style={{ flex: 1 }}>{[l.time ? clock(l.time, use24h) : null, what, account].filter(Boolean).join(" · ")}</AppText>
        </View>
      </View>
      <AppText variant="body" weight={800} color={l.kind === "in" ? "accent" : l.kind === "move" ? "textSecondary" : "text"} style={digits}>{`${l.kind === "in" ? "+" : l.kind === "out" ? "-" : ""}${won(l.amount)}`}</AppText>
    </Pressable>
  );
}
