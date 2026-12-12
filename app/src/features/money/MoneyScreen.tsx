import { useState } from "react";
import { Pressable, ScrollView, TextInput, View } from "react-native";
import {
  AppText, BottomSheet, Button, Calendar, Check, ChevronDown, ChevronLeft, ChevronRight, ChevronUp, ConfirmDialog, Lock, Plus, ScreenHeader, Toggle, useToast, X,
} from "../../components";
import { deleteMoneyAccount, deleteMoneyPlan, saveMoneyAccount, saveMoneyPlan, toggleMoneyPlanDone, useDB } from "../../data/store";
import type { MoneyAccount, MoneyPlan, MoneyRepeat } from "../../data/types";
import { parseDay, today } from "../../lib/dates";
import { commaDigits, monthKey, parseWon, planMonths, repeatLabel, summarize, won } from "../../lib/money";
import { goBack } from "../../lib/nav";
import { fontFamily, tokens, useInsets, useTheme } from "../../theme";

/**
 * 자산 (메인 앱, user 2026-12-12; only the owner sees it, never shared). The money there is now (accounts, entered by
 * hand), what goes out this month (repeats of every kind, user 12-12: daily, every few weeks, yearly...), and from
 * them how much is free to spend this month, and per day for the days left. A page (/money) and the panel that comes
 * in from the right on 홈/달력.
 */
type Sheet = { kind: "account"; item?: MoneyAccount } | { kind: "plan"; item?: MoneyPlan } | null;

