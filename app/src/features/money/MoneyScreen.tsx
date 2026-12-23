import { useState } from "react";
import { Pressable, ScrollView, TextInput, View } from "react-native";
import {
  AppText, ArrowRight, ArrowUpDown, BottomSheet, Bus, CalendarDays, Button, Calendar, Check, ChevronDown, ChevronLeft, ChevronRight, ChevronUp, ConfirmDialog, Minus, CreditCard, Ellipsis, Gift, House, Lock, PiggyBank, Plus,
  ScreenHeader, Shield, ShoppingBag, Smartphone, Toggle, Tv, useToast, Utensils, X,
  TypingInput,
} from "../../components";
import { getPrefs, setPref, usePrefs } from "../../data/prefs";
import { useMoneyPlans } from "./useMoneyPlans";
import { answerAsk, DailyAskCard, takeBack } from "./DailyAsk";
import { replanNotifications } from "../../data/notifications";
import { deleteMoneyAccount, deleteMoneyPlan, deleteMoneyRecord, moveMoneyAccount, saveMoneyAccount, saveMoneyPlan, saveMoneyRecord, toggleEventDone, toggleMoneyPlanDone, useDB } from "../../data/store";
import type { MoneyAccount, MoneyPlan, MoneyRecord, MoneyRepeat } from "../../data/types";
import { parseDay, today } from "../../lib/dates";
import { accountBalance, categoryOf, commaDigits, dailyIds, dailyToday, freeSign, inFreeMoney, type BudgetState, mainAccount, MONEY_ASK_AT, MONEY_CATEGORIES, parseWon, periodLabel, planMonths, repeatLabel, summarize, won, type PlanMonth } from "../../lib/money";
import { goBack } from "../../lib/nav";
import { fontFamily, tokens, useInsets, useTheme } from "../../theme";

/**
 * 자산 (메인 앱, user 2026-12-12; only the owner sees it, never shared). The money there is now (accounts, entered by
 * hand), what goes out this month (repeats of every kind, user 12-12: daily, every few weeks, yearly...), and from
 * them how much is free to spend this month, and per day for the days left. A page (/money) and the panel that comes
 * in from the right on 홈/달력.
 */
type Sheet = { kind: "account"; item?: MoneyAccount; balance?: number } | { kind: "plan"; item?: MoneyPlan } | { kind: "payday" } | { kind: "calendar" } | { kind: "calPlan"; item: MoneyPlan }
  | { kind: "record"; item?: MoneyRecord; start?: MoneyRecord["kind"] } | { kind: "budget" } | null;

const CATEGORY_ICONS: Record<string, typeof House> = {
  home: House, phone: Smartphone, sub: Tv, insure: Shield, loan: CreditCard, move: Bus, food: Utensils, life: ShoppingBag, gift: Gift, etc: Ellipsis,
};
const WD = "일월화수목금토";

const byOrder = <T extends { sortOrder: number }>(xs: T[]) => [...xs].sort((a, b) => a.sortOrder - b.sortOrder);
const accountsOf = (d: { money_accounts: MoneyAccount[] }) => d.money_accounts;

export function MoneyScreen() {
  const insets = useInsets();
  const { c } = useTheme();
  return (
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: insets.top }}>
      <ScreenHeader title="자산" onBack={() => goBack("/")} />
      <MoneyBody />
    </View>
  );
}

/** The panel's header: the title and ✕ (the page has the usual back header). */
export function MoneyPanelHeader({ onClose }: { onClose: () => void }) {
  const { c } = useTheme();
  return (
    <View style={{ height: tokens.layout.headerHeight + 4, flexDirection: "row", alignItems: "center", paddingHorizontal: tokens.layout.gutter }}>
      <AppText variant="screenTitle" accessibilityRole="header" style={{ flex: 1 }}>자산</AppText>
      <Pressable onPress={onClose} hitSlop={10} accessibilityRole="button" accessibilityLabel="자산 닫기"
        style={{ width: 36, height: 36, borderRadius: 18, backgroundColor: c.surface, alignItems: "center", justifyContent: "center" }}>
        <X size={20} color={c.text} />
      </Pressable>
    </View>
  );
}

