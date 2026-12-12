import { useState } from "react";
import { Pressable, ScrollView, TextInput, View } from "react-native";
import { AppText, BottomSheet, Button, Check, ConfirmDialog, Lock, Plus, ScreenHeader, Toggle, useToast } from "../../components";
import { deleteMoneyAccount, deleteMoneyPlan, saveMoneyAccount, saveMoneyPlan, toggleMoneyPlanDone, useDB } from "../../data/store";
import type { MoneyAccount, MoneyPlan } from "../../data/types";
import { monthKey, parseWon, planState, plansOf, summarize, won } from "../../lib/money";
import { goBack } from "../../lib/nav";
import { fontFamily, tokens, useInsets, useTheme } from "../../theme";

/**
 * 자산 (메인 앱, user 2026-12-12; only the owner sees it, never shared). Step one: the money there is now (accounts,
 * entered by hand), the month's 고정 지출 (every month on a day) and 예상 지출 (this month only), and from them how much
 * is free to spend this month, and per day for the days left.
 */
type Sheet = { kind: "account"; item?: MoneyAccount } | { kind: "plan"; item?: MoneyPlan; monthly: boolean } | null;

const byOrder = <T extends { sortOrder: number }>(xs: T[]) => [...xs].sort((a, b) => a.sortOrder - b.sortOrder);
const accountsOf = (d: { money_accounts: MoneyAccount[] }) => d.money_accounts;
const plansAll = (d: { money_plans: MoneyPlan[] }) => d.money_plans;

export function MoneyScreen() {
  const { c } = useTheme();
  const insets = useInsets();
  const accounts = byOrder(useDB(accountsOf));
  const allPlans = useDB(plansAll);
  const [sheet, setSheet] = useState<Sheet>(null);
  const [toast, notice] = useToast();
  const now = new Date();
  const month = monthKey(now);
  const s = summarize(accounts, allPlans, now);
  const plans = byOrder(plansOf(allPlans, now)).sort((a, b) => (a.day ?? 99) - (b.day ?? 99));
  const G = tokens.layout.gutter;
  const base = s.baseDate ? `${s.baseDate.getMonth() + 1}월 ${s.baseDate.getDate()}일` : null;

  const section = (title: string, sub: string | null, add: { label: string; onPress: () => void }[]) => (
    <View style={{ flexDirection: "row", alignItems: "flex-end", gap: 8, marginTop: 18, marginBottom: 8 }}>
      <View style={{ flex: 1 }}>
        <AppText variant="bodyLg" weight={800}>{title}</AppText>
        {sub ? <AppText variant="small" color="textMuted">{sub}</AppText> : null}
      </View>
      {add.map((a) => (
        <Pressable key={a.label} onPress={a.onPress} accessibilityRole="button" accessibilityLabel={a.label}
          style={{ flexDirection: "row", alignItems: "center", gap: 4, height: 32, paddingHorizontal: 10, borderRadius: 16, backgroundColor: c.surface }}>
          <Plus size={14} color={c.text} strokeWidth={2.6} />
          <AppText variant="small" weight={700}>{a.label.replace(" 추가", "")}</AppText>
        </Pressable>
      ))}
    </View>
  );

  return (
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: insets.top }}>
      <ScreenHeader title="자산" onBack={() => goBack("/")} />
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

        {section("자산", base ? `전체 ${won(s.total)} · ${base}에 적은 금액` : "통장, 현금, 적금 같은 지금 있는 돈", [{ label: "자산 추가", onPress: () => setSheet({ kind: "account" }) }])}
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

        {section("이번 달 지출", `고정 지출은 매달 ${won(s.fixedTotal)}`, [
          { label: "고정 추가", onPress: () => setSheet({ kind: "plan", monthly: true }) },
          { label: "예상 추가", onPress: () => setSheet({ kind: "plan", monthly: false }) },
        ])}
        {plans.length === 0 ? <AppText variant="body" color="textMuted">월세, 통신비, 구독료 같은 고정 지출과 이번 달에 쓸 예정인 돈을 적어 보세요.</AppText> : null}
        {plans.map((p) => {
          const st = planState(p, now, s.baseDate);
          const gone = st !== "left";
          return (
            <View key={p.id} style={{ flexDirection: "row", alignItems: "center", gap: 10, minHeight: 58, paddingLeft: 10, paddingRight: 14, marginBottom: 8, borderRadius: tokens.radius.md, backgroundColor: c.surface }}>
              <Pressable onPress={() => toggleMoneyPlanDone(p.id, month)} hitSlop={8} accessibilityRole="checkbox" accessibilityState={{ checked: st === "done" }}
                accessibilityLabel={`${p.title} 이번 달 나갔어요`}
                style={{ width: 28, height: 28, borderRadius: 14, alignItems: "center", justifyContent: "center", borderWidth: gone ? 0 : 2, borderColor: c.textMuted, backgroundColor: gone ? c.surfaceStrong : "transparent" }}>
                {gone ? <Check size={16} color={c.text} strokeWidth={3} /> : null}
              </Pressable>
              <Pressable onPress={() => setSheet({ kind: "plan", item: p, monthly: p.month === null })} accessibilityRole="button" accessibilityLabel={`${p.title} 고치기`} style={{ flex: 1, flexDirection: "row", alignItems: "center", gap: 10, paddingVertical: 8 }}>
                <View style={{ flex: 1 }}>
                  <AppText variant="body" weight={700} color={gone ? "textMuted" : "text"} numberOfLines={1}>{p.title || "이름 없음"}</AppText>
                  <AppText variant="small" color="textMuted">
                    {`${p.month === null ? "고정" : "예상"}${p.day ? ` · ${p.day}일` : ""}${st === "done" ? " · 나갔어요" : st === "before" ? " · 자산에 이미 반영" : ""}`}
                  </AppText>
                </View>
                <AppText variant="body" weight={800} color={gone ? "textMuted" : "text"}>{won(p.amount)}</AppText>
              </Pressable>
            </View>
          );
        })}
        <View style={{ flexDirection: "row", gap: 8, marginTop: 18, alignItems: "flex-start" }}>
          <Lock size={14} color={c.textMuted} />
          <AppText variant="small" color="textMuted" style={{ flex: 1 }}>
            자산은 나만 볼 수 있어요. 자산 금액을 고친 날보다 앞선 고정 지출은 이미 빠져나간 걸로 봐요. 그 뒤에 나간 지출은 자산 금액을 고치거나, 금액에 이미 반영했다면 동그라미를 눌러 표시해 주세요.
          </AppText>
        </View>
      </ScrollView>
      {sheet?.kind === "account" ? <AccountSheet item={sheet.item} onClose={() => setSheet(null)} notice={notice} /> : null}
      {sheet?.kind === "plan" ? <PlanSheet item={sheet.item} monthly={sheet.monthly} month={month} onClose={() => setSheet(null)} notice={notice} /> : null}
      {toast}
    </View>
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

