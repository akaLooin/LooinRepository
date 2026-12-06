import { ORES, WORLD_W, stratumOf } from './config';

// 타일 종류. 0 이상은 광물 인덱스(ORES).
export const AIR = -1;
export const SOIL = -2;
export const ROCK = -3;
export const GAS = -4; // 캐면 터져서 선체가 상한다

// 좌표와 시드만으로 항상 같은 값을 내는 해시 (0..1)
export const hash01 = (seed: number, x: number, y: number, salt = 0): number => {
  let h = (seed ^ Math.imul(x + 374761393, 668265263) ^ Math.imul(y + 1274126177, 2246822519) ^ Math.imul(salt + 1, 3266489917)) | 0;
  h = Math.imul(h ^ (h >>> 15), 2246822519);
  h = Math.imul(h ^ (h >>> 13), 3266489917);
  h ^= h >>> 16;
  return (h >>> 0) / 4294967296;
};

// 지층에서 나올 수 있는 광물 중 하나를 고른다. 새로 열린(비싼) 광물일수록 드물다.
export const pickOre = (stratum: number, r: number): number => {
  const pool: number[] = [];
  ORES.forEach((o, i) => {
    if (o.minStratum <= stratum) pool.push(i);
  });
  const recent = pool.slice(-4); // 그 지층의 주력 광물 4종
  const weights = recent.map((_, i) => recent.length - i); // 싼 것일수록 흔하다
  const total = weights.reduce((a, b) => a + b, 0);
  let t = r * total;
  for (let i = 0; i < recent.length; i++) {
    t -= weights[i];
    if (t < 0) return recent[i];
  }
  return recent[recent.length - 1];
};

// 캐기 전의 원래 지형
export const generate = (seed: number, x: number, y: number): number => {
  if (y < 0) return AIR;
  if (x < 0 || x >= WORLD_W) return ROCK;
  const s = stratumOf(y);
  const r = hash01(seed, x, y);
  if (y === 0) return SOIL; // 첫 줄은 항상 흙
  const oreChance = 0.09 + Math.min(0.05, s * 0.005);
  const rockChance = Math.min(0.2, 0.06 + s * 0.012);
  const gasChance = s === 0 ? 0 : Math.min(0.06, 0.015 + s * 0.005);
  if (r < oreChance) return pickOre(s, hash01(seed, x, y, 1));
  if (r < oreChance + rockChance) return ROCK;
  if (r < oreChance + rockChance + gasChance) return GAS;
  return SOIL;
};

export class World {
  readonly dug = new Set<number>();

  constructor(public seed: number, dug: number[] = []) {
    for (const k of dug) this.dug.add(k);
  }

  static key(x: number, y: number): number {
    return y * WORLD_W + x;
  }

  get(x: number, y: number): number {
    if (y < 0) return AIR;
    if (x < 0 || x >= WORLD_W) return ROCK;
    if (this.dug.has(World.key(x, y))) return AIR;
    return generate(this.seed, x, y);
  }

  // 캐낸 뒤, 원래 있던 타일 종류를 돌려준다
  dig(x: number, y: number): number {
    const t = this.get(x, y);
    if (t !== AIR && y >= 0 && x >= 0 && x < WORLD_W) this.dug.add(World.key(x, y));
    return t;
  }
}