export function MoneyBody() {
  const { c } = useTheme();
  const insets = useInsets();
  const accounts = byOrder(useDB(accountsOf));
  const { plans: allPlans, calendar, paydays, payday: paydayRule, fromCalendar, records, deductions, missingAccounts } = useMoneyPlans();
  const [ordering, setOrdering] = useState(false);
  const balanceOf = (a: MoneyAccount) => accountBalance(a, records, deductions);
  const main = mainAccount(accounts);
  const [sheet, setSheet] = useState<Sheet>(null);
  const [toast, notice] = useToast();
  const prefs = usePrefs();
  const payday = prefs.moneyPayday;
  const [status, setStatus] = useState<"all" | "left" | "gone">("all");
  const [cat, setCat] = useState<string | null>(null);
  const now = new Date();
  const s = summarize(accounts, allPlans, now, paydayRule, records, deductions);
  const month = s.period.key;
  const daily = dailyIds(allPlans, now);
  // 이번 달 지출: spendings and 이체 between accounts (user, 2026-12-21)
  const months = planMonths(allPlans.filter((p) => p.direction === "out" || p.direction === "move"), now, s.baseDate, paydayRule);
  const pd = s.period.startDate.getDate();
  const basis = fromCalendar ? " (캘린더의 월급날 기준)" : payday === 1 ? " (1일 기준)" : ` (월급날 ${payday}일 기준)`;
  const usedCats = MONEY_CATEGORIES.filter((k) => months.some((pm) => pm.plan.category === k.id));
  const isGone = (pm: PlanMonth) => pm.left.length === 0;
  const shownPlans = months.filter((pm) => (status === "all" || (status === "left") !== isGone(pm)) && (!cat || pm.plan.category === cat));
  const G = tokens.layout.gutter;
  const accName = (id: string | null | undefined) => accounts.find((a) => a.id === id)?.name ?? "계좌 없음";
  // 기록 of this period: written ones, and the calendar spendings checked off (from the calendar)
  const periodRecords = records.filter((r) => r.day >= s.period.start && r.day <= s.period.end);
  const calChecked = allPlans.filter((p) => p.eventId).flatMap((p) => (p.doneDates ?? []).filter((d) => d >= s.period.start && d <= s.period.end).map((d) => ({ p, d })));
  type Line = { key: string; day: string; kind: MoneyRecord["kind"]; title: string; amount: number; account: string; onPress: () => void; fromCalendar?: boolean };
  const lines: Line[] = [
    ...periodRecords.map((r) => ({ key: r.id, day: r.day, kind: r.kind, title: r.title || (r.kind === "move" ? "옮김" : r.kind === "in" ? "수입" : "지출"), amount: r.amount,
      account: r.kind === "move" ? `${accName(r.accountId)} → ${accName(r.toAccountId)}` : accName(r.accountId), onPress: () => setSheet({ kind: "record", item: r }) })),
    ...calChecked.map(({ p, d }) => ({ key: `${p.id}|${d}`, day: d, kind: "out" as const, title: p.title, amount: p.amount, account: accName(p.accountId), onPress: () => setSheet({ kind: "calPlan", item: p }), fromCalendar: true })),
  ].sort((a, b) => b.day.localeCompare(a.day) || a.key.localeCompare(b.key));
  const recOut = lines.filter((l) => l.kind === "out").reduce((n, l) => n + l.amount, 0);
  const recIn = lines.filter((l) => l.kind === "in").reduce((n, l) => n + l.amount, 0);
  /**
   * The circle: a written spending leaves a 지출 record from its account (or the 주 계좌); a 지출 캘린더 one checks off
   * its times up to today on the calendar too (하이브리드 모드, user 2026-12-12), or takes the checks off again.
   */
  const toggleDone = (pm: PlanMonth) => {
    const p = pm.plan;
    if (!p.eventId && p.repeat !== "once" && daily.has(p.id) && !p.doneMonths.includes(month)) {
      // a daily one: the circle answers its days up to today, not the whole month (that ended the daily question
      // until the next payday; user, 2026-12-23). Pressed again, today's answer is taken back.
      const due = pm.left.filter((d) => d && d <= today());
      const answered = dailyToday(allPlans, now, paydayRule).find((x) => x.plan.id === p.id && (x.state === "gone" || x.state === "notGone"));
      if (due.length) due.forEach((date) => answerAsk({ plan: p, date }, true, main?.id ?? null, accounts.map((a) => a.id)));
      else if (answered) takeBack(answered, month);
      else notice("다가올 지출은 그날이 되면 체크할 수 있어요");
      return;
    }
    if (!p.eventId) {
      const acc = p.accountId && accounts.some((a) => a.id === p.accountId) ? p.accountId : main?.id ?? null;
      return toggleMoneyPlanDone(p.id, month, { amount: pm.amountLeft, accountId: acc, toAccountId: p.toAccountId ?? null });
    }
    if (p.doneMonths.includes(month)) { // a mark kept on this phone by the earlier version
      const k = `${p.eventId}|${month}`;
      return setPref("moneyCalDone", getPrefs().moneyCalDone.filter((x) => x !== k));
    }
    const t = today();
    const one = (d: string) => { const own = p.dateIds?.[d]; toggleEventDone(own ? { id: own, startDate: d } : { id: `${p.eventId}~${d}`, occurrence: d, startDate: d }); };
    const due = pm.left.filter((d) => d && d <= t);
    const checked = pm.days.filter((d) => d && p.doneDates?.includes(d));
    if (due.length) due.forEach(one);
    else if (checked.length) checked.forEach(one);
    else notice("다가올 지출은 그날이 되면 체크할 수 있어요");
  };
  const base = s.baseDate ? `${s.baseDate.getMonth() + 1}월 ${s.baseDate.getDate()}일` : null;
  // the line under a plan's name: where an 이체 goes, and whether it touches the free money
  const planNote = (p: MoneyPlan) => {
    if (p.direction === "move") {
      const sign = freeSign(p, accounts);
      return `${accName(p.accountId ?? main?.id)} → ${accName(p.toAccountId)} · ${sign < 0 ? "여유 자금에서 빠짐" : sign > 0 ? "여유 자금에 더함" : "여유 자금 그대로"} · `;
    }
    return inFreeMoney(p, accounts) ? "" : "여유 자금 제외 · ";
  };

  const section = (title: string, sub: string | null, add: { label: string; short: string; onPress: () => void }, extra?: { label: string; short: string; onPress: () => void }) => (
    <View style={{ flexDirection: "row", alignItems: "flex-end", gap: 8, marginTop: 18, marginBottom: 8 }}>
      <View style={{ flex: 1 }}>
        <AppText variant="bodyLg" weight={800}>{title}</AppText>
        {sub ? <AppText variant="small" color="textMuted">{sub}</AppText> : null}
      </View>
      {extra ? (
        <Pressable onPress={extra.onPress} accessibilityRole="button" accessibilityLabel={extra.label} style={{ height: 32, paddingHorizontal: 10, borderRadius: 16, justifyContent: "center" }}>
          <AppText variant="small" weight={700} color="textSecondary">{extra.short}</AppText>
        </Pressable>
      ) : null}
      <Pressable onPress={add.onPress} accessibilityRole="button" accessibilityLabel={add.label}
        style={{ flexDirection: "row", alignItems: "center", gap: 4, height: 32, paddingHorizontal: 10, borderRadius: 16, backgroundColor: c.surface }}>
        <Plus size={14} color={c.text} strokeWidth={2.6} />
        <AppText variant="small" weight={700}>{add.short}</AppText>
      </Pressable>
    </View>
  );

  return (
    <>
      <ScrollView contentContainerStyle={{ paddingHorizontal: G, paddingBottom: insets.bottom + 40 }}>
        {/* this month's free money, the answer the page is for */}
        <View style={{ padding: 18, gap: 6, borderRadius: tokens.radius.lg, backgroundColor: s.free >= 0 ? c.accent : c.danger }} accessibilityLabel={`이번 달 여유 자금 ${won(s.free)}`}>
          <AppText variant="helper" weight={700} raw={c.onAccent}>{!fromCalendar && payday === 1 ? `${now.getMonth() + 1}월에 자유롭게 쓸 수 있는 돈` : "이번 달(월급날부터) 자유롭게 쓸 수 있는 돈"}</AppText>
          <AppText raw={c.onAccent} style={{ fontFamily: fontFamily(800), fontSize: 34, lineHeight: 42 }}>{won(s.free)}</AppText>
          <AppText variant="helper" weight={600} raw={c.onAccent}>
            {s.free > 0 ? `남은 ${s.daysLeft}일 동안 하루 약 ${won(s.perDay)}` : s.free < 0 ? "나갈 돈이 쓸 수 있는 돈보다 많아요" : accounts.length ? "이번 달은 여유가 없어요" : "아래에 자산을 먼저 적어 주세요"}
          </AppText>
        </View>
        {/* 예산 (user, 2026-12-21): what each budget has left this month, right under the free money */}
        <BudgetCard budgets={s.budgets} onEdit={() => setSheet({ kind: "budget" })} />
        <DailyAskCard style={{ marginTop: 10 }} max={20} />
        {paydays.clashes.length ? (
          // two paydays in one month on the 지출 캘린더: warned, and the payday picked by hand is used meanwhile
          <View style={{ marginTop: 10, padding: 12, borderRadius: tokens.radius.md, borderWidth: 1, borderColor: c.danger }} accessibilityRole="alert">
            <AppText variant="small" weight={800} color="danger">
              {`캘린더에 월급날이 한 달에 두 번 이상 있어요: ${paydays.clashes.map((m) => `${Number(m.slice(5))}월 (${paydays.dates.filter((d) => d.startsWith(m)).map((d) => `${Number(d.slice(8))}일`).join(", ")})`).join(" · ")}`}
            </AppText>
            <AppText variant="small" color="textSecondary" style={{ marginTop: 2 }}>
              {`'월급날' 라벨이 붙은 일정을 한 달에 하나만 남겨 주세요. 그때까지는 직접 정한 월급날(${payday === 1 ? "1일" : `${payday}일`})로 계산해요.`}
            </AppText>
          </View>
        ) : null}
        <View style={{ marginTop: 10, padding: 14, gap: 6, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
          {/* where 이번 달 starts: the calendar month, or from payday (user, 2026-12-12) */}
          <Pressable onPress={() => setSheet({ kind: "payday" })} accessibilityRole="button" accessibilityLabel={`한 달 기준 ${fromCalendar ? `캘린더 월급날 ${pd}일` : payday === 1 ? "매달 1일" : `월급날 ${payday}일`}, 바꾸기`}
            style={{ flexDirection: "row", alignItems: "center", gap: 6, paddingBottom: 6, marginBottom: 2, borderBottomWidth: 1, borderBottomColor: c.divider }}>
            <AppText variant="small" color="textMuted" style={{ flex: 1 }}>{`${periodLabel(s.period)}${basis}`}</AppText>
            <AppText variant="small" weight={700} color="textSecondary">{!fromCalendar && payday === 1 ? "월급날 정하기" : "바꾸기"}</AppText>
            <ChevronRight size={14} color={c.textSecondary} />
          </Pressable>
          <Line label="쓸 수 있는 자산" value={won(s.spendable)} />
          {s.leftIn ? <Line label="이번 달 들어올 돈" value={`+ ${won(s.leftIn)}`} /> : null}
          <Line label="이번 달 남은 지출" value={`- ${won(s.leftOut)}`} />
          {s.budgets.length ? <Line label="예산으로 떼어 둔 돈" value={`- ${won(s.budgetLeft)}`} /> : null}
          <View style={{ height: 1, backgroundColor: c.divider, marginVertical: 2 }} />
          <Line label="여유 자금" value={won(s.free)} strong />
        </View>

        {/* 빠른 기록 (user, 2026-12-14): 지출 · 수입 · 옮김 right above the accounts */}
        <View style={{ flexDirection: "row", gap: 8, marginTop: 12 }}>
          {([["out", "지출", Minus, c.danger], ["in", "수입", Plus, c.accent], ["move", "옮김", ArrowUpDown, c.info]] as const).map(([k, label, I, tint]) => (
            <Pressable key={k} onPress={() => setSheet({ kind: "record", start: k })} accessibilityRole="button" accessibilityLabel={`${label} 기록하기`}
              style={({ pressed }) => ({ flex: 1, height: 46, flexDirection: "row", alignItems: "center", justifyContent: "center", gap: 6, borderRadius: tokens.radius.md, backgroundColor: pressed ? c.surfaceButton : c.surface })}>
              <I size={18} color={tint} strokeWidth={2.6} />
              <AppText variant="body" weight={700}>{label}</AppText>
            </Pressable>
          ))}
        </View>

        {section("자산", base ? `전체 ${won(s.total)}` : "통장, 현금, 적금 같은 지금 있는 돈", { label: "자산 추가", short: "자산", onPress: () => setSheet({ kind: "account" }) },
          accounts.length > 1 ? { label: ordering ? "순서 바꾸기 끝내기" : "계좌 순서 바꾸기", short: ordering ? "완료" : "순서", onPress: () => setOrdering(!ordering) } : undefined)}
        {accounts.length === 0 ? <AppText variant="body" color="textMuted">아직 없어요. 통장 잔액부터 적어 보세요.</AppText> : null}
        {accounts.map((a, i) => {
          const bal = balanceOf(a);
          return (
            <View key={a.id} style={{ flexDirection: "row", alignItems: "center", gap: 8, marginBottom: 8 }}>
              <Pressable onPress={() => (ordering ? null : setSheet({ kind: "account", item: a, balance: bal }))} accessibilityRole="button" accessibilityLabel={`${a.name}${a.id === main?.id ? " (주 계좌)" : ""} ${won(bal)}, 고치기`}
                style={({ pressed }) => ({ flex: 1, flexDirection: "row", alignItems: "center", gap: 10, minHeight: 56, paddingHorizontal: 14, borderRadius: tokens.radius.md, backgroundColor: pressed && !ordering ? c.surfaceRow : c.surface })}>
                <View style={{ flex: 1 }}>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
                    <AppText variant="body" weight={700} numberOfLines={1} style={{ flexShrink: 1 }}>{a.name || "이름 없음"}</AppText>
                    {a.id === main?.id ? (
                      <View style={{ paddingHorizontal: 6, paddingVertical: 1, borderRadius: 6, backgroundColor: c.accent }}><AppText variant="small" weight={800} raw={c.onAccent}>주 계좌</AppText></View>
                    ) : null}
                  </View>
                  {!a.spendable ? <AppText variant="small" color="textMuted">여유 자금에 넣지 않아요</AppText> : null}
                </View>
                <AppText variant="body" weight={800} color={a.spendable ? "text" : "textMuted"}>{won(bal)}</AppText>
              </Pressable>
              {ordering ? (
                <View style={{ gap: 4 }}>
                  <Pressable onPress={() => moveMoneyAccount(a.id, -1)} disabled={i === 0} hitSlop={4} accessibilityRole="button" accessibilityLabel={`${a.name} 위로`}
                    style={{ width: 34, height: 26, borderRadius: 8, alignItems: "center", justifyContent: "center", backgroundColor: c.surface, opacity: i === 0 ? 0.35 : 1 }}><ChevronUp size={18} color={c.text} /></Pressable>
                  <Pressable onPress={() => moveMoneyAccount(a.id, 1)} disabled={i === accounts.length - 1} hitSlop={4} accessibilityRole="button" accessibilityLabel={`${a.name} 아래로`}
                    style={{ width: 34, height: 26, borderRadius: 8, alignItems: "center", justifyContent: "center", backgroundColor: c.surface, opacity: i === accounts.length - 1 ? 0.35 : 1 }}><ChevronDown size={18} color={c.text} /></Pressable>
                </View>
              ) : null}
            </View>
          );
        })}

        {section("이번 달 지출", `이번 달에 나갈 돈 모두 ${won(s.monthOut)} · 계좌 간 이체도 넣을 수 있어요`, { label: "지출 추가", short: "지출", onPress: () => setSheet({ kind: "plan" }) })}
        {/* 지출 캘린더: a Google calendar whose "<제목>: <금액>" events count as spendings (user, 2026-12-12) */}
        <Pressable onPress={() => setSheet({ kind: "calendar" })} accessibilityRole="button" accessibilityLabel="지출 캘린더 연동"
          style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 44, paddingHorizontal: 12, marginBottom: 10, borderRadius: tokens.radius.md, borderWidth: 1, borderColor: c.divider, backgroundColor: pressed ? c.surfaceRow : "transparent" })}>
          <CalendarDays size={16} color={c.textSecondary} />
          <AppText variant="small" color="textSecondary" style={{ flex: 1 }} numberOfLines={1}>
            {prefs.moneyCalendarId ? `구글 캘린더 '${prefs.googleAllCalendars.find((k) => k.id === prefs.moneyCalendarId)?.summary ?? "?"}'에서 ${calendar.plans.length}개 읽음${calendar.skipped.length ? ` · ${calendar.skipped.length}개는 못 읽음` : ""}` : "구글 캘린더에서 지출 읽어 오기"}
          </AppText>
          <ChevronRight size={14} color={c.textSecondary} />
        </Pressable>
        {months.length === 0 ? <AppText variant="body" color="textMuted">월세, 통신비, 구독료처럼 반복해서 나가는 돈과 이번 달에 쓸 예정인 돈을 적어 보세요.</AppText> : null}
        {months.length ? (
          <>
            {/* 남은 것 / 나간 것 / 전체, and by date or by category (user, 2026-12-12: the long list was hard to read) */}
            <View style={{ flexDirection: "row", alignItems: "center", gap: 6, marginBottom: 8 }}>
              {([["all", `전체 ${months.length}`], ["left", `남은 것 ${months.filter((x) => !isGone(x)).length}`], ["gone", `나간 것 ${months.filter(isGone).length}`]] as const).map(([v, label]) => (
                <Chip key={v} label={label} on={status === v} onPress={() => setStatus(v)} />
              ))}
              <View style={{ flex: 1 }} />
              <Pressable onPress={() => setPref("moneyView", prefs.moneyView === "date" ? "category" : "date")} hitSlop={6} accessibilityRole="button"
                accessibilityLabel={`보기: ${prefs.moneyView === "date" ? "날짜순" : "분류별"}, 바꾸기`} style={{ flexDirection: "row", alignItems: "center", gap: 4, height: 32 }}>
                <ArrowUpDown size={14} color={c.textSecondary} />
                <AppText variant="small" weight={700} color="textSecondary">{prefs.moneyView === "date" ? "날짜순" : "분류별"}</AppText>
              </Pressable>
            </View>
            {usedCats.length > 1 ? (
              <ScrollView horizontal showsHorizontalScrollIndicator={false} style={{ marginBottom: 10, marginHorizontal: -G }} contentContainerStyle={{ gap: 6, paddingHorizontal: G }}>
                <Chip label="모든 분류" on={!cat} onPress={() => setCat(null)} small />
                {usedCats.map((k) => <Chip key={k.id} label={k.label} on={cat === k.id} onPress={() => setCat(cat === k.id ? null : k.id)} small icon={CATEGORY_ICONS[k.id]} />)}
              </ScrollView>
            ) : null}
            {shownPlans.length === 0 ? <AppText variant="body" color="textMuted" style={{ paddingVertical: 8 }}>해당하는 지출이 없어요</AppText> : null}
            {prefs.moneyView === "category"
              ? MONEY_CATEGORIES.map((k) => {
                  const xs = shownPlans.filter((pm) => categoryOf(pm.plan.category).id === k.id);
                  if (!xs.length) return null;
                  const Icon = CATEGORY_ICONS[k.id];
                  const left = xs.reduce((n, x) => n + x.amountLeft, 0), all = xs.reduce((n, x) => n + x.amountMonth, 0);
                  return (
                    <View key={k.id} style={{ marginBottom: 6 }}>
                      <View style={{ flexDirection: "row", alignItems: "center", gap: 8, paddingVertical: 6 }}>
                        <Icon size={15} color={c.textSecondary} />
                        <AppText variant="helper" weight={800} style={{ flex: 1 }}>{`${k.label} · ${xs.length}`}</AppText>
                        <AppText variant="small" color="textMuted">{left === all ? won(all) : `${won(left)} 남음 / ${won(all)}`}</AppText>
                      </View>
                      {xs.map((pm) => <PlanRow key={pm.plan.id} pm={pm} month={month} note={planNote(pm.plan)} onToggle={() => toggleDone(pm)} onEdit={() => setSheet(pm.plan.eventId ? { kind: "calPlan", item: pm.plan } : { kind: "plan", item: pm.plan })} />)}
                    </View>
                  );
                })
              : shownPlans.map((pm, i) => (
                  <View key={pm.plan.id}>
                    {status === "all" && isGone(pm) && (i === 0 || !isGone(shownPlans[i - 1]))
                      ? <AppText variant="helper" weight={800} color="textMuted" style={{ marginTop: 8, marginBottom: 6 }}>이미 나간 지출</AppText> : null}
                    <PlanRow pm={pm} month={month} showCategory note={planNote(pm.plan)} onToggle={() => toggleDone(pm)} onEdit={() => setSheet(pm.plan.eventId ? { kind: "calPlan", item: pm.plan } : { kind: "plan", item: pm.plan })} />
                  </View>
                ))}
          </>
        ) : null}
        {/* 기록: 지출 / 수입 / 옮김 (user, 2026-12-12) */}
        {section("기록", lines.length ? `이번 달 지출 ${won(recOut)} · 수입 ${won(recIn)}` : "쓴 돈, 들어온 돈, 계좌끼리 옮긴 돈", { label: "기록 추가", short: "기록", onPress: () => setSheet({ kind: "record" }) })}
        {lines.length === 0 ? <AppText variant="body" color="textMuted">아직 이번 달 기록이 없어요. 지출을 동그라미로 표시하거나 달력에서 체크해도 여기에 남아요.</AppText> : null}
        {lines.map((l, i) => {
          const head = i === 0 || lines[i - 1].day !== l.day;
          const d = parseDay(l.day);
          const KindIcon = l.kind === "in" ? Plus : l.kind === "move" ? ArrowRight : Minus;
          return (
            <View key={l.key}>
              {head ? <AppText variant="small" weight={700} color="textMuted" style={{ marginTop: i ? 10 : 0, marginBottom: 4 }}>{`${d.m}월 ${d.d}일 (${WD[new Date(d.y, d.m - 1, d.d).getDay()]})`}</AppText> : null}
              <Pressable onPress={l.onPress} accessibilityRole="button" accessibilityLabel={`${l.title} ${l.kind === "in" ? "수입" : l.kind === "move" ? "옮김" : "지출"} ${won(l.amount)}, ${l.account}`}
                style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 50, paddingHorizontal: 12, marginBottom: 6, borderRadius: tokens.radius.md, backgroundColor: pressed ? c.surfaceRow : c.surface })}>
                <View style={{ width: 26, height: 26, borderRadius: 13, alignItems: "center", justifyContent: "center", backgroundColor: c.surfaceStrong }}><KindIcon size={14} color={c.text} strokeWidth={2.6} /></View>
                <View style={{ flex: 1 }}>
                  <AppText variant="body" weight={700} numberOfLines={1}>{l.title}</AppText>
                  <View style={{ flexDirection: "row", alignItems: "center", gap: 4 }}>
                    {l.fromCalendar ? <CalendarDays size={11} color={c.textMuted} /> : null}
                    <AppText variant="small" color="textMuted" numberOfLines={1} style={{ flex: 1 }}>{l.fromCalendar ? `달력에서 체크 · ${l.account}` : l.account}</AppText>
                  </View>
                </View>
                <AppText variant="body" weight={800} color={l.kind === "in" ? "accent" : "text"}>{`${l.kind === "in" ? "+" : l.kind === "out" ? "-" : ""}${won(l.amount)}`}</AppText>
              </Pressable>
            </View>
          );
        })}
        {daily.size ? (
          // 매일 묻기 알림 (user, 2026-12-14): an evening notice while a daily fixed spending of that day is not answered
          <View style={{ flexDirection: "row", alignItems: "center", gap: 10, marginTop: 18, padding: 14, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
            <View style={{ flex: 1 }}>
              <AppText variant="body" weight={700}>매일 지출 확인 알림</AppText>
              <AppText variant="small" color="textMuted">{`매일 나가는 지출이 있는 날 밤 ${Number(MONEY_ASK_AT.slice(0, 2)) - 12}시에 나갔는지 물어봐요`}</AppText>
            </View>
            <Toggle value={prefs.moneyDailyAsk} onChange={(v) => { setPref("moneyDailyAsk", v); replanNotifications(); }} label="매일 지출 확인 알림" />
          </View>
        ) : null}
        <View style={{ flexDirection: "row", gap: 8, marginTop: 18, alignItems: "flex-start" }}>
          <Lock size={14} color={c.textMuted} />
          <AppText variant="small" color="textMuted" style={{ flex: 1 }}>
            {"자산은 나만 볼 수 있어요. 계좌 잔액은 직접 적은 금액에서 그 뒤의 기록과 달력에서 체크한 지출을 더하고 빼서 계산해요. 금액을 직접 다시 적으면 그때부터 새로 계산해요. 지출의 동그라미를 누르면 그 계좌(정하지 않았으면 주 계좌)에서 빠져나가요."}
            {missingAccounts.length ? `\n지출 캘린더의 '지출 계좌'와 이름이 맞는 계좌가 없어 주 계좌로 계산했어요: ${missingAccounts.join(", ")}` : ""}
          </AppText>
        </View>
      </ScrollView>
      {sheet?.kind === "account" ? <AccountSheet item={sheet.item} balance={sheet.balance} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "record" ? <RecordSheet item={sheet.item} start={sheet.start} accounts={accounts} balanceOf={balanceOf} mainId={main?.id ?? null} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "plan" ? <PlanSheet item={sheet.item} accounts={accounts} mainId={main?.id ?? null} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "budget" ? <BudgetSheet budgets={s.budgets} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "payday" ? <PaydaySheet value={payday} fromCalendar={fromCalendar} onClose={() => setSheet(null)} /> : null}
      {sheet?.kind === "calendar" ? <CalendarPickSheet skipped={calendar.skipped} onClose={() => setSheet(null)} /> : null}
      {sheet?.kind === "calPlan" ? <CalPlanSheet item={sheet.item} accountName={sheet.item.accountId ? accName(sheet.item.accountId) : null} isMain={!!sheet.item.accountId && sheet.item.accountId === mainAccount(accounts)?.id} onClose={() => setSheet(null)} /> : null}
      {toast}
    </>
  );
}

