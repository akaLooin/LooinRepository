import { Pressable, View, type ViewStyle } from "react-native";
import { AppText } from "../../components";
import { getPrefs, setPref } from "../../data/prefs";
import { replanNotifications } from "../../data/notifications";
import { answerDailySpend, toggleEventDone, toggleMoneyPlanDone, unanswerDailySpend, useDB } from "../../data/store";
import { addDays, parseDay, today } from "../../lib/dates";
import { baseDateOf, dailyAsks, dailyToday, mainAccount, periodOf, won, type DailyAsk, type DailyToday } from "../../lib/money";
import { tokens, useTheme } from "../../theme";
import { useMoneyPlans } from "./useMoneyPlans";

const checkOnCalendar = ({ plan: p, date }: DailyAsk) => {
  const own = p.dateIds?.[date];
  toggleEventDone(own ? { id: own, startDate: date } : { id: `${p.eventId}~${date}`, occurrence: date, startDate: date });
};

/** Take today's answer back (or the mark on the whole month), so it is asked again. */
export function takeBack(a: DailyToday, month: string) {
  const p = a.plan;
  if (a.state === "month") {
    if (p.eventId) setPref("moneyCalDone", getPrefs().moneyCalDone.filter((k) => k !== `${p.eventId}|${month}`));
    else toggleMoneyPlanDone(p.id, month);
  } else if (!p.eventId) unanswerDailySpend(p.id, a.date);
  else if (a.state === "gone") checkOnCalendar(a);
  else setPref("moneyCalSkip", getPrefs().moneyCalSkip.filter((k) => k !== `${p.eventId}|x:${a.date}`));
  replanNotifications();
}

/** Answer one day of a daily fixed spending: written ones leave a record, calendar ones are checked on the calendar. */
export function answerAsk(a: DailyAsk, gone: boolean, mainId: string | null, accountIds: string[]) {
  const p = a.plan;
  if (!p.eventId) {
    const acc = p.accountId && accountIds.includes(p.accountId) ? p.accountId : mainId;
    answerDailySpend(p.id, a.date, gone, acc);
    return;
  }
  if (gone) checkOnCalendar(a);
  else {
    setPref("moneyCalSkip", [...getPrefs().moneyCalSkip.filter((k) => k.slice(k.lastIndexOf("|x:") + 3) >= addDays(today(), -100)), `${p.eventId}|x:${a.date}`]);
    replanNotifications();
  }
}

/** "나갔어요", or "옮겼어요" for an 이체 between accounts. */
const verb = (a: { plan: DailyAsk["plan"] }) => (a.plan.direction === "move" ? "옮겼어요" : "나갔어요");
/** marked for the whole period (a one-time spending has only today, so that reads as today's answer) */
const wholeMonth = (x: DailyToday) => x.state === "month" && x.plan.repeat !== "once";

const dayName = (d: string) => {
  const t = today();
  if (d === t) return "오늘";
  if (d === addDays(t, -1)) return "어제";
  const { m, d: dd } = parseDay(d);
  return `${m}월 ${dd}일`;
};

/**
 * 매일 묻기 (user, 2026-12-14): the daily fixed spendings of the last week not answered yet, each with 나갔어요 /
 * 안 나갔어요. Today's stay on the card after they are answered, with 바꾸기 (user, 2026-12-23: the card seemed to be
 * gone). Nothing is shown only when no daily spending falls on today and none is left to answer.
 */
