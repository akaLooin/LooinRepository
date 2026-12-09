import { goBack } from "../../lib/nav";
import { useDesignScale, useInsets } from "../../theme";
import { onKeyboard } from "../../lib/keyboardEvents";
import { useLocalSearchParams } from "expo-router";
import AsyncStorage from "@react-native-async-storage/async-storage";
import { useEffect, useRef, useState } from "react";
import { Platform, Pressable, ScrollView, TextInput, View, type ScrollViewInstance } from "react-native";
import Svg, { Circle } from "react-native-svg";
import {
  AppText, BottomSheet, Button, ChevronDown, ConfirmDialog, ZoomPhoto, Image, MoodGauge, MoodMark, KeyboardSpacer, RadioCheck, ScreenHeader, Slider, SmilePlus, Sticker, StoredImage, Thermometer,
  useToast, VisibilityIcon, Music, VisibilityTiles, VISIBILITY_WORD, type Visibility, Droplet, Stamp, RomanceGauge, ROMANCE_STAGES, romanceStage,
} from "../../components";
import { saveDiary, selectDiary, useDB } from "../../data/store";
import { reactionsOnMine, type Reaction } from "../../data/social";
import { pickPhoto } from "../../lib/photos";
import { parseDay, today, weekday } from "../../lib/dates";
import { contrast, fontFamily, tokens, useTheme } from "../../theme";
import { VISIBILITY_LABEL } from "../categories/CategoryEditScreen";
import { ReactionSheet } from "../social/ReactionSheet";
import { DIARY_COLORS } from "./colors";
import { DESIGN_TRIAL } from "../../lib/variant";
import type { DiarySong } from "../../data/types";
import { SongRow } from "./song";

const ORDER: Visibility[] = ["public", "followers", "partial", "private"];
const WD = "일월화수목금토";

/**
 * S09, as in the user's recording of the original: the mood on top is a sticker (or an emoji) picked from the panel,
 * with its 기분 온도 (0–100°) under it; name, date and who can see it; the text; photos full width with a "−" to take
 * them out. At the bottom: background colour (a big grid, previewed live, 확인 to keep), photo, 기분 온도 (original:
 * the sticker is picked on top, the temperature from the bottom button, user's correction). Closing with changes
 * asks whether to leave without a 임시 저장 (draft kept on this phone and offered back next time; user's request).
 */
