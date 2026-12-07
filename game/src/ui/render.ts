import { ITEMS, MONSTERS } from '../core/data';
import type { Game } from '../core/game';
import { idx, tileAt } from '../core/map';
import { Tile, type Pos } from '../core/types';
import { sprite, spriteKeyForItem, spriteKeyForMonster } from './sprites';

export const TILE = 24;

interface LiveFx {
  x: number;
  y: number;
  text: string;
  color: string;
  born: number;
}

export interface DrawOpts {
  ascii: boolean;
  path: Pos[];
  targetId: number | null;
}

const ASCII_TILE: Record<number, [string, string]> = {
  [Tile.Floor]: ['.', '#4f4858'],
  [Tile.Wall]: ['#', '#8d8698'],
  [Tile.Corridor]: ['#', '#5a5363'],
  [Tile.Door]: ['+', '#c48a4a'],
  [Tile.Water]: ['~', '#4aa3e0'],
  [Tile.Stairs]: ['>', '#ffffff'],
  [Tile.Trap]: ['^', '#ff4d4d']
};
const ASCII_MON: Record<string, string> = {
  rat: '#c9a07a',
  goblin: '#6fd04a',
  bat: '#a08ac0',
  goblinWarrior: '#4fb03a',
  skeleton: '#e6e0cf',
  goblinShaman: '#4ac0c0',
  skeletonKnight: '#b8a8e8'
};
const ASCII_ITEM: Record<string, string> = { '$': '#f2c14e', '!': '#ff6a7a', '%': '#e07a5f', '(': '#ff9a3d', '?': '#b48cff', ')': '#c7cfdb', '[': '#c7cfdb' };

/** 지도 캔버스. 플레이어를 가운데 두고, 본 적 있는 칸은 어둡게, 지금 보이는 칸은 밝게 그린다. */
export class MapView {
  canvas: HTMLCanvasElement;
  private ctx: CanvasRenderingContext2D;
  private cssW = 0;
  private cssH = 0;
  private fx: LiveFx[] = [];
  private raf = 0;
  private last: { game: Game; opts: DrawOpts } | null = null;
  cam = { x: 0, y: 0 };

  constructor(private host: HTMLElement) {
    this.canvas = document.createElement('canvas');
    this.canvas.className = 'map-canvas';
    host.prepend(this.canvas);
    this.ctx = this.canvas.getContext('2d')!;
    new ResizeObserver(() => this.resize()).observe(host);
    this.resize();
  }

  private resize() {
    const r = this.host.getBoundingClientRect();
    const dpr = window.devicePixelRatio || 1;
    this.cssW = Math.max(1, Math.floor(r.width));
    this.cssH = Math.max(1, Math.floor(r.height));
    this.canvas.width = this.cssW * dpr;
    this.canvas.height = this.cssH * dpr;
    this.canvas.style.width = this.cssW + 'px';
    this.canvas.style.height = this.cssH + 'px';
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    if (this.last) this.draw(this.last.game, this.last.opts);
  }

  /** 화면 좌표 → 지도 칸 */
  tileFromClient(clientX: number, clientY: number): Pos {
    const r = this.canvas.getBoundingClientRect();
    return {
      x: Math.floor((clientX - r.left + this.cam.x) / TILE),
      y: Math.floor((clientY - r.top + this.cam.y) / TILE)
    };
  }

  addFx(list: { x: number; y: number; text: string; color: string }[]) {
    const now = performance.now();
    list.forEach((f, i) => this.fx.push({ ...f, born: now + i * 60 }));
    this.loop();
  }

  private loop() {
    if (this.raf) return;
    const tick = () => {
      this.raf = 0;
      if (this.last) this.draw(this.last.game, this.last.opts);
      if (this.fx.length) this.raf = requestAnimationFrame(tick);
    };
    this.raf = requestAnimationFrame(tick);
  }