function Line({ label, value, strong }: { label: string; value: string; strong?: boolean }) {
  return (
    <View style={{ flexDirection: "row", alignItems: "center" }}>
      <AppText variant="body" weight={strong ? 800 : 500} color={strong ? "text" : "textSecondary"} style={{ flex: 1 }}>{label}</AppText>
      <AppText variant="body" weight={strong ? 800 : 600}>{value}</AppText>
    </View>
  );
}

function Chip({ label, on, onPress, small, icon: Icon }: { label: string; on: boolean; onPress: () => void; small?: boolean; icon?: typeof House }) {
  const { c } = useTheme();
  return (
    <Pressable onPress={onPress} accessibilityRole="radio" accessibilityState={{ checked: on }} accessibilityLabel={label}
      style={{ flexDirection: "row", alignItems: "center", gap: 4, height: small ? 30 : 32, paddingHorizontal: small ? 10 : 12, borderRadius: 16, backgroundColor: on ? c.selectedBg : c.surface }}>
      {Icon ? <Icon size={13} color={on ? c.onSelected : c.textSecondary} /> : null}
      <AppText variant="small" weight={700} color={on ? "onSelected" : "textSecondary"}>{label}</AppText>
    </Pressable>
  );
}

/** One spending: the done circle, when it goes out next, the name with how it repeats, and the money this month. */
function PlanRow({ pm, onEdit, onToggle, showCategory, note }: { pm: PlanMonth; month: string; onEdit: () => void; onToggle: () => void; showCategory?: boolean; note?: string }) {
  const { c } = useTheme();
  const { plan: p, days, left, amountMonth, done, next } = pm;
  const gone = left.length === 0;
  const times = days.length > 1 ? ` · ${days.length}번${left.length && left.length < days.length ? `(${left.length}번 남음)` : ""}` : "";
  const checked = p.doneDates?.filter((d) => days.includes(d)).length ?? 0;
  const state = done ? " · 나갔어요" : gone && checked ? " · 달력에서 체크함" : gone ? " · 반영됨" : "";
  const nd = next ? new Date(Number(next.slice(0, 4)), Number(next.slice(5, 7)) - 1, Number(next.slice(8, 10))) : null;
  const isMove = p.direction === "move";
  const Icon = isMove ? ArrowRight : CATEGORY_ICONS[categoryOf(p.category).id];
  return (
    <View style={{ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 58, paddingLeft: 10, paddingRight: 14, marginBottom: 6, borderRadius: tokens.radius.md, backgroundColor: c.surface, opacity: gone ? 0.6 : 1 }}>
      <Pressable onPress={onToggle} hitSlop={8} accessibilityRole="checkbox" accessibilityState={{ checked: done }}
        accessibilityLabel={`${p.title} 이번 달 ${isMove ? "옮겼어요" : "나갔어요"}`}
        style={{ width: 26, height: 26, borderRadius: 13, alignItems: "center", justifyContent: "center", borderWidth: gone ? 0 : 2, borderColor: c.textMuted, backgroundColor: gone ? c.surfaceStrong : "transparent" }}>
        {gone ? <Check size={15} color={c.text} strokeWidth={3} /> : null}
      </Pressable>
      <Pressable onPress={onEdit} accessibilityRole="button" accessibilityLabel={`${p.title} 고치기`} style={{ flex: 1, flexDirection: "row", alignItems: "center", gap: 10, paddingVertical: 8 }}>
        {/* when it goes out next */}
        <View style={{ width: 44, alignItems: "center" }}>
          {nd ? (
            <>
              <AppText variant="bodyLg" weight={800} style={{ lineHeight: 22 }}>{String(nd.getDate())}</AppText>
              <AppText variant="small" color="textMuted" numberOfLines={1}>{nd.getMonth() === new Date().getMonth() ? WD[nd.getDay()] : `${nd.getMonth() + 1}월 ${WD[nd.getDay()]}`}</AppText>
            </>
          ) : <AppText variant="small" weight={700} color="textMuted">미정</AppText>}
        </View>
        <View style={{ flex: 1 }}>
          <AppText variant="body" weight={700} numberOfLines={1}>{p.title || "이름 없음"}</AppText>
          <View style={{ flexDirection: "row", alignItems: "center", gap: 4 }}>
            {p.eventId ? <CalendarDays size={11} color={c.textMuted} /> : null}
            {showCategory || isMove ? <Icon size={11} color={c.textMuted} /> : null}
            <AppText variant="small" color="textMuted" numberOfLines={1} style={{ flex: 1 }}>{`${isMove ? "이체 · " : ""}${note ?? ""}${showCategory && !isMove ? `${categoryOf(p.category).label} · ` : ""}${repeatLabel(p)}${times}${isMove && done ? " · 옮겼어요" : state}`}</AppText>
          </View>
        </View>
        <AppText variant="body" weight={800}>{won(amountMonth)}</AppText>
      </Pressable>
    </View>
  );
}

