import type { Hero } from './game';
import type { GameState, LogLine } from './types';

/** 쓰러진 원정 하나의 기록 = 차원의 도서관 서가에 꽂힌 책 한 권 */
export interface RunRecord {
  no: number;
  date: string;
  mode: 'solo';
  depth: number;
  cause: string;
  escaped: boolean;
  turns: number;
  kills: number;
  goldFound: number;
  goldKept: number;
  xpGained: number;
  level: number;
  lastLog: LogLine[];
}

export interface Meta {
  hero: Hero;
  /** 도서관에 맡겨 둔 금화 */
  bank: number;
  runs: RunRecord[];
  best: { depth: number; turns: number };
  totalKills: number;
}

const META_KEY = 'looin.meta.v1';
const RUN_KEY = 'looin.run.v1';

export function defaultMeta(): Meta {
  return { hero: { name: '로완', level: 1, xp: 0 }, bank: 0, runs: [], best: { depth: 0, turns: 0 }, totalKills: 0 };
}

function storage(): Storage | null {
  try {
    return typeof localStorage === 'undefined' ? null : localStorage;
  } catch {
    return null;
  }
}

export function loadMeta(): Meta {
  const raw = storage()?.getItem(META_KEY);
  if (!raw) return defaultMeta();
  try {
    return { ...defaultMeta(), ...JSON.parse(raw) };
  } catch {
    return defaultMeta();
  }
}

export function saveMeta(m: Meta) {
  storage()?.setItem(META_KEY, JSON.stringify(m));
}

export function loadRun(): GameState | null {
  const raw = storage()?.getItem(RUN_KEY);
  if (!raw) return null;
  try {
    const s = JSON.parse(raw) as GameState;
    return s.version === 1 && !s.dead ? s : null;
  } catch {
    return null;
  }
}

export function saveRun(s: GameState | null) {
  const st = storage();
  if (!st) return;
  if (s && !s.dead) st.setItem(RUN_KEY, JSON.stringify(s));
  else st.removeItem(RUN_KEY);
}

/** 원정이 끝났을 때: 기록을 남기고, 금화 절반과 경험치는 캐릭터에게 남긴다 */
export function settleRun(meta: Meta, s: GameState): RunRecord {
  const p = s.player;
  const goldKept = Math.floor(p.gold / 2);
  const rec: RunRecord = {
    no: (meta.runs[0]?.no ?? 0) + 1,
    date: new Date().toISOString(),
    mode: 'solo',
    depth: s.stats.maxDepth,
    cause: s.dead?.cause ?? '알 수 없음',
    escaped: false,
    turns: s.turn,
    kills: s.stats.kills,
    goldFound: s.stats.goldFound,
    goldKept,
    xpGained: s.stats.xpGained,
    level: p.level,
    lastLog: s.log.slice(-4)
  };
  meta.runs.unshift(rec);
  meta.runs = meta.runs.slice(0, 50);
  meta.bank += goldKept;
  meta.hero = { name: p.name, level: p.level, xp: p.xp };
  meta.totalKills += s.stats.kills;
  if (rec.depth > meta.best.depth) meta.best.depth = rec.depth;
  if (rec.turns > meta.best.turns) meta.best.turns = rec.turns;
  return rec;
}