export function DailyAskCard({ style, max = 5 }: { style?: ViewStyle; max?: number }) {
  const { c } = useTheme();
  const accounts = useDB((d) => d.money_accounts);
  const { plans, payday } = useMoneyPlans();
  const asks = dailyAsks(plans, new Date(), baseDateOf(accounts), payday);
  const settled = dailyToday(plans, new Date(), payday).filter((x) => x.state !== "ask");
  if (!asks.length && !settled.length) return null;
  const month = periodOf(new Date(), payday).key;
  const main = mainAccount(accounts)?.id ?? null;
  const ids = accounts.map((a) => a.id);
  // which account it leaves, so a wrong one is seen before answering (user, 2026-12-24)
  const from = (p: DailyAsk["plan"]) => { const a = accounts.find((x) => x.id === p.accountId) ?? mainAccount(accounts); return a ? ` · ${a.name || "이름 없음"}` : ""; };
  const btn = (label: string, on: () => void, primary: boolean, a11y: string) => (
    <Pressable onPress={on} accessibilityRole="button" accessibilityLabel={a11y}
      style={({ pressed }) => ({ height: 32, paddingHorizontal: 12, borderRadius: 16, justifyContent: "center", opacity: pressed ? 0.7 : 1, backgroundColor: primary ? c.accent : c.surfaceButton })}>
      <AppText variant="small" weight={700} raw={primary ? c.onAccent : undefined}>{label}</AppText>
    </Pressable>
  );
  return (
    <View style={[{ padding: 14, gap: 4, borderRadius: tokens.radius.lg, backgroundColor: c.surface }, style]} accessibilityLabel="매일 나가는 지출 확인">
      <AppText variant="body" weight={800}>{asks.length ? "매일 나가는 지출, 나갔나요?" : "매일 나가는 지출"}</AppText>
      <AppText variant="small" color="textMuted" style={{ marginBottom: 4 }}>
        {asks.length ? "답하면 나간 것은 그 계좌에서 빠지고, 안 나간 것은 이번 달 지출에서 빠져요" : settled.some(wholeMonth) ? "이번 달치를 한 번에 표시한 지출은 매일 묻지 않아요" : "오늘은 모두 확인했어요. 내일 다시 물어볼게요"}
      </AppText>
      {asks.slice(0, max).map((a) => (
        <View key={`${a.plan.id}-${a.date}`} style={{ flexDirection: "row", alignItems: "center", gap: 8, paddingVertical: 6, borderTopWidth: 1, borderTopColor: c.divider }}>
          <View style={{ flex: 1 }}>
            <AppText variant="body" weight={700} numberOfLines={1}>{a.plan.title || "이름 없음"}</AppText>
            <AppText variant="small" color="textMuted">{`${dayName(a.date)} · ${won(a.plan.amount)}${from(a.plan)}`}</AppText>
          </View>
          {btn(`안 ${verb(a)}`, () => answerAsk(a, false, main, ids), false, `${a.plan.title} ${dayName(a.date)} 안 ${verb(a)}`)}
          {btn(verb(a), () => answerAsk(a, true, main, ids), true, `${a.plan.title} ${dayName(a.date)} ${verb(a)}`)}
        </View>
      ))}
      {asks.length > max ? <AppText variant="small" color="textMuted">{`외 ${asks.length - max}개는 자산 화면에서 확인할 수 있어요`}</AppText> : null}
      {settled.map((x) => (
        <View key={`${x.plan.id}-today`} style={{ flexDirection: "row", alignItems: "center", gap: 8, paddingVertical: 6, borderTopWidth: 1, borderTopColor: c.divider }}>
          <View style={{ flex: 1 }}>
            <AppText variant="body" weight={700} color="textSecondary" numberOfLines={1}>{x.plan.title || "이름 없음"}</AppText>
            <AppText variant="small" color="textMuted">{`${wholeMonth(x) ? "이번 달치 모두 나감" : x.state === "notGone" ? `오늘 안 ${verb(x)}` : `오늘 ${verb(x)}`} · ${won(x.plan.amount)}${from(x.plan)}`}</AppText>
          </View>
          {btn(wholeMonth(x) ? "매일 묻기" : "바꾸기", () => takeBack(x, month), false, `${x.plan.title} ${wholeMonth(x) ? "매일 묻기" : "오늘 답 바꾸기"}`)}
        </View>
      ))}
    </View>
  );
}
