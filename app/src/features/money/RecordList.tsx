import { useState } from "react";
import { Pressable, View } from "react-native";
import { AppText, ArrowRight, CalendarDays, ChevronDown, Plus } from "../../components";
import { usePrefs } from "../../data/prefs";
import { addDays, parseDay, today } from "../../lib/dates";
import { clock } from "../../lib/events";
import { categoryOf, won } from "../../lib/money";
import { recordDays, type RecordDay, type RecordKind, type RecordLine } from "../../lib/moneyRecords";
import { tokens, useTheme } from "../../theme";
import { CATEGORY_ICONS, Chip, WD } from "./parts";

const DAYS_FIRST = 7; // days shown before 더 보기
const KINDS: [RecordKind, string][] = [["out", "지출"], ["in", "수입"], ["move", "옮김"]];
const digits = { fontVariant: ["tabular-nums" as const] };

/**
 * 기록 (redesign, user 2026-12-30): what went out and came in this month, 지출 / 수입 / 옮김 filters, then one card a day
 * with its date and total on top and its records under it, latest first (see lib/moneyRecords).
 */
export function RecordList({ lines, accountName, onOpen }: { lines: RecordLine[]; accountName: (id: string | null) => string; onOpen: (l: RecordLine) => void }) {
  const { c } = useTheme();
  const [kind, setKind] = useState<RecordKind | null>(null);
  const [all, setAll] = useState(false);
  if (!lines.length) return <AppText variant="body" color="textMuted">아직 이번 달 기록이 없어요. 지출을 동그라미로 표시하거나 달력에서 체크해도 여기에 남아요.</AppText>;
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
  return (
    <View style={{ gap: 10 }}>
      <View style={{ flexDirection: "row", gap: 12, padding: 14, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
        {sum("이번 달 나간 돈", won(total("out")), "text")}
        <View style={{ width: 1, backgroundColor: c.sectionLine }} />
        {sum("이번 달 들어온 돈", won(total("in")), total("in") ? "accent" : "text")}
      </View>
      {kinds.length > 1 ? (
        <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
          <Chip label={`전체 ${lines.length}`} on={!picked} onPress={() => setKind(null)} />
          {kinds.map(([k, label]) => <Chip key={k} label={`${label} ${count(k)}`} on={picked === k} onPress={() => setKind(k)} />)}
        </View>
      ) : null}
      {shown.map((d) => <DayCard key={d.day} d={d} accountName={accountName} onOpen={onOpen} />)}
      {hidden || all ? (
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

function DayCard({ d, accountName, onOpen }: { d: RecordDay; accountName: (id: string | null) => string; onOpen: (l: RecordLine) => void }) {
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
