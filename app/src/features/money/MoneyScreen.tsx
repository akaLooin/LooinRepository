import { useState } from "react";
import { Pressable, ScrollView, TextInput, View } from "react-native";
import {
  AppText, ArrowUpDown, BottomSheet, Bus, CalendarDays, Button, Calendar, Check, ChevronLeft, ChevronRight, ConfirmDialog, CreditCard, Ellipsis, Gift, House, Lock, Plus,
  ScreenHeader, Shield, ShoppingBag, Smartphone, Toggle, Tv, useToast, Utensils, X,
} from "../../components";
import { getPrefs, setPref, usePrefs } from "../../data/prefs";
import { useMoneyPlans } from "./useMoneyPlans";
import { deleteMoneyAccount, deleteMoneyPlan, saveMoneyAccount, saveMoneyPlan, toggleMoneyPlanDone, useDB } from "../../data/store";
import type { MoneyAccount, MoneyPlan, MoneyRepeat } from "../../data/types";
import { parseDay, today } from "../../lib/dates";
import { categoryOf, commaDigits, MONEY_CATEGORIES, parseWon, periodLabel, planMonths, repeatLabel, summarize, won, type PlanMonth } from "../../lib/money";
import { goBack } from "../../lib/nav";
import { fontFamily, tokens, useInsets, useTheme } from "../../theme";

/**
 * 자산 (메인 앱, user 2026-12-12; only the owner sees it, never shared). The money there is now (accounts, entered by
 * hand), what goes out this month (repeats of every kind, user 12-12: daily, every few weeks, yearly...), and from
 * them how much is free to spend this month, and per day for the days left. A page (/money) and the panel that comes
 * in from the right on 홈/달력.
 */
type Sheet = { kind: "account"; item?: MoneyAccount } | { kind: "plan"; item?: MoneyPlan } | { kind: "payday" } | { kind: "calendar" } | { kind: "calPlan"; item: MoneyPlan } | null;