/** A labelled text field that keeps its own text (see useOwnText: values sent back mixed up Korean letters). */
function Field({ label, value, onChange, placeholder, numeric }: { label: string; value: string; onChange: (s: string) => void; placeholder: string; numeric?: boolean }) {
  const { c } = useTheme();
  return (
    <View style={{ gap: 4 }}>
      <AppText variant="helper" weight={700} color="textSecondary">{label}</AppText>
      <TextInput defaultValue={value} onChangeText={onChange} placeholder={placeholder} placeholderTextColor={c.textPlaceholder} accessibilityLabel={label}
        keyboardType={numeric ? "number-pad" : "default"}
        style={{ height: 48, paddingHorizontal: 14, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, color: c.text, fontFamily: fontFamily(numeric ? 700 : 400), fontSize: tokens.type.bodyLg.size, outlineStyle: "none" as never }} />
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
        <Field label="지금 금액 (원)" value={amount} onChange={setAmount} placeholder="예: 1500000" numeric />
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

function PlanSheet({ item, monthly: startMonthly, month, onClose, notice }: { item?: MoneyPlan; monthly: boolean; month: string; onClose: () => void; notice: (s: string) => void }) {
  const { c } = useTheme();
  const [title, setTitle] = useState(item?.title ?? "");
  const [amount, setAmount] = useState(item ? String(item.amount) : "");
  const [day, setDay] = useState(item?.day ? String(item.day) : "");
  const [monthly, setMonthly] = useState(startMonthly);
  const [asking, setAsking] = useState(false);
  const save = () => {
    const n = parseWon(amount);
    const d = day.trim() ? Number(day.replace(/[^0-9]/g, "")) : null;
    if (!title.trim()) return notice("이름을 적어 주세요");
    if (n === null) return notice("금액을 숫자로 적어 주세요");
    if (monthly && !d) return notice("고정 지출은 매달 며칠에 나가는지 적어 주세요");
    if (d !== null && (d < 1 || d > 31)) return notice("날짜는 1일부터 31일까지예요");
    saveMoneyPlan({ id: item?.id, title: title.trim(), amount: n, day: d, month: monthly ? null : item?.month ?? month });
    onClose();
  };
  return (
    <BottomSheet visible onClose={onClose} title={item ? "지출 고치기" : monthly ? "고정 지출 추가" : "예상 지출 추가"}>
      <View style={{ gap: 12 }}>
        <View style={{ flexDirection: "row", gap: 8 }}>
          {([[true, "고정 (매달)"], [false, "예상 (이번 달만)"]] as const).map(([v, label]) => (
            <Pressable key={label} onPress={() => setMonthly(v)} accessibilityRole="radio" accessibilityState={{ checked: monthly === v }} accessibilityLabel={label}
              style={{ flex: 1, height: 40, borderRadius: 20, alignItems: "center", justifyContent: "center", backgroundColor: monthly === v ? c.selectedBg : c.surfaceButton }}>
              <AppText variant="helper" weight={700} color={monthly === v ? "onSelected" : "text"}>{label}</AppText>
            </Pressable>
          ))}
        </View>
        <Field label="이름" value={title} onChange={setTitle} placeholder={monthly ? "예: 월세, 통신비, 넷플릭스" : "예: 친구 생일 선물"} />
        <Field label="금액 (원)" value={amount} onChange={setAmount} placeholder="예: 17000" numeric />
        <Field label={monthly ? "매달 며칠" : "며칠 (몰라도 돼요)"} value={day} onChange={setDay} placeholder="예: 25" numeric />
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
