import { Linking, Pressable, View } from "react-native";
import { AppText, Music, Play } from "../../components";
import type { DiarySong } from "../../data/types";
import { songLine, songUrl } from "../../lib/song";
import { tokens } from "../../theme";

export const playSong = (s: DiarySong) => Linking.openURL(songUrl(s)).catch(() => {});

/**
 * 오늘의 노래 (user, 2026-12-09) as a line on the diary page: a note, the song, and ▶ to listen (its link, or a
 * YouTube search). Without a song (and `onEdit`), an invitation to pick one.
 */
export function SongRow({ song, ink, muted, tint, onEdit }: { song?: DiarySong | null; ink: string; muted: string; tint: string; onEdit?: () => void }) {
  const body = (
    <>
      <Music size={16} color={tokens.sticker.purple} />
      <AppText variant="helper" weight={700} raw={ink}>오늘의 노래</AppText>
      <AppText variant="helper" raw={song ? ink : muted} numberOfLines={1} style={{ flex: 1 }}>{song ? songLine(song) : "오늘을 대표하는 노래는?"}</AppText>
    </>
  );
  return (
    <View style={{ flexDirection: "row", alignItems: "center", gap: 10, paddingVertical: 10, paddingHorizontal: 12, borderRadius: tokens.radius.md, backgroundColor: tint }}>
      {onEdit ? (
        <Pressable onPress={onEdit} accessibilityRole="button" accessibilityLabel={song ? `오늘의 노래 ${songLine(song)}, 바꾸기` : "오늘의 노래 정하기"}
          style={{ flex: 1, flexDirection: "row", alignItems: "center", gap: 10 }}>{body}</Pressable>
      ) : <View style={{ flex: 1, flexDirection: "row", alignItems: "center", gap: 10 }} accessibilityLabel={song ? `오늘의 노래 ${songLine(song)}` : undefined}>{body}</View>}
      {song ? (
        <Pressable onPress={() => playSong(song)} hitSlop={8} accessibilityRole="button" accessibilityLabel={`${song.title} 듣기`}
          style={{ width: 28, height: 28, borderRadius: 14, backgroundColor: tokens.sticker.purple, alignItems: "center", justifyContent: "center" }}>
          <Play size={13} color={tokens.sticker.white} fill={tokens.sticker.white} />
        </Pressable>
      ) : null}
    </View>
  );
}
