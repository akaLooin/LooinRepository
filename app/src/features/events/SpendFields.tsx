import { Pressable, TextInput, View } from "react-native";
import { AppText, CreditCard } from "../../components";
import { useDB } from "../../data/store";
import type { MoneyAccount } from "../../data/types";
import { commaDigits, mainAccount, parseWon } from "../../lib/money";
import { fontFamily, tokens, useTheme } from "../../theme";

const accountsOf = (d: { money_accounts: MoneyAccount[] }) => d.money_accounts;

/**
 * 지출 금액 · 지출 계좌 (user, 2026-12-12): shown under the description of an event in the 지출 캘린더, instead of
 * writing them into the description. No amount = not a spending; no account = the 주 계좌. In one time of
 * a repeat the 주 계좌 is written by its id, since nothing there means "as the repeat".
 */
export function SpendFields({ amount, accountId, oneOfRepeat, onChange }: { amount?: number | null; accountId?: string | null; oneOfRepeat?: boolean; onChange: (patch: { spendAmount?: number | null; spendAccountId?: string | null }) => void }) {
  const { c } = useTheme();
  const accounts = [...useDB(accountsOf)].sort((a, b) => a.sortOrder - b.sortOrder);
  const main = mainAccount(accounts);
  const picked = accountId && accountId !== main?.id && accounts.some((a) => a.id === accountId) ? accountId : null;
  const chip = (id: string | null, label: string) => {
    const on = picked === id;
    return (
      <Pressable key={id ?? "main"} onPress={() => onChange({ spendAccountId: id ?? (oneOfRepeat ? main?.id ?? null : null) })} accessibilityRole="radio" accessibilityState={{ checked: on }} accessibilityLabel={`지출 계좌 ${label}`}
        style={{ height: 30, paddingHorizontal: 10, borderRadius: 15, justifyContent: "center", backgroundColor: on ? c.selectedBg : c.surfaceButton }}>
        <AppText variant="small" weight={700} color={on ? "onSelected" : "textSecondary"}>{label}</AppText>
      </Pressable>
    );
  };
  return (
    <View style={{ marginTop: 8, padding: 12, gap: 10, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput }}>
      <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
        <CreditCard size={20} color={c.textMuted} />
        <AppText variant="body" weight={700} numberOfLines={1} style={{ flexShrink: 0 }}>지출 금액</AppText>
        <TextInput value={amount ? commaDigits(String(amount)) : ""} onChangeText={(t) => onChange({ spendAmount: parseWon(t) })}
          placeholder="0" placeholderTextColor={c.textPlaceholder} keyboardType="number-pad" accessibilityLabel="지출 금액 (원)"
          style={{ flex: 1, minWidth: 0, textAlign: "right", outlineStyle: "none" as never, fontFamily: fontFamily(700), fontSize: tokens.type.bodyLg.size, color: c.text, paddingVertical: 6 }} />
        <AppText variant="body" color="textSecondary" style={{ flexShrink: 0 }}>원</AppText>
      </View>
      <View style={{ gap: 6 }}>
        <AppText variant="helper" weight={700} color="textSecondary">지출 계좌</AppText>
        {accounts.length ? (
          <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 6 }}>
            {chip(null, `주 계좌${main ? ` (${main.name || "이름 없음"})` : ""}`)}
            {accounts.filter((a) => a.id !== main?.id).map((a) => chip(a.id, a.name || "이름 없음"))}
          </View>
        ) : (
          <AppText variant="small" color="textMuted">자산에 계좌를 더하면 여기서 고를 수 있어요</AppText>
        )}
      </View>
      <AppText variant="small" color="textMuted">지출 캘린더의 일정이라 금액을 적으면 자산의 지출로 들어가요. 립마크에만 저장되고 구글 캘린더에는 올라가지 않아요</AppText>
    </View>
  );
}