/** 지출 캘린더: which Google calendar is read, and how its events are read. */
function CalendarPickSheet({ skipped, onClose }: { skipped: string[]; onClose: () => void }) {
  const { c } = useTheme();
  const prefs = usePrefs();
  const list = prefs.googleAllCalendars;
  const pick = (id: string | null) => { setPref("moneyCalendarId", id); onClose(); };
  const row = (id: string | null, label: string, color?: string) => (
    <Pressable key={id ?? "none"} onPress={() => pick(id)} accessibilityRole="radio" accessibilityState={{ checked: prefs.moneyCalendarId === id }} accessibilityLabel={label}
      style={{ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 48, paddingHorizontal: 12, borderRadius: tokens.radius.md, backgroundColor: prefs.moneyCalendarId === id ? c.surfaceStrong : c.surface }}>
      <View style={{ width: 12, height: 12, borderRadius: 6, backgroundColor: color ?? "transparent", borderWidth: color ? 0 : 1, borderColor: c.textMuted }} />
      <AppText variant="body" weight={prefs.moneyCalendarId === id ? 800 : 500} style={{ flex: 1 }} numberOfLines={1}>{label}</AppText>
      {prefs.moneyCalendarId === id ? <Check size={18} color={c.text} strokeWidth={3} /> : null}
    </Pressable>
  );
  return (
    <BottomSheet visible onClose={onClose} title="지출 캘린더">
      <ScrollView style={{ flexShrink: 1 }} contentContainerStyle={{ gap: 8 }}>
        <AppText variant="body" color="textSecondary">
          {"립마크 달력에서 이 캘린더의 일정을 만들거나 열면 설명 아래에 '지출 금액'과 '지출 계좌'가 나와요. 금액을 적은 일정이 지출이 되고, 이름은 일정 제목 그대로예요. 반복이 없으면 한 번 나가는 돈, 반복이 있으면 그 반복대로 나가는 고정 지출이에요. 계좌를 고르지 않으면 주 계좌에서 나가요."}
        </AppText>
        {list.length === 0 ? <AppText variant="body" color="textMuted" style={{ paddingVertical: 8 }}>구글 캘린더가 연결되어 있지 않아요. 설정 → 구글 캘린더에서 먼저 연결해 주세요.</AppText> : null}
        {list.length ? row(null, "연동 안 함") : null}
        {list.map((k) => row(k.id, k.summary, k.color))}
        {prefs.moneyCalendarId && skipped.length ? (
          <View style={{ marginTop: 6, gap: 2 }}>
            <AppText variant="helper" weight={700} color="textSecondary">{`지출 금액을 적지 않은 일정 ${skipped.length}개`}</AppText>
            {skipped.slice(0, 6).map((t, i) => <AppText key={i} variant="small" color="textMuted" numberOfLines={1}>{`· ${t}`}</AppText>)}
          </View>
        ) : null}
      </ScrollView>
    </BottomSheet>
  );
}