/** Mark a plan's times in this period as gone out; a 지출 캘린더 one keeps its mark on this phone. */
function toggleDone(p: MoneyPlan, period: string) {
  if (!p.eventId) return toggleMoneyPlanDone(p.id, period);
  const k = `${p.eventId}|${period}`, cur = getPrefs().moneyCalDone;
  setPref("moneyCalDone", cur.includes(k) ? cur.filter((x) => x !== k) : [...cur.slice(-300), k]);
}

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
  const { plans: allPlans, calendar, paydays, payday: paydayRule, fromCalendar } = useMoneyPlans();
  const [sheet, setSheet] = useState<Sheet>(null);
  const [toast, notice] = useToast();
  const prefs = usePrefs();
  const payday = prefs.moneyPayday;
  const [status, setStatus] = useState<"all" | "left" | "gone">("all");
  const [cat, setCat] = useState<string | null>(null);
  const now = new Date();
  const s = summarize(accounts, allPlans, now, paydayRule);
  const month = s.period.key;
  const months = planMonths(allPlans.filter((p) => p.direction === "out"), now, s.baseDate, paydayRule);
  const pd = s.period.startDate.getDate();
  const basis = fromCalendar ? " (캘린더의 월급날 기준)" : payday === 1 ? " (1일 기준)" : ` (월급날 ${payday}일 기준)`;
  const usedCats = MONEY_CATEGORIES.filter((k) => months.some((pm) => pm.plan.category === k.id));
  const isGone = (pm: PlanMonth) => pm.left.length === 0;
  const shownPlans = months.filter((pm) => (status === "all" || (status === "left") !== isGone(pm)) && (!cat || pm.plan.category === cat));
  const G = tokens.layout.gutter;
  const base = s.baseDate ? `${s.baseDate.getMonth() + 1}월 ${s.baseDate.getDate()}일` : null;

  const section = (title: string, sub: string | null, add: { label: string; short: string; onPress: () => void }) => (
    <View style={{ flexDirection: "row", alignItems: "flex-end", gap: 8, marginTop: 18, marginBottom: 8 }}>
      <View style={{ flex: 1 }}>
        <AppText variant="bodyLg" weight={800}>{title}</AppText>
        {sub ? <AppText variant="small" color="textMuted">{sub}</AppText> : null}
      </View>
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
          <Line label="이번 달 남은 지출" value={`- ${won(s.leftOut)}`} />
          <View style={{ height: 1, backgroundColor: c.divider, marginVertical: 2 }} />
          <Line label="여유 자금" value={won(s.free)} strong />
        </View>

        {section("자산", base ? `전체 ${won(s.total)} · ${base}에 적은 금액` : "통장, 현금, 적금 같은 지금 있는 돈", { label: "자산 추가", short: "자산", onPress: () => setSheet({ kind: "account" }) })}
        {accounts.length === 0 ? <AppText variant="body" color="textMuted">아직 없어요. 통장 잔액부터 적어 보세요.</AppText> : null}
        {accounts.map((a) => (
          <Pressable key={a.id} onPress={() => setSheet({ kind: "account", item: a })} accessibilityRole="button" accessibilityLabel={`${a.name} ${won(a.amount)}, 고치기`}
            style={({ pressed }) => ({ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 56, paddingHorizontal: 14, marginBottom: 8, borderRadius: tokens.radius.md, backgroundColor: pressed ? c.surfaceRow : c.surface })}>
            <View style={{ flex: 1 }}>
              <AppText variant="body" weight={700} numberOfLines={1}>{a.name || "이름 없음"}</AppText>
              {!a.spendable ? <AppText variant="small" color="textMuted">여유 자금에 넣지 않아요</AppText> : null}
            </View>
            <AppText variant="body" weight={800} color={a.spendable ? "text" : "textMuted"}>{won(a.amount)}</AppText>
          </Pressable>
        ))}

        {section("이번 달 지출", `이번 달에 나갈 돈 모두 ${won(s.monthOut)}`, { label: "지출 추가", short: "지출", onPress: () => setSheet({ kind: "plan" }) })}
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
                      {xs.map((pm) => <PlanRow key={pm.plan.id} pm={pm} month={month} onEdit={() => setSheet(pm.plan.eventId ? { kind: "calPlan", item: pm.plan } : { kind: "plan", item: pm.plan })} />)}
                    </View>
                  );
                })
              : shownPlans.map((pm, i) => (
                  <View key={pm.plan.id}>
                    {status === "all" && isGone(pm) && (i === 0 || !isGone(shownPlans[i - 1]))
                      ? <AppText variant="helper" weight={800} color="textMuted" style={{ marginTop: 8, marginBottom: 6 }}>이미 나간 지출</AppText> : null}
                    <PlanRow pm={pm} month={month} showCategory onEdit={() => setSheet(pm.plan.eventId ? { kind: "calPlan", item: pm.plan } : { kind: "plan", item: pm.plan })} />
                  </View>
                ))}
          </>
        ) : null}
        <View style={{ flexDirection: "row", gap: 8, marginTop: 18, alignItems: "flex-start" }}>
          <Lock size={14} color={c.textMuted} />
          <AppText variant="small" color="textMuted" style={{ flex: 1 }}>
            자산은 나만 볼 수 있어요. 자산 금액을 고친 날보다 앞선 지출은 이미 빠져나간 걸로 봐요. 그 뒤에 나간 지출은 자산 금액을 고치거나, 금액에 이미 반영했다면 동그라미를 눌러 표시해 주세요.
          </AppText>
        </View>
      </ScrollView>
      {sheet?.kind === "account" ? <AccountSheet item={sheet.item} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "plan" ? <PlanSheet item={sheet.item} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "payday" ? <PaydaySheet value={payday} fromCalendar={fromCalendar} onClose={() => setSheet(null)} /> : null}
      {sheet?.kind === "calendar" ? <CalendarPickSheet skipped={calendar.skipped} onClose={() => setSheet(null)} /> : null}
      {sheet?.kind === "calPlan" ? <CalPlanSheet item={sheet.item} onClose={() => setSheet(null)} /> : null}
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
function PlanRow({ pm, month, onEdit, showCategory }: { pm: PlanMonth; month: string; onEdit: () => void; showCategory?: boolean }) {
  const { c } = useTheme();
  const { plan: p, days, left, amountMonth, done, next } = pm;
  const gone = left.length === 0;
  const times = days.length > 1 ? ` · ${days.length}번${left.length && left.length < days.length ? `(${left.length}번 남음)` : ""}` : "";
  const checked = p.doneDates?.filter((d) => days.includes(d)).length ?? 0;
  const state = done ? " · 나갔어요" : gone && checked ? " · 달력에서 체크함" : gone ? " · 반영됨" : "";
  const nd = next ? new Date(Number(next.slice(0, 4)), Number(next.slice(5, 7)) - 1, Number(next.slice(8, 10))) : null;
  const Icon = CATEGORY_ICONS[categoryOf(p.category).id];
  return (
    <View style={{ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 58, paddingLeft: 10, paddingRight: 14, marginBottom: 6, borderRadius: tokens.radius.md, backgroundColor: c.surface, opacity: gone ? 0.6 : 1 }}>
      <Pressable onPress={() => toggleDone(p, month)} hitSlop={8} accessibilityRole="checkbox" accessibilityState={{ checked: done }}
        accessibilityLabel={`${p.title} 이번 달 나갔어요`}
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
            {showCategory ? <Icon size={11} color={c.textMuted} /> : null}
            <AppText variant="small" color="textMuted" numberOfLines={1} style={{ flex: 1 }}>{`${showCategory ? `${categoryOf(p.category).label} · ` : ""}${repeatLabel(p)}${times}${state}`}</AppText>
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
          {"고른 구글 캘린더의 일정 중 설명(메모)에 \"지출 금액: 17,000원\"처럼 적힌 일정을 지출로 읽어요. 이름은 일정 제목 그대로예요 (금액은 50만, 1.5만원처럼 써도 돼요). 반복이 없으면 한 번 나가는 돈, 반복이 있으면 그 반복대로 나가는 고정 지출이에요. 이름·금액·반복은 구글 캘린더에서 고치면 여기도 바뀌어요."}
        </AppText>
        {list.length === 0 ? <AppText variant="body" color="textMuted" style={{ paddingVertical: 8 }}>구글 캘린더가 연결되어 있지 않아요. 설정 → 구글 캘린더에서 먼저 연결해 주세요.</AppText> : null}
        {list.length ? row(null, "연동 안 함") : null}
        {list.map((k) => row(k.id, k.summary, k.color))}
        {prefs.moneyCalendarId && skipped.length ? (
          <View style={{ marginTop: 6, gap: 2 }}>
            <AppText variant="helper" weight={700} color="textSecondary">{`설명에 "지출 금액"이 없어 읽지 못한 일정 ${skipped.length}개`}</AppText>
            {skipped.slice(0, 6).map((t, i) => <AppText key={i} variant="small" color="textMuted" numberOfLines={1}>{`· ${t}`}</AppText>)}
          </View>
        ) : null}
      </ScrollView>
    </BottomSheet>
  );
}

