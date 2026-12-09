import { memo } from "react";
import Svg, { Circle, Ellipse, G, Line, Path, Polygon, Rect, Text as SvgText } from "react-native-svg";
import { DESIGN_TRIAL } from "../lib/variant";
import { tokens } from "../theme";
import { starPath } from "./Clover";
import { CLOVER_STICKERS, CloverSticker } from "./StickerClover";

/**
 * 마크 친구들 (립마크, user 2026-12-09: a new pack in the app's own idea): "마크", the app's four-point check star,
 * mint with a face, and a librarian's marking-note prop per sticker — stamps, books, a bookmark ribbon, a pencil,
 * "쉿". Our own drawing, in code. Used for reactions, in 대화 and as the diary's 기분 도장.
 *
 * Stored as an id ("mark.best"). The copy app's stickers ("clover.best") are drawn here as the 마크 of the same name,
 * so old reactions, messages and diaries still show; the copy app draws "mark.*" as its clover of the same name.
 */
const K = tokens.sticker;
type Eyes = "dot" | "happy" | "closed" | "heart" | "star" | "xd" | "big" | "wink" | "glasses";
type Mouth = "smile" | "grin" | "open" | "o" | "flat" | "frown" | "side" | "cat" | "shh";
type Def = { label: string; eyes: Eyes; mouth: Mouth; cheeks?: boolean; tilt?: number; prop?: () => React.ReactNode; under?: () => React.ReactNode };

const heartPath = (x: number, y: number, s: number) =>
  `M${x} ${y + s * 0.3} C${x} ${y - s * 0.2} ${x - s} ${y - s * 0.2} ${x - s} ${y + s * 0.25} C${x - s} ${y + s * 0.6} ${x} ${y + s * 0.85} ${x} ${y + s} ` +
  `C${x} ${y + s * 0.85} ${x + s} ${y + s * 0.6} ${x + s} ${y + s * 0.25} C${x + s} ${y - s * 0.2} ${x} ${y - s * 0.2} ${x} ${y + s * 0.3}Z`;
const sparkle = (cx: number, cy: number, r: number) =>
  `M${cx} ${cy - r} Q${cx + r * 0.15} ${cy - r * 0.15} ${cx + r} ${cy} Q${cx + r * 0.15} ${cy + r * 0.15} ${cx} ${cy + r} ` +
  `Q${cx - r * 0.15} ${cy + r * 0.15} ${cx - r} ${cy} Q${cx - r * 0.15} ${cy - r * 0.15} ${cx} ${cy - r}Z`;
const star5 = (cx: number, cy: number, r: number) =>
  Array.from({ length: 10 }, (_, i) => {
    const a = (Math.PI / 5) * i - Math.PI / 2, rr = i % 2 ? r * 0.45 : r;
    return `${(cx + rr * Math.cos(a)).toFixed(1)},${(cy + rr * Math.sin(a)).toFixed(1)}`;
  }).join(" ");

/** a round red library stamp with a word in it, a little turned */
const RoundStamp = ({ x, y, r, word, size }: { x: number; y: number; r: number; word: string; size: number }) => (
  <G transform={`rotate(-14 ${x} ${y})`}>
    <Circle cx={x} cy={y} r={r + 2} fill={K.white} />
    <Circle cx={x} cy={y} r={r} fill="none" stroke={K.stamp} strokeWidth={2.6} />
    <Circle cx={x} cy={y} r={r - 3.6} fill="none" stroke={K.stamp} strokeWidth={1} />
    <SvgText x={x} y={y + size * 0.36} fontSize={size} fontWeight="bold" fill={K.stamp} textAnchor="middle">{word}</SvgText>
  </G>
);
/** an open book seen from the front */
const OpenBook = ({ x, y, w, cover = K.purple }: { x: number; y: number; w: number; cover?: string }) => {
  const h = w * 0.5, m = x + w / 2;
  return (
    <G>
      <Path d={`M${x - 2} ${y + 2} L${m} ${y + h * 0.18 + 2} L${x + w + 2} ${y + 2} L${x + w + 2} ${y + h + 4} L${m} ${y + h + 4 + h * 0.12} L${x - 2} ${y + h + 4}Z`} fill={cover} />
      <Path d={`M${x} ${y} Q${x + w * 0.25} ${y - 3} ${m} ${y + h * 0.18} L${m} ${y + h + h * 0.12} Q${x + w * 0.25} ${y + h - 3} ${x} ${y + h}Z`} fill={K.paper} stroke={K.ink} strokeWidth={1.6} strokeLinejoin="round" />
      <Path d={`M${x + w} ${y} Q${x + w * 0.75} ${y - 3} ${m} ${y + h * 0.18} L${m} ${y + h + h * 0.12} Q${x + w * 0.75} ${y + h - 3} ${x + w} ${y + h}Z`} fill={K.paper} stroke={K.ink} strokeWidth={1.6} strokeLinejoin="round" />
      <Path d={`M${x + w * 0.12} ${y + h * 0.35} L${x + w * 0.38} ${y + h * 0.42} M${x + w * 0.12} ${y + h * 0.6} L${x + w * 0.38} ${y + h * 0.67} M${x + w * 0.62} ${y + h * 0.42} L${x + w * 0.88} ${y + h * 0.35} M${x + w * 0.62} ${y + h * 0.67} L${x + w * 0.88} ${y + h * 0.6}`} stroke={K.gray} strokeWidth={1.4} strokeLinecap="round" />
    </G>
  );
};
/** the green bookmark ribbon of the 립마크 icon */
const Ribbon = ({ x, y, w, h }: { x: number; y: number; w: number; h: number }) => (
  <Path d={`M${x} ${y} L${x + w} ${y} L${x + w} ${y + h} L${x + w / 2} ${y + h - w * 0.45} L${x} ${y + h}Z`} fill={K.ribbon} stroke={K.white} strokeWidth={1.6} strokeLinejoin="round" />
);

