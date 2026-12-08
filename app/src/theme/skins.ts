import type { FontFace } from "./fonts";
import type { Palette } from "./tokens";

/**
 * 스킨 (user, 2026-11-23): whole looks the user can own and switch in 설정 → 스킨; a shop to get more comes later.
 * A skin sets colours (and so light or dark), may set a font, a shape (square corners) and a decoration.
 * Each one only borrows a mood: no characters, logos, names or pictures from any film, game or brand.
 *
 * - 황혼의 재즈 (twilight jazz): a city evening turning to night: deep indigo and violet sky, warm gold lamplight,
 *   a pink-orange horizon, small twinkling stars.
 * - 8비트 모험 (8-bit adventure): an old handheld game's adventure: cream paper, black pixel frames, square corners,
 *   a pixel font, bright red and blue.
 * - 설레는 마음 (love, 2026-11-23): soft pink paper, rose accents, small hearts floating up.
 * - 첫눈 오는 날 (winter, 2026-11-23): white snow and pale sky blue, flakes drifting down.
 * - 슈퍼메카닉 (mecha, 2026-12-08): gunmetal and brushed steel, hazard orange and cyan lights, a cockpit HUD with
 *   corner brackets and a scan line, steel-edged panels.
 * - 신선놀음 (ink, 2026-12-08): an ink-wash painting on hanji: ivory paper, ink black, a cinnabar seal, misty
 *   mountains in layers of ink, mist drifting and plum petals falling.
 * 2026-12-08: every skin got more of its own life (shooting stars, pixel sparkles, a pink glow, a snow bank).
 */
export type SkinId = "default" | "twilight" | "pixel" | "love" | "winter" | "mecha" | "ink";
export type Skin = {
  id: SkinId;
  name: string;
  desc: string;
  /** forced light or dark; null = the 테마 setting decides */
  scheme: "dark" | "light" | null;
  colors: Partial<Palette>;
  font?: FontFace;
  /** square corners and black frames */
  square?: boolean;
  decor?: "stars" | "hearts" | "snow" | "mecha" | "ink" | "pixel";
  /** a thin edge on cards, sheets and bars (슈퍼메카닉: steel) */
  frame?: { width: number; color: string };
  /** corners no rounder than this (슈퍼메카닉: machined edges) */
  radiusMax?: number;
  /** a few colours for the preview card in 설정 → 스킨 */
  swatch: string[];
};

