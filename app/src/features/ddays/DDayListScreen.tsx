import { goBack } from "../../lib/nav";
import { useInsets } from "../../theme";
import { router } from "expo-router";
import { View } from "react-native";
import { AddPill, AppText, Lock, PillRow, ReorderableList, ScreenHeader, DragScrollView } from "../../components";
import { ddayLabel, isDDayToday, reorderDDays, selectDDays, useDB } from "../../data/store";
import { bySoonest } from "../../data/dday";
import { tokens, useTheme } from "../../theme";
import { DESIGN_TRIAL } from "../../lib/variant";

/** S21. The first D-day others can see is the one shown on the home screen. Hold and drag to reorder. */
export function DDayListScreen() {
  const { c } = useTheme();
  const insets = useInsets();
  const stored = useDB(selectDDays);
  // 메인 앱: soonest first, by itself (user, 2026-12-08); the copy app keeps the order you drag
  const ddays = DESIGN_TRIAL ? bySoonest(stored) : stored;
  return (
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: insets.top }}>
      <ScreenHeader title="디데이 관리" onBack={() => goBack("/")} />
      <DragScrollView contentContainerStyle={{ padding: tokens.layout.gutter, gap: 12, paddingBottom: 40 }}>
        <AppText variant="helper" color="textMuted">{DESIGN_TRIAL ? "다가오는 날이 빠른 순서로 저절로 놓여요. 지난 날은 맨 아래에 있어요. 눌러서 고쳐요." : "눌러서 고치고, 길게 눌러 끌면 순서가 바뀌어요. 맨 위의 공개 디데이가 홈에 보여요."}</AppText>
        <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", marginTop: 12 }}>
          <AppText variant="bodyLg" weight={700}>{DESIGN_TRIAL ? "세고 있는 날" : "디데이"}</AppText>
          <AddPill onPress={() => router.push("/ddays/new" as never)} />
        </View>
        {ddays.length === 0 ? <AppText variant="body" color="textMuted" style={{ paddingVertical: 20 }}>아직 디데이가 없어요. 시험, 기념일, 마감일을 추가해 보세요.</AppText> : null}
        <ReorderableList items={ddays} keyOf={(d) => d.id} labelOf={(d) => d.title} gap={12} onReorder={reorderDDays} fixed={() => DESIGN_TRIAL}
          renderItem={(d, drag) => (
            <PillRow title={d.title} right={ddayLabel(d)} rightColor="dday" rightNeon={isDDayToday(d)} {...drag}
              left={d.isPrivate ? <Lock size={16} color={c.textMuted} fill={c.textMuted} /> : undefined}
              onPress={() => router.push(`/ddays/${d.id}` as never)} />
          )} />
      </DragScrollView>
    </View>
  );
}
