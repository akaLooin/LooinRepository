import { router } from "expo-router";
import { FlatList, Pressable, View } from "react-native";
import { AppText, Plus, ScreenHeader } from "../../components";
import { selectNotes, useDB } from "../../data/store";
import type { Note } from "../../data/types";
import { goBack } from "../../lib/nav";
import { tokens, useInsets, useTheme } from "../../theme";

/** The first line of a note when it has no title. */
export const noteTitle = (n: Pick<Note, "title" | "body">) => n.title.trim() || n.body.trim().split("\n")[0].slice(0, 40) || "빈 메모";
const when = (iso: string) => {
  const d = new Date(iso);
  const t = new Date();
  return d.toDateString() === t.toDateString()
    ? `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`
    : `${d.getFullYear() === t.getFullYear() ? "" : `${d.getFullYear()}. `}${d.getMonth() + 1}. ${d.getDate()}.`;
};

/**
 * 메모장 (메인 앱, user 2026-12-07): many notes, not one page. Opened by swiping left to right on 홈 or 달력 (not on
 * the calendar itself). Pinned notes first, then the latest changed; a tap opens one, + starts a new one.
 */
export function NotesScreen() {
  const { c } = useTheme();
  const insets = useInsets();
  return (
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: insets.top }}>
      <ScreenHeader title="메모장" onBack={() => goBack("/")} />
      <NotesList onOpen={(id) => router.push(`/notes/${id}` as never)} />
    </View>
  );
}

/** The notes, a tap opens one (`onOpen("new")` starts one). Used by the side panel and the /notes page. */
export function NotesList({ onOpen }: { onOpen: (id: string) => void }) {
  const { c } = useTheme();
  const insets = useInsets();
  const notes = useDB(selectNotes);
  const G = tokens.layout.gutter;
  return (
    <View style={{ flex: 1 }}>
      <FlatList
        data={notes}
        keyExtractor={(n) => n.id}
        contentContainerStyle={{ paddingHorizontal: G, paddingBottom: insets.bottom + 90, gap: 10 }}
        keyboardShouldPersistTaps="handled"
        ListEmptyComponent={<AppText variant="body" color="textMuted" center style={{ paddingVertical: 60 }}>아직 메모가 없어요. 오른쪽 아래 + 를 눌러 적어 보세요.</AppText>}
        renderItem={({ item: n }) => (
          <Pressable onPress={() => onOpen(n.id)} accessibilityRole="button" accessibilityLabel={`메모 ${noteTitle(n)}`}
            style={({ pressed }) => ({ padding: 14, borderRadius: tokens.radius.lg, backgroundColor: pressed ? c.surfaceRow : c.surface, borderLeftWidth: n.color ? 4 : 0, borderLeftColor: n.color ?? "transparent", gap: 4 })}>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 6 }}>
              {n.pinned ? <AppText variant="small">📌</AppText> : null}
              <AppText variant="body" weight={700} numberOfLines={1} style={{ flex: 1 }}>{noteTitle(n)}</AppText>
              <AppText variant="small" color="textMuted">{when(n.updatedAt)}</AppText>
            </View>
            {n.body.trim() && n.title.trim() ? <AppText variant="small" color="textSecondary" numberOfLines={2}>{n.body.trim()}</AppText> : null}
          </Pressable>
        )}
      />
      <Pressable onPress={() => onOpen("new")} accessibilityRole="button" accessibilityLabel="새 메모"
        style={{ position: "absolute", right: G, bottom: insets.bottom + 24, width: 56, height: 56, borderRadius: 28, backgroundColor: c.accent, alignItems: "center", justifyContent: "center" }}>
        <Plus size={26} color={c.bg} strokeWidth={2.6} />
      </Pressable>
    </View>
  );
}