export const STICKERS: Record<string, Def> = {
  "mark.love": { label: "좋아해", eyes: "heart", mouth: "grin", cheeks: true,
    prop: () => <><Path d={heartPath(84, 8, 9)} fill={K.heart} stroke={K.white} strokeWidth={1.5} /><Path d={heartPath(16, 14, 6)} fill={K.heart} stroke={K.white} strokeWidth={1.5} /></> },
  "mark.best": { label: "최고", eyes: "happy", mouth: "grin", cheeks: true,
    prop: () => <><Polygon points="34,20 38,4 50,13 62,4 66,20" fill={K.gold} stroke={K.goldDark} strokeWidth={2.2} strokeLinejoin="round" /><Circle cx={50} cy={11} r={2.4} fill={K.heart} /></> },
  "mark.cheer": { label: "화이팅", eyes: "big", mouth: "open", tilt: -6,
    // a raised pencil
    prop: () => <G transform="rotate(30 84 30)"><Rect x={79} y={12} width={10} height={34} rx={1.5} fill={K.pencil} stroke={K.ink} strokeWidth={1.6} />
      <Rect x={79} y={10} width={10} height={6} rx={1.5} fill={K.heart} stroke={K.ink} strokeWidth={1.6} /><Path d="M79 46 L84 56 L89 46Z" fill={K.cream} stroke={K.ink} strokeWidth={1.6} strokeLinejoin="round" /><Path d="M82.5 52 L84 56 L85.5 52Z" fill={K.ink} /></G> },
  "mark.party": { label: "축하해", eyes: "happy", mouth: "open", cheeks: true,
    prop: () => <><Polygon points="50,0 40,20 60,20" fill={K.purple} stroke={K.white} strokeWidth={1.5} strokeLinejoin="round" /><Circle cx={50} cy={1.5} r={3.5} fill={K.gold} />
      <Rect x={12} y={16} width={6} height={6} fill={K.gold} transform="rotate(20 15 19)" /><Rect x={84} y={24} width={6} height={6} fill={K.heart} transform="rotate(-20 87 27)" />
      <Circle cx={90} cy={56} r={3} fill={K.tear} /><Circle cx={9} cy={50} r={3} fill={K.heart} /><Rect x={80} y={78} width={5} height={5} fill={K.ribbon} transform="rotate(30 82 80)" /></> },
  "mark.sparkle": { label: "반짝반짝", eyes: "star", mouth: "smile",
    prop: () => <><Path d={sparkle(86, 14, 9)} fill={K.gold} /><Path d={sparkle(13, 22, 6)} fill={K.gold} /><Path d={sparkle(88, 84, 5)} fill={K.gold} /></> },
  "mark.lol": { label: "웃겨", eyes: "xd", mouth: "open",
    prop: () => <><SvgText x={86} y={26} fontSize={17} fontWeight="bold" fill={K.purple} textAnchor="middle" transform="rotate(12 86 20)">ㅋㅋ</SvgText>
      <Path d="M32 50 C28 56 28 60 32 62 C36 60 36 56 32 50Z" fill={K.tear} /><Path d="M68 50 C64 56 64 60 68 62 C72 60 72 56 68 50Z" fill={K.tear} /></> },
  "mark.cry": { label: "슬퍼", eyes: "closed", mouth: "frown",
    prop: () => <><Path d="M40 52 C36 60 35 66 40 68 C45 66 44 60 40 52Z" fill={K.tear} /><Path d="M61 52 C58 58 57 62 61 64 C65 62 64 58 61 52Z" fill={K.tear} /></> },
  "mark.wow": { label: "놀랐어", eyes: "big", mouth: "o",
    prop: () => <><Path d="M86 6 L84 22" stroke={K.stamp} strokeWidth={6} strokeLinecap="round" /><Circle cx={83.5} cy={31} r={3.5} fill={K.stamp} />
      <Path d="M14 26 L20 30 M12 36 L19 37" stroke={K.stamp} strokeWidth={2.4} strokeLinecap="round" /></> },
  "mark.sweat": { label: "머쓱", eyes: "dot", mouth: "side",
    prop: () => <Path d="M72 26 C66 36 66 42 72 44 C78 42 78 36 72 26Z" fill={K.tear} stroke={K.white} strokeWidth={1.5} /> },
  "mark.sleep": { label: "졸려", eyes: "closed", mouth: "o",
    // tucked under an open book
    prop: () => <><OpenBook x={30} y={70} w={40} /><SvgText x={78} y={22} fontSize={17} fontWeight="bold" fill={K.purple}>Z</SvgText><SvgText x={89} y={11} fontSize={11} fontWeight="bold" fill={K.purple}>z</SvgText></> },
  "mark.hundred": { label: "100점", eyes: "happy", mouth: "grin", cheeks: true,
    prop: () => <RoundStamp x={80} y={22} r={15} word="100" size={11} /> },
  "mark.done": { label: "다 했다", eyes: "happy", mouth: "smile", cheeks: true,
    // the librarian's square 완료 stamp
    prop: () => <G transform="rotate(-12 80 80)"><Rect x={62} y={68} width={36} height={22} rx={3} fill={K.white} /><Rect x={64} y={70} width={32} height={18} rx={2} fill="none" stroke={K.stamp} strokeWidth={2.4} />
      <SvgText x={80} y={83.5} fontSize={11} fontWeight="bold" fill={K.stamp} textAnchor="middle">완료</SvgText></G> },
  "mark.thanks": { label: "고마워", eyes: "happy", mouth: "cat", cheeks: true,
    // a letter with a heart seal
    prop: () => <G transform="rotate(-10 80 80)"><Rect x={64} y={68} width={30} height={20} rx={2.5} fill={K.paper} stroke={K.ink} strokeWidth={1.6} />
      <Path d="M64.8 69 L79 80 L93.2 69" stroke={K.ink} strokeWidth={1.6} fill="none" strokeLinejoin="round" /><Path d={heartPath(79, 75, 4.5)} fill={K.heart} /></G> },
  "mark.coffee": { label: "커피 한잔", eyes: "wink", mouth: "smile",
    prop: () => <><Rect x={70} y={66} width={20} height={22} rx={4} fill={K.cream} stroke={K.brown} strokeWidth={2.4} />
      <Path d="M90 72 C97 72 97 82 90 82" stroke={K.brown} strokeWidth={2.4} fill="none" /><Path d="M76 60 C74 56 78 54 76 50 M84 60 C82 56 86 54 84 50" stroke={K.gray} strokeWidth={2} fill="none" strokeLinecap="round" /></> },
  "mark.study": { label: "공부 중", eyes: "glasses", mouth: "side",
    prop: () => <OpenBook x={56} y={70} w={36} cover={K.ribbon} /> },
  "mark.workout": { label: "운동 중", eyes: "big", mouth: "grin",
    prop: () => <><Rect x={64} y={80} width={30} height={4} rx={2} fill={K.gray} /><Rect x={60} y={72} width={7} height={20} rx={2} fill={K.purple} /><Rect x={91} y={72} width={7} height={20} rx={2} fill={K.purple} />
      <Path d="M24 24 L18 18 M18 30 L10 28" stroke={K.tear} strokeWidth={2.4} strokeLinecap="round" /></> },
  "mark.hmm": { label: "궁금해", eyes: "dot", mouth: "side",
    // a magnifying glass and a question mark
    prop: () => <><Circle cx={78} cy={76} r={9} fill={K.white} fillOpacity={0.6} stroke={K.ink} strokeWidth={2.6} /><Path d="M84.5 82.5 L94 92" stroke={K.brown} strokeWidth={4.5} strokeLinecap="round" />
      <SvgText x={82} y={28} fontSize={26} fontWeight="bold" fill={K.purple} textAnchor="middle">?</SvgText></> },
  "mark.shh": { label: "쉿", eyes: "closed", mouth: "shh",
    // the library's 쉿
    prop: () => <><Rect x={66} y={6} width={30} height={18} rx={9} fill={K.white} stroke={K.ink} strokeWidth={1.6} /><Path d="M72 23 L68 30 L78 23.5" fill={K.white} stroke={K.ink} strokeWidth={1.6} strokeLinejoin="round" />
      <SvgText x={81} y={19.5} fontSize={11} fontWeight="bold" fill={K.ink} textAnchor="middle">쉿!</SvgText></> },
  "mark.reading": { label: "읽는 중", eyes: "dot", mouth: "smile", cheeks: true,
    prop: () => <><OpenBook x={30} y={70} w={40} cover={K.heart} /><Ribbon x={47} y={70} w={6} h={22} /></> },
  "mark.bookmark": { label: "찜", eyes: "wink", mouth: "grin", cheeks: true,
    prop: () => <><Ribbon x={74} y={2} w={14} h={30} /><Path d={sparkle(16, 18, 6)} fill={K.gold} /></> },
  "mark.stamp": { label: "참 잘했어요", eyes: "happy", mouth: "grin", cheeks: true,
    // the teacher's red stamp: a big star in a double ring
    prop: () => <><RoundStamp x={80} y={78} r={16} word="" size={1} /><Polygon points={star5(80, 79, 9)} fill={K.stamp} /></> },
};
export const STICKER_IDS = DESIGN_TRIAL ? Object.keys(STICKERS) : Object.keys(CLOVER_STICKERS);
export const isSticker = (v: string) => v.startsWith("mark.") || v.startsWith("clover.");
const nameOf = (id: string) => id.replace(/^(mark|clover)\./, "");
export const stickerLabel = (id: string) => (DESIGN_TRIAL ? STICKERS[`mark.${nameOf(id)}`]?.label : CLOVER_STICKERS[`clover.${nameOf(id)}`]?.label) ?? "스티커";

