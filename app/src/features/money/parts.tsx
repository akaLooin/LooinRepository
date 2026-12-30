import { Pressable } from "react-native";
import { AppText, Bus, CreditCard, Ellipsis, Gift, House, Shield, ShoppingBag, Smartphone, Tv, Utensils } from "../../components";
import { useTheme } from "../../theme";

/** Shared by the 자산 page and its 기록 list. */
export const CATEGORY_ICONS: Record<string, typeof House> = {
  home: House, phone: Smartphone, sub: Tv, insure: Shield, loan: CreditCard, move: Bus, food: Utensils, life: ShoppingBag, gift: Gift, etc: Ellipsis,
};
export const WD = "일월화수목금토";

export function Chip({ label, on, onPress, small, icon: Icon }: { label: string; on: boolean; onPress: () => void; small?: boolean; icon?: typeof House }) {
  const { c } = useTheme();
  return (
    <Pressable onPress={onPress} accessibilityRole="radio" accessibilityState={{ checked: on }} accessibilityLabel={label}
      style={{ flexDirection: "row", alignItems: "center", gap: 4, height: small ? 30 : 32, paddingHorizontal: small ? 10 : 12, borderRadius: 16, backgroundColor: on ? c.selectedBg : c.surface }}>
      {Icon ? <Icon size={13} color={on ? c.onSelected : c.textSecondary} /> : null}
      <AppText variant="small" weight={700} color={on ? "onSelected" : "textSecondary"}>{label}</AppText>
    </Pressable>
  );
}