  draw(game: Game, opts: DrawOpts) {
    this.last = { game, opts };
    const ctx = this.ctx;
    const lv = game.lv;
    const p = game.p;
    ctx.imageSmoothingEnabled = false;
    // 플레이어가 가운데 오게
    this.cam.x = Math.round(p.x * TILE + TILE / 2 - this.cssW / 2);
    this.cam.y = Math.round(p.y * TILE + TILE / 2 - this.cssH / 2);
    ctx.fillStyle = '#08070a';
    ctx.fillRect(0, 0, this.cssW, this.cssH);

    const x0 = Math.floor(this.cam.x / TILE);
    const y0 = Math.floor(this.cam.y / TILE);
    const x1 = Math.ceil((this.cam.x + this.cssW) / TILE);
    const y1 = Math.ceil((this.cam.y + this.cssH) / TILE);
    const pathSet = new Set(opts.path.map((q) => idx(lv, q.x, q.y)));
    const dest = opts.path[opts.path.length - 1];

    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) {
        if (x < 0 || y < 0 || x >= lv.w || y >= lv.h) continue;
        const i = idx(lv, x, y);
        if (!lv.seen[i]) continue;
        const sx = x * TILE - this.cam.x;
        const sy = y * TILE - this.cam.y;
        const t = lv.tiles[i];
        if (opts.ascii) this.asciiTile(t, sx, sy);
        else this.pixelTile(t, sx, sy, x, y);
        if (pathSet.has(i)) {
          ctx.fillStyle = 'rgba(232,178,58,0.28)';
          ctx.fillRect(sx + 7, sy + 7, TILE - 14, TILE - 14);
        }
      }
    }

    // 바닥의 물건(본 적 있는 칸이면 기억으로 그린다)
    for (const it of lv.items) {
      if (!lv.seen[idx(lv, it.x, it.y)]) continue;
      const sx = it.x * TILE - this.cam.x;
      const sy = it.y * TILE - this.cam.y;
      if (opts.ascii) {
        if (opts.ascii) this.asciiGlyph(ITEMS[it.item.kind].glyph, ASCII_ITEM[ITEMS[it.item.kind].glyph] ?? '#fff', sx, sy);
      } else this.spriteAt(spriteKeyForItem(it.item.kind), sx, sy);
    }

    // 어둠: 지금 안 보이는 칸은 어둡게 덮는다
    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) {
        if (x < 0 || y < 0 || x >= lv.w || y >= lv.h) continue;
        const i = idx(lv, x, y);
        if (lv.seen[i] && !game.visible.has(i)) {
          ctx.fillStyle = 'rgba(8,7,10,0.66)';
          ctx.fillRect(x * TILE - this.cam.x, y * TILE - this.cam.y, TILE, TILE);
        }
      }
    }

    // 괴물(지금 보이는 것만)
    for (const m of lv.monsters) {
      if (!game.visible.has(idx(lv, m.x, m.y))) continue;
      const sx = m.x * TILE - this.cam.x;
      const sy = m.y * TILE - this.cam.y;
      if (opts.ascii) this.asciiGlyph(MONSTERS[m.kind].glyph, ASCII_MON[m.kind], sx, sy);
      else this.spriteAt(spriteKeyForMonster(m.kind), sx, sy);
      if (m.hp < m.maxHp) {
        ctx.fillStyle = '#3a0f14';
        ctx.fillRect(sx + 3, sy - 4, 18, 3);
        ctx.fillStyle = '#e04a4a';
        ctx.fillRect(sx + 3, sy - 4, Math.max(1, Math.round((18 * m.hp) / m.maxHp)), 3);
      }
      if (!m.awake) {
        ctx.fillStyle = '#a8c8ff';
        ctx.font = "700 9px 'Press Start 2P', monospace";
        ctx.fillText('z', sx + 18, sy + 6);
      }
      if (m.id === opts.targetId) this.targetBox(sx, sy);
    }

    // 나
    const px = p.x * TILE - this.cam.x;
    const py = p.y * TILE - this.cam.y;
    if (opts.ascii) {
      ctx.fillStyle = '#2e2410';
      ctx.fillRect(px, py, TILE, TILE);
      this.asciiGlyph('@', '#ffd23f', px, py);
    } else this.spriteAt('hero', px, py);
    if (p.shieldUntil > game.state.turn) {
      ctx.strokeStyle = 'rgba(138,184,255,0.8)';
      ctx.lineWidth = 2;
      ctx.beginPath();
      ctx.arc(px + TILE / 2, py + TILE / 2, 14, 0, Math.PI * 2);
      ctx.stroke();
    }
    if (dest) {
      const dx = dest.x * TILE - this.cam.x;
      const dy = dest.y * TILE - this.cam.y;
      ctx.strokeStyle = '#ffd23f';
      ctx.lineWidth = 2;
      ctx.strokeRect(dx + 1, dy + 1, TILE - 2, TILE - 2);
    }

    // 빛: 내 주위만 따뜻하게, 멀어질수록 어둡게
    if (!opts.ascii) {
      const cx = px + TILE / 2;
      const cy = py + TILE / 2;
      const reach = game.sight() * TILE;
      const g = ctx.createRadialGradient(cx, cy, 0, cx, cy, reach + TILE * 2);
      g.addColorStop(0, 'rgba(255,180,90,0.16)');
      g.addColorStop(0.35, 'rgba(255,180,90,0.05)');
      g.addColorStop(0.6, 'rgba(6,4,10,0)');
      g.addColorStop(1, 'rgba(6,4,10,0.5)');
      ctx.fillStyle = g;
      ctx.fillRect(0, 0, this.cssW, this.cssH);
    }

    // 떠오르는 숫자
    const now = performance.now();
    this.fx = this.fx.filter((f) => now - f.born < 900);
    ctx.textAlign = 'center';
    ctx.font = "11px 'Press Start 2P', monospace";
    for (const f of this.fx) {
      const tt = Math.max(0, now - f.born) / 900;
      const fx = f.x * TILE - this.cam.x + TILE / 2;
      const fy = f.y * TILE - this.cam.y - 4 - tt * 22;
      ctx.globalAlpha = tt < 0.75 ? 1 : 1 - (tt - 0.75) / 0.25;
      ctx.fillStyle = '#140f16';
      ctx.fillText(f.text, fx + 2, fy + 2);
      ctx.fillStyle = f.color;
      ctx.fillText(f.text, fx, fy);
    }
    ctx.globalAlpha = 1;
    ctx.textAlign = 'start';
  }

  private spriteAt(key: string, sx: number, sy: number) {
    const s = sprite(key);
    if (s) this.ctx.drawImage(s, sx, sy, TILE, TILE);
  }

  private targetBox(sx: number, sy: number) {
    const ctx = this.ctx;
    ctx.save();
    ctx.strokeStyle = '#ffd23f';
    ctx.lineWidth = 2;
    ctx.setLineDash([5, 3]);
    ctx.lineDashOffset = -((performance.now() / 50) % 16);
    ctx.strokeRect(sx - 3, sy - 3, TILE + 6, TILE + 6);
    ctx.restore();
  }

  private asciiTile(t: Tile, sx: number, sy: number) {
    this.ctx.fillStyle = '#0b090d';
    this.ctx.fillRect(sx, sy, TILE, TILE);
    const g = ASCII_TILE[t];
    if (g) this.asciiGlyph(g[0], g[1], sx, sy);
  }

  private asciiGlyph(ch: string, color: string, sx: number, sy: number) {
    const ctx = this.ctx;
    ctx.fillStyle = color;
    ctx.font = "700 18px 'JetBrains Mono', ui-monospace, monospace";
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(ch, sx + TILE / 2, sy + TILE / 2 + 1);
    ctx.textAlign = 'start';
    ctx.textBaseline = 'alphabetic';
  }

  /** 시안의 CSS 무늬를 캔버스로 옮긴 칸 그림. 1단위 = 2px */
  private pixelTile(t: Tile, sx: number, sy: number, x: number, y: number) {
    const ctx = this.ctx;
    const u = TILE / 12;
    const floor = () => {
      ctx.fillStyle = '#2f2936';
      ctx.fillRect(sx, sy, TILE, TILE);
      ctx.fillStyle = 'rgba(0,0,0,0.28)';
      ctx.fillRect(sx, sy, TILE, 1);
      ctx.fillRect(sx, sy + TILE / 2, TILE, 1);
      ctx.fillRect(sx, sy, 1, TILE);
      ctx.fillRect(sx + TILE / 2, sy, 1, TILE);
    };
    switch (t) {
      case Tile.Floor:
        floor();
        break;
      case Tile.Trap:
        floor();
        ctx.fillStyle = '#c0392b';
        ctx.fillRect(sx + 4 * u, sy + 4 * u, 4 * u, 4 * u);
        ctx.fillStyle = '#ff6a5a';
        ctx.fillRect(sx + 5 * u, sy + 5 * u, 2 * u, 2 * u);
        break;
      case Tile.Wall: {
        ctx.fillStyle = '#5d5368';
        ctx.fillRect(sx, sy, TILE, TILE);
        ctx.fillStyle = '#3a3243';
        for (let r = 0; r < 3; r++) {
          const yy = sy + r * 9 * (TILE / 24);
          ctx.fillRect(sx, yy, TILE, 2);
          const off = (r + x + y) % 2 ? 6 : 0;
          ctx.fillRect(sx + off, yy, 2, 9 * (TILE / 24));
          ctx.fillRect(sx + off + 12, yy, 2, 9 * (TILE / 24));
        }
        // 아래가 바닥이면 벽 아래에 그림자
        if (tileAt(this.last!.game.lv, x, y + 1) !== Tile.Wall) {
          ctx.fillStyle = '#110d14';
          ctx.fillRect(sx, sy + TILE - 6, TILE, 6);
        }
        break;
      }
      case Tile.Corridor:
        ctx.fillStyle = '#19161d';
        ctx.fillRect(sx, sy, TILE, TILE);
        ctx.fillStyle = '#2c2733';
        for (let yy = 2; yy < TILE; yy += 8) for (let xx = 2; xx < TILE; xx += 8) ctx.fillRect(sx + xx, sy + yy, 3, 3);
        break;
      case Tile.Door:
        ctx.fillStyle = '#8a5530';
        ctx.fillRect(sx, sy, TILE, TILE);
        ctx.fillStyle = '#3b2414';
        for (let xx = 0; xx < TILE; xx += 6) ctx.fillRect(sx + xx, sy, 2, TILE);
        ctx.fillStyle = '#e8b23a';
        ctx.fillRect(sx + TILE - 7, sy + TILE / 2, 2, 2);
        break;
      case Tile.Water: {
        ctx.fillStyle = '#1f4a73';
        ctx.fillRect(sx, sy, TILE, TILE);
        ctx.fillStyle = 'rgba(150,210,255,0.35)';
        const ph = Math.floor(performance.now() / 600 + x) % 2;
        ctx.fillRect(sx + 2 + ph * 4, sy + 7, 8, 2);
        ctx.fillRect(sx + 12 - ph * 4, sy + 17, 8, 2);
        break;
      }
      case Tile.Stairs:
        for (let k = 0; k < 6; k++) {
          ctx.fillStyle = k % 2 ? '#221d28' : '#6a6176';
          ctx.fillRect(sx, sy + k * 4, TILE, 4);
        }
        break;
      default:
        break;
    }
  }
}