export const SKINS: Record<SkinId, Skin> = {
  default: { id: "default", name: "립마크 기본", desc: "깔끔한 기본 모습. 테마 설정(다크·라이트)을 따라요.", scheme: null, colors: {}, swatch: ["#000000", "#1c1c1c", "#00ff7f", "#ffffff"] },
  twilight: {
    id: "twilight", name: "황혼의 재즈", desc: "해 질 녘 도시의 보랏빛 하늘, 금빛 가로등, 반짝이는 별과 가끔 지나가는 별똥별, 지평선의 노을빛.", scheme: "dark", decor: "stars",
    swatch: ["#151235", "#2a2462", "#f5c542", "#ff8fa8"],
    colors: {
      bg: "#151235", surface: "#211c4f", surfaceRaised: "#1c1846", surfaceInput: "#29235f", surfaceRow: "#2c2666", surfaceButton: "#332c70",
      surfaceStrong: "#3a3279", selectedDay: "#3a3279", text: "#f8f1e3", textSecondary: "#d4cdef", textMuted: "#a19ccf", textPlaceholder: "#7f79ad",
      iconInactive: "#7f79ad", accent: "#f5c542", onAccent: "#151235", sunday: "#ff8fa8", saturday: "#86cdff", dday: "#ff8fa8", sectionLine: "#2f2966",
      todayCell: "#3a3279", divider: "#2f2966", grabber: "#4a4290", cloverEmpty: "#3d3678", selectedBg: "#f5c542", onSelected: "#151235",
      toggleOn: "#f5c542", toggleOff: "#3d3678", dropTarget: "#4a3f8f", spanDone: "#4a4290", hourLine: "#2a2560", nowLine: "#ff8fa8", danger: "#ff7a8a",
      cloverNumber: "#f8f1e3", info: "#86cdff", play: "#f5c542",
    },
  },
  pixel: {
    id: "pixel", name: "8비트 모험", desc: "옛 휴대용 게임기 속 모험처럼. 네모난 창, 검은 테두리, 픽셀 글씨, 반짝이는 픽셀 별과 흘러가는 구름.", scheme: "light", font: "galmuri", square: true, decor: "pixel",
    swatch: ["#f4efdc", "#ffffff", "#d8402e", "#2f5fcf"],
    colors: {
      bg: "#f4efdc", surface: "#fffdf4", surfaceRaised: "#fffdf4", surfaceInput: "#efe8cf", surfaceRow: "#e8e0c2", surfaceButton: "#e8e0c2",
      surfaceStrong: "#e2d9b8", selectedDay: "#e2d9b8", text: "#1d1d1d", textSecondary: "#3c3c3c", textMuted: "#6d6a5c", textPlaceholder: "#9b977f",
      iconInactive: "#8d8970", accent: "#d8402e", onAccent: "#ffffff", sunday: "#d8402e", saturday: "#2f5fcf", dday: "#d8402e", sectionLine: "#1d1d1d",
      todayCell: "#e2d9b8", divider: "#cfc6a5", grabber: "#1d1d1d", cloverEmpty: "#cfc6a5", selectedBg: "#1d1d1d", onSelected: "#fffdf4",
      toggleOn: "#2f5fcf", toggleOff: "#cfc6a5", dropTarget: "#f2c94c", spanDone: "#b9b193", hourLine: "#e2d9b8", nowLine: "#d8402e", danger: "#d8402e",
      cloverNumber: "#1d1d1d", info: "#2f5fcf", play: "#d8402e", checkWhite: "#ffffff",
    },
  },
  love: {
    id: "love", name: "설레는 마음", desc: "연분홍 편지지에 장밋빛 포인트, 크고 작은 하트가 둥실 떠오르고 반짝임이 스쳐요.", scheme: "light", decor: "hearts",
    swatch: ["#FFF0F4", "#FFFFFF", "#FF5C8A", "#E8456B"],
    colors: {
      bg: "#FFF0F4", surface: "#FFFFFF", surfaceRaised: "#FFFFFF", surfaceInput: "#FFE4EC", surfaceRow: "#FFE9F0", surfaceButton: "#FFE1EA",
      surfaceStrong: "#FFD3E0", selectedDay: "#FFD3E0", text: "#4A2333", textSecondary: "#6E3A50", textMuted: "#A26A80", textPlaceholder: "#C99AAD",
      iconInactive: "#C08AA0", accent: "#FF5C8A", onAccent: "#FFFFFF", sunday: "#E8456B", saturday: "#7A6CF0", dday: "#E8456B", sectionLine: "#F6CFDC",
      todayCell: "#FFD3E0", divider: "#F6CFDC", grabber: "#E7A9BE", cloverEmpty: "#F7CFDC", selectedBg: "#FF5C8A", onSelected: "#FFFFFF",
      toggleOn: "#FF5C8A", toggleOff: "#F2C4D3", dropTarget: "#FFC2D6", spanDone: "#E7B8C7", hourLine: "#FBE0E9", nowLine: "#FF5C8A", danger: "#E0435F",
      cloverNumber: "#4A2333", info: "#7A6CF0", play: "#FF5C8A", checkWhite: "#FFFFFF",
    },
  },
  winter: {
    id: "winter", name: "첫눈 오는 날", desc: "하얀 눈과 맑은 하늘색, 멀고 가까운 눈송이, 아래에 소복이 쌓인 눈.", scheme: "light", decor: "snow",
    swatch: ["#F3F9FF", "#FFFFFF", "#4AA8E8", "#9BD0F5"],
    colors: {
      bg: "#F3F9FF", surface: "#FFFFFF", surfaceRaised: "#FFFFFF", surfaceInput: "#E6F2FC", surfaceRow: "#EAF4FD", surfaceButton: "#E1EFFB",
      surfaceStrong: "#D3E7F8", selectedDay: "#D3E7F8", text: "#1E3550", textSecondary: "#3C5A7A", textMuted: "#6F8BA8", textPlaceholder: "#9DB4CB",
      iconInactive: "#8EA8C2", accent: "#4AA8E8", onAccent: "#FFFFFF", sunday: "#E0627A", saturday: "#3B86D6", dday: "#E0627A", sectionLine: "#D6E6F5",
      todayCell: "#D3E7F8", divider: "#D6E6F5", grabber: "#A9C6E2", cloverEmpty: "#D5E5F4", selectedBg: "#4AA8E8", onSelected: "#FFFFFF",
      toggleOn: "#4AA8E8", toggleOff: "#C9DDF0", dropTarget: "#BFE0F8", spanDone: "#B8CCE0", hourLine: "#E3EEF9", nowLine: "#4AA8E8", danger: "#D9536A",
      cloverNumber: "#1E3550", info: "#3B86D6", play: "#4AA8E8", checkWhite: "#FFFFFF",
    },
  },
  mecha: {
    id: "mecha", name: "슈퍼메카닉", desc: "건메탈과 브러시드 스틸, 위험 표시 주황과 시안 불빛. 조종석 화면처럼 모서리 표시와 지나가는 스캔 빛.", scheme: "dark", decor: "mecha",
    frame: { width: 1, color: "#56636F" }, radiusMax: 6,
    swatch: ["#0E1114", "#1C2228", "#FF8A1F", "#3FD0FF"],
    colors: {
      bg: "#0E1114", surface: "#1A1F25", surfaceRaised: "#161B20", surfaceInput: "#222930", surfaceRow: "#232A32", surfaceButton: "#28303A",
      surfaceStrong: "#2E3742", selectedDay: "#2E3742", text: "#E6EDF3", textSecondary: "#AAB6C2", textMuted: "#7D8A97", textPlaceholder: "#5D6974",
      iconInactive: "#6A7784", accent: "#FF8A1F", onAccent: "#0E1114", sunday: "#FF5A5A", saturday: "#3FD0FF", dday: "#FF5A5A", sectionLine: "#29313A",
      todayCell: "#2E3742", divider: "#29313A", grabber: "#56636F", cloverEmpty: "#2E3742", selectedBg: "#FF8A1F", onSelected: "#0E1114",
      toggleOn: "#3FD0FF", toggleOff: "#2E3742", dropTarget: "#3A4A58", spanDone: "#3A4450", hourLine: "#1E242B", nowLine: "#FF8A1F", danger: "#FF5A5A",
      cloverNumber: "#E6EDF3", info: "#3FD0FF", play: "#FF8A1F",
    },
  },
  ink: {
    id: "ink", name: "신선놀음", desc: "한지 위의 수묵화. 먹빛 글씨와 붉은 낙관, 겹겹의 먼 산과 흘러가는 안개, 흩날리는 매화 꽃잎.", scheme: "light", decor: "ink", radiusMax: 10,
    swatch: ["#F4EFE3", "#FBF8F0", "#1F1B16", "#B23A2B"],
    colors: {
      bg: "#F4EFE3", surface: "#FBF8F0", surfaceRaised: "#FBF8F0", surfaceInput: "#EEE7D6", surfaceRow: "#EFE8D8", surfaceButton: "#E9E1CE",
      surfaceStrong: "#E2D8C2", selectedDay: "#E2D8C2", text: "#1F1B16", textSecondary: "#4A433A", textMuted: "#7D7465", textPlaceholder: "#A79E8D",
      iconInactive: "#9A907E", accent: "#B23A2B", onAccent: "#FBF8F0", sunday: "#B23A2B", saturday: "#3C5A6B", dday: "#B23A2B", sectionLine: "#DDD3BE",
      todayCell: "#E2D8C2", divider: "#DDD3BE", grabber: "#B8AD97", cloverEmpty: "#DCD2BC", selectedBg: "#1F1B16", onSelected: "#FBF8F0",
      toggleOn: "#4E6B4A", toggleOff: "#D6CCB5", dropTarget: "#E8D9B5", spanDone: "#CFC4AC", hourLine: "#E8E0CE", nowLine: "#B23A2B", danger: "#B23A2B",
      cloverNumber: "#1F1B16", info: "#3C5A6B", play: "#B23A2B", checkWhite: "#FFFFFF",
    },
  },
};

export const SKIN_ORDER: SkinId[] = ["default", "twilight", "pixel", "love", "winter", "mecha", "ink"];
/** Skins everyone has for now (the shop comes later): listed even when the saved owned list is older. */
export const FREE_SKINS: SkinId[] = ["default", "twilight", "pixel", "love", "winter", "mecha", "ink"];
export const skinOf = (id: string | undefined): Skin => SKINS[(id as SkinId) in SKINS ? (id as SkinId) : "default"];

/** Square corners for the pixel skin (pills too, so buttons look like a game's menu boxes). */
export const pixelRadius = (r: number) => Math.min(r, 3);
