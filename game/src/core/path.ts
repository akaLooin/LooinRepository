import { idx, inBounds, tileAt, walkable } from './map';
import type { Level, Pos } from './types';

export const DIRS: Pos[] = [
  { x: 0, y: -1 },
  { x: 1, y: 0 },
  { x: 0, y: 1 },
  { x: -1, y: 0 },
  { x: 1, y: -1 },
  { x: 1, y: 1 },
  { x: -1, y: 1 },
  { x: -1, y: -1 }
];

/** 대각선으로 벽 모서리를 비집고 지나가는 것을 막는다(문 칸에서는 대각선 이동 불가) */
export function canStep(level: Level, x: number, y: number, dx: number, dy: number): boolean {
  const nx = x + dx;
  const ny = y + dy;
  if (!inBounds(level, nx, ny) || !walkable(tileAt(level, nx, ny))) return false;
  if (dx !== 0 && dy !== 0) {
    if (tileAt(level, x, y) === 4 || tileAt(level, nx, ny) === 4) return false; // Tile.Door
    if (!walkable(tileAt(level, x + dx, y)) && !walkable(tileAt(level, x, y + dy))) return false;
  }
  return true;
}

/**
 * 너비 우선 탐색으로 가장 짧은 길. 시작 칸은 빼고 도착 칸까지 돌려준다. 길이 없으면 null.
 * known이 있으면 이미 본 칸만 지나간다(모르는 곳으로 길을 그리지 않기 위해).
 * blocked 칸은 지나갈 수 없다(괴물 등). 도착 칸은 blocked여도 된다.
 */
export function findPath(
  level: Level,
  from: Pos,
  to: Pos,
  opts: { known?: boolean[]; blocked?: Set<number>; maxLen?: number } = {}
): Pos[] | null {
  if (from.x === to.x && from.y === to.y) return [];
  const start = idx(level, from.x, from.y);
  const goal = idx(level, to.x, to.y);
  const prev = new Map<number, number>();
  prev.set(start, -1);
  let frontier = [start];
  let depth = 0;
  const maxLen = opts.maxLen ?? 400;
  while (frontier.length && depth < maxLen) {
    const next: number[] = [];
    for (const cur of frontier) {
      const cx = cur % level.w;
      const cy = Math.floor(cur / level.w);
      for (const d of DIRS) {
        if (!canStep(level, cx, cy, d.x, d.y)) continue;
        const n = idx(level, cx + d.x, cy + d.y);
        if (prev.has(n)) continue;
        if (opts.known && !opts.known[n]) continue;
        if (n !== goal && opts.blocked?.has(n)) continue;
        prev.set(n, cur);
        if (n === goal) {
          const out: Pos[] = [];
          let c = n;
          while (c !== start) {
            out.push({ x: c % level.w, y: Math.floor(c / level.w) });
            c = prev.get(c)!;
          }
          return out.reverse();
        }
        next.push(n);
      }
    }
    frontier = next;
    depth++;
  }
  return null;
}