export function DiaryScreen() {
  const params = useLocalSearchParams<{ date: string }>();
  const date = params.date && params.date !== "today" ? params.date : today();
  const { c } = useTheme();
  const insets = useInsets();
  const existing = useDB(selectDiary(date));
  const profile = useDB((d) => d.profile);
  const [emoji, setEmoji] = useState(existing?.emoji);
  const [temp, setTemp] = useState<number | null | undefined>(existing?.moodTemp);
  // the writing keeps its own text (user, 2026-12-09: a long diary got slow to type): a value sent back on every
  // letter re-drew the whole page and the field each time; now the text lives in a ref and the field only gets it
  // again (a new key) when a 임시 저장 is brought back
  const body = useRef(existing?.body ?? "");
  const [bodyKey, setBodyKey] = useState(0);
  const setBody = (v: string) => { body.current = v; };
  const [visibility, setVisibility] = useState<Visibility>(existing?.visibility ?? "private");
  const [bg, setBg] = useState<string | undefined>(existing?.backgroundColor);
  const [images, setImages] = useState<string[]>(existing?.imagePaths ?? []);
  // 오늘의 노래 (메인 앱, user 2026-12-09): null = taken away, undefined = never set
  const [song, setSong] = useState<DiarySong | null | undefined>(existing?.song);
  const [songDraft, setSongDraft] = useState<DiarySong>({ title: "" });
  const [songKey, setSongKey] = useState(0); // the song fields start afresh each time the sheet opens
  const [sheet, setSheet] = useState<null | "mood" | "temp" | "visibility" | "color" | "song">(null);
  const [draftBg, setDraftBg] = useState<string | undefined>(bg);
  const [draftTemp, setDraftTemp] = useState(50);
  const [asking, setAsking] = useState(false);
  const [toast, notice] = useToast();
  // stickers and emoji friends left on this diary (shown under it, with who sent them)
  const [received, setReceived] = useState<Reaction[]>([]);
  useEffect(() => {
    if (!existing) return;
    let alive = true;
    reactionsOnMine(date, date).then((r) => { if (alive) setReceived(r.diaries[existing.id] ?? []); }).catch(() => {});
    return () => { alive = false; };
  }, [date, existing?.id]); // eslint-disable-line react-hooks/exhaustive-deps

  // 임시 저장: a draft kept on this phone per day, offered back when the diary is opened again
  const draftKey = `todomate:diary-draft:${date}`;
  useEffect(() => {
    AsyncStorage.getItem(draftKey).then((v) => {
      if (!v) return;
      const d = JSON.parse(v) as { emoji?: string; temp?: number | null; body: string; visibility: Visibility; bg?: string; images: string[]; song?: DiarySong | null };
      setEmoji(d.emoji); setTemp(d.temp ?? undefined); setBody(d.body ?? ""); setBodyKey((k) => k + 1); setVisibility(d.visibility ?? "private"); setBg(d.bg); setImages(d.images ?? []);
      if (d.song !== undefined) setSong(d.song);
      notice("임시 저장한 일기를 불러왔어요");
    }).catch(() => {});
  }, [draftKey]); // eslint-disable-line react-hooks/exhaustive-deps
  const saveDraft = () => AsyncStorage.setItem(draftKey, JSON.stringify({ emoji, temp, body: body.current, visibility, bg, images, song })).catch(() => {});
  const dropDraft = () => AsyncStorage.removeItem(draftKey).catch(() => {});

  const shownBg = sheet === "color" ? draftBg : bg;
  const background = shownBg ?? c.bg;
  const ink = shownBg ? (contrast(c.checkWhite, shownBg) >= 4.5 ? c.checkWhite : c.onSelected) : c.text;
  const inkMuted = shownBg ? (ink === c.checkWhite ? c.textSecondary : c.surfaceStrong) : c.textMuted;
  const { y, m, d } = parseDay(date);
  const changed = () => (emoji ?? "") !== (existing?.emoji ?? "") || (temp ?? null) !== (existing?.moodTemp ?? null) || body.current !== (existing?.body ?? "")
    || visibility !== (existing?.visibility ?? "private") || (bg ?? "") !== (existing?.backgroundColor ?? "") || images.join() !== (existing?.imagePaths ?? []).join()
    || JSON.stringify(song ?? null) !== JSON.stringify(existing?.song ?? null);
  const done = () => {
    dropDraft();
    saveDiary(date, { emoji, body: body.current.trim(), visibility, backgroundColor: bg, imagePaths: images, ...(temp !== undefined ? { moodTemp: temp } : {}), ...(song !== undefined ? { song } : {}) });
    goBack("/");
  };
  const close = () => (changed() ? setAsking(true) : goBack("/"));

  // 메인 앱: the page takes the picked paper colour (the desk around it stays the app's)
  const page = shownBg ?? c.surface;
  const inkFaint = shownBg ? inkMuted : c.surfaceStrong;
  const paperLine = shownBg ? `${ink}1A` : c.bg;
  const addPhoto = async () => {
    if (images.length >= 4) return notice("사진은 4장까지 넣을 수 있어요");
    const uri = await pickPhoto().catch(() => null);
    if (uri) setImages((xs) => [...xs, uri]);
  };
  const tool = (icon: React.ReactNode, label: string, onPress: () => void) => (
    <Pressable onPress={onPress} accessibilityRole="button" accessibilityLabel={label} style={{ flex: 1, alignItems: "center", gap: 4, paddingVertical: 4 }}>
      {icon}
      <AppText variant="small" weight={600} color="textSecondary">{label}</AppText>
    </Pressable>
  );
  // a long diary (user, 2026-12-09): the writing scrolls inside its own box, and once that box reaches its end the
  // same drag carries on scrolling the page (Android nested scrolling: nestedScrollEnabled on both). The box is as
  // tall as the screen allows (smaller with the keyboard up). Typing makes no animated scrolls any more (they made the
  // text flicker): Android keeps the caret in view by itself; writing at the end only jumps the box to its bottom
  // when the new line would fall out of sight.
  const scroll = useRef<ScrollViewInstance>(null);
  const box = useRef<ScrollViewInstance>(null);
  const at = useRef({ card: 0, boxY: 0, y: 0, boxH: 0, boxTop: 0, caretAtEnd: true, tapY: -1, tapAt: 0 });
  // the page's height with the keyboard closed, and how much the keyboard takes of it (set as it starts to open, so the
  // box and the page can be lined up while it slides up rather than after)
  const [fullH, setFullH] = useState(0);
  const [kb, setKb] = useState(0);
  const [sliding, setSliding] = useState(false); // room under the page while the keyboard slides, so the scroll is not cut short
  const scale = useDesignScale();
  const view = Math.max(0, (fullH || 640) - kb);
  const boxMax = Math.max(180, view - 140);
  const boxShown = () => Math.min(at.current.boxH || boxMax, boxMax);
  const showBox = () => {
    const a = at.current;
    const bottom = a.card + a.boxY + boxShown() + 16;
    if (bottom > a.y + view) scroll.current?.scrollTo({ y: bottom - view, animated: true });
  };
  // a tap on the writing with the keyboard closed (user, 2026-12-09): the tapped line is brought into the box and the
  // box above the keyboard as the keyboard comes up
  const toTappedLine = () => {
    const a = at.current;
    if (a.tapY < 0 || Date.now() - a.tapAt > 1500) return showBox();
    const line = 28;
    if (a.tapY < a.boxTop || a.tapY + line > a.boxTop + boxMax) box.current?.scrollTo({ y: Math.max(0, a.tapY - boxMax * 0.4), animated: true });
    const target = Math.max(0, a.card + a.boxY + boxShown() + 16 - view);
    if (Math.abs(target - a.y) > 2) scroll.current?.scrollTo({ y: target, animated: true });
    a.tapY = -1;
  };
  const kbOpen = useRef(false);
  useEffect(() => onKeyboard(
    (h) => { kbOpen.current = true; setSliding(true); setKb(Math.max(0, h / scale - insets.bottom)); },
    () => { kbOpen.current = false; setKb(0); },
    () => setSliding(false),
  ), [scale, insets.bottom]);
  // once the new box size is laid out, line things up (the keyboard is still sliding)
  useEffect(() => { if (kb > 0) { const t = setTimeout(toTappedLine, 30); return () => clearTimeout(t); } }, [kb]); // eslint-disable-line react-hooks/exhaustive-deps
  const openSong = () => { setSongDraft(song ?? { title: "" }); setSongKey((k) => k + 1); setSheet("song"); };
  const songField = (key: keyof DiarySong, label: string, placeholder: string, extra?: object) => (
    <View style={{ gap: 4 }}>
      <AppText variant="helper" weight={700} color="textSecondary">{label}</AppText>
      {/* keeps its own text (see useOwnText): a value sent back while typing mixed up Korean letters */}
      <TextInput key={`${key}${songKey}`} defaultValue={songDraft[key] ?? ""} onChangeText={(v) => setSongDraft((d) => ({ ...d, [key]: v }))} placeholder={placeholder}
        placeholderTextColor={c.textPlaceholder} accessibilityLabel={label} maxLength={key === "url" ? 500 : 80} {...extra}
        style={{ height: 46, paddingHorizontal: 14, borderRadius: tokens.radius.md, backgroundColor: c.surfaceInput, color: c.text, fontFamily: fontFamily(400), fontSize: tokens.type.body.size, outlineStyle: "none" as never }} />
    </View>
  );
  const sheets = (
    <>
      {DESIGN_TRIAL ? (
        // 오늘의 노래: title (needed), singer, and a link to play it (else ▶ searches YouTube)
        <BottomSheet visible={sheet === "song"} onClose={() => setSheet(null)} title="오늘의 노래">
          <View style={{ gap: 12 }}>
            {songField("title", "제목", "노래 제목")}
            {songField("artist", "가수", "부른 사람 (없어도 돼요)")}
            {songField("url", "들을 링크", "유튜브·멜론·스포티파이 주소 (없어도 돼요)", { autoCapitalize: "none", autoCorrect: false, keyboardType: "url" })}
            <AppText variant="small" color="textMuted">링크가 없으면 ▶를 눌렀을 때 유튜브에서 제목과 가수로 찾아요.</AppText>
            <View style={{ flexDirection: "row", gap: 10 }}>
              {song ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => { setSong(null); setSheet(null); }} /></View> : null}
              <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="확인" onPress={() => {
                const title = songDraft.title.trim();
                if (!title) return notice("노래 제목을 적어 주세요");
                const artist = songDraft.artist?.trim(), url = songDraft.url?.trim();
                setSong({ title, ...(artist ? { artist } : {}), ...(url ? { url } : {}) });
                setSheet(null);
              }} /></View>
            </View>
          </View>
        </BottomSheet>
      ) : null}
      <ReactionSheet visible={sheet === "mood"} current={emoji} onClose={() => setSheet(null)}
        onPick={(v) => { setSheet(null); if (v === emoji) { setEmoji(undefined); setTemp(temp === undefined ? undefined : null); } else setEmoji(v); }} />

      {DESIGN_TRIAL ? (
        // 낭만 농도 (user, 2026-11-23): five words to pick from, then the exact percentage
        <BottomSheet visible={sheet === "temp"} onClose={() => setSheet(null)} title="낭만 농도">
          <AppText center style={{ fontSize: 40, lineHeight: 50, fontFamily: fontFamily(800), marginTop: 4 }} accessibilityLiveRegion="polite">{`${draftTemp}%`}</AppText>
          <AppText center variant="body" color="textSecondary" style={{ marginBottom: 14 }}>{romanceStage(draftTemp)}</AppText>
          <View style={{ flexDirection: "row", gap: 6, marginBottom: 14 }}>
            {ROMANCE_STAGES.map((w, i) => {
              const on = romanceStage(draftTemp) === w;
              return (
                <Pressable key={w} onPress={() => setDraftTemp(i * 20 + 10)} accessibilityRole="radio" accessibilityState={{ checked: on }} accessibilityLabel={w}
                  style={{ flex: 1, height: 52, borderRadius: tokens.radius.md, alignItems: "center", justifyContent: "center", gap: 2, backgroundColor: on ? c.selectedBg : c.surfaceButton }}>
                  <Droplet size={14 + i * 2} color={on ? c.onSelected : tokens.sticker.heart} fill={on ? c.onSelected : tokens.sticker.heart} fillOpacity={0.2 + i * 0.2} />
                  <AppText variant="small" weight={700} raw={on ? c.onSelected : undefined} numberOfLines={1}>{w.split(" ")[0].replace(/한$/, "")}</AppText>
                </Pressable>
              );
            })}
          </View>
          <Slider value={draftTemp} onChange={setDraftTemp} label="낭만 농도" color={tokens.sticker.heart} />
          <View style={{ flexDirection: "row", justifyContent: "space-between", marginBottom: 16 }}>
            <AppText variant="small" color="textMuted">0%</AppText>
            <AppText variant="small" color="textMuted">100%</AppText>
          </View>
          <View style={{ flexDirection: "row", gap: 10 }}>
            {typeof temp === "number" ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => { setTemp(null); setSheet(null); }} /></View> : null}
            <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="확인" onPress={() => { setTemp(draftTemp); setSheet(null); }} /></View>
          </View>
        </BottomSheet>
      ) : (
      <BottomSheet visible={sheet === "temp"} onClose={() => setSheet(null)} title="기분 온도">
        <AppText center style={{ fontSize: 40, lineHeight: 52, fontFamily: fontFamily(700), marginVertical: 8 }} accessibilityLiveRegion="polite">{`${draftTemp}°`}</AppText>
        <Slider value={draftTemp} onChange={setDraftTemp} label="기분 온도" color={tokens.sticker.heart} />
        <View style={{ flexDirection: "row", justifyContent: "space-between", marginBottom: 16 }}>
          <AppText variant="small" color="textMuted">0°</AppText>
          <AppText variant="small" color="textMuted">100°</AppText>
        </View>
        <View style={{ flexDirection: "row", gap: 10 }}>
          {typeof temp === "number" ? <View style={{ flex: 1 }}><Button kind="danger" label="지우기" onPress={() => { setTemp(null); setSheet(null); }} /></View> : null}
          <View style={{ flex: 1 }}><Button kind="sheetPrimary" label="확인" onPress={() => { setTemp(draftTemp); setSheet(null); }} /></View>
        </View>
      </BottomSheet>
      )}
      <BottomSheet visible={sheet === "visibility"} onClose={() => setSheet(null)} title={DESIGN_TRIAL ? "누가 볼 수 있나요" : "공개설정"}>
        {DESIGN_TRIAL ? <VisibilityTiles value={visibility} onChange={(v) => { setVisibility(v); setSheet(null); }} /> : null}
        {(DESIGN_TRIAL ? [] : ORDER).map((v) => (
          <Pressable key={v} onPress={() => { setVisibility(v); setSheet(null); }} accessibilityRole="radio" accessibilityState={{ checked: visibility === v }}
            style={{ flexDirection: "row", alignItems: "center", height: 58, gap: 14 }}>
            <VisibilityIcon value={v} color={c.textMuted} size={22} />
            <AppText variant="bodyLg" style={{ flex: 1 }}>{VISIBILITY_LABEL[v]}</AppText>
            <RadioCheck selected={visibility === v} />
          </Pressable>
        ))}
      </BottomSheet>

      <BottomSheet visible={sheet === "color"} onClose={() => setSheet(null)} title={DESIGN_TRIAL ? "종이 색" : "색상 선택"}>
        <View style={{ flexDirection: "row", flexWrap: "wrap", rowGap: 12 }}>
          {DIARY_COLORS.map((col) => {
            const on = (draftBg ?? null) === col;
            return (
              <Pressable key={col ?? "none"} onPress={() => setDraftBg(col ?? undefined)} accessibilityRole="radio" accessibilityState={{ checked: on }}
                accessibilityLabel={col ? `배경 ${col}` : "배경 없음"} style={{ width: "16.66%", alignItems: "center" }}>
                <View style={{ width: 40, height: 40, borderRadius: 20, alignItems: "center", justifyContent: "center", borderWidth: on ? 2.5 : 0, borderColor: c.text }}>
                  <View style={{ width: on ? 30 : 34, height: on ? 30 : 34, borderRadius: 17, backgroundColor: col ?? c.surfaceButton, alignItems: "center", justifyContent: "center" }}>
                    {col ? null : <View style={{ width: 20, height: 2, backgroundColor: c.textMuted, transform: [{ rotate: "-45deg" }] }} />}
                  </View>
                </View>
              </Pressable>
            );
          })}
        </View>
        <View style={{ marginTop: 20 }}><Button kind="sheetPrimary" label="확인" onPress={() => { setBg(draftBg); setSheet(null); }} /></View>
      </BottomSheet>

      <ConfirmDialog visible={asking} message="임시 저장하지 않고 나갈까요?" cancel="임시 저장" ok="나가기" danger
        onCancel={() => { setAsking(false); saveDraft().then(() => goBack("/")); }}
        onOk={() => { setAsking(false); dropDraft(); goBack("/"); }} />
      {toast}
    </>
  );

  if (DESIGN_TRIAL) return (
    // 메인 앱 (user, 2026-11-23: still too close to the original, rebuild it): a page on the desk. The date in big
    // type on the left, the mood as a stamp on the right corner, 낭만 농도 as a bar under them, then the writing and
    // the photos in a two-column grid; who can see it under the page; a labelled toolbar at the bottom.
    <View style={{ flex: 1, backgroundColor: c.bg, paddingTop: insets.top }}>
      <ScreenHeader title="일기" close onBack={close} right={{ label: "완료", onPress: done }} />
      <ScrollView ref={scroll} contentContainerStyle={{ paddingHorizontal: tokens.layout.gutter, gap: 14, paddingBottom: 40 + (sliding ? kb : 0) }} keyboardShouldPersistTaps="handled"
        nestedScrollEnabled
        onLayout={(ev) => { const h = Math.round(ev.nativeEvent.layout.height); if (!kbOpen.current && Math.abs(h - fullH) > 2) setFullH(h); }} scrollEventThrottle={32}
        onScroll={(ev) => { at.current.y = ev.nativeEvent.contentOffset.y; }}>
        <View onLayout={(ev) => { at.current.card = ev.nativeEvent.layout.y; }} style={{ borderRadius: tokens.radius.lg, backgroundColor: page, padding: 18, gap: 16, minHeight: 440 }}>
          <View style={{ flexDirection: "row", alignItems: "flex-start", gap: 12 }}>
            <View style={{ flex: 1 }}>
              <AppText variant="small" weight={700} raw={inkMuted}>{`${y}년 ${m}월`}</AppText>
              <View style={{ flexDirection: "row", alignItems: "flex-end", gap: 8 }}>
                <AppText raw={ink} style={{ fontFamily: fontFamily(800), fontSize: 44, lineHeight: 50 }}>{String(d)}</AppText>
                <AppText variant="bodyLg" weight={700} raw={ink} style={{ marginBottom: 7 }}>{`${WD[weekday(date)]}요일`}</AppText>
              </View>
            </View>
            {/* 기분 도장: the mood pressed on the corner of the page, a little tilted */}
            <Pressable onPress={() => setSheet("mood")} accessibilityRole="button" accessibilityLabel={emoji ? "기분 도장 바꾸기" : "기분 도장 찍기"}
              style={{ width: 76, height: 76, borderRadius: 38, borderWidth: 2, borderStyle: emoji ? "solid" : "dashed", borderColor: emoji ? tokens.sticker.heart : inkMuted,
                alignItems: "center", justifyContent: "center", transform: [{ rotate: "-10deg" }] }}>
              {emoji ? <MoodMark value={emoji} size={50} /> : (
                <View style={{ alignItems: "center", gap: 2 }}>
                  <Stamp size={22} color={inkMuted} />
                  <AppText variant="small" weight={700} raw={inkMuted}>기분 도장</AppText>
                </View>
              )}
            </Pressable>
          </View>
          <Pressable onPress={() => { setDraftTemp(temp ?? 50); setSheet("temp"); }} accessibilityRole="button"
            accessibilityLabel={typeof temp === "number" ? `낭만 농도 ${temp}%, 바꾸기` : "낭만 농도 정하기"}
            style={{ flexDirection: "row", alignItems: "center", gap: 10, paddingVertical: 10, paddingHorizontal: 12, borderRadius: tokens.radius.md, backgroundColor: paperLine }}>
            <Droplet size={16} color={tokens.sticker.heart} fill={tokens.sticker.heart} fillOpacity={0.5} />
            <AppText variant="helper" weight={700} raw={ink}>낭만 농도</AppText>
            {typeof temp === "number" ? <RomanceGauge value={temp} ink={ink} track={inkFaint} wide /> : <AppText variant="helper" raw={inkMuted} style={{ flex: 1 }}>오늘은 얼마나 낭만적이었나요?</AppText>}
          </Pressable>
          <SongRow song={song} ink={ink} muted={inkMuted} tint={paperLine} onEdit={openSong} />
          <ScrollView ref={box} nestedScrollEnabled keyboardShouldPersistTaps="handled" style={{ maxHeight: boxMax }} scrollEventThrottle={32}
            onLayout={(ev) => { at.current.boxY = ev.nativeEvent.layout.y; }}
            onScroll={(ev) => { at.current.boxTop = ev.nativeEvent.contentOffset.y; }}
            onContentSizeChange={(_, h) => {
              const a = at.current;
              a.boxH = h;
              if (a.caretAtEnd && h > a.boxTop + boxMax) box.current?.scrollToEnd({ animated: false });
            }}>
            <TextInput
              key={`body${bodyKey}`}
              defaultValue={body.current}
              onChangeText={setBody}
              multiline
              scrollEnabled={false}
              onSelectionChange={(ev) => { at.current.caretAtEnd = ev.nativeEvent.selection.end >= body.current.length - 1; }}
              onPressIn={(ev) => { at.current.tapY = ev.nativeEvent.locationY; at.current.tapAt = Date.now(); }}
              onFocus={() => { if (Platform.OS === "web" || kbOpen.current) setTimeout(showBox, 350); }}
              placeholder="오늘의 장면을 한 장 남겨요"
              placeholderTextColor={inkMuted}
              accessibilityLabel="일기 내용"
              style={{ minHeight: Math.min(images.length ? 140 : 260, boxMax), color: ink, fontFamily: fontFamily(400), fontSize: tokens.type.bodyLg.size, lineHeight: 28, textAlignVertical: "top", outlineStyle: "none" as never }}
            />
          </ScrollView>
          {images.length ? (
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 8 }}>
              {images.map((u, i) => (
                <View key={u + i} style={{ width: "48.5%" }}>
                  <ZoomPhoto uri={u} label={`일기 사진 ${i + 1}`} others={false}><StoredImage uri={u} label={`일기 사진 ${i + 1}`} style={{ width: "100%", aspectRatio: 1, borderRadius: tokens.radius.md }} /></ZoomPhoto>
                  <Pressable onPress={() => setImages((xs) => xs.filter((_, j) => j !== i))} accessibilityRole="button" accessibilityLabel={`일기 사진 ${i + 1} 빼기`} hitSlop={8}
                    style={{ position: "absolute", top: 6, right: 6, width: 24, height: 24, borderRadius: 12, backgroundColor: c.surfaceButton, alignItems: "center", justifyContent: "center" }}>
                    <View style={{ width: 11, height: 2.5, borderRadius: 1, backgroundColor: c.text }} />
                  </Pressable>
                </View>
              ))}
            </View>
          ) : null}
        </View>
        <Pressable onPress={() => setSheet("visibility")} accessibilityRole="button" accessibilityLabel={`공개 범위 ${VISIBILITY_LABEL[visibility]}, 바꾸기`}
          style={{ flexDirection: "row", alignItems: "center", gap: 8, alignSelf: "flex-start", height: 36, paddingHorizontal: 12, borderRadius: 18, backgroundColor: c.surface }}>
          <VisibilityIcon value={visibility} color={c.text} size={15} />
          <AppText variant="helper" weight={600}>{`${VISIBILITY_WORD[visibility]} 볼 수 있어요`}</AppText>
          <ChevronDown size={14} color={c.textMuted} />
        </Pressable>
        {received.length ? (
          <View style={{ gap: 10 }} accessibilityLabel="받은 반응">
            <AppText variant="helper" color="textMuted">{`받은 반응 ${received.length}`}</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 12 }}>
              {received.map((r, i) => (
                <View key={i} style={{ alignItems: "center", gap: 2, width: 64 }}>
                  {r.kind === "sticker" ? <Sticker id={r.value} size={52} /> : <AppText style={{ fontSize: 34, lineHeight: 52 }}>{r.value}</AppText>}
                  <AppText variant="small" color="textMuted" numberOfLines={1}>{r.nickname ?? ""}</AppText>
                </View>
              ))}
            </View>
          </View>
        ) : null}
      </ScrollView>
      <View style={{ flexDirection: "row", paddingHorizontal: tokens.layout.gutter, paddingTop: 8, paddingBottom: insets.bottom + 8, borderTopWidth: 1, borderTopColor: c.sectionLine, backgroundColor: c.bg }}>
        {tool(<View style={{ width: 22, height: 22, borderRadius: 6, backgroundColor: bg ?? c.surfaceStrong, borderWidth: 1, borderColor: c.divider }} />, "종이 색", () => { setDraftBg(bg); setSheet("color"); })}
        {tool(<Image size={22} color={c.text} />, "사진", addPhoto)}
        {tool(<Droplet size={22} color={tokens.sticker.heart} />, "낭만 농도", () => { setDraftTemp(temp ?? 50); setSheet("temp"); })}
        {tool(<Music size={22} color={c.text} />, "노래", openSong)}
        {tool(<Stamp size={22} color={c.text} />, "기분 도장", () => setSheet("mood"))}
      </View>
      <KeyboardSpacer />
      {sheets}
    </View>
  );

  const CHIP = { flexDirection: "row" as const, alignItems: "center" as const, gap: 6, height: 36, paddingHorizontal: 12, borderRadius: 18, borderWidth: 1, borderColor: inkMuted };
  return (
    <View style={{ flex: 1, backgroundColor: background, paddingTop: insets.top }}>
      <ScreenHeader title="일기" close onBack={close} right={{ label: "완료", onPress: done }} ink={shownBg ? ink : undefined} />
      <ScrollView contentContainerStyle={{ padding: tokens.layout.gutter, gap: 18, paddingBottom: 40 }} keyboardShouldPersistTaps="handled">
        {(
        <>
        <View style={{ alignItems: "center", gap: 8, marginVertical: 8 }}>
          <Pressable onPress={() => setSheet("mood")} accessibilityRole="button" accessibilityLabel={emoji ? "오늘의 기분 스티커 바꾸기" : "오늘의 기분 고르기"}>
            {emoji ? <MoodMark value={emoji} size={72} /> : (
              <View style={{ width: 72, height: 72, alignItems: "center", justifyContent: "center" }}>
                <Svg width={72} height={72} style={{ position: "absolute" }}>
                  <Circle cx={36} cy={36} r={32} stroke={inkMuted} strokeWidth={2.5} strokeDasharray="6 6" fill="none" />
                </Svg>
                <SmilePlus size={32} color={inkMuted} />
              </View>
            )}
          </Pressable>
          {typeof temp === "number" ? (
            <Pressable onPress={() => { setDraftTemp(temp); setSheet("temp"); }} accessibilityRole="button" accessibilityLabel={`기분 온도 ${temp}도, 바꾸기`}>
              <MoodGauge temp={temp} ink={ink} track={inkMuted} />
            </Pressable>
          ) : null}
        </View>
        <View style={{ flexDirection: "row", alignItems: "center", gap: 14 }}>
          <StoredImage uri={profile.avatarUri} label="프로필 사진" style={{ width: 46, height: 46, borderRadius: 23 }} />
          <View style={{ gap: 2 }}>
            <AppText variant="bodyLg" weight={700} raw={ink}>{profile.nickname || "나"}</AppText>
            <View style={{ flexDirection: "row", alignItems: "center", gap: 10 }}>
              <AppText variant="body" raw={ink}>{`${y}년 ${m}월 ${d}일 ${WD[weekday(date)]}요일`}</AppText>
              <Pressable onPress={() => setSheet("visibility")} accessibilityRole="button" accessibilityLabel={`공개 범위 ${VISIBILITY_LABEL[visibility]}, 바꾸기`} style={{ flexDirection: "row", alignItems: "center", gap: 4 }}>
                <VisibilityIcon value={visibility} color={inkMuted} size={15} />
                <AppText variant="body" raw={ink}>{VISIBILITY_LABEL[visibility]}</AppText>
                <ChevronDown size={14} color={inkMuted} />
              </Pressable>
            </View>
          </View>
        </View>
        </>
        )}
        {images.map((u, i) => (
          <View key={u + i}>
            <ZoomPhoto uri={u} label={`일기 사진 ${i + 1}`} others={false}><StoredImage uri={u} label={`일기 사진 ${i + 1}`} style={{ width: "100%", aspectRatio: 1, borderRadius: tokens.radius.lg }} /></ZoomPhoto>
            <Pressable onPress={() => setImages((xs) => xs.filter((_, j) => j !== i))} accessibilityRole="button" accessibilityLabel={`일기 사진 ${i + 1} 빼기`} hitSlop={8}
              style={{ position: "absolute", top: 8, right: 8, width: 26, height: 26, borderRadius: 13, backgroundColor: c.surfaceButton, alignItems: "center", justifyContent: "center" }}>
              <View style={{ width: 12, height: 2.5, borderRadius: 1, backgroundColor: c.text }} />
            </Pressable>
          </View>
        ))}
        <TextInput
          key={`body${bodyKey}`}
          defaultValue={body.current}
          onChangeText={setBody}
          multiline
          placeholder="오늘은 어떤 하루였나요?"
          placeholderTextColor={inkMuted}
          accessibilityLabel="일기 내용"
          style={{ minHeight: images.length ? 120 : 320, color: ink, fontFamily: fontFamily(400), fontSize: tokens.type.bodyLg.size, lineHeight: 26, textAlignVertical: "top", outlineStyle: "none" as never }}
        />
        {received.length ? (
          <View style={{ gap: 10, marginTop: 8 }} accessibilityLabel="받은 반응">
            <AppText variant="helper" raw={inkMuted}>받은 반응 {received.length}</AppText>
            <View style={{ flexDirection: "row", flexWrap: "wrap", gap: 12 }}>
              {received.map((r, i) => (
                <View key={i} style={{ alignItems: "center", gap: 2, width: 64 }}>
                  {r.kind === "sticker" ? <Sticker id={r.value} size={52} /> : <AppText style={{ fontSize: 34, lineHeight: 52 }}>{r.value}</AppText>}
                  <AppText variant="small" raw={inkMuted} numberOfLines={1}>{r.nickname ?? ""}</AppText>
                </View>
              ))}
            </View>
          </View>
        ) : null}
      </ScrollView>

      <View style={DESIGN_TRIAL
        ? { flexDirection: "row", gap: 14, alignSelf: "center", paddingHorizontal: 14, paddingVertical: 8, marginBottom: insets.bottom + 10, borderRadius: 28, backgroundColor: c.surfaceButton }
        : { flexDirection: "row", gap: 14, paddingHorizontal: tokens.layout.gutter, paddingTop: 10, paddingBottom: insets.bottom + 10, backgroundColor: c.surfaceButton }}>
        <Pressable onPress={() => { setDraftBg(bg); setSheet("color"); }} accessibilityRole="button" accessibilityLabel="배경색" style={{ width: 40, height: 40, borderRadius: 20, overflow: "hidden", flexDirection: "row", flexWrap: "wrap" }}>
          {[DIARY_COLORS[1], DIARY_COLORS[20], DIARY_COLORS[33], DIARY_COLORS[39]].map((col) => <View key={col} style={{ width: "50%", height: "50%", backgroundColor: col ?? c.bg }} />)}
        </Pressable>
        <Pressable onPress={async () => {
            if (images.length >= 4) return notice("사진은 4장까지 넣을 수 있어요");
            const uri = await pickPhoto().catch(() => null);
            if (uri) setImages((xs) => [...xs, uri]);
          }} accessibilityRole="button" accessibilityLabel="사진 넣기" style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: c.surface, alignItems: "center", justifyContent: "center" }}>
          <Image size={21} color={c.menuPhoto} />
        </Pressable>
        <Pressable onPress={() => { setDraftTemp(temp ?? 50); setSheet("temp"); }} accessibilityRole="button" accessibilityLabel="기분 온도"
          style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: c.surface, alignItems: "center", justifyContent: "center" }}>
          <Thermometer size={21} color={tokens.sticker.heart} />
        </Pressable>
      </View>
      <KeyboardSpacer />

      {sheets}
    </View>
  );
}