function EyesShape({ kind }: { kind: Eyes }) {
  const L = 42, R = 58, y = 47;
  const line = { stroke: K.ink, strokeWidth: 3.2, fill: "none", strokeLinecap: "round" as const, strokeLinejoin: "round" as const };
  switch (kind) {
    case "happy": return <><Path d={`M${L - 4.5} ${y + 2} Q${L} ${y - 4.5} ${L + 4.5} ${y + 2}`} {...line} /><Path d={`M${R - 4.5} ${y + 2} Q${R} ${y - 4.5} ${R + 4.5} ${y + 2}`} {...line} /></>;
    case "closed": return <><Path d={`M${L - 4.5} ${y} Q${L} ${y + 4.5} ${L + 4.5} ${y}`} {...line} /><Path d={`M${R - 4.5} ${y} Q${R} ${y + 4.5} ${R + 4.5} ${y}`} {...line} /></>;
    case "heart": return <><Path d={heartPath(L, y - 4.5, 5)} fill={K.heart} /><Path d={heartPath(R, y - 4.5, 5)} fill={K.heart} /></>;
    case "star": return <><Path d={sparkle(L, y, 5.5)} fill={K.gold} stroke={K.goldDark} strokeWidth={0.8} /><Path d={sparkle(R, y, 5.5)} fill={K.gold} stroke={K.goldDark} strokeWidth={0.8} /></>;
    case "xd": return <><Path d={`M${L - 4} ${y - 4.5} L${L + 3.5} ${y} L${L - 4} ${y + 4.5}`} {...line} /><Path d={`M${R + 4} ${y - 4.5} L${R - 3.5} ${y} L${R + 4} ${y + 4.5}`} {...line} /></>;
    case "big": return <><Circle cx={L} cy={y} r={5} fill={K.ink} /><Circle cx={R} cy={y} r={5} fill={K.ink} /><Circle cx={L + 1.8} cy={y - 1.8} r={1.7} fill={K.white} /><Circle cx={R + 1.8} cy={y - 1.8} r={1.7} fill={K.white} /></>;
    case "wink": return <><Circle cx={L} cy={y} r={3.6} fill={K.ink} /><Path d={`M${R - 4.5} ${y + 1} Q${R} ${y - 3.5} ${R + 4.5} ${y + 1}`} {...line} /></>;
    // round reading glasses
    case "glasses": return <><Circle cx={L} cy={y} r={6.5} fill={K.white} fillOpacity={0.55} stroke={K.ink} strokeWidth={2.2} /><Circle cx={R} cy={y} r={6.5} fill={K.white} fillOpacity={0.55} stroke={K.ink} strokeWidth={2.2} />
      <Line x1={L + 6.5} y1={y} x2={R - 6.5} y2={y} stroke={K.ink} strokeWidth={2.2} /><Circle cx={L} cy={y} r={2.6} fill={K.ink} /><Circle cx={R} cy={y} r={2.6} fill={K.ink} /></>;
    default: return <><Circle cx={L} cy={y} r={3.6} fill={K.ink} /><Circle cx={R} cy={y} r={3.6} fill={K.ink} /></>;
  }
}

