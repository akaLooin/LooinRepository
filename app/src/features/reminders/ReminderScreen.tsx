import { goBack } from "../../lib/nav";
import { useInsets } from "../../theme";
import { useState } from "react";
import { Platform, Pressable, ScrollView, View } from "react-native";
import { AddPill, AppText, Bell, BottomSheet, Button, PillRow, Plus, ScreenHeader, TimeGrid, Toggle, Trash2, useToast, X } from "../../components";
import { DESIGN_TRIAL } from "../../lib/variant";
import { ensurePermission, replanNotifications } from "../../data/notifications";
import { partOfDay } from "../../lib/notificationPlan";
import { NotificationCheck } from "./NotificationCheck";
import { formatTime, setPref, usePrefs } from "../../data/prefs";
import { addReminder, deleteReminder, selectReminders, setReminderTime, useDB } from "../../data/store";
import { tokens, useTheme } from "../../theme";

// 아침·점심·저녁 in one tap (user, 2026-12-11)
const PRESETS: [string, string][] = [["아침", "08:00"], ["점심", "12:30"], ["저녁", "21:00"]];
const asDate = (hhmm: string) => { const [h, m] = hhmm.split(":").map(Number); const d = new Date(); d.setHours(h, m, 0, 0); return d; };

/** S22: times of day when the phone reminds you of today's to-dos. */
export function ReminderScreen() {
  const { c } = useTheme();
  const insets = useInsets();
  const reminders = useDB(selectReminders);
  const { use24h } = usePrefs();
  const [open, setOpen] = useState(false);
  const [time, setTime] = useState({ h: 9, m: 0 });
  const [toast, notice] = useToast();

  const p = usePrefs();
  const [editing, setEditing] = useState<string | null>(null); // a time being changed, else a new one
  const sorted = [...reminders].sort((a, b) => a.timeOfDay.localeCompare(b.timeOfDay));
  const askPermission = async () => {
    if (Platform.OS === "web") return notice("알림은 폰 앱에서만 울려요");
    if (!(await ensurePermission())) notice("알림 권한이 꺼져 있어요. 폰 설정에서 켜 주세요");
  };
  const addAt = async (hhmm: string) => {
    if (!addReminder(hhmm)) return notice("이미 있는 시간이에요");
    await askPermission();
  };
  const add = async () => {
    setOpen(false);
    const hhmm = `${String(time.h).padStart(2, "0")}:${String(time.m).padStart(2, "0")}`;
    if (editing) { if (!setReminderTime(editing, hhmm)) notice("이미 있는 시간이에요"); setEditing(null); return; }
    await addAt(hhmm);
  };
  const editAt = (id: string, hhmm: string) => {
    const [h, m] = hhmm.split(":").map(Number);
    setTime({ h, m }); setEditing(id); setOpen(true);
  };
  const pause = (id: string, off: boolean) => {
    const rest = p.remindersPaused.filter((x) => x !== id);
    setPref("remindersPaused", off ? [...rest, id] : rest);
    replanNotifications();
  };
  const switchAll = (v: boolean) => {
    setPref("dailyReminders", v);
    replanNotifications();
    if (v && reminders.length) askPermission();
  };

  return (
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: insets.top }}>
      <ScreenHeader title={DESIGN_TRIAL ? "하루 알림" : "리마인더 관리"} onBack={() => goBack("/")} />
      <ScrollView contentContainerStyle={{ padding: tokens.layout.gutter, gap: 12, paddingBottom: 40 }}>
        {DESIGN_TRIAL ? (
          // 메인 앱 (user, 2026-11-23; 12-11: an on/off switch, 아침·점심·저녁 in one tap, each time with its own switch
          // and a tap to change it)
          <>
            <View style={{ padding: 16, gap: 10, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
              <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
                <Bell size={20} color={c.text} />
                <AppText variant="bodyLg" weight={800} style={{ flex: 1 }}>하루 알림</AppText>
                <Toggle value={p.dailyReminders} onChange={switchAll} label="하루 알림 켜기" />
              </View>
              <AppText variant="small" color="textMuted">고른 시간마다 매일, 그날 아직 남은 할 일이 몇 개인지 알려 줘요.</AppText>
            </View>
            {p.dailyReminders ? (
              <>
                <AppText variant="helper" weight={700} color="textSecondary" style={{ marginTop: 6 }}>한 번에 넣기</AppText>
                <View style={{ flexDirection: "row", gap: 8 }}>
                  {PRESETS.map(([label, hhmm]) => {
                    const has = reminders.some((r) => r.timeOfDay === hhmm);
                    return (
                      <Pressable key={hhmm} onPress={() => (has ? notice("이미 있는 시간이에요") : addAt(hhmm))} accessibilityRole="button" accessibilityLabel={`${label} ${hhmm} 넣기`}
                        accessibilityState={{ selected: has }}
                        style={{ flex: 1, alignItems: "center", gap: 2, paddingVertical: 10, borderRadius: tokens.radius.md, backgroundColor: has ? c.accent : c.surface }}>
                        <AppText variant="helper" weight={800} raw={has ? c.onAccent : undefined}>{label}</AppText>
                        <AppText variant="small" raw={has ? c.onAccent : c.textMuted}>{formatTime(asDate(hhmm), use24h)}</AppText>
                      </Pressable>
                    );
                  })}
                </View>
                <AppText variant="helper" weight={700} color="textSecondary" style={{ marginTop: 6 }}>알림 시간</AppText>
                {sorted.map((r) => {
                  const on = !p.remindersPaused.includes(r.id);
                  return (
                    <View key={r.id} style={{ flexDirection: "row", alignItems: "center", gap: 12, paddingLeft: 16, paddingRight: 10, minHeight: 60, borderRadius: tokens.radius.lg, backgroundColor: c.surface }}>
                      <Pressable onPress={() => editAt(r.id, r.timeOfDay)} accessibilityRole="button" accessibilityLabel={`${partOfDay(r.timeOfDay)} ${r.timeOfDay}, 시간 바꾸기`} style={{ flex: 1, paddingVertical: 8 }}>
                        <AppText variant="small" weight={700} color="textMuted">{partOfDay(r.timeOfDay)}</AppText>
                        <AppText variant="bodyLg" weight={800} color={on ? "text" : "textMuted"} style={{ fontSize: 20 }}>{formatTime(asDate(r.timeOfDay), use24h)}</AppText>
                      </Pressable>
                      <Toggle value={on} onChange={(v) => pause(r.id, !v)} label={`${r.timeOfDay} 알림 켜기`} />
                      <Pressable onPress={() => { deleteReminder(r.id); pause(r.id, false); }} hitSlop={8} accessibilityRole="button" accessibilityLabel={`${r.timeOfDay} 알림 빼기`}
                        style={{ width: 30, height: 30, borderRadius: 15, backgroundColor: c.surfaceStrong, alignItems: "center", justifyContent: "center" }}>
                        <X size={15} color={c.text} />
                      </Pressable>
                    </View>
                  );
                })}
                {reminders.length === 0 ? <AppText variant="body" color="textMuted">아직 시간이 없어요. 위에서 아침·점심·저녁을 눌러 넣거나 원하는 시간을 더해 보세요.</AppText> : null}
                <Pressable onPress={() => { setEditing(null); setOpen(true); }} accessibilityRole="button" accessibilityLabel="원하는 시간 추가"
                  style={{ alignSelf: "flex-start", flexDirection: "row", alignItems: "center", gap: 6, height: 40, paddingHorizontal: 16, borderRadius: 20, backgroundColor: c.text }}>
                  <Plus size={16} color={c.bg} strokeWidth={2.6} />
                  <AppText variant="helper" weight={700} raw={c.bg}>원하는 시간 추가</AppText>
                </Pressable>
              </>
            ) : <AppText variant="body" color="textMuted">꺼져 있어요. 켜면 정해 둔 시간에 다시 알려 줘요.</AppText>}
          </>
        ) : (
        <>
        <AppText variant="helper" color="textMuted">정한 시간마다 매일, 그날 남은 할 일을 알려 줘요.</AppText>
        <View style={{ flexDirection: "row", alignItems: "center", justifyContent: "space-between", marginTop: 12 }}>
          <AppText variant="bodyLg" weight={700}>리마인더</AppText>
          <AddPill onPress={() => setOpen(true)} />
        </View>
        {reminders.length === 0 ? <AppText variant="body" color="textMuted" style={{ paddingVertical: 20 }}>아직 리마인더가 없어요. 아침이나 저녁 시간을 추가해 보세요.</AppText> : null}
        {reminders.map((r) => (
          <View key={r.id} style={{ flexDirection: "row", alignItems: "center", gap: 8 }}>
            <View style={{ flex: 1 }}><PillRow title={`매일 ${formatTime(asDate(r.timeOfDay), use24h)}`} right="" /></View>
            <Pressable onPress={() => deleteReminder(r.id)} hitSlop={8} accessibilityRole="button" accessibilityLabel={`${r.timeOfDay} 리마인더 삭제`}
              style={{ width: 44, height: 44, alignItems: "center", justifyContent: "center" }}>
              <Trash2 size={20} color={c.textMuted} />
            </Pressable>
          </View>
        ))}
        </>
        )}
        <NotificationCheck notice={notice} />
      </ScrollView>
      <BottomSheet visible={open} onClose={() => setOpen(false)} title={DESIGN_TRIAL ? (editing ? "시간 바꾸기" : "알림 받을 시간") : "리마인더 시간"}>
        <TimeGrid hour={time.h} minute={time.m} onChange={(h, m) => setTime({ h, m })} />
        <View style={{ marginTop: 20 }}><Button kind="sheetBlock" label="완료" onPress={add} /></View>
      </BottomSheet>
      {toast}
    </View>
  );
}
