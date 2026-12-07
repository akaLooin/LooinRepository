import { useLocalSearchParams } from "expo-router";
import { useEffect, useRef, useState } from "react";
import { Pressable, ScrollView, TextInput, View } from "react-native";
import { AppText, ConfirmDialog, ScreenHeader, Trash2 } from "../../components";
import { deleteNote, saveNote, useDB } from "../../data/store";
import { goBack } from "../../lib/nav";
import { fontFamily, tokens, useInsets, useTheme } from "../../theme";

const COLORS = [null, "#FF6B81", "#FFB347", "#FFE066", "#00C896", "#3DA5F4", "#B39DDB"];

/**
 * One note: a title and the text. It keeps itself as it is typed (a moment after the last key, and on leaving); a new
 * note that stays empty is never kept. 📌 keeps it at the top of the list.
 */
export function NoteEditScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  return <NoteEditor noteId={id} onDone={() => goBack("/notes")} />;
}

/** One note's editor; `noteId` "new" starts one. Used by the side panel and the /notes/[id] page. */
export function NoteEditor({ noteId: param, onDone, inPanel }: { noteId: string; onDone: () => void; inPanel?: boolean }) {
  const { c } = useTheme();
  const insets = useInsets();
  const existing = useDB((d) => (param && param !== "new" ? d.notes.find((n) => n.id === param) : undefined));
  // the inputs keep their own text (like the other fields of the main app: values sent back mixed up Korean letters)
  const text = useRef({ title: existing?.title ?? "", body: existing?.body ?? "" });
  const id = useRef<string | undefined>(existing?.id);
  const [pinned, setPinned] = useState(!!existing?.pinned);
  const [color, setColor] = useState<string | null>(existing?.color ?? null);
  const [asking, setAsking] = useState(false);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const gone = useRef(false);

  const keep = (extra: { pinned?: boolean; color?: string | null } = {}) => {
    if (gone.current) return;
    const { title, body } = text.current;
    if (!id.current && !title.trim() && !body.trim()) return; // nothing written yet
    id.current = saveNote({ id: id.current, title, body, pinned, color, ...extra });
  };
  const soon = () => { if (timer.current) clearTimeout(timer.current); timer.current = setTimeout(() => keep(), 600); };
  // leaving keeps what was typed last
  useEffect(() => () => { if (timer.current) clearTimeout(timer.current); keep(); }, []); // eslint-disable-line react-hooks/exhaustive-deps

  const G = tokens.layout.gutter;
  return (
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: inPanel ? 0 : insets.top }}>
      <ScreenHeader title="메모" onBack={onDone} right={{ label: "완료", onPress: onDone }} />
      <ScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={{ paddingHorizontal: G, paddingBottom: insets.bottom + 40 }}>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 8, marginBottom: 6 }}>
          <Pressable onPress={() => { setPinned(!pinned); keep({ pinned: !pinned }); }} accessibilityRole="switch" accessibilityState={{ checked: pinned }} accessibilityLabel="맨 위에 고정"
            style={{ height: 32, paddingHorizontal: 12, borderRadius: 16, justifyContent: "center", backgroundColor: pinned ? c.selectedBg : c.surface }}>
            <AppText variant="small" weight={600} color={pinned ? "onSelected" : "text"}>📌 고정</AppText>
          </Pressable>
          <View style={{ flex: 1, flexDirection: "row", gap: 6, justifyContent: "flex-end" }}>
            {COLORS.map((col) => (
              <Pressable key={col ?? "none"} onPress={() => { setColor(col); keep({ color: col }); }} accessibilityRole="radio" accessibilityState={{ checked: color === col }} accessibilityLabel={col ? `색 ${col}` : "색 없음"}
                style={{ width: 22, height: 22, borderRadius: 11, backgroundColor: col ?? "transparent", borderWidth: color === col ? 2.5 : 1, borderColor: color === col ? c.text : c.divider }} />
            ))}
          </View>
        </View>
        <TextInput defaultValue={text.current.title} onChangeText={(t) => { text.current.title = t; soon(); }} placeholder="제목" placeholderTextColor={c.textPlaceholder}
          accessibilityLabel="메모 제목" maxLength={100} autoFocus={!existing} returnKeyType="next"
          style={{ outlineStyle: "none" as never, fontFamily: fontFamily(700), fontSize: 22, color: c.text, paddingVertical: 10 }} />
        <TextInput defaultValue={text.current.body} onChangeText={(t) => { text.current.body = t; soon(); }} placeholder="내용을 적어 보세요" placeholderTextColor={c.textPlaceholder}
          accessibilityLabel="메모 내용" multiline maxLength={20000} textAlignVertical="top"
          style={{ outlineStyle: "none" as never, fontFamily: fontFamily(400), fontSize: tokens.type.bodyLg.size, lineHeight: tokens.type.bodyLg.size * 1.6, color: c.text, minHeight: 320, paddingVertical: 6 }} />
        {existing || id.current ? (
          <Pressable onPress={() => setAsking(true)} accessibilityRole="button" accessibilityLabel="메모 지우기"
            style={{ flexDirection: "row", alignItems: "center", justifyContent: "center", gap: 8, height: 46, marginTop: 24, borderRadius: 23, borderWidth: 1, borderColor: c.danger }}>
            <Trash2 size={18} color={c.danger} />
            <AppText variant="body" weight={700} color="danger">메모 지우기</AppText>
          </Pressable>
        ) : null}
      </ScrollView>
      <ConfirmDialog visible={asking} message="이 메모를 지울까요?" cancel="취소" ok="지우기" danger onCancel={() => setAsking(false)}
        onOk={() => { setAsking(false); gone.current = true; if (timer.current) clearTimeout(timer.current); if (id.current) deleteNote(id.current); onDone(); }} />
    </View>
  );
}
