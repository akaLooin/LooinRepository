import { idx, inBounds, opaque, tileAt } from './map';
import type { Level } from './types';

/**
 * 플레이어 시야. 반지름 안의 둘레 칸마다 선을 쏴서 벽에 막히기 전까지 보이게 한다.
 * 벽 자체는 보이고, 그 너머는 안 보인다. 결과는 칸 번호 집합.
 */
export function computeFov(level: Level, ox: number, oy: number, radius: number): Set<number> {
  const vis = new Set<number>();
  vis.add(idx(level, ox, oy));
  const r2 = radius * radius + radius;
  for (let ty = oy - radius; ty <= oy + radius; ty++) {
    for (let tx = ox - radius; tx <= ox + radius; tx++) {
      if (tx !== ox - radius && tx !== ox + radius && ty !== oy - radius && ty !== oy + radius) continue;
      castLine(level, ox, oy, tx, ty, r2, vis);
    }
  }
  return vis;
}

function castLine(level: Level, x0: number, y0: number, x1: number, y1: number, r2: number, vis: Set<number>) {
  const dx = Math.abs(x1 - x0);
  const dy = Math.abs(y1 - y0);
  const sx = x0 < x1 ? 1 : -1;
  const sy = y0 < y1 ? 1 : -1;
  let err = dx - dy;
  let x = x0;
  let y = y0;
  for (;;) {
    if (x === x1 && y === y1) break;
    const e2 = 2 * err;
    if (e2 > -dy) {
      err -= dy;
      x += sx;
    }
    if (e2 < dx) {
      err += dx;
      y += sy;
    }
    if (!inBounds(level, x, y)) return;
    if ((x - x0) * (x - x0) + (y - y0) * (y - y0) > r2) return;
    vis.add(idx(level, x, y));
    if (opaque(tileAt(level, x, y))) return;
  }
}