/** A spending read from the 지출 캘린더: shown, with only its category to pick here. */
function CalPlanSheet({ item, accountName, isMain, onClose }: { item: MoneyPlan; accountName: string | null; isMain: boolean; onClose: () => void }) {
  const prefs = usePrefs();
  const cal = prefs.googleAllCalendars.find((k) => k.id === prefs.moneyCalendarId)?.summary ?? "구글 캘린더";
  const pickCat = (id: string) => { setPref("moneyCalCategory", { ...prefs.moneyCalCategory, [item.eventId!]: id }); onClose(); };
  return (
    <BottomSheet visible onClose={onClose} title={item.title}>
      <View style={{ gap: 12 }}>
        <View style={{ gap: 4 }}>
          <AppText variant="bodyLg" weight={800}>{won(item.amount)}</AppText>
          <AppText variant="body" color="textSecondary">{repeatLabel(item)}</AppText>
          <AppText variant="body" color="textSecondary">{accountName ? `나가는 계좌: ${accountName}${isMain ? " (주 계좌)" : ""}` : "나가는 계좌 없음 (자산에 계좌를 먼저 더해 주세요)"}</AppText>
          {item.accountName && accountName && accountName.replace(/\s/g, "") !== item.accountName.replace(/\s/g, "") ? <AppText variant="small" color="textMuted">{`설명의 '지출 계좌: ${item.accountName}'로 찾았어요`}</AppText> : null}
        </View>
        <AppText variant="small" color="textMuted">{`구글 캘린더 '${cal}'의 일정에서 읽은 지출이에요. 이름·반복은 일정에서, 지출 금액·지출 계좌는 립마크 달력에서 그 일정을 열어 설명 아래에서 고쳐 주세요. 계좌를 고르지 않으면 주 계좌에서 빠져나가요.`}</AppText>
        <View style={{ gap: 6 }}>
          <AppText variant="helper" weight={700} color="textSecondary">분류</AppText>
          <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
            {MONEY_CATEGORIES.map((k) => <Chip key={k.id} label={k.label} on={item.category === k.id} onPress={() => pickCat(k.id)} small icon={CATEGORY_ICONS[k.id]} />)}
          </View>
        </View>
      </View>
    </BottomSheet>
  );
}

const RECORD_KINDS: [MoneyRecord["kind"], string][] = [["out", "지출"], ["in", "수입"], ["move", "옮김"]];
/** 기록 한 줄: 지출 (from an account) / 수입 (into one) / 옮김 (from one account to another). */
function RecordSheet({ item, start, accounts, balanceOf, mainId, onClose, notice }: { item?: MoneyRecord; start?: MoneyRecord["kind"]; accounts: MoneyAccount[]; balanceOf: (a: MoneyAccount) => number; mainId: string | null; onClose: () => void; notice: (s: string) => void }) {
  const { c } = useTheme();
  const [kind, setKind] = useState<MoneyRecord["kind"]>(item?.kind ?? start ?? "out");
  const [amount, setAmount] = useState(item ? String(item.amount) : "");
  const [title, setTitle] = useState(item?.title ?? "");
  const [category, setCategory] = useState(item?.category ?? "etc");
  const [from, setFrom] = useState<string | null>(item?.accountId ?? mainId);
  const [to, setTo] = useState<string | null>(item?.toAccountId ?? accounts.find((a) => a.id !== (item?.accountId ?? mainId))?.id ?? null);
  const [day, setDay] = useState(item?.day ?? today());
  const [picking, setPicking] = useState(false);
  const [ym, setYm] = useState(() => ({ y: parseDay(day).y, m: parseDay(day).m }));
  const [asking, setAsking] = useState(false);
  const shift = (k: number) => setYm(({ y, m }) => { const d = new Date(y, m - 1 + k, 1); return { y: d.getFullYear(), m: d.getMonth() + 1 }; });
  const save = () => {
    const n = parseWon(amount);
    if (n === null || n <= 0) return notice("금액을 숫자로 적어 주세요");
    if (!from) return notice(kind === "in" ? "들어온 계좌를 골라 주세요" : "계좌를 골라 주세요");
    if (kind === "move" && (!to || to === from)) return notice("받는 계좌를 다른 계좌로 골라 주세요");
    saveMoneyRecord({ id: item?.id, kind, amount: n, title: title.trim(), category: kind === "out" ? category : "etc", accountId: from, toAccountId: kind === "move" ? to : null, day });
    onClose();
  };
  // 계좌 고르기 as a list (user, 2026-12-14): name, 주 계좌 mark and balance on each row, a check on the picked one
  const accountChips = (value: string | null, set: (v: string) => void, except?: string | null) => (
    <View accessibilityRole="radiogroup" style={{ borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, overflow: "hidden" }}>
      {accounts.filter((a) => a.id !== except).map((a, i) => {
        const on = value === a.id;
        return (
          <Pressable key={a.id} onPress={() => set(a.id)} accessibilityRole="radio" accessibilityState={{ checked: on }} accessibilityLabel={`${a.name || "이름 없음"}${a.id === mainId ? " (주 계좌)" : ""}`}
            style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 48, paddingHorizontal: 14, borderTopWidth: i ? 1 : 0, borderTopColor: c.divider, backgroundColor: pressed ? c.surfaceButton : "transparent" })}>
            <View style={{ width: 18, height: 18, borderRadius: 9, borderWidth: 2, borderColor: on ? c.accent : c.textMuted, alignItems: "center", justifyContent: "center" }}>
              {on ? <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: c.accent }} /> : null}
            </View>
            <AppText variant="body" weight={on ? 700 : 400} numberOfLines={1} style={{ flex: 1 }}>{a.name || "이름 없음"}</AppText>
            {a.id === mainId ? <AppText variant="small" weight={700} color="textSecondary">주 계좌</AppText> : null}
            <AppText variant="small" color="textMuted">{won(balanceOf(a))}</AppText>
          </Pressable>
        );
      })}
    </View>
  );
  const d = parseDay(day);
  return (
    <BottomSheet visible onClose={onClose} title={picking ? "날짜 고르기" : item ? "기록 고치기" : "기록 추가"} onBack={picking ? () => setPicking(false) : undefined}>
      {picking ? (
        <View style={{ gap: 8 }}>
          <View style={{ flexDirection: "row", alignItems: "center", gap: 12 }}>
            <AppText variant="body" weight={700} style={{ flex: 1 }}>{`${ym.y}년 ${ym.m}월`}</AppText>
            <Pressable onPress={() => shift(-1)} hitSlop={8} accessibilityRole="button" accessibilityLabel="이전 달"><ChevronLeft size={20} color={c.text} /></Pressable>
            <Pressable onPress={() => shift(1)} hitSlop={8} accessibilityRole="button" accessibilityLabel="다음 달"><ChevronRight size={20} color={c.text} /></Pressable>
          </View>
          <Calendar picker year={ym.y} month={ym.m} today={today()} selected={day} onSelect={(x) => { setDay(x); setPicking(false); }} />
          <Button kind="sheetBlock" label="돌아가기" onPress={() => setPicking(false)} />
        </View>
      ) : (
      <>
      <ScrollView style={{ flexShrink: 1 }} keyboardShouldPersistTaps="handled" contentContainerStyle={{ gap: 12, paddingBottom: 4 }}>
        <View style={{ flexDirection: "row", gap: 6 }}>
          {RECORD_KINDS.map(([v, label]) => (
            <Pressable key={v} onPress={() => setKind(v)} accessibilityRole="radio" accessibilityState={{ checked: kind === v }} accessibilityLabel={label}
              style={{ flex: 1, height: 40, borderRadius: 20, alignItems: "center", justifyContent: "center", backgroundColor: kind === v ? c.selectedBg : c.surfaceButton }}>
              <AppText variant="helper" weight={700} color={kind === v ? "onSelected" : "text"}>{label}</AppText>
            </Pressable>
          ))}
        </View>
        <Field label="금액 (원)" value={amount} onChange={setAmount} placeholder="예: 12,000" kind="won" />
        <Field label="내용" value={title} onChange={setTitle} placeholder={kind === "in" ? "예: 월급, 용돈, 환불" : kind === "move" ? "예: 적금 넣기" : "예: 점심, 커피, 장보기"} />
        {accounts.length === 0 ? <AppText variant="body" color="textMuted">자산에 계좌를 먼저 더해 주세요.</AppText> : (
          <>
            <View style={{ gap: 6 }}>
              <AppText variant="helper" weight={700} color="textSecondary">{kind === "in" ? "들어온 계좌" : kind === "move" ? "보내는 계좌" : "나간 계좌"}</AppText>
              {accountChips(from, (v) => { setFrom(v); if (v === to) setTo(accounts.find((a) => a.id !== v)?.id ?? null); })}
            </View>
            {kind === "move" ? (
              <View style={{ gap: 6 }}>
                <AppText variant="helper" weight={700} color="textSecondary">받는 계좌</AppText>
                {accounts.length > 1 ? accountChips(to, setTo, from) : <AppText variant="small" color="textMuted">옮기려면 계좌가 둘 이상 있어야 해요</AppText>}
              </View>
            ) : null}
          </>
        )}
        {kind === "out" ? (
          <View style={{ gap: 6 }}>
            <AppText variant="helper" weight={700} color="textSecondary">분류</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              {MONEY_CATEGORIES.map((k) => <Chip key={k.id} label={k.label} on={category === k.id} onPress={() => setCategory(k.id)} small icon={CATEGORY_ICONS[k.id]} />)}
            </View>
          </View>
        ) : null}
        <Pressable onPress={() => { setYm({ y: d.y, m: d.m }); setPicking(true); }} accessibilityRole="button" accessibilityLabel={`날짜 ${d.m}월 ${d.d}일`}
          style={{ height: 50, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, flexDirection: "row", alignItems: "center", paddingHorizontal: 14, gap: 10 }}>
          <AppText variant="body" style={{ flex: 1 }}>날짜</AppText>
          <AppText variant="body" weight={700}>{day === today() ? `오늘 · ${d.m}월 ${d.d}일` : `${d.m}월 ${d.d}일`}</AppText>
          <ChevronRight size={18} color={c.text} />
        </Pressable>
        {item?.planId ? <AppText variant="small" color="textMuted">지출의 동그라미로 남은 기록이에요. 지우면 그 지출의 '나갔어요' 표시는 그대로예요.</AppText> : null}
      </ScrollView>
      <View style={{ flexDirection: "row", gap: 8, marginTop: 12 }}>
        {item ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => setAsking(true)} /></View> : null}
        <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="저장" onPress={save} /></View>
      </View>
      </>
      )}
      <ConfirmDialog visible={asking} message="이 기록을 지울까요?" cancel="취소" ok="지우기" danger onCancel={() => setAsking(false)}
        onOk={() => { setAsking(false); if (item) deleteMoneyRecord(item.id); onClose(); }} />
    </BottomSheet>
  );
}