/** A spending read from the 지출 캘린더: shown, with only its category to pick here. */
function CalPlanSheet({ item, onClose }: { item: MoneyPlan; onClose: () => void }) {
  const prefs = usePrefs();
  const cal = prefs.googleAllCalendars.find((k) => k.id === prefs.moneyCalendarId)?.summary ?? "구글 캘린더";
  const pickCat = (id: string) => { setPref("moneyCalCategory", { ...prefs.moneyCalCategory, [item.eventId!]: id }); onClose(); };
  return (
    <BottomSheet visible onClose={onClose} title={item.title}>
      <View style={{ gap: 12 }}>
        <View style={{ gap: 4 }}>
          <AppText variant="bodyLg" weight={800}>{won(item.amount)}</AppText>
          <AppText variant="body" color="textSecondary">{repeatLabel(item)}</AppText>
        </View>
        <AppText variant="small" color="textMuted">{`구글 캘린더 '${cal}'에서 읽은 지출이에요. 이름·금액·반복은 구글 캘린더(또는 립마크 달력)의 일정에서 고쳐 주세요.`}</AppText>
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

/** A labelled text field. Words keep their own text (see useOwnText); amounts show commas as they are typed. */
function Field({ label, value, onChange, placeholder, kind = "text" }: { label: string; value: string; onChange: (s: string) => void; placeholder: string; kind?: "text" | "won" | "count" }) {
  const { c } = useTheme();
  const style = { height: 48, paddingHorizontal: 14, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, color: c.text, fontFamily: fontFamily(kind === "text" ? 400 : 700), fontSize: tokens.type.bodyLg.size, outlineStyle: "none" as never };
  return (
    <View style={{ gap: 4 }}>
      <AppText variant="helper" weight={700} color="textSecondary">{label}</AppText>
      {kind === "text" ? (
        <TextInput defaultValue={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor={c.textPlaceholder} accessibilityLabel={label} style={style} />
      ) : (
        // digits only (no Korean letters to mix up), so the value can be sent back with its commas (user, 2026-12-12)
        <TextInput value={kind === "won" ? commaDigits(value) : value.replace(/[^0-9]/g, "")} onChangeText={(t) => onChange(t.replace(/[^0-9]/g, ""))}
          placeholder={placeholder} placeholderTextColor={c.textPlaceholder} accessibilityLabel={label} keyboardType="number-pad" style={style} />
      )}
    </View>
  );
}

function AccountSheet({ item, onClose, notice }: { item?: MoneyAccount; onClose: () => void; notice: (s: string) => void }) {
  const [name, setName] = useState(item?.name ?? "");
  const [amount, setAmount] = useState(item ? String(item.amount) : "");
  const [spendable, setSpendable] = useState(item?.spendable ?? true);
  const [asking, setAsking] = useState(false);
  const save = () => {
    const n = parseWon(amount);
    if (!name.trim()) return notice("이름을 적어 주세요");
    if (n === null) return notice("금액을 숫자로 적어 주세요");
    saveMoneyAccount({ id: item?.id, name: name.trim(), amount: n, spendable });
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

function PlanSheet({ item, onClose, notice }: { item?: MoneyPlan; onClose: () => void; notice: (s: string) => void }) {
  const { c } = useTheme();
  const [title, setTitle] = useState(item?.title ?? "");
  const [amount, setAmount] = useState(item ? String(item.amount) : "");
  const [repeat, setRepeat] = useState<MoneyRepeat>(item?.repeat ?? "monthly");
  const [every, setEvery] = useState(String(item?.every ?? 1));
  const [start, setStart] = useState(item?.start ?? today());
  const [category, setCategory] = useState(item?.category ?? "etc");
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
    saveMoneyPlan({ id: item?.id, title: title.trim(), amount: n, repeat, every: repeat === "once" ? 1 : e, start, noDate: repeat === "once" && noDate, category });
    onClose();
  };
  return (
    <BottomSheet visible onClose={onClose} title={picking ? (repeat === "once" ? "날짜 고르기" : "시작하는 날 고르기") : item ? "지출 고치기" : "지출 추가"} onBack={picking ? () => setPicking(false) : undefined}>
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
        <Field label="이름" value={title} onChange={setTitle} placeholder="예: 월세, 통신비, 넷플릭스, 교통비" />
        <Field label="한 번에 나가는 금액 (원)" value={amount} onChange={setAmount} placeholder="예: 17,000" kind="won" />
        <View style={{ gap: 6 }}>
          <AppText variant="helper" weight={700} color="textSecondary">분류</AppText>
          <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
            {MONEY_CATEGORIES.map((k) => <Chip key={k.id} label={k.label} on={category === k.id} onPress={() => setCategory(k.id)} small icon={CATEGORY_ICONS[k.id]} />)}
          </View>
        </View>
        <View style={{ gap: 6 }}>
          <AppText variant="helper" weight={700} color="textSecondary">언제 나가요?</AppText>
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
      <ConfirmDialog visible={asking} message={`${item?.title ?? "이 지출"}을(를) 지울까요?`} cancel="취소" ok="지우기" danger onCancel={() => setAsking(false)}
        onOk={() => { setAsking(false); if (item) deleteMoneyPlan(item.id); onClose(); }} />
    </BottomSheet>
  );
}