function MouthShape({ kind }: { kind: Mouth }) {
  const line = { stroke: K.ink, strokeWidth: 3.2, fill: "none", strokeLinecap: "round" as const };
  switch (kind) {
    case "grin": return <Path d="M43 55 Q50 66 57 55 Z" fill={K.ink} stroke={K.ink} strokeWidth={2} strokeLinejoin="round" />;
    case "open": return <><Path d="M43.5 55 Q50 68 56.5 55 Z" fill={K.ink} stroke={K.ink} strokeWidth={2} strokeLinejoin="round" /><Ellipse cx={50} cy={60.5} rx={3.4} ry={2.2} fill={K.cheek} /></>;
    case "o": return <Ellipse cx={50} cy={58} rx={3.4} ry={4.2} fill={K.ink} />;
    case "flat": return <Path d="M45.5 58 L54.5 58" {...line} />;
    case "frown": return <Path d="M45 61 Q50 55 55 61" {...line} />;
    case "side": return <Path d="M46 58 Q51.5 60 55 55.5" {...line} />;
    case "cat": return <Path d="M44 55.5 Q47 60 50 55.5 Q53 60 56 55.5" {...line} />;
    // a finger over closed lips
    case "shh": return <><Path d="M45.5 58 L54.5 58" {...line} /><Rect x={47} y={49} width={6} height={17} rx={3} fill={K.cream} stroke={K.ink} strokeWidth={1.6} /></>;
    default: return <Path d="M45 55.5 Q50 61.5 55 55.5" {...line} />;
  }
}