/** 월급날: 이번 달 runs from that day to the day before the next one (user, 2026-12-12). */
function PaydaySheet({ value, fromCalendar, onClose }: { value: number; fromCalendar: boolean; onClose: () => void }) {
  const { c } = useTheme();
  const pick = (d: number) => { setPref("moneyPayday", d); onClose(); };
  return (
    <BottomSheet visible onClose={onClose} title="한 달 기준">
      <AppText variant="body" color="textSecondary" style={{ marginBottom: 12 }}>
        월급날을 고르면 그날부터 다음 월급날 전날까지를 한 달로 계산해요. 1일을 고르면 달력의 한 달(1일~말일) 그대로예요. 그달에 없는 날(예: 2월 30일)은 그달 마지막 날로 봐요.
      </AppText>
      <AppText variant="small" color={fromCalendar ? "text" : "textMuted"} weight={fromCalendar ? 700 : 400} style={{ marginBottom: 12 }}>
        {fromCalendar
          ? "지금은 지출 캘린더에서 '월급날' 라벨이 붙은 일정의 날짜로 계산하고 있어요. 그런 일정이 없어지면 여기서 고른 날로 계산해요."
          : "지출 캘린더의 일정에 '월급날'이라는 이름의 라벨(색)을 붙이면 그 날짜를 월급날로 자동으로 써요."}
      </AppText>
      <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
        {Array.from({ length: 31 }, (_, i) => i + 1).map((d) => (
          <Pressable key={d} onPress={() => pick(d)} accessibilityRole="radio" accessibilityState={{ checked: value === d }} accessibilityLabel={d === 1 ? "1일 (달력 그대로)" : `월급날 ${d}일`}
            style={{ width: "12.4%", aspectRatio: 1, borderRadius: 999, alignItems: "center", justifyContent: "center", backgroundColor: value === d ? c.selectedBg : c.surfaceButton }}>
            <AppText variant="body" weight={700} color={value === d ? "onSelected" : "text"}>{String(d)}</AppText>
          </Pressable>
        ))}
      </View>
    </BottomSheet>
  );
}

/** A labelled text field. Words keep their own text (see TypingInput); amounts show commas as they are typed. */
function Field({ label, value, onChange, placeholder, kind = "text" }: { label: string; value: string; onChange: (s: string) => void; placeholder: string; kind?: "text" | "won" | "count" }) {
  const { c } = useTheme();
  const style = { height: 48, paddingHorizontal: 14, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, color: c.text, fontFamily: fontFamily(kind === "text" ? 400 : 700), fontSize: tokens.type.bodyLg.size, outlineStyle: "none" as never };
  return (
    <View style={{ gap: 4 }}>
      <AppText variant="helper" weight={700} color="textSecondary">{label}</AppText>
      {kind === "text" ? (
        <TypingInput value={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor={c.textPlaceholder} accessibilityLabel={label} style={style} />
      ) : (
        // digits only (no Korean letters to mix up), so the value can be sent back with its commas (user, 2026-12-12)
        <TextInput value={kind === "won" ? commaDigits(value) : value.replace(/[^0-9]/g, "")} onChangeText={(t) => onChange(t.replace(/[^0-9]/g, ""))}
          placeholder={placeholder} placeholderTextColor={c.textPlaceholder} accessibilityLabel={label} keyboardType="number-pad" style={style} />
      )}
    </View>
  );
}

function AccountSheet({ item, balance, onClose, notice }: { item?: MoneyAccount; balance?: number; onClose: () => void; notice: (s: string) => void }) {
  const shown = balance ?? item?.amount;
  const [name, setName] = useState(item?.name ?? "");
  const [amount, setAmount] = useState(shown !== undefined ? String(shown) : "");
  const [spendable, setSpendable] = useState(item?.spendable ?? true);
  const [isMain, setIsMain] = useState(item?.isMain ?? false);
  const [asking, setAsking] = useState(false);
  const save = () => {
    const n = parseWon(amount);
    if (!name.trim()) return notice("이름을 적어 주세요");
    if (n === null) return notice("금액을 숫자로 적어 주세요");
    // the amount as shown left alone: the balance keeps counting from the records; changed: it starts over from here
    saveMoneyAccount({ id: item?.id, name: name.trim(), ...(item && n === shown ? {} : { amount: n }), spendable, ...(isMain ? { isMain: true } : item?.isMain ? {} : { isMain: false }) });
    onClose();
  };
  return (
    <BottomSheet visible onClose={onClose} title={item ? "자산 고치기" : "자산 추가"}>
      <View style={{ gap: 12 }}>
        <Field label="이름" value={name} onChange={setName} placeholder="예: 월급 통장, 현금, 적금" />
        <Field label="지금 금액 (원)" value={amount} onChange={setAmount} placeholder="예: 1,500,000" kind="won" />
        <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
          <View style={{ flex: 1 }}>
            <AppText variant="body" weight={700}>여유 자금에 넣기</AppText>
            <AppText variant="small" color="textMuted">적금·비상금처럼 쓰지 않을 돈은 꺼 두세요</AppText>
          </View>
          <Toggle value={spendable} onChange={setSpendable} label="여유 자금에 넣기" />
        </View>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
          <View style={{ flex: 1 }}>
            <AppText variant="body" weight={700}>주 계좌</AppText>
            <AppText variant="small" color="textMuted">{item?.isMain ? "지금 주 계좌예요. 다른 계좌를 주 계좌로 정하면 바뀌어요" : "계좌를 정하지 않은 지출이 여기서 빠져나가요 (하나만)"}</AppText>
          </View>
          <Toggle value={isMain || !!item?.isMain} onChange={(v) => { if (!item?.isMain) setIsMain(v); }} label="주 계좌" />
        </View>
        <View style={{ flexDirection: "row", gap: 8, marginTop: 4 }}>
          {item ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => setAsking(true)} /></View> : null}
          <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="저장" onPress={save} /></View>
        </View>
      </View>
      <ConfirmDialog visible={asking} message={`${item?.name ?? "이 자산"}을(를) 지울까요?`} cancel="취소" ok="지우기" danger onCancel={() => setAsking(false)}
        onOk={() => { setAsking(false); if (item) deleteMoneyAccount(item.id); onClose(); }} />
    </BottomSheet>
  );
}