const byOrder = <T extends { sortOrder: number }>(xs: T[]) => [...xs].sort((a, b) => a.sortOrder - b.sortOrder);
const accountsOf = (d: { money_accounts: MoneyAccount[] }) => d.money_accounts;
const plansAll = (d: { money_plans: MoneyPlan[] }) => d.money_plans;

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
  const allPlans = useDB(plansAll);
  const [sheet, setSheet] = useState<Sheet>(null);
  const [toast, notice] = useToast();
  const now = new Date();
  const month = monthKey(now);
  const s = summarize(accounts, allPlans, now);
  const months = planMonths(allPlans.filter((p) => p.direction === "out"), now, s.baseDate);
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
          <AppText variant="helper" weight={700} raw={c.onAccent}>{`${now.getMonth() + 1}월에 자유롭게 쓸 수 있는 돈`}</AppText>
          <AppText raw={c.onAccent} style={{ fontFamily: fontFamily(800), fontSize: 34, lineHeight: 42 }}>{won(s.free)}</AppText>
          <AppText variant="helper" weight={600} raw={c.onAccent}>
            {s.free > 0 ? `남은 ${s.daysLeft}일 동안 하루 약 ${won(s.perDay)}` : s.free < 0 ? "나갈 돈이 쓸 수 있는 돈보다 많아요" : accounts.length ? "이번 달은 여유가 없어요" : "아래에 자산을 먼저 적어 주세요"}
          </AppText>
        </View>
        <View style={{ marginTop: 10, padding: 14, gap: 6, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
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
        {months.length === 0 ? <AppText variant="body" color="textMuted">월세, 통신비, 구독료처럼 반복해서 나가는 돈과 이번 달에 쓸 예정인 돈을 적어 보세요.</AppText> : null}
        {months.map(({ plan: p, days, left, amountMonth, done }) => {
          const gone = left.length === 0;
          const times = days.length > 1 ? ` · 이번 달 ${days.length}번${left.length && left.length < days.length ? `, ${left.length}번 남음` : ""}` : "";
          const state = done ? " · 나갔어요" : gone ? " · 자산에 이미 반영" : "";
          return (
            <View key={p.id} style={{ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 58, paddingLeft: 10, paddingRight: 14, marginBottom: 8, borderRadius: tokens.radius.md, backgroundColor: c.surface }}>
              <Pressable onPress={() => toggleMoneyPlanDone(p.id, month)} hitSlop={8} accessibilityRole="checkbox" accessibilityState={{ checked: done }}
                accessibilityLabel={`${p.title} 이번 달 나갔어요`}
                style={{ width: 28, height: 28, borderRadius: 14, alignItems: "center", justifyContent: "center", borderWidth: gone ? 0 : 2, borderColor: c.textMuted, backgroundColor: gone ? c.surfaceStrong : "transparent" }}>
                {gone ? <Check size={16} color={c.text} strokeWidth={3} /> : null}
              </Pressable>
              <Pressable onPress={() => setSheet({ kind: "plan", item: p })} accessibilityRole="button" accessibilityLabel={`${p.title} 고치기`} style={{ flex: 1, flexDirection: "row", alignItems: "center", gap: 10, paddingVertical: 8 }}>
                <View style={{ flex: 1 }}>
                  <AppText variant="body" weight={700} color={gone ? "textMuted" : "text"} numberOfLines={1}>{p.title || "이름 없음"}</AppText>
                  <AppText variant="small" color="textMuted">{`${repeatLabel(p)}${times}${state}`}</AppText>
                </View>
                <AppText variant="body" weight={800} color={gone ? "textMuted" : "text"}>{won(amountMonth)}</AppText>
              </Pressable>
            </View>
          );
        })}
        <View style={{ flexDirection: "row", gap: 8, marginTop: 18, alignItems: "flex-start" }}>
          <Lock size={14} color={c.textMuted} />
          <AppText variant="small" color="textMuted" style={{ flex: 1 }}>
            자산은 나만 볼 수 있어요. 자산 금액을 고친 날보다 앞선 지출은 이미 빠져나간 걸로 봐요. 그 뒤에 나간 지출은 자산 금액을 고치거나, 금액에 이미 반영했다면 동그라미를 눌러 표시해 주세요.
          </AppText>
        </View>
      </ScrollView>
      {sheet?.kind === "account" ? <AccountSheet item={sheet.item} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "plan" ? <PlanSheet item={sheet.item} onClose={() => setSheet(null)} notice={notice} /> : null}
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
    saveMoneyPlan({ id: item?.id, title: title.trim(), amount: n, repeat, every: repeat === "once" ? 1 : e, start, noDate: repeat === "once" && noDate });
    onClose();
  };
  return (
    <BottomSheet visible onClose={onClose} title={item ? "지출 고치기" : "지출 추가"}>
      <View style={{ gap: 12 }}>
        <Field label="이름" value={title} onChange={setTitle} placeholder="예: 월세, 통신비, 넷플릭스, 교통비" />
        <Field label="한 번에 나가는 금액 (원)" value={amount} onChange={setAmount} placeholder="예: 17,000" kind="won" />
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
            <View style={{ width: 90 }}><Field label="몇" value={every} onChange={setEvery} placeholder="1" kind="count" /></View>
            <AppText variant="body" weight={700} style={{ marginTop: 20 }}>{`${unit}마다`}</AppText>
            <AppText variant="small" color="textMuted" style={{ flex: 1, marginTop: 20 }}>{`예: 2${unit}마다`}</AppText>
          </View>
        ) : (
          <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
            <AppText variant="body" style={{ flex: 1 }}>날짜는 아직 몰라요 (그달 중)</AppText>
            <Toggle value={noDate} onChange={setNoDate} label="날짜 모름" />
          </View>
        )}
        <Pressable onPress={() => setPicking(!picking)} accessibilityRole="button" accessibilityLabel={`${repeat === "once" ? "날짜" : "시작하는 날"} ${startLabel}`}
          style={{ height: 50, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, flexDirection: "row", alignItems: "center", paddingHorizontal: 14, gap: 10 }}>
          <AppText variant="body" style={{ flex: 1 }}>{repeat === "once" ? "날짜" : "시작하는 날"}</AppText>
          <AppText variant="body" weight={700}>{startLabel}</AppText>
          {picking ? <ChevronUp size={18} color={c.text} /> : <ChevronDown size={18} color={c.text} />}
        </Pressable>
        {picking ? (
          <View style={{ gap: 8 }}>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
              <AppText variant="body" weight={700} style={{ flex: 1 }}>{`${ym.y}년 ${ym.m}월`}</AppText>
              <Pressable onPress={() => shift(-1)} hitSlop={8} accessibilityRole="button" accessibilityLabel="이전 달"><ChevronLeft size={20} color={c.text} /></Pressable>
              <Pressable onPress={() => shift(1)} hitSlop={8} accessibilityRole="button" accessibilityLabel="다음 달"><ChevronRight size={20} color={c.text} /></Pressable>
            </View>
            <Calendar picker year={ym.y} month={ym.m} today={today()} selected={start} onSelect={(d) => { setStart(d); setPicking(false); }} />
          </View>
        ) : null}
        <View style={{ flexDirection: "row", gap: 8, marginTop: 4 }}>
          {item ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => setAsking(true)} /></View> : null}
          <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="저장" onPress={save} /></View>
        </View>
      </View>
      <ConfirmDialog visible={asking} message={`${item?.title ?? "이 지출"}을(를) 지울까요?`} cancel="취소" ok="지우기" danger onCancel={() => setAsking(false)}
        onOk={() => { setAsking(false); if (item) deleteMoneyPlan(item.id); onClose(); }} />
    </BottomSheet>
  );
}