/** the 마크 body: the app's check star at 76% of the box (room for the props in the corners), a white sticker edge */
const BODY = { d: starPath(76), at: "translate(12 12)" };

const MarkSticker = memo(function MarkSticker({ id, size }: { id: string; size: number }) {
  const d = STICKERS[`mark.${nameOf(id)}`] ?? { label: "스티커", eyes: "dot" as const, mouth: "smile" as const };
  return (
    <Svg width={size} height={size} viewBox="0 0 100 100" accessibilityLabel={`${d.label} 스티커`}>
      {d.under?.()}
      <G transform={d.tilt ? `rotate(${d.tilt} 50 50)` : undefined}>
        <G transform={BODY.at}>
          <Path d={BODY.d} fill={K.white} stroke={K.white} strokeWidth={9} strokeLinejoin="round" />
          <Path d={BODY.d} fill={K.mark} stroke={K.markDark} strokeWidth={3} strokeLinejoin="round" />
        </G>
        {/* a soft shine on the upper left */}
        <Ellipse cx={38} cy={36} rx={6} ry={3.2} fill={K.white} opacity={0.45} transform="rotate(-35 38 36)" />
        {d.cheeks ? <><Ellipse cx={36} cy={55} rx={4.4} ry={2.6} fill={K.cheek} opacity={0.9} /><Ellipse cx={64} cy={55} rx={4.4} ry={2.6} fill={K.cheek} opacity={0.9} /></> : null}
        <EyesShape kind={d.eyes} />
        <MouthShape kind={d.mouth} />
      </G>
      {d.prop?.()}
    </Svg>
  );
});

/** A sticker by its id: 립마크 draws 마크 친구들, the copy app its clover friends (each takes the other's ids). */
export const Sticker = memo(function Sticker({ id, size = 64 }: { id: string; size?: number }) {
  return DESIGN_TRIAL ? <MarkSticker id={id} size={size} /> : <CloverSticker id={`clover.${nameOf(id)}`} size={size} />;
});