const REPEAT_CHOICES: [MoneyRepeat, string, string][] = [
  ["once", "한 번", ""], ["daily", "매일", "일"], ["weekly", "매주", "주"], ["monthly", "매달", "달"], ["yearly", "매년", "년"],
];

function PlanSheet({ item, accounts, mainId, onClose, notice }: { item?: MoneyPlan; accounts: MoneyAccount[]; mainId: string | null; onClose: () => void; notice: (s: string) => void }) {
  const { c } = useTheme();
  const [title, setTitle] = useState(item?.title ?? "");
  const [amount, setAmount] = useState(item ? String(item.amount) : "");
  const [repeat, setRepeat] = useState<MoneyRepeat>(item?.repeat ?? "monthly");
  const [every, setEvery] = useState(String(item?.every ?? 1));
  const [start, setStart] = useState(item?.start ?? today());
  const [category, setCategory] = useState(item?.category ?? "etc");
  const [accountId, setAccountId] = useState<string | null>(item?.accountId ?? null);
  // 지출 or 이체 between two accounts (user, 2026-12-21)
  const [isMove, setIsMove] = useState(item?.direction === "move");
  const [toId, setToId] = useState<string | null>(item?.toAccountId ?? null);
  const fromId = accountId ?? mainId;
  const [noDate, setNoDate] = useState(item?.noDate ?? false);
  const [picking, setPicking] = useState(false);
  const [ym, setYm] = useState(() => ({ y: parseDay(start).y, m: parseDay(start).m }));
  const [asking, setAsking] = useState(false);
  const unit = REPEAT_CHOICES.find((r) => r[0] === repeat)![2];
  const shift = (k: number) => setYm(({ y, m }) => { const d = new Date(y, m - 1 + k, 1); return { y: d.getFullYear(), m: d.getMonth() + 1 }; });
  const { m: sm, d: sd } = parseDay(start);
  const startLabel = repeat === "once" ? (noDate ? `${sm}월 중 (날짜 모름)` : `${sm}월 ${sd}일`) : repeat === "monthly" ? `${sd}일부터 · ${sm}월 시작` : `${sm}월 ${sd}일부터`;
  const save = () => {
    const n = parseWon(amount);
    const e = Math.max(1, Math.min(365, Number(every) || 1));
    if (!title.trim()) return notice("이름을 적어 주세요");
    if (n === null) return notice("금액을 숫자로 적어 주세요");
    if (isMove && (!toId || toId === fromId)) return notice("받는 계좌를 보내는 계좌와 다른 계좌로 골라 주세요");
    saveMoneyPlan({ id: item?.id, title: title.trim(), amount: n, repeat, every: repeat === "once" ? 1 : e, start, noDate: repeat === "once" && noDate, category: isMove ? "etc" : category, accountId,
      direction: isMove ? "move" : "out", toAccountId: isMove ? toId : null });
    onClose();
  };
  return (
    <BottomSheet visible onClose={onClose} title={picking ? (repeat === "once" ? "날짜 고르기" : "시작하는 날 고르기") : item ? (isMove ? "이체 고치기" : "지출 고치기") : isMove ? "이체 추가" : "지출 추가"} onBack={picking ? () => setPicking(false) : undefined}>
      {picking ? (
        // the calendar takes the sheet's place, so 저장 never ends up under the navigation bar (user, 2026-12-12)
        <View style={{ gap: 8 }}>
          <View style={{ flexDirection: "row", alignItems: "center", gap: 12 }}>
            <AppText variant="body" weight={700} style={{ flex: 1 }}>{`${ym.y}년 ${ym.m}월`}</AppText>
            <Pressable onPress={() => shift(-1)} hitSlop={8} accessibilityRole="button" accessibilityLabel="이전 달"><ChevronLeft size={20} color={c.text} /></Pressable>
            <Pressable onPress={() => shift(1)} hitSlop={8} accessibilityRole="button" accessibilityLabel="다음 달"><ChevronRight size={20} color={c.text} /></Pressable>
          </View>
          <Calendar picker year={ym.y} month={ym.m} today={today()} selected={start} onSelect={(d) => { setStart(d); setPicking(false); }} />
          <Button kind="sheetBlock" label="돌아가기" onPress={() => setPicking(false)} />
        </View>
      ) : (
      <>
      <ScrollView style={{ flexShrink: 1 }} keyboardShouldPersistTaps="handled" contentContainerStyle={{ gap: 12, paddingBottom: 4 }}>
        <View style={{ flexDirection: "row", gap: 6 }}>
          {([[false, "지출"], [true, "계좌 간 이체"]] as const).map(([v, label]) => (
            <Pressable key={label} onPress={() => setIsMove(v)} accessibilityRole="radio" accessibilityState={{ checked: isMove === v }} accessibilityLabel={label}
              style={{ flex: 1, height: 40, borderRadius: 20, alignItems: "center", justifyContent: "center", backgroundColor: isMove === v ? c.selectedBg : c.surfaceButton }}>
              <AppText variant="helper" weight={700} color={isMove === v ? "onSelected" : "text"}>{label}</AppText>
            </Pressable>
          ))}
        </View>
        <Field label="이름" value={title} onChange={setTitle} placeholder={isMove ? "예: 적금 넣기, 비상금 옮기기" : "예: 월세, 통신비, 넷플릭스, 교통비"} />
        <Field label={isMove ? "한 번에 옮기는 금액 (원)" : "한 번에 나가는 금액 (원)"} value={amount} onChange={setAmount} placeholder={isMove ? "예: 300,000" : "예: 17,000"} kind="won" />
        {!isMove ? (
          <View style={{ gap: 6 }}>
            <AppText variant="helper" weight={700} color="textSecondary">분류</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              {MONEY_CATEGORIES.map((k) => <Chip key={k.id} label={k.label} on={category === k.id} onPress={() => setCategory(k.id)} small icon={CATEGORY_ICONS[k.id]} />)}
            </View>
          </View>
        ) : null}
        {isMove && accounts.length < 2 ? <AppText variant="small" color="textMuted">이체하려면 자산에 계좌가 둘 이상 있어야 해요</AppText> : null}
        {accounts.length ? (
          <View style={{ gap: 6 }}>
            <AppText variant="helper" weight={700} color="textSecondary">{isMove ? "보내는 계좌" : "나가는 계좌"}</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              <Chip label={`주 계좌${mainId ? ` (${accounts.find((a) => a.id === mainId)?.name ?? ""})` : ""}`} on={!accountId} onPress={() => setAccountId(null)} small />
              {accounts.filter((a) => a.id !== mainId).map((a) => <Chip key={a.id} label={a.name || "이름 없음"} on={accountId === a.id} onPress={() => setAccountId(a.id)} small />)}
            </View>
          </View>
        ) : null}
        {isMove && accounts.length > 1 ? (
          <View style={{ gap: 6 }}>
            <AppText variant="helper" weight={700} color="textSecondary">받는 계좌</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              {accounts.filter((a) => a.id !== fromId).map((a) => <Chip key={a.id} label={`${a.name || "이름 없음"}${a.spendable ? "" : " (여유 자금 밖)"}`} on={toId === a.id} onPress={() => setToId(a.id)} small />)}
            </View>
          </View>
        ) : null}
        <View style={{ gap: 6 }}>
          <AppText variant="helper" weight={700} color="textSecondary">{isMove ? "언제 옮겨요?" : "언제 나가요?"}</AppText>
          <View style={{ flexDirection: "row", gap: 6 }}>
            {REPEAT_CHOICES.map(([v, label]) => (
              <Pressable key={v} onPress={() => setRepeat(v)} accessibilityRole="radio" accessibilityState={{ checked: repeat === v }} accessibilityLabel={label}
                style={{ flex: 1, height: 40, borderRadius: 20, alignItems: "center", justifyContent: "center", backgroundColor: repeat === v ? c.selectedBg : c.surfaceButton }}>
                <AppText variant="helper" weight={700} color={repeat === v ? "onSelected" : "text"}>{label}</AppText>
              </Pressable>
            ))}
          </View>
        </View>
        {repeat !== "once" ? (
          <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
            <View style={{ width: 90 }}><Field label="간격" value={every} onChange={setEvery} placeholder="1" kind="count" /></View>
            <AppText variant="body" weight={700} style={{ marginTop: 20 }}>{`${unit}마다`}</AppText>
            <AppText variant="small" color="textMuted" style={{ flex: 1, marginTop: 20 }}>{`예: 2${unit}마다`}</AppText>
          </View>
        ) : (
          <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
            <AppText variant="body" style={{ flex: 1 }}>날짜는 아직 몰라요 (그달 중)</AppText>
            <Toggle value={noDate} onChange={setNoDate} label="날짜 모름" />
          </View>
        )}
        <Pressable onPress={() => { setYm({ y: parseDay(start).y, m: parseDay(start).m }); setPicking(true); }} accessibilityRole="button" accessibilityLabel={`${repeat === "once" ? "날짜" : "시작하는 날"} ${startLabel}`}
          style={{ height: 50, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, flexDirection: "row", alignItems: "center", paddingHorizontal: 14, gap: 10 }}>
          <AppText variant="body" style={{ flex: 1 }}>{repeat === "once" ? "날짜" : "시작하는 날"}</AppText>
          <AppText variant="body" weight={700}>{startLabel}</AppText>
          <ChevronRight size={18} color={c.text} />
        </Pressable>
      </ScrollView>
      <View style={{ flexDirection: "row", gap: 8, marginTop: 12 }}>
        {item ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => setAsking(true)} /></View> : null}
        <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="저장" onPress={save} /></View>
      </View>
      </>
      )}
      <ConfirmDialog visible={asking} message={`${item?.title ?? (isMove ? "이 이체" : "이 지출")}을(를) 지울까요?`} cancel="취소" ok="지우기" danger onCancel={() => setAsking(false)}
        onOk={() => { setAsking(false); if (item) deleteMoneyPlan(item.id); onClose(); }} />
    </BottomSheet>
  );
}

