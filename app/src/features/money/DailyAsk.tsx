import { Pressable, View, type ViewStyle } from "react-native";
import { AppText } from "../../components";
import { getPrefs, setPref } from "../../data/prefs";
import { replanNotifications } from "../../data/notifications";
import { answerDailySpend, toggleEventDone, useDB } from "../../data/store";
import { addDays, parseDay, today } from "../../lib/dates";
import { baseDateOf, dailyAsks, mainAccount, won, type DailyAsk } from "../../lib/money";
import { tokens, useTheme } from "../../theme";
import { useMoneyPlans } from "./useMoneyPlans";

/** Answer one day of a daily fixed spending: written ones leave a record, calendar ones are checked on the calendar. */
export function answerAsk(a: DailyAsk, gone: boolean, mainId: string | null, accountIds: string[]) {
  const p = a.plan;
  if (!p.eventId) {
    const acc = p.accountId && accountIds.includes(p.accountId) ? p.accountId : mainId;
    answerDailySpend(p.id, a.date, gone, acc);
    return;
  }
  if (gone) {
    const own = p.dateIds?.[a.date];
    toggleEventDone(own ? { id: own, startDate: a.date } : { id: `${p.eventId}~${a.date}`, occurrence: a.date, startDate: a.date });
  } else {
    setPref("moneyCalSkip", [...getPrefs().moneyCalSkip.filter((k) => k.slice(k.lastIndexOf("|x:") + 3) >= addDays(today(), -100)), `${p.eventId}|x:${a.date}`]);
    replanNotifications();
  }
}

const dayName = (d: string) => {
  const t = today();
  if (d === t) return "오늘";
  if (d === addDays(t, -1)) return "어제";
  const { m, d: dd } = parseDay(d);
  return `${m}월 ${dd}일`;
};

/**
 * 매일 묻기 (user, 2026-12-14): the daily fixed spendings of the last week not answered yet, each with 나갔어요 /
 * 안 나갔어요. Nothing is shown when every one is answered.
 */
export function DailyAskCard({ style, max = 5 }: { style?: ViewStyle; max?: number }) {
  const { c } = useTheme();
  const accounts = useDB((d) => d.money_accounts);
  const { plans, payday } = useMoneyPlans();
  const asks = dailyAsks(plans, new Date(), baseDateOf(accounts), payday);
  if (!asks.length) return null;
  const main = mainAccount(accounts)?.id ?? null;
  const ids = accounts.map((a) => a.id);
  const btn = (label: string, on: () => void, primary: boolean, a11y: string) => (
    <Pressable onPress={on} accessibilityRole="button" accessibilityLabel={a11y}
      style={({ pressed }) => ({ height: 32, paddingHorizontal: 12, borderRadius: 16, justifyContent: "center", opacity: pressed ? 0.7 : 1, backgroundColor: primary ? c.accent : c.surfaceButton })}>
      <AppText variant="small" weight={700} raw={primary ? c.onAccent : undefined}>{label}</AppText>
    </Pressable>
  );
  return (
    <View style={[{ padding: 14, gap: 4, borderRadius: tokens.radius.lg, backgroundColor: c.surface }, style]} accessibilityLabel="매일 나가는 지출 확인">
      <AppText variant="body" weight={800}>매일 나가는 지출, 나갔나요?</AppText>
      <AppText variant="small" color="textMuted" style={{ marginBottom: 4 }}>답하면 나간 것은 그 계좌에서 빠지고, 안 나간 것은 이번 달 지출에서 빠져요</AppText>
      {asks.slice(0, max).map((a) => (
        <View key={`${a.plan.id}-${a.date}`} style={{ flexDirection: "row", alignItems: "center", gap: 8, paddingVertical: 6, borderTopWidth: 1, borderTopColor: c.divider }}>
          <View style={{ flex: 1 }}>
            <AppText variant="body" weight={700} numberOfLines={1}>{a.plan.title || "이름 없음"}</AppText>
            <AppText variant="small" color="textMuted">{`${dayName(a.date)} · ${won(a.plan.amount)}`}</AppText>
          </View>
          {btn("안 나갔어요", () => answerAsk(a, false, main, ids), false, `${a.plan.title} ${dayName(a.date)} 안 나갔어요`)}
          {btn("나갔어요", () => answerAsk(a, true, main, ids), true, `${a.plan.title} ${dayName(a.date)} 나갔어요`)}
        </View>
      ))}
      {asks.length > max ? <AppText variant="small" color="textMuted">{`외 ${asks.length - max}개는 자산 화면에서 확인할 수 있어요`}</AppText> : null}
    </View>
  );
}
