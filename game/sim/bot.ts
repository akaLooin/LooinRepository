// 난이도 점검용 자동 플레이 봇. `npx vite-node sim/bot.ts`
import { Game, dist, newGame } from '../src/core/game';
import { idx, tileAt, walkable } from '../src/core/map';
import { findPath } from '../src/core/path';
import { Tile, type Pos } from '../src/core/types';

function frontier(g: Game): Pos | null {
  const lv = g.lv;
  let best: Pos | null = null;
  let bd = 1e9;
  for (let y = 1; y < lv.h - 1; y++)
    for (let x = 1; x < lv.w - 1; x++) {
      const i = idx(lv, x, y);
      if (!lv.seen[i] || !walkable(lv.tiles[i])) continue;
      const open = [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dy]) => !lv.seen[idx(lv, x + dx, y + dy)]);
      if (!open) continue;
      const d = Math.abs(x - g.p.x) + Math.abs(y - g.p.y);
      if (d < bd && d > 0) {
        bd = d;
        best = { x, y };
      }
    }
  return best;
}

function nearestTile(g: Game, t: Tile): Pos | null {
  const lv = g.lv;
  let best: Pos | null = null;
  let bd = 1e9;
  lv.tiles.forEach((tt, i) => {
    if (tt !== t || !lv.seen[i]) return;
    const p = { x: i % lv.w, y: Math.floor(i / lv.w) };
    const d = dist(p, g.p);
    if (d < bd) {
      bd = d;
      best = p;
    }
  });
  return best;
}

function stepTo(g: Game, to: Pos): boolean {
  const path = g.pathTo(to) ?? findPath(g.lv, g.p, to, { known: g.lv.seen });
  if (!path || !path.length) return false;
  return g.move(path[0].x - g.p.x, path[0].y - g.p.y);
}

function play(seed: number, level: number) {
  const g = new Game(newGame(seed, { name: 'bot', level, xp: 0 }));
  const inv = (k: string) => g.p.inv.findIndex((i) => i.kind === k);
  let stuck = 0;
  while (!g.state.dead && g.state.turn < 20000) {
    const p = g.p;
    const adj = g.lv.monsters.find((m) => dist(m, p) === 1);
    if (p.hp < p.maxHp * 0.4 && inv('potionHeal') >= 0) { g.useItem(inv('potionHeal')); continue; }
    if (p.hp < p.maxHp * 0.5 && g.skillState('firstAid').ok) { g.useSkill('firstAid', null); continue; }
    if (p.hunger < 200 && (inv('bread') >= 0 || inv('meat') >= 0)) { g.useItem(inv('bread') >= 0 ? inv('bread') : inv('meat')); continue; }
    if (adj) { if (!g.move(adj.x - p.x, adj.y - p.y)) g.wait(); continue; }
    if (p.thirst < 300) {
      if (g.hereTile() === Tile.Water) { g.drink(); continue; }
      const w = nearestTile(g, Tile.Water);
      if (w && stepTo(g, w)) continue;
    }
    const t = g.nearestTarget();
    if (t && dist(t, p) <= 6 && stepTo(g, t)) continue;
    if (g.itemsHere().length) { if (g.pickup()) continue; }
    const it = g.lv.items.find((o) => g.lv.seen[idx(g.lv, o.x, o.y)] && dist(o, p) <= 8);
    if (it && stepTo(g, it)) continue;
    // 장비는 더 좋으면 바로 낀다
    const w = p.inv.findIndex((i) => ['longsword', 'axe', 'chain', 'plate', 'leather'].includes(i.kind));
    if (w >= 0) { g.useItem(w); continue; }
    const f = frontier(g);
    if (f && stepTo(g, f)) { stuck = 0; continue; }
    if (g.hereTile() === Tile.Stairs) { g.descend(); continue; }
    const s = nearestTile(g, Tile.Stairs);
    if (s && stepTo(g, s)) continue;
    g.wait();
    if (++stuck > 200) break;
  }
  return { depth: g.lv.depth, turn: g.state.turn, cause: g.state.dead?.cause ?? 'alive', level: g.p.level, kills: g.state.stats.kills };
}

for (const level of [1, 5]) {
  const res = Array.from({ length: 150 }, (_, i) => play(1000 + i, level));
  const depths = res.map((r) => r.depth).sort((a, b) => a - b);
  const causes: Record<string, number> = {};
  res.forEach((r) => (causes[r.cause] = (causes[r.cause] ?? 0) + 1));
  const avg = (k: 'turn' | 'kills' | 'level') => Math.round(res.reduce((s, r) => s + r[k], 0) / res.length);
  console.log(`hero Lv.${level}: median depth ${depths[75]}, p10 ${depths[15]}, p90 ${depths[135]}, max ${depths[149]}, avg turns ${avg('turn')}, kills ${avg('kills')}, end lv ${avg('level')}`);
  console.log('  causes', JSON.stringify(Object.entries(causes).sort((a, b) => b[1] - a[1]).slice(0, 8)));
}

// 문이 두 칸 붙어 생기는지 확인
let doubles = 0;
for (let s = 1; s <= 300; s++) {
  const g = new Game(newGame(s, { name: 'x', level: 1, xp: 0 }));
  const lv = g.lv;
  for (let y = 0; y < lv.h; y++) for (let x = 0; x < lv.w; x++)
    if (tileAt(lv, x, y) === Tile.Door && (tileAt(lv, x + 1, y) === Tile.Door || tileAt(lv, x, y + 1) === Tile.Door)) doubles++;
}
console.log('double doors in 300 floors:', doubles);