/**
 * 예산 (user, 2026-12-21) under the free money: for each budget a gauge of what is left this month. With none yet, a
 * row that opens 예산 설정.
 */
function BudgetCard({ budgets, onEdit }: { budgets: BudgetState[]; onEdit: () => void }) {
  const { c } = useTheme();
  if (!budgets.length) {
    return (
      <Pressable onPress={onEdit} accessibilityRole="button" accessibilityLabel="예산 설정"
        style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 48, marginTop: 10, paddingHorizontal: 14, borderRadius: tokens.radius.md, borderWidth: 1, borderColor: c.divider, backgroundColor: pressed ? c.surfaceRow : "transparent" })}>
        <PiggyBank size={16} color={c.textSecondary} />
        <AppText variant="small" color="textSecondary" style={{ flex: 1 }}>예산 정하기 · 식비, 교통비처럼 이번 달에 떼어 둘 돈</AppText>
        <ChevronRight size={14} color={c.textSecondary} />
      </Pressable>
    );
  }
  const sorted = [...budgets].sort((a, b) => MONEY_CATEGORIES.findIndex((k) => k.id === a.plan.category) - MONEY_CATEGORIES.findIndex((k) => k.id === b.plan.category));
  return (
    <View style={{ marginTop: 10, padding: 14, gap: 12, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
      <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
        <PiggyBank size={16} color={c.text} />
        <AppText variant="body" weight={800} style={{ flex: 1 }}>예산</AppText>
        <AppText variant="small" color="textMuted">{`${won(budgets.reduce((n, b) => n + b.left, 0))} 남음`}</AppText>
        <Pressable onPress={onEdit} hitSlop={8} accessibilityRole="button" accessibilityLabel="예산 설정" style={{ height: 28, paddingHorizontal: 8, justifyContent: "center" }}>
          <AppText variant="small" weight={700} color="textSecondary">설정</AppText>
        </Pressable>
      </View>
      {sorted.map((b) => {
        const k = categoryOf(b.plan.category);
        const Icon = CATEGORY_ICONS[k.id];
        const share = b.plan.amount > 0 ? b.left / b.plan.amount : 0;
        return (
          <View key={b.plan.id} style={{ gap: 6 }} accessibilityLabel={`${k.label} 예산 ${won(b.plan.amount)} 중 ${b.over ? `${won(b.over)} 넘게 썼어요` : `${won(b.left)} 남음`}`}>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
              <Icon size={14} color={c.textSecondary} />
              <AppText variant="helper" weight={700} style={{ flex: 1 }}>{k.label}</AppText>
              <AppText variant="small" weight={700} color={b.over ? "danger" : "text"}>{b.over ? `${won(b.over)} 넘음` : `${won(b.left)} 남음`}</AppText>
              <AppText variant="small" color="textMuted">{`/ ${won(b.plan.amount)}`}</AppText>
            </View>
            <View style={{ height: 8, borderRadius: 4, backgroundColor: c.surfaceStrong, overflow: "hidden" }}>
              <View style={{ width: `${b.over ? 100 : Math.round(share * 100)}%`, height: 8, borderRadius: 4, backgroundColor: b.over ? c.danger : share < 0.2 ? c.danger : c.accent }} />
            </View>
          </View>
        );
      })}
      <AppText variant="small" color="textMuted">{"예산은 여유 자금에서 미리 떼어 두고, 그 분류로 적은 지출 기록이 예산에서 빠져요. 다음 달이 되면 다시 채워져요."}</AppText>
    </View>
  );
}

/** 예산 설정: add a budget for a spending kind, change its amount, or take it away. */
function BudgetSheet({ budgets, onClose, notice }: { budgets: BudgetState[]; onClose: () => void; notice: (s: string) => void }) {
  const { c } = useTheme();
  const [amounts, setAmounts] = useState<Record<string, string>>(() => Object.fromEntries(budgets.map((b) => [b.plan.id, String(b.plan.amount)])));
  const [gone, setGone] = useState<string[]>([]);
  const [cat, setCat] = useState<string | null>(null);
  const [amount, setAmount] = useState("");
  const kept = budgets.filter((b) => !gone.includes(b.plan.id));
  const free = MONEY_CATEGORIES.filter((k) => !kept.some((b) => b.plan.category === k.id));
  const save = () => {
    const changes: { id: string; amount: number }[] = [];
    for (const b of kept) {
      const n = parseWon(amounts[b.plan.id] ?? "");
      if (n === null || n <= 0) return notice(`${categoryOf(b.plan.category).label} 예산을 숫자로 적어 주세요`);
      if (n !== b.plan.amount) changes.push({ id: b.plan.id, amount: n });
    }
    let add: number | null = null;
    if (cat) {
      add = parseWon(amount);
      if (add === null || add <= 0) return notice("새 예산 금액을 숫자로 적어 주세요");
    } else if (amount.trim()) return notice("새 예산의 분류를 골라 주세요");
    for (const id of gone) deleteMoneyPlan(id);
    for (const x of changes) saveMoneyPlan(x);
    if (cat && add) saveMoneyPlan({ title: `${categoryOf(cat).label} 예산`, amount: add, direction: "budget", category: cat, repeat: "monthly", every: 1, start: today(), noDate: false });
    onClose();
  };
  return (
    <BottomSheet visible onClose={onClose} title="예산 설정">
      <ScrollView style={{ flexShrink: 1 }} keyboardShouldPersistTaps="handled" contentContainerStyle={{ gap: 12, paddingBottom: 4 }}>
        <AppText variant="small" color="textMuted">{"이번 달 동안 그 분류에 쓸 돈을 정해요. 정한 만큼은 자유롭게 쓸 수 있는 돈에서 빼 두고, 그 분류로 적은 지출 기록은 예산에서 빠져요. 예산을 넘긴 만큼만 여유 자금에서 빠져요."}</AppText>
        {kept.map((b) => {
          const k = categoryOf(b.plan.category);
          return (
            <View key={b.plan.id} style={{ flexDirection: "row", alignItems: "flex-end", gap: 8 }}>
              <View style={{ flex: 1 }}>
                <Field label={k.label} value={amounts[b.plan.id] ?? ""} onChange={(v) => setAmounts({ ...amounts, [b.plan.id]: v })} placeholder="예: 400,000" kind="won" />
              </View>
              <Pressable onPress={() => setGone([...gone, b.plan.id])} hitSlop={6} accessibilityRole="button" accessibilityLabel={`${k.label} 예산 빼기`}
                style={{ width: 44, height: 50, borderRadius: tokens.radius.md, alignItems: "center", justifyContent: "center", backgroundColor: c.surfaceButton }}>
                <X size={18} color={c.text} />
              </Pressable>
            </View>
          );
        })}
        {free.length ? (
          <View style={{ gap: 8, paddingTop: kept.length ? 8 : 0, borderTopWidth: kept.length ? 1 : 0, borderTopColor: c.divider }}>
            <AppText variant="helper" weight={700} color="textSecondary">{kept.length ? "예산 더하기" : "어떤 지출에 예산을 둘까요?"}</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
              {free.map((k) => <Chip key={k.id} label={k.label} on={cat === k.id} onPress={() => setCat(cat === k.id ? null : k.id)} small icon={CATEGORY_ICONS[k.id]} />)}
            </View>
            {cat ? <Field label={`${categoryOf(cat).label} 예산 (원)`} value={amount} onChange={setAmount} placeholder="예: 400,000" kind="won" /> : null}
          </View>
        ) : null}
      </ScrollView>
      <View style={{ marginTop: 12 }}><Button kind="sheetPrimary" label="저장" onPress={save} /></View>
    </BottomSheet>
  );
}
