import type { ItemKind, MonsterKind, SkillId } from './types';

export interface MonsterDef {
  name: string;
  glyph: string;
  hp: number;
  atk: number;
  def: number;
  xp: number;
  /** 나오는 층 범위 */
  minDepth: number;
  maxDepth: number;
  /** 등장 빈도 가중치 */
  weight: number;
  /** 제멋대로 움직일 확률(박쥐) */
  erratic?: number;
}

export const MONSTERS: Record<MonsterKind, MonsterDef> = {
  rat: { name: '거대 쥐', glyph: 'r', hp: 4, atk: 2, def: 0, xp: 2, minDepth: 1, maxDepth: 4, weight: 10 },
  goblin: { name: '고블린', glyph: 'g', hp: 7, atk: 3, def: 0, xp: 4, minDepth: 1, maxDepth: 6, weight: 10 },
  bat: { name: '동굴 박쥐', glyph: 'b', hp: 5, atk: 2, def: 0, xp: 3, minDepth: 2, maxDepth: 7, weight: 6, erratic: 0.5 },
  goblinWarrior: { name: '고블린 전사', glyph: 'G', hp: 13, atk: 5, def: 1, xp: 9, minDepth: 3, maxDepth: 9, weight: 7 },
  skeleton: { name: '해골 병사', glyph: 'Z', hp: 15, atk: 6, def: 2, xp: 12, minDepth: 4, maxDepth: 12, weight: 7 },
  goblinShaman: { name: '고블린 주술사', glyph: 'S', hp: 11, atk: 7, def: 1, xp: 14, minDepth: 5, maxDepth: 12, weight: 4 },
  skeletonKnight: { name: '해골 기사', glyph: 'K', hp: 28, atk: 9, def: 4, xp: 30, minDepth: 7, maxDepth: 99, weight: 5 }
};

export type ItemUse = 'drink' | 'eat' | 'light' | 'read' | 'wield' | 'wear' | 'none';

export interface ItemDef {
  name: string;
  glyph: string;
  use: ItemUse;
  stack: boolean;
  /** 장비 수치 */
  atk?: number;
  def?: number;
  minDepth: number;
  weight: number;
  price: number;
}

export const ITEMS: Record<ItemKind, ItemDef> = {
  gold: { name: '금화', glyph: '$', use: 'none', stack: true, minDepth: 1, weight: 14, price: 1 },
  potionHeal: { name: '치유 물약', glyph: '!', use: 'drink', stack: true, minDepth: 1, weight: 10, price: 40 },
  potionMana: { name: '마나 물약', glyph: '!', use: 'drink', stack: true, minDepth: 1, weight: 6, price: 50 },
  potionCure: { name: '해독 물약', glyph: '!', use: 'drink', stack: true, minDepth: 2, weight: 4, price: 35 },
  bread: { name: '빵', glyph: '%', use: 'eat', stack: true, minDepth: 1, weight: 9, price: 12 },
  meat: { name: '말린 고기', glyph: '%', use: 'eat', stack: true, minDepth: 2, weight: 5, price: 18 },
  torch: { name: '횃불', glyph: '(', use: 'light', stack: true, minDepth: 1, weight: 5, price: 15 },
  scrollTeleport: { name: '순간이동 두루마리', glyph: '?', use: 'read', stack: true, minDepth: 1, weight: 4, price: 60 },
  scrollMap: { name: '지도 두루마리', glyph: '?', use: 'read', stack: true, minDepth: 2, weight: 3, price: 80 },
  scrollFire: { name: '불꽃 두루마리', glyph: '?', use: 'read', stack: true, minDepth: 3, weight: 3, price: 120 },
  dagger: { name: '단검', glyph: ')', use: 'wield', stack: false, atk: 2, minDepth: 1, weight: 3, price: 60 },
  longsword: { name: '강철 장검', glyph: ')', use: 'wield', stack: false, atk: 4, minDepth: 3, weight: 2, price: 320 },
  axe: { name: '전투 도끼', glyph: ')', use: 'wield', stack: false, atk: 6, minDepth: 6, weight: 1, price: 600 },
  leather: { name: '가죽 갑옷', glyph: '[', use: 'wear', stack: false, def: 1, minDepth: 1, weight: 3, price: 180 },
  chain: { name: '사슬 갑옷', glyph: '[', use: 'wear', stack: false, def: 3, minDepth: 4, weight: 2, price: 450 },
  plate: { name: '판금 갑옷', glyph: '[', use: 'wear', stack: false, def: 5, minDepth: 8, weight: 1, price: 900 }
};

/** 읽기 전에는 진짜 이름 대신 보이는 가짜 이름. 원정마다 섞인다. */
export const SCROLL_FAKE_NAMES = ['흐린 글씨 두루마리', '붉은 인장 두루마리', '찢어진 두루마리', '별무늬 두루마리', '젖은 두루마리'];

export const SCROLLS: ItemKind[] = ['scrollTeleport', 'scrollMap', 'scrollFire'];

export interface SkillDef {
  name: string;
  icon: string;
  mp: number;
  /** 다시 쓰기까지 기다리는 턴 */
  cd: number;
  /** 배우는 레벨 */
  learn: number;
  needsTarget: boolean;
  desc: string;
}

export const SKILLS: Record<SkillId, SkillDef> = {
  dash: { name: '돌진', icon: 'dash', mp: 6, cd: 0, learn: 1, needsTarget: true, desc: '3칸 안의 대상에게 달려가 1.5배로 벤다' },
  spin: { name: '회전 베기', icon: 'spin', mp: 10, cd: 0, learn: 1, needsTarget: false, desc: '둘러싼 적을 모두 벤다' },
  shield: { name: '방패 막기', icon: 'shield', mp: 4, cd: 6, learn: 1, needsTarget: false, desc: '5턴 동안 받는 피해가 절반' },
  shout: { name: '전투 함성', icon: 'shout', mp: 12, cd: 15, learn: 2, needsTarget: false, desc: '보이는 적을 2턴 동안 얼어붙게 한다' },
  firstAid: { name: '응급 처치', icon: 'heal', mp: 8, cd: 10, learn: 1, needsTarget: false, desc: '최대 체력의 30%를 회복' },
  execute: { name: '처형', icon: 'spin', mp: 8, cd: 4, learn: 5, needsTarget: true, desc: '체력 30% 이하의 옆 적을 단번에 쓰러뜨린다' }
};

export const SKILL_ORDER: SkillId[] = ['dash', 'spin', 'shield', 'shout', 'firstAid', 'execute'];

export function xpForLevel(level: number): number {
  return Math.round(20 * Math.pow(level, 1.5));
}
