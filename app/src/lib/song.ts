import type { DiarySong } from "../data/types";

/** "제목 · 가수" */
export const songLine = (s: DiarySong) => (s.artist?.trim() ? `${s.title} · ${s.artist.trim()}` : s.title);

/** A link of its own (http/https only), else a YouTube search for the title and singer. */
export function songUrl(s: DiarySong): string {
  const u = s.url?.trim();
  if (u && /^https?:\/\/\S+$/i.test(u)) return u;
  return `https://www.youtube.com/results?search_query=${encodeURIComponent(`${s.title} ${s.artist ?? ""}`.trim())}`;
}
